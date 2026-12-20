package pt.upcacare.app.repositories

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

// Disparado pelo alarme à hora da toma: abre o aviso em ecrã inteiro, como um despertador.
class AlarmeTomaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tomaId = intent.getStringExtra(NotificacoesHelper.EXTRA_TOMA_ID) ?: return
        val nome = intent.getStringExtra(NotificacoesHelper.EXTRA_NOME) ?: "medicamento"
        val hora = intent.getLongExtra(NotificacoesHelper.EXTRA_HORA, System.currentTimeMillis())
        val mensagem = "Está na hora de tomar $nome (${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(hora))})."

        // 1. Notificação com ecrã inteiro (abre sozinha com o ecrã bloqueado ou apagado)
        NotificacoesHelper.mostrarToma(context, tomaId, nome, hora, "Hora da toma", mensagem)

        // 2. Com a permissão "aparecer sobre outras aplicações", abre o ecrã inteiro mesmo com o telemóvel em uso
        if (Settings.canDrawOverlays(context)) {
            try {
                context.startActivity(NotificacoesHelper.intentAlarme(context, tomaId, nome, hora, false))
            } catch (_: Exception) {
            }
        }

        val pendente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TomaAcoes.registarAviso(tomaId, nome, mensagem)
            } catch (_: Exception) {
            } finally {
                pendente.finish()
            }
        }
    }
}
