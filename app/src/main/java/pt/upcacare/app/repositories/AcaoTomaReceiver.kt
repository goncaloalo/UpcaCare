package pt.upcacare.app.repositories

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AcaoTomaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tomaId = intent.getStringExtra(NotificacoesHelper.EXTRA_TOMA_ID) ?: return
        val uid = intent.getStringExtra(NotificacoesHelper.EXTRA_UTENTE_ID) ?: return
        val realizada = intent.action == TOMEI
        if (!realizada && intent.action != NAO_TOMEI) return
        val pendente = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                TomaAcoes.registar(context.applicationContext, uid, tomaId, realizada)
                Toast.makeText(context, RegistoTomaPendente.MENSAGEM_GUARDADA, Toast.LENGTH_LONG).show()
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                Toast.makeText(context, "Não foi possível guardar a toma.", Toast.LENGTH_LONG).show()
            } finally {
                pendente.finish()
            }
        }
    }

    companion object {
        const val TOMEI = "pt.upcacare.app.TOMEI"
        const val NAO_TOMEI = "pt.upcacare.app.NAO_TOMEI"
    }
}
