package pt.upcacare.app.repositories

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Recebe o toque no botão "TOMADA" da notificação, sem ser preciso abrir a aplicação.
class AcaoTomaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tomaId = intent.getStringExtra(NotificacoesHelper.EXTRA_TOMA_ID) ?: return
        val pendente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TomaAcoes.confirmar(context.applicationContext, tomaId)
            } catch (_: Exception) {
            } finally {
                pendente.finish()
            }
        }
    }
}
