package pt.upcacare.app.repositories

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pt.upcacare.app.MainActivity

object NotificacoesHelper {
    private const val CANAL_ID = "upcacare-lembretes"
    private const val CANAL_TOMAS_ID = "upcacare-tomas"
    const val EXTRA_TOMA_ID = "toma_id"
    const val EXTRA_NOME = "toma_nome"
    const val EXTRA_HORA = "toma_hora"
    const val EXTRA_ABRIR_ADIAR = "abrir_adiar"

    fun criarCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID,
                "Lembretes e alertas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Lembretes de tomas, alertas de toma pendente e exames" }
            val gestor = context.getSystemService(NotificationManager::class.java)
            gestor.createNotificationChannel(canal)
            gestor.createNotificationChannel(
                NotificationChannel(
                    CANAL_TOMAS_ID,
                    "Avisos de toma (ecrã inteiro)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Aviso grande para tomar o medicamento, com as opções Tomada e Adiar"
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            )
        }
    }

    // Remove avisos de toma que já não estão pendentes (confirmada na app, medicamento excluído, etc.)
    fun limparTomasResolvidas(context: Context, idsPendentes: Set<Int>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gestor = context.getSystemService(NotificationManager::class.java)
        gestor.activeNotifications
            .filter { it.notification.channelId == CANAL_TOMAS_ID && it.id !in idsPendentes }
            .forEach { gestor.cancel(it.id) }
    }

    // Android 14+: a permissão de ecrã inteiro pode ter de ser dada nas definições da aplicação.
    fun podeUsarEcraInteiro(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun intentAlarme(context: Context, tomaId: String, nome: String, hora: Long, abrirAdiar: Boolean): Intent =
        Intent(context, pt.upcacare.app.ui.alarme.AlarmeTomaActivity::class.java)
            .putExtra(EXTRA_TOMA_ID, tomaId)
            .putExtra(EXTRA_NOME, nome)
            .putExtra(EXTRA_HORA, hora)
            .putExtra(EXTRA_ABRIR_ADIAR, abrirAdiar)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    /**
     * Abre o ecrã inteiro da toma por cima de tudo, mesmo com o telemóvel desbloqueado e em uso.
     * Precisa da permissão "Aparecer sobre outras aplicações". Nas versões recentes do Android essa
     * permissão só deixa abrir ecrãs a partir do segundo plano se a app tiver uma janela sobreposta
     * visível, por isso mostra-se uma janela de 1 pixel durante um instante e abre-se o ecrã a seguir.
     */
    fun abrirEcraInteiroSobreposto(
        context: Context,
        tomaId: String,
        nome: String,
        hora: Long,
        aoTerminar: () -> Unit = {}
    ) {
        val app = context.applicationContext
        if (!Settings.canDrawOverlays(app)) {
            Log.d("Notificacoes", "Sem permissão para aparecer sobre outras aplicações")
            aoTerminar()
            return
        }
        val principal = Handler(Looper.getMainLooper())
        principal.post {
            val janelas = app.getSystemService(WindowManager::class.java)
            val marca = View(app)
            var adicionada = false
            try {
                @Suppress("DEPRECATION")
                val tipo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                janelas.addView(
                    marca,
                    WindowManager.LayoutParams(
                        1, 1, tipo,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                        PixelFormat.TRANSLUCENT
                    )
                )
                adicionada = true
            } catch (e: Exception) {
                Log.e("Notificacoes", "Não foi possível mostrar a janela sobreposta", e)
            }
            principal.postDelayed({
                try {
                    app.startActivity(intentAlarme(app, tomaId, nome, hora, false))
                    Log.d("Notificacoes", "Ecrã inteiro da toma aberto")
                } catch (e: Exception) {
                    Log.e("Notificacoes", "Não foi possível abrir o ecrã inteiro", e)
                }
                principal.postDelayed({
                    if (adicionada) {
                        try {
                            janelas.removeView(marca)
                        } catch (_: Exception) {
                        }
                    }
                    aoTerminar()
                }, 1500)
            }, 300)
        }
    }

    // Aviso de toma: ecrã inteiro, não se pode dispensar e só tem duas opções (Tomada e Adiar).
    fun mostrarToma(context: Context, tomaId: String, nome: String, hora: Long, titulo: String, texto: String) {
        if (!temPermissao(context)) {
            Log.e("Notificacoes", "Sem permissão POST_NOTIFICATIONS: aviso de toma não mostrado")
            return
        }
        val id = TomaAcoes.idNotificacao(tomaId)

        fun abrirAlarme(abrirAdiar: Boolean, codigo: Int): PendingIntent = PendingIntent.getActivity(
            context,
            id + codigo,
            intentAlarme(context, tomaId, nome, hora, abrirAdiar),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val tomada = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, AcaoTomaReceiver::class.java).putExtra(EXTRA_TOMA_ID, tomaId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notificacao = NotificationCompat.Builder(context, CANAL_TOMAS_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)          // não desaparece ao deslizar
            .setAutoCancel(false)
            .setFullScreenIntent(abrirAlarme(false, 1), true)
            .setContentIntent(abrirAlarme(false, 2))
            .addAction(0, "TOMADA", tomada)
            .addAction(0, "ADIAR", abrirAlarme(true, 3))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notificacao)
            Log.d("Notificacoes", "Aviso de toma mostrado: $nome")
        } catch (e: SecurityException) {
            Log.e("Notificacoes", "Falha ao mostrar o aviso de toma", e)
        }
    }

    fun temPermissao(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun mostrar(context: Context, id: Int, titulo: String, texto: String) {
        if (!temPermissao(context)) return
        val abrir = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notificacao = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notificacao)
        } catch (_: SecurityException) {
        }
    }
}
