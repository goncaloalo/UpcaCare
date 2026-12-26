package pt.upcacare.app.repositories

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.MainActivity

/**
 * Alarmes exatos das tomas, como num despertador. Cada toma pendente das próximas 72 horas tem um alarme
 * no AlarmManager (setAlarmClock), que o Android dispara à hora certa mesmo com a aplicação fechada.
 * Quando há alterações nas tomas (nova toma, toma confirmada, toma adiada, medicamento editado ou excluído)
 * os alarmes são sincronizados; depois de reiniciar o telemóvel são agendados outra vez.
 */
object AlarmesTomas {
    private const val TAG = "AlarmesTomas"
    private const val PREFS = "alarmes_tomas"
    private const val CHAVE = "agendados"
    private const val ACAO = "pt.upcacare.app.ALARME_TOMA"
    private const val JANELA_MS = 72L * 60 * 60 * 1000
    private const val MAXIMO = 100

    private var iniciado = false
    private var listener: ListenerRegistration? = null
    private var listenerPreferencias: ListenerRegistration? = null
    private var notificacoesAtivas = true
    private var conta: String? = null
    private var ultimasTomas: List<DocumentSnapshot>? = null

    // Alarmes exatos precisam de permissão (Android 12+); sem ela usa-se um alarme aproximado
    fun podeAgendarExatos(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    // Chamado quando a app volta ao ecrã (por exemplo depois de o utilizador dar a permissão)
    @Synchronized
    fun reagendar(context: Context) {
        if (conta != FirebaseAuth.getInstance().currentUser?.uid) return
        try {
            aplicar(context.applicationContext, conta ?: return, ultimasTomas ?: return)
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao reagendar alarmes", e)
        }
    }

    // Chamado uma vez quando a aplicação arranca; acompanha o início e o fim de sessão.
    @Synchronized
    fun iniciar(context: Context) {
        if (iniciado) return
        iniciado = true
        val app = context.applicationContext
        FirebaseAuth.getInstance().addAuthStateListener { auth ->

            listener?.remove()
            listener = null
            listenerPreferencias?.remove()
            listenerPreferencias = null
            notificacoesAtivas = true
            val uid = auth.currentUser?.uid
            ultimasTomas = null
            conta = uid
            if (uid == null) {
                cancelarTodos(app)
            } else {
                // "Notificações ativas" desligado: cancela os alarmes; ao voltar a ligar, agenda-os de novo
                listenerPreferencias = FirebaseFirestore.getInstance().collection("users").document(uid)
                    .collection("preferenciasNotificacao").document("config")
                    .addSnapshotListener { snapshot, erro ->
                        if (erro == null && snapshot != null && conta == uid) {
                            notificacoesAtivas = snapshot.getBoolean("notificacoesAtivas") ?: true
                            if (!notificacoesAtivas) NotificacoesHelper.limparTomasResolvidas(app, emptySet())
                            reagendar(app)
                        }
                    }
                listener = FirebaseFirestore.getInstance().collection("users").document(uid)
                    .collection("tomas").whereEqualTo("estado", "pendente")
                    .addSnapshotListener { snapshot, erro ->
                        if (erro == null && snapshot != null && conta == uid) {
                            ultimasTomas = snapshot.documents
                            reagendar(app)
                        } else if (erro != null) Log.e(TAG, "Falha ao obter tomas", erro)
                    }
            }
        }
    }

    private data class TomaAlarme(
        val id: String,
        val nome: String,
        val medicamentoId: String?,
        val prevista: Long,
        val quando: Long
    )

    private fun intentDoAlarme(context: Context, tomaId: String): Intent =
        Intent(context, AlarmeTomaReceiver::class.java)
            .setAction(ACAO)
            .setData(Uri.parse("upcacare://toma/$tomaId"))

    private fun agendarUma(
        context: Context,
        uid: String,
        tomaId: String,
        nome: String,
        medicamentoId: String?,
        hora: Long,
        quando: Long
    ) {
        val gestor = context.getSystemService(AlarmManager::class.java)
        val operacao = PendingIntent.getBroadcast(
            context, 0,
            intentDoAlarme(context, tomaId)
                .putExtra(NotificacoesHelper.EXTRA_UTENTE_ID, uid)
                .putExtra(NotificacoesHelper.EXTRA_TOMA_ID, tomaId)
                .putExtra(NotificacoesHelper.EXTRA_NOME, nome)
                .putExtra(NotificacoesHelper.EXTRA_HORA, hora)
                .apply {
                    if (!medicamentoId.isNullOrBlank()) {
                        putExtra(NotificacoesHelper.EXTRA_MEDICAMENTO_ID, medicamentoId)
                    }
                },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val abrirApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (podeAgendarExatos(context)) {
                gestor.setAlarmClock(AlarmManager.AlarmClockInfo(quando, abrirApp), operacao)
            } else {
                // Sem a permissão de alarmes exatos: alarme aproximado (pode atrasar alguns minutos)
                gestor.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, operacao)
                Log.w(TAG, "Sem permissão para alarmes exatos")
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "O sistema recusou o alarme", e)
            gestor.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, operacao)
        }
    }

    private fun cancelarUma(context: Context, tomaId: String) {
        val operacao = PendingIntent.getBroadcast(
            context, 0, intentDoAlarme(context, tomaId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        if (operacao != null) {
            context.getSystemService(AlarmManager::class.java).cancel(operacao)
            operacao.cancel()
        }
    }

    suspend fun reagendarAposReinicio(context: Context) {
        val app = context.applicationContext
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val query = FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .collection("tomas").whereEqualTo("estado", "pendente")
        val snapshot = runCatching { query.get().await() }.getOrNull()
            ?: runCatching { query.get(Source.CACHE).await() }.getOrNull()
            ?: return
        synchronized(this) {
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
            conta = uid
            ultimasTomas = snapshot.documents
            aplicar(app, uid, snapshot.documents)
        }
    }

    fun cancelarTodos(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getStringSet(CHAVE, emptySet()).orEmpty().forEach { cancelarUma(context, it) }
        prefs.edit().remove(CHAVE).apply()
    }

    // Alinha os alarmes com as tomas pendentes: agenda as novas e cancela as que já não fazem sentido.
    @Synchronized
    private fun aplicar(context: Context, uid: String, tomas: List<DocumentSnapshot>) {
        val agora = System.currentTimeMillis()
        val novos = (if (notificacoesAtivas) tomas else emptyList()).mapNotNull { toma ->
            val prevista = toma.getTimestamp("dataHoraPrevista")?.toDate()?.time ?: return@mapNotNull null
            // Uma toma adiada toca quando o adiamento termina
            val quando = toma.getTimestamp("adiadaAte")?.toDate()?.time ?: prevista
            if (quando <= agora || quando > agora + JANELA_MS) return@mapNotNull null
            TomaAlarme(
                id = toma.id,
                nome = toma.getString("medicamentoNome") ?: "medicamento",
                medicamentoId = toma.getString("medicamentoId"),
                prevista = prevista,
                quando = quando
            )
        }.sortedBy { it.quando }.take(MAXIMO)

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val anteriores = prefs.getStringSet(CHAVE, emptySet()).orEmpty()
        val ids = novos.map { it.id }.toSet()
        (anteriores - ids).forEach { cancelarUma(context, it) }
        novos.forEach { agendarUma(context, uid, it.id, it.nome, it.medicamentoId, it.prevista, it.quando) }
        prefs.edit().putStringSet(CHAVE, ids).apply()
    }
}