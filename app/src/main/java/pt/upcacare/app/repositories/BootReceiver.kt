package pt.upcacare.app.repositories

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Ao reiniciar o telemóvel o Android apaga os alarmes. Quando a aplicação arranca (UpcaCareApp), os alarmes
// das tomas são agendados outra vez; este recetor só serve para a aplicação arrancar após o reinício.
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmesTomas.iniciar(context)
    }
}
