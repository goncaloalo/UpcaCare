package pt.upcacare.app.repositories

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.DateFormat
import java.util.Date

class AlarmeTomaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tomaId = intent.getStringExtra(NotificacoesHelper.EXTRA_TOMA_ID) ?: return
        val uid = intent.getStringExtra(NotificacoesHelper.EXTRA_UTENTE_ID) ?: return
        val medicamentoId = intent.getStringExtra(NotificacoesHelper.EXTRA_MEDICAMENTO_ID)
        val nome = intent.getStringExtra(NotificacoesHelper.EXTRA_NOME) ?: "medicamento"
        val hora = intent.getLongExtra(NotificacoesHelper.EXTRA_HORA, System.currentTimeMillis())
        val mensagem = "Está na hora de tomar $nome (${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(hora))})."
        val pendente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (FirebaseAuth.getInstance().currentUser?.uid != uid ||
                    RegistoTomaPendente.aguardaSincronizacao(context, uid, tomaId)
                ) return@launch
                if (!NotificacoesHelper.notificacoesAtivas(context, uid)) return@launch
                if (!notificacoesAtivas(uid)) {
                    NotificacoesHelper.definirNotificacoesAtivas(context, uid, false)
                    NotificacoesHelper.definirSobreposicaoAtiva(context, uid, false)
                    return@launch
                }
                val ref = FirebaseFirestore.getInstance().collection("users").document(uid)
                    .collection("tomas").document(tomaId)
                val atual = withTimeoutOrNull(2_000) { runCatching { ref.get(Source.SERVER).await() }.getOrNull() }
                    ?: runCatching { ref.get(Source.CACHE).await() }.getOrNull()
                if (atual != null && (!atual.exists() || atual.getString("estado") != "pendente" ||
                    atual.getTimestamp("dataHoraPrevista")?.toDate()?.time != hora ||
                    (atual.getTimestamp("adiadaAte")?.toDate()?.time ?: 0L) > System.currentTimeMillis())) return@launch
                if (FirebaseAuth.getInstance().currentUser?.uid != uid ||
                    !NotificacoesHelper.notificacoesAtivas(context, uid) ||
                    RegistoTomaPendente.aguardaSincronizacao(context, uid, tomaId)) return@launch
                NotificacoesHelper.mostrarToma(context, uid, tomaId, nome, hora, "Hora da toma", mensagem, medicamentoId)
                if (NotificacoesHelper.sobreposicaoAtiva(context, uid) && Settings.canDrawOverlays(context)) {
                    runCatching {
                        context.startActivity(
                            NotificacoesHelper.intentAlarme(context, uid, tomaId, nome, hora, false, medicamentoId)
                        )
                    }
                }
                withTimeoutOrNull(4_000) { TomaAcoes.registarAviso(uid, tomaId, mensagem) }
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
            } finally {
                pendente.finish()
            }
        }
    }

    // Se não for possível ler a preferência, o alarme toca: é mais seguro do que falhar uma toma
    private suspend fun notificacoesAtivas(uid: String): Boolean {
        val config = FirebaseFirestore.getInstance().collection("users").document(uid)
            .collection("preferenciasNotificacao").document("config")
        val documento = withTimeoutOrNull(2_000) { runCatching { config.get().await() }.getOrNull() }
            ?: withTimeoutOrNull(1_000) { runCatching { config.get(Source.CACHE).await() }.getOrNull() }
        return documento?.getBoolean("notificacoesAtivas") ?: true
    }
}