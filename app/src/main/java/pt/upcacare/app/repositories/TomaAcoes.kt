package pt.upcacare.app.repositories

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

// Ações sobre uma toma feitas a partir da notificação / ecrã inteiro: marcar como tomada ou adiar.
object TomaAcoes {
    // Tempos de adiamento oferecidos ao utente (em minutos)
    val OPCOES_ADIAR: List<Pair<Int, String>> = listOf(
        5 to "5 minutos",
        10 to "10 minutos",
        15 to "15 minutos",
        30 to "30 minutos",
        60 to "1 hora"
    )

    fun idNotificacao(tomaId: String): Int = tomaId.hashCode()

    suspend fun confirmar(context: Context, tomaId: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val user = db.collection("users").document(uid)
        val tomaRef = user.collection("tomas").document(tomaId)
        db.runTransaction { transacao ->
            val toma = transacao.get(tomaRef)
            // Só confirma tomas ainda pendentes (evita duplicar se o utente tocar duas vezes)
            if (toma.exists() && toma.getString("estado") == "pendente") {
                transacao.update(
                    tomaRef,
                    mapOf(
                        "estado" to "realizada",
                        "dataHoraRealizada" to Timestamp.now(),
                        "adiadaAte" to FieldValue.delete()
                    )
                )
                toma.getString("medicamentoId")?.let { medicamentoId ->
                    transacao.update(
                        user.collection("medicamentos").document(medicamentoId),
                        "revisaoTomas", FieldValue.increment(1L)
                    )
                }
            }
            Unit
        }.await()
        NotificationManagerCompat.from(context).cancel(idNotificacao(tomaId))
        WorkManager.getInstance(context).cancelUniqueWork("adiar-toma-$tomaId")
        AuditoriaRepository(db).registar(uid, "toma confirmada", "tomas", tomaId)
    }

    suspend fun adiar(context: Context, tomaId: String, minutos: Int) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val ate = Timestamp(java.util.Date(System.currentTimeMillis() + minutos * 60_000L))
        db.collection("users").document(uid).collection("tomas").document(tomaId).update(
            mapOf(
                "adiadaAte" to ate,
                // Evita o alerta de "toma pendente" enquanto a toma estiver adiada
                "alertaEm" to Timestamp.now()
            )
        ).await()
        NotificationManagerCompat.from(context).cancel(idNotificacao(tomaId))
        // Volta a avisar quando o adiamento terminar
        WorkManager.getInstance(context).enqueueUniqueWork(
            "adiar-toma-$tomaId",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<NotificacoesWorker>()
                .setInitialDelay(minutos.toLong(), TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        )
        AuditoriaRepository(db).registar(uid, "toma adiada $minutos min", "tomas", tomaId)
    }
}
