package pt.upcacare.app.repositories

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import kotlinx.coroutines.flow.first
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.map
import java.util.UUID

internal enum class EstadoRegistoToma(val valor: String) {
    REALIZADA("realizada"),
    NAO_REALIZADA("nao_realizada")
}

internal enum class DecisaoRegistoToma { GRAVAR, JA_REGISTADA, RECUSAR }

internal fun decidirRegistoToma(
    estadoAtual: String?,
    pretendido: EstadoRegistoToma,
    independente: Boolean
): DecisaoRegistoToma = when {
    estadoAtual == pretendido.valor -> DecisaoRegistoToma.JA_REGISTADA
    independente && estadoAtual == null -> DecisaoRegistoToma.GRAVAR
    !independente && estadoAtual == "pendente" -> DecisaoRegistoToma.GRAVAR
    else -> DecisaoRegistoToma.RECUSAR
}

internal data class SincronizacaoTomas(
    val pendentes: Set<String> = emptySet(),
    val falhas: Set<String> = emptySet()
)

internal object RegistoTomaPendente {
    const val MENSAGEM_GUARDADA = "Registo guardado neste telemóvel. A aguardar sincronização."
    const val MENSAGEM_ERRO = "Não foi possível sincronizar o registo da toma. Consulte Medicamentos."
    private const val TAG_TOMA = "registo-toma:"
    internal const val UID = "uid"
    internal const val TOMA = "toma"
    internal const val MEDICAMENTO = "medicamento"
    internal const val INDEPENDENTE = "independente"
    internal const val INSTANTE = "instante"
    internal const val ESTADO = "estado"

    suspend fun guardar(
        context: Context,
        uid: String,
        tomaPendenteId: String?,
        estado: EstadoRegistoToma,
        medicamentoId: String? = null,
        instanteMillis: Long = System.currentTimeMillis()
    ) {
        check(FirebaseAuth.getInstance().currentUser?.uid == uid)
        val independente = tomaPendenteId == null
        require(!independente || (medicamentoId != null && estado == EstadoRegistoToma.REALIZADA))
        val tomaId = tomaPendenteId ?: UUID.randomUUID().toString()
        val gestor = WorkManager.getInstance(context)
        val trabalho = OneTimeWorkRequestBuilder<SincronizarTomaWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(
                UID to uid,
                TOMA to tomaId,
                MEDICAMENTO to medicamentoId,
                INDEPENDENTE to independente,
                INSTANTE to instanteMillis,
                ESTADO to estado.name
            ))
            .addTag(tagUtente(uid))
            .addTag("$TAG_TOMA$tomaId")
            .build()
        gestor.enqueueUniqueWork(nomeTrabalho(uid, tomaId), ExistingWorkPolicy.KEEP, trabalho).await()
        if (!independente) {
            NotificationManagerCompat.from(context).cancel(TomaAcoes.idNotificacao(tomaId))
            gestor.cancelUniqueWork("adiar-toma-$tomaId")
        }
    }

    fun observar(context: Context, uid: String) =
        WorkManager.getInstance(context).getWorkInfosByTagFlow(tagUtente(uid)).map { trabalhos ->
            val pendentes = trabalhos.filter { !it.state.isFinished }.mapNotNull { trabalho ->
                trabalho.tags.firstOrNull { it.startsWith(TAG_TOMA) }?.removePrefix(TAG_TOMA)
            }.toSet()
            val falhas = trabalhos.filter { it.state == WorkInfo.State.FAILED }
                .mapNotNull { it.outputData.getString(TOMA) }.toSet()
            SincronizacaoTomas(pendentes, falhas)
        }

    suspend fun aguardaSincronizacao(context: Context, uid: String, tomaId: String): Boolean =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(nomeTrabalho(uid, tomaId)).first()
            .any { !it.state.isFinished || it.state == WorkInfo.State.SUCCEEDED }

    fun cancelarTrabalho(context: Context, uid: String, tomaId: String) {
        val gestor = WorkManager.getInstance(context)
        gestor.cancelUniqueWork(nomeTrabalho(uid, tomaId))
        gestor.cancelUniqueWork("adiar-toma-$tomaId")
    }

    private fun tagUtente(uid: String) = "registos-toma-utente:$uid"
    private fun nomeTrabalho(uid: String, tomaId: String) = "registar-toma:$uid:$tomaId"
}

class SincronizarTomaWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = inputData.getString(RegistoTomaPendente.UID) ?: return Result.failure()
        val tomaId = inputData.getString(RegistoTomaPendente.TOMA) ?: return Result.failure()
        val estado = EstadoRegistoToma.entries.firstOrNull {
            it.name == inputData.getString(RegistoTomaPendente.ESTADO)
        } ?: return Result.failure()
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser?.uid != uid) return Result.retry()

        return try {
            val guardada = MedicamentosRepository(FirebaseFirestore.getInstance()).sincronizarToma(
                uid = uid,
                tomaId = tomaId,
                medicamentoId = inputData.getString(RegistoTomaPendente.MEDICAMENTO),
                independente = inputData.getBoolean(RegistoTomaPendente.INDEPENDENTE, false),
                instanteMillis = inputData.getLong(RegistoTomaPendente.INSTANTE, 0L),
                estado = estado
            )
            if (guardada) Result.success() else falhar(uid, tomaId)
        } catch (erro: FirebaseFirestoreException) {
            when (erro.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    if (auth.currentUser?.uid != uid) Result.retry() else falhar(uid, tomaId)
                FirebaseFirestoreException.Code.INVALID_ARGUMENT,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                FirebaseFirestoreException.Code.NOT_FOUND -> falhar(uid, tomaId)
                else -> Result.retry()
            }
        }
    }

    private fun falhar(uid: String, tomaId: String): Result {
        if (FirebaseAuth.getInstance().currentUser?.uid == uid) {
            NotificacoesHelper.mostrar(applicationContext, "erro-$tomaId".hashCode(),
                "Registo de toma", RegistoTomaPendente.MENSAGEM_ERRO)
        }
        return Result.failure(workDataOf(RegistoTomaPendente.TOMA to tomaId))
    }
}
