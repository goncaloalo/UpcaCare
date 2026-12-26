package pt.upcacare.app.repositories

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pt.upcacare.app.MainActivity

object NotificacoesHelper {
    private const val CANAL_ID = "upcacare-lembretes"
    private const val CANAL_TOMAS_ID = "upcacare-tomas-alarme"
    private const val CANAL_TOMAS_BANNER_ID = "upcacare-tomas-banner"
    private const val PREFS_NOTIFICACOES = "preferencias_notificacoes"
    const val EXTRA_UTENTE_ID = "toma_utente_id"
    const val EXTRA_TOMA_ID = "toma_id"
    const val EXTRA_MEDICAMENTO_ID = "toma_medicamento_id"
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
            gestor.deleteNotificationChannel("upcacare-tomas") // canal antigo, sem som de alarme
            gestor.createNotificationChannel(
                NotificationChannel(
                    CANAL_TOMAS_ID,
                    "Avisos de toma (ecrã inteiro)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Aviso grande para tomar o medicamento, com as opções Tomei, Adiar e Não tomei"
                    enableVibration(true)
                    setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            )
            gestor.createNotificationChannel(
                NotificationChannel(
                    CANAL_TOMAS_BANNER_ID,
                    "Avisos de toma (notificação flutuante)",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notificação flutuante para tomar o medicamento, sem abrir o ecrã de alarme por cima"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 300, 150, 300)
                    setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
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
            .filter {
                (it.notification.channelId == CANAL_TOMAS_ID ||
                        it.notification.channelId == CANAL_TOMAS_BANNER_ID) &&
                        it.id !in idsPendentes
            }
            .forEach { gestor.cancel(it.id) }
    }

    // Android 14+: a permissão de ecrã inteiro pode ter de ser dada nas definições da aplicação.
    private fun chaveNotificacoesAtivas(uid: String) = "notificacoes_ativas_$uid"

    fun notificacoesAtivas(context: Context, uid: String): Boolean =
        context.getSharedPreferences(PREFS_NOTIFICACOES, Context.MODE_PRIVATE)
            .getBoolean(chaveNotificacoesAtivas(uid), true)

    fun definirNotificacoesAtivas(context: Context, uid: String, ativas: Boolean) {
        context.getSharedPreferences(PREFS_NOTIFICACOES, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(chaveNotificacoesAtivas(uid), ativas)
            .apply()
    }

    private fun chaveSobreposicao(uid: String) = "sobreposicao_alarme_$uid"

    fun sobreposicaoAtiva(context: Context, uid: String): Boolean =
        context.getSharedPreferences(PREFS_NOTIFICACOES, Context.MODE_PRIVATE)
            .getBoolean(chaveSobreposicao(uid), true)

    fun definirSobreposicaoAtiva(context: Context, uid: String, ativa: Boolean) {
        context.getSharedPreferences(PREFS_NOTIFICACOES, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(chaveSobreposicao(uid), ativa)
            .apply()
    }

    private fun chaveFalarAlarme(uid: String) = "falar_alarme_$uid"

    fun falarAlarmeAtivo(context: Context, uid: String): Boolean =
        context.getSharedPreferences(PREFS_NOTIFICACOES, Context.MODE_PRIVATE)
            .getBoolean(chaveFalarAlarme(uid), false)

    fun definirFalarAlarmeAtivo(context: Context, uid: String, ativo: Boolean) {
        context.getSharedPreferences(PREFS_NOTIFICACOES, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(chaveFalarAlarme(uid), ativo)
            .apply()
    }

    fun podeUsarEcraInteiro(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 ||
                context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun intentAlarme(
        context: Context,
        uid: String,
        tomaId: String,
        nome: String,
        hora: Long,
        abrirAdiar: Boolean,
        medicamentoId: String? = null
    ): Intent =
        Intent(context, pt.upcacare.app.ui.alarme.AlarmeTomaActivity::class.java)
            .setData(android.net.Uri.Builder().scheme("upcacare").authority("aviso")
                .appendPath(uid).appendPath(tomaId).appendPath(abrirAdiar.toString()).build())
            .putExtra(EXTRA_UTENTE_ID, uid)
            .putExtra(EXTRA_TOMA_ID, tomaId)
            .putExtra(EXTRA_NOME, nome)
            .putExtra(EXTRA_HORA, hora)
            .putExtra(EXTRA_ABRIR_ADIAR, abrirAdiar)
            .apply { if (!medicamentoId.isNullOrBlank()) putExtra(EXTRA_MEDICAMENTO_ID, medicamentoId) }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun mostrarToma(
        context: Context,
        uid: String,
        tomaId: String,
        nome: String,
        hora: Long,
        titulo: String,
        texto: String,
        medicamentoId: String? = null
    ) {
        if (!temPermissao(context)) return
        val id = TomaAcoes.idNotificacao(tomaId)

        fun abrirAlarme(abrirAdiar: Boolean, codigo: Int): PendingIntent = PendingIntent.getActivity(
            context,
            id + codigo,
            intentAlarme(context, uid, tomaId, nome, hora, abrirAdiar, medicamentoId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        fun acaoToma(acao: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            Intent(context, AcaoTomaReceiver::class.java)
                .setAction(acao)
                .setData(android.net.Uri.Builder().scheme("upcacare").authority("acao-toma")
                    .appendPath(uid).appendPath(tomaId).build())
                .putExtra(EXTRA_UTENTE_ID, uid)
                .putExtra(EXTRA_TOMA_ID, tomaId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        criarCanal(context)
        val usarSobreposicao = sobreposicaoAtiva(context, uid)
        val canalId = if (usarSobreposicao) CANAL_TOMAS_ID else CANAL_TOMAS_BANNER_ID
        val notificacaoBuilder = NotificationCompat.Builder(context, canalId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 300, 150, 300))
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setOnlyAlertOnce(false)
            .setOngoing(true)          // não desaparece ao deslizar
            .setAutoCancel(false)
            .setContentIntent(abrirAlarme(false, 2))
            .addAction(0, "Tomei", acaoToma(AcaoTomaReceiver.TOMEI))
            .addAction(0, "Adiar", abrirAlarme(true, 3))
            .addAction(0, "Não tomei", acaoToma(AcaoTomaReceiver.NAO_TOMEI))
        // Com o ecrã desbloqueado, setFullScreenIntent força a notificação flutuante (heads-up)
        // com Tomei / Adiar / Não tomei, sem abrir o ecrã de alarme por cima das outras apps.
        val powerManager = context.getSystemService(PowerManager::class.java)
        val keyguardManager = context.getSystemService(KeyguardManager::class.java)
        val ecraDesbloqueado = powerManager.isInteractive && !keyguardManager.isKeyguardLocked
        if (usarSobreposicao || ecraDesbloqueado) {
            notificacaoBuilder.setFullScreenIntent(abrirAlarme(false, 1), true)
        }
        if (usarSobreposicao && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            notificacaoBuilder.setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                android.media.AudioManager.STREAM_ALARM
            )
        }
        val notificacao = notificacaoBuilder.build()
        // Com a sobreposição ligada, o som repete como um despertador até o utente responder
        if (usarSobreposicao) notificacao.flags = notificacao.flags or android.app.Notification.FLAG_INSISTENT
        try {
            NotificationManagerCompat.from(context).notify(id, notificacao)
        } catch (_: SecurityException) {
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