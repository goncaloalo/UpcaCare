package pt.upcacare.app.repositories

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger

// Disparado pelo alarme à hora da toma: abre o aviso em ecrã inteiro, como um despertador.
class AlarmeTomaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.d("AlarmeToma", "Alarme disparou")
        val tomaId = intent.getStringExtra(NotificacoesHelper.EXTRA_TOMA_ID) ?: run {
            Log.e("AlarmeToma", "Alarme sem id da toma")
            return
        }
        val nome = intent.getStringExtra(NotificacoesHelper.EXTRA_NOME) ?: "medicamento"
        val hora = intent.getLongExtra(NotificacoesHelper.EXTRA_HORA, System.currentTimeMillis())
        val mensagem = "Está na hora de tomar $nome (${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(hora))})."

        // 1. Notificação com ecrã inteiro (abre sozinha com o ecrã bloqueado ou apagado)
        NotificacoesHelper.mostrarToma(context, tomaId, nome, hora, "Hora da toma", mensagem)

        // O receiver só termina quando o ecrã inteiro foi aberto e o aviso foi registado
        val pendente = goAsync()
        val porConcluir = AtomicInteger(2)
        val concluir: () -> Unit = { if (porConcluir.decrementAndGet() == 0) pendente.finish() }

        // 2. Com a permissão "aparecer sobre outras aplicações", abre o ecrã inteiro mesmo com o telemóvel em uso
        NotificacoesHelper.abrirEcraInteiroSobreposto(context, tomaId, nome, hora, concluir)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                TomaAcoes.registarAviso(tomaId, nome, mensagem)
            } catch (e: Exception) {
                Log.e("AlarmeToma", "Falha ao registar o aviso", e)
            } finally {
                concluir()
            }
        }
    }
}
