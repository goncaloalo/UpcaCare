package pt.upcacare.app.repositories

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Ao reiniciar o telemóvel o Android apaga os alarmes. Usa goAsync() para garantir que os alarmes
// das tomas são reagendados antes de o sistema encerrar o recetor.
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext
        AlarmesTomas.iniciar(app)
        val pendente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000) {
                    AlarmesTomas.reagendarAposReinicio(app)
                }
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
            } finally {
                pendente.finish()
            }
        }
    }
}
