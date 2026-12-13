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

class AtualizarTomasWorker(context: Context, parametros: WorkerParameters) :
    CoroutineWorker(context, parametros) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        return try {
            MedicamentosRepository(FirebaseFirestore.getInstance()).atualizarAgenda(uid)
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
                "atualizar-tomas",
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<AtualizarTomasWorker>().setConstraints(rede).build()
            )
            workManager.enqueueUniquePeriodicWork(
                "atualizar-tomas-diariamente",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<AtualizarTomasWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(1, TimeUnit.DAYS)
                    .setConstraints(rede)
                    .build()
            )
        }
    }
}
