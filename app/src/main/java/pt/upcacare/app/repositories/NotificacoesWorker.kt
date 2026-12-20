package pt.upcacare.app.repositories

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.concurrent.TimeUnit

// Verifica a cada 15 minutos (mínimo permitido pelo WorkManager) se há tomas ou exames para notificar.
class NotificacoesWorker(context: Context, parametros: WorkerParameters) :
    CoroutineWorker(context, parametros) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        return try {
            NotificacoesRepository(FirebaseFirestore.getInstance()).verificar(applicationContext, uid)
            Result.success()
        } catch (erro: FirebaseFirestoreException) {
            when (erro.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> Result.failure()
                else -> Result.retry()
            }
        }
    }

    companion object {
        fun agendar(context: Context) {
            val rede = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val workManager = WorkManager.getInstance(context)
            workManager.enqueueUniqueWork(
                "verificar-notificacoes",
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<NotificacoesWorker>().setConstraints(rede).build()
            )
            workManager.enqueueUniquePeriodicWork(
                "verificar-notificacoes-periodico",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<NotificacoesWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(rede)
                    .build()
            )
        }
    }
}
