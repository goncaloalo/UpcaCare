package pt.upcacare.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import pt.upcacare.app.repositories.AlarmesTomas
import pt.upcacare.app.repositories.NotificacoesHelper

@HiltAndroidApp
class UpcaCareApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificacoesHelper.criarCanal(this)
        AlarmesTomas.iniciar(this)
        pt.upcacare.app.widget.WidgetTomas.iniciar(this)
        pt.upcacare.app.widget.WidgetPassos.iniciar(this)
    }
}