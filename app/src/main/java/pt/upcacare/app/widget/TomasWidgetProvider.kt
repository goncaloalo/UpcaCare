package pt.upcacare.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Date
import pt.upcacare.app.MainActivity
import pt.upcacare.app.R

class TomasWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetTomas.atualizar(context)
    }

    override fun onDisabled(context: Context) {
        WidgetTomas.limpar(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetTomas.ACAO_ATUALIZAR) {
            WidgetTomas.atualizar(context)
        } else {
            super.onReceive(context, intent)
        }
    }
}

object WidgetTomas {
    internal const val ACAO_ATUALIZAR = "pt.upcacare.app.widget.ATUALIZAR"

    // Os callbacks de autenticação, do Firestore e do widget correm na thread principal.
    private var iniciado = false
    private var uidObservado: String? = null
    private var observador: ListenerRegistration? = null
    private var tomas: List<TomaWidget>? = null

    fun iniciar(context: Context) {
        if (iniciado) return
        iniciado = true
        val app = context.applicationContext
        FirebaseAuth.getInstance().addAuthStateListener { atualizar(app) }
    }

    fun limpar(context: Context) {
        observador?.remove()
        observador = null
        uidObservado = null
        tomas = null
        agendarAtualizacao(context, null)
        mostrar(context, emptyList(), R.string.widget_tomas_sessao)
    }

    internal fun atualizar(context: Context) {
        val auth = FirebaseAuth.getInstance()
        val uid = auth.currentUser?.uid
        if (uid == null || ids(context).isEmpty()) {
            limpar(context)
            return
        }

        if (uidObservado != uid) {
            limpar(context)
            uidObservado = uid
            observador = FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("tomas").whereEqualTo("estado", "pendente")
                .addSnapshotListener { snapshot, erro ->
                    if (uidObservado != uid || auth.currentUser?.uid != uid) return@addSnapshotListener
                    if (erro != null) {
                        tomas = null
                        observador?.remove()
                        observador = null
                        uidObservado = null
                        mostrar(context, emptyList(), R.string.widget_tomas_indisponivel)
                        agendarAtualizacao(context, null)
                        return@addSnapshotListener
                    }
                    tomas = snapshot?.documents?.map { documento ->
                        val dados = documento.data.orEmpty()
                        TomaWidget(
                            prevista = (dados["dataHoraPrevista"] as? Timestamp)?.toDate()?.time,
                            adiadaAte = (dados["adiadaAte"] as? Timestamp)?.toDate()?.time,
                            estado = dados["estado"] as? String ?: ""
                        )
                    }
                    mostrarTomas(context)
                }
        }
        mostrarTomas(context)
    }

    private fun mostrarTomas(context: Context) {
        val registo = tomas
        val proximas = proximasTomas(registo.orEmpty(), System.currentTimeMillis())
        val mensagem = if (registo == null) R.string.widget_tomas_a_carregar else R.string.widget_tomas_vazio
        mostrar(context, proximas, mensagem)
        agendarAtualizacao(context, proximas.firstOrNull())
    }

    private fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context)
        .getAppWidgetIds(ComponentName(context, TomasWidgetProvider::class.java))

    private fun mostrar(context: Context, proximas: List<Long>, mensagem: Int) {
        val ids = ids(context)
        if (ids.isEmpty()) return
        val abrir = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val views = RemoteViews(context.packageName, R.layout.widget_tomas)
        views.setOnClickPendingIntent(R.id.widget_tomas_raiz, abrir)
        val linhas = listOf(R.id.widget_tomas_primeira, R.id.widget_tomas_segunda, R.id.widget_tomas_terceira)
        val data = DateFormat.getDateFormat(context)
        val hora = DateFormat.getTimeFormat(context)
        linhas.forEachIndexed { indice, linha ->
            val instante = proximas.getOrNull(indice)
            views.setViewVisibility(linha, if (instante == null) View.GONE else View.VISIBLE)
            val texto = instante?.let {
                val toma = Date(it)
                context.getString(R.string.widget_tomas_data_hora, data.format(toma), hora.format(toma))
            }
            views.setTextViewText(linha, texto.orEmpty())
        }
        views.setTextViewText(R.id.widget_tomas_mensagem, context.getString(mensagem))
        views.setViewVisibility(R.id.widget_tomas_mensagem, if (proximas.isEmpty()) View.VISIBLE else View.GONE)
        AppWidgetManager.getInstance(context).updateAppWidget(ids, views)
    }

    private fun agendarAtualizacao(context: Context, quando: Long?) {
        val gestor = context.getSystemService(AlarmManager::class.java)
        val operacao = PendingIntent.getBroadcast(
            context, 0, Intent(context, TomasWidgetProvider::class.java).setAction(ACAO_ATUALIZAR),
            PendingIntent.FLAG_IMMUTABLE
        )
        if (quando == null) {
            gestor.cancel(operacao)
            operacao.cancel()
        } else {
            gestor.set(AlarmManager.RTC, quando, operacao)
        }
    }
}
