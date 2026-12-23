package pt.upcacare.app.widget

import android.health.connect.datatypes.AggregationType
import android.health.connect.datatypes.DistanceRecord
import android.view.View
import java.util.Locale
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.AggregateRecordsResponse
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.StepsRecord
import android.os.Build
import android.os.OutcomeReceiver
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import pt.upcacare.app.MainActivity
import pt.upcacare.app.R

class PassosWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetPassos.atualizar(context)
        WidgetPassos.agendar(context)
    }

    override fun onDisabled(context: Context) {
        WidgetPassos.cancelar(context)
    }
}

// Lê os passos com a app fechada (só com a permissão de leitura em segundo plano)
class PassosWidgetWorker(context: Context, parametros: WorkerParameters) : CoroutineWorker(context, parametros) {
    override suspend fun doWork(): Result {
        if (Build.VERSION.SDK_INT >= 34) lerEGuardar(applicationContext)
        WidgetPassos.atualizar(applicationContext) // também limpa os dados do dia anterior
        return Result.success()
    }

    @RequiresApi(34)
    private suspend fun lerEGuardar(context: Context) {
        fun tem(nome: String) =
            context.checkSelfPermission("android.permission.health.$nome") == PackageManager.PERMISSION_GRANTED
        if (!tem("READ_STEPS") || !tem("READ_HEALTH_DATA_IN_BACKGROUND")) return
        val gestor = context.getSystemService(HealthConnectManager::class.java) ?: return
        val inicio = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val agora = Instant.now()
        if (agora <= inicio) return
        val intervalo = TimeInstantRangeFilter.Builder().setStartTime(inicio).setEndTime(agora).build()
        val passos = somar(gestor, context, intervalo, StepsRecord.STEPS_COUNT_TOTAL) ?: return
        val metros = if (tem("READ_DISTANCE")) {
            somar(gestor, context, intervalo, DistanceRecord.DISTANCE_TOTAL)?.inMeters
        } else null
        WidgetPassos.guardar(context, passos, metros)
    }

    @RequiresApi(34)
    private suspend fun <T : Any> somar(
        gestor: HealthConnectManager,
        context: Context,
        intervalo: TimeInstantRangeFilter,
        tipo: AggregationType<T>
    ): T? {
        val pedido = AggregateRecordsRequest.Builder<T>(intervalo).addAggregationType(tipo).build()
        return suspendCancellableCoroutine { continuacao ->
            gestor.aggregate(
                pedido,
                context.mainExecutor,
                object : OutcomeReceiver<AggregateRecordsResponse<T>, HealthConnectException> {
                    override fun onResult(result: AggregateRecordsResponse<T>) {
                        continuacao.resume(result.get(tipo))
                    }

                    override fun onError(error: HealthConnectException) {
                        continuacao.resume(null)
                    }
                }
            )
        }
    }
}

object WidgetPassos {
    private const val TRABALHO = "widget_passos"

    fun iniciar(context: Context) {
        val app = context.applicationContext
        // Ao mudar de conta ou terminar sessão, o widget deixa de mostrar os passos anteriores
        FirebaseAuth.getInstance().addAuthStateListener { atualizar(app) }
    }

    // metros = null quando quem chama só leu os passos: mantém-se a última distância de hoje
    fun guardar(context: Context, passos: Long, metros: Double? = null) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val dados = context.getSharedPreferences(TRABALHO, Context.MODE_PRIVATE)
        val hoje = LocalDateCompat.hoje()
        val editor = dados.edit()
        if (dados.getString("uid", null) != uid || dados.getString("dia", null) != hoje) editor.remove("metros")
        editor.putString("uid", uid).putLong("passos", passos).putString("dia", hoje)
        if (metros != null) editor.putFloat("metros", metros.toFloat())
        editor.apply()
        atualizar(context)
    }

    fun atualizar(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, PassosWidgetProvider::class.java))
        if (ids.isEmpty()) return

        val uid = FirebaseAuth.getInstance().currentUser?.uid
        val dados = context.getSharedPreferences(TRABALHO, Context.MODE_PRIVATE)
        val valido = uid != null && dados.getString("uid", null) == uid &&
                dados.getString("dia", null) == LocalDateCompat.hoje()
        val passos = if (valido) dados.getLong("passos", 0) else 0L
        val objetivo = context.getSharedPreferences("objetivo_passos", Context.MODE_PRIVATE).getInt(uid ?: "", 8000)

        val views = RemoteViews(context.packageName, R.layout.widget_passos)
        views.setTextViewText(
            R.id.widget_passos_valor,
            if (valido) NumberFormat.getIntegerInstance().format(passos) else "—"
        )
        views.setProgressBar(R.id.widget_passos_barra, objetivo, passos.coerceAtMost(objetivo.toLong()).toInt(), false)
        val metros = if (valido && dados.contains("metros")) dados.getFloat("metros", 0f) else null
        views.setTextViewText(
            R.id.widget_passos_distancia,
            metros?.let { String.format(Locale.getDefault(), "%.2f km", it / 1000) } ?: "— km"
        )
        // Estimativa: cerca de 0,04 kcal por passo
        views.setTextViewText(
            R.id.widget_passos_calorias,
            if (valido) "≈ ${(passos * 0.04).toInt()} kcal" else "— kcal"
        )
        // A mensagem só aparece quando não há dados de hoje
        views.setTextViewText(
            R.id.widget_passos_info,
            if (uid == null) "Inicia sessão na app" else "Abre a app para atualizar"
        )
        views.setViewVisibility(R.id.widget_passos_info, if (valido) View.GONE else View.VISIBLE)
        val abrir = Intent(context, MainActivity::class.java)
            .putExtra("abrir_rota", "mais/saude")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        views.setOnClickPendingIntent(
            R.id.widget_passos_raiz,
            PendingIntent.getActivity(context, 1, abrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        )
        manager.updateAppWidget(ids, views)
    }

    fun agendar(context: Context) {
        val gestor = WorkManager.getInstance(context)
        gestor.enqueueUniquePeriodicWork(
            TRABALHO, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<PassosWidgetWorker>(15, TimeUnit.MINUTES).build()
        )
        gestor.enqueueUniqueWork(
            TRABALHO + "_agora", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<PassosWidgetWorker>().build()
        )
    }

    fun cancelar(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(TRABALHO)
    }
}

// A app suporta versões anteriores ao Android 8, onde java.time não existe
private object LocalDateCompat {
    fun hoje(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(Date())
}