package pt.upcacare.app.repositories

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import pt.upcacare.app.models.OPCOES_LEMBRETE_EXAME
import java.util.concurrent.TimeUnit

// Agenda uma verificação para o momento de cada aviso de um exame (além da verificação periódica de 15 em 15 minutos).
object LembretesExames {
    private fun nome(exameId: String, minutos: Long) = "lembrete-exame-$exameId-$minutos"

    fun agendar(context: Context, exameId: String, dataHoraMillis: Long, minutos: List<Long>) {
        cancelar(context, exameId, minutos)
        val agora = System.currentTimeMillis()
        if (dataHoraMillis <= agora) return
        val rede = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val workManager = WorkManager.getInstance(context)
        minutos.distinct().forEach { m ->
            val atraso = dataHoraMillis - m * 60_000L - agora
            if (atraso >= 0) {
                workManager.enqueueUniqueWork(
                    nome(exameId, m),
                    ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<NotificacoesWorker>()
                        .setInitialDelay(atraso, TimeUnit.MILLISECONDS)
                        .setConstraints(rede)
                        .build()
                )
            }
        }
    }

    fun cancelar(context: Context, exameId: String, extra: List<Long> = emptyList()) {
        val workManager = WorkManager.getInstance(context)
        (OPCOES_LEMBRETE_EXAME + extra).distinct().forEach { workManager.cancelUniqueWork(nome(exameId, it)) }
    }
}
