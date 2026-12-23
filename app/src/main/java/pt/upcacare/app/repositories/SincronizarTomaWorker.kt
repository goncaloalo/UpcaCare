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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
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

internal data class FalhaSincronizacaoToma(
    val workId: String,
    val tomaId: String,
    val medicamentoId: String? = null,
    val independente: Boolean = false,
    val instanteMillis: Long? = null,
    val estado: EstadoRegistoToma? = null,
    val motivo: String? = null
) {
    val podeRetentar: Boolean
        get() = estado != null && (!independente || medicamentoId != null)
}

internal data class SincronizacaoTomas(
    val pendentes: Set<String> = emptySet(),
    val falhas: List<FalhaSincronizacaoToma> = emptyList()
)

internal object RegistoTomaPendente {
    const val MENSAGEM_GUARDADA = "Registo guardado neste telemóvel. A aguardar sincronização."
    const val MENSAGEM_ERRO = "Não foi possível sincronizar o registo da toma. Consulte Medicamentos."
    private const val PREFS_FALHAS = "sincronizacao_tomas_falhas"
    private const val TAG_TOMA = "registo-toma:"
    internal const val UID = "uid"
    internal const val TOMA = "toma"
    internal const val MEDICAMENTO = "medicamento"
    internal const val INDEPENDENTE = "independente"
    internal const val INSTANTE = "instante"
    internal const val ESTADO = "estado"
    internal const val MOTIVO = "motivo"

    private val versaoFalhasOcultas = MutableStateFlow(0)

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
        enfileirar(
            context = context,
            uid = uid,
            tomaId = tomaId,
            medicamentoId = medicamentoId,
            independente = independente,
            instanteMillis = instanteMillis,
            estado = estado,
            politica = ExistingWorkPolicy.KEEP
        )
        if (!independente) {
            NotificationManagerCompat.from(context).cancel(TomaAcoes.idNotificacao(tomaId))
            WorkManager.getInstance(context).cancelUniqueWork("adiar-toma-$tomaId")
        }
    }

    suspend fun retentar(context: Context, uid: String, falha: FalhaSincronizacaoToma) {
        check(FirebaseAuth.getInstance().currentUser?.uid == uid)
        val estado = falha.estado ?: return
        if (falha.independente && falha.medicamentoId == null) return
        descartarFalha(context, uid, falha.workId)
        enfileirar(
            context = context,
            uid = uid,
            tomaId = falha.tomaId,
            medicamentoId = falha.medicamentoId,
            independente = falha.independente,
            instanteMillis = falha.instanteMillis ?: System.currentTimeMillis(),
            estado = estado,
            politica = ExistingWorkPolicy.REPLACE
        )
    }

    fun observar(context: Context, uid: String) = combine(
        WorkManager.getInstance(context).getWorkInfosByTagFlow(tagUtente(uid)),
        versaoFalhasOcultas
    ) { trabalhos, _ ->
        val ocultas = lerFalhasOcultas(context, uid)
        val pendentes = trabalhos.filter { !it.state.isFinished }.mapNotNull { trabalho ->
            trabalho.tags.firstOrNull { it.startsWith(TAG_TOMA) }?.removePrefix(TAG_TOMA)
        }.toSet()
        val falhas = trabalhos
            .filter { it.state == WorkInfo.State.FAILED && it.id.toString() !in ocultas }
            .mapNotNull { trabalho ->
                val tomaId = trabalho.outputData.getString(TOMA)
                    ?: trabalho.tags.firstOrNull { it.startsWith(TAG_TOMA) }?.removePrefix(TAG_TOMA)
                    ?: return@mapNotNull null
                val estadoNome = trabalho.outputData.getString(ESTADO)
                FalhaSincronizacaoToma(
                    workId = trabalho.id.toString(),
                    tomaId = tomaId,
                    medicamentoId = trabalho.outputData.getString(MEDICAMENTO),
                    independente = trabalho.outputData.getBoolean(INDEPENDENTE, false),
                    instanteMillis = trabalho.outputData.getLong(INSTANTE, 0L).takeIf { it > 0L },
                    estado = EstadoRegistoToma.entries.firstOrNull { it.name == estadoNome },
                    motivo = trabalho.outputData.getString(MOTIVO)
                )
            }
            .distinctBy { it.tomaId }
        SincronizacaoTomas(pendentes, falhas)
    }

    fun descartarFalha(context: Context, uid: String, workId: String) {
        guardarFalhasOcultas(context, uid, lerFalhasOcultas(context, uid) + workId)
    }

    fun descartarTodasFalhas(context: Context, uid: String, workIds: Collection<String>) {
        if (workIds.isEmpty()) return
        guardarFalhasOcultas(context, uid, lerFalhasOcultas(context, uid) + workIds)
    }

    suspend fun aguardaSincronizacao(context: Context, uid: String, tomaId: String): Boolean =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(nomeTrabalho(uid, tomaId)).first()
            .any { !it.state.isFinished || it.state == WorkInfo.State.SUCCEEDED }

    fun cancelarTrabalho(context: Context, uid: String, tomaId: String) {
        val gestor = WorkManager.getInstance(context)
        gestor.cancelUniqueWork(nomeTrabalho(uid, tomaId))
        gestor.cancelUniqueWork("adiar-toma-$tomaId")
    }

    private suspend fun enfileirar(
        context: Context,
        uid: String,
        tomaId: String,
        medicamentoId: String?,
        independente: Boolean,
        instanteMillis: Long,
        estado: EstadoRegistoToma,
        politica: ExistingWorkPolicy
    ) {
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
        WorkManager.getInstance(context)
            .enqueueUniqueWork(nomeTrabalho(uid, tomaId), politica, trabalho)
            .await()
    }

    private fun chaveFalhasOcultas(uid: String) = "falhas_ocultas_$uid"

    private fun lerFalhasOcultas(context: Context, uid: String): Set<String> =
        context.getSharedPreferences(PREFS_FALHAS, Context.MODE_PRIVATE)
            .getStringSet(chaveFalhasOcultas(uid), emptySet())
            .orEmpty()
            .toSet()

    private fun guardarFalhasOcultas(context: Context, uid: String, ocultas: Set<String>) {
        context.getSharedPreferences(PREFS_FALHAS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(chaveFalhasOcultas(uid), ocultas)
            .apply()
        versaoFalhasOcultas.update { it + 1 }
    }

    private fun tagUtente(uid: String) = "registos-toma-utente:$uid"
    private fun nomeTrabalho(uid: String, tomaId: String) = "registar-toma:$uid:$tomaId"
}

class SincronizarTomaWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = inputData.getString(RegistoTomaPendente.UID) ?: return Result.failure()
        val tomaId = inputData.getString(RegistoTomaPendente.TOMA) ?: return Result.failure()
        val medicamentoId = inputData.getString(RegistoTomaPendente.MEDICAMENTO)
        val independente = inputData.getBoolean(RegistoTomaPendente.INDEPENDENTE, false)
        val instanteMillis = inputData.getLong(RegistoTomaPendente.INSTANTE, 0L)
        val estado = EstadoRegistoToma.entries.firstOrNull {
            it.name == inputData.getString(RegistoTomaPendente.ESTADO)
        } ?: return Result.failure()
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser?.uid != uid) return Result.retry()

        return try {
            val guardada = MedicamentosRepository(FirebaseFirestore.getInstance()).sincronizarToma(
                uid = uid,
                tomaId = tomaId,
                medicamentoId = medicamentoId,
                independente = independente,
                instanteMillis = instanteMillis,
                estado = estado
            )
            if (guardada) {
                Result.success()
            } else {
                falhar(
                    uid, tomaId, medicamentoId, independente, instanteMillis, estado,
                    "Esta toma já foi alterada ou o medicamento foi removido."
                )
            }
        } catch (erro: FirebaseFirestoreException) {
            when (erro.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    if (auth.currentUser?.uid != uid) {
                        Result.retry()
                    } else {
                        falhar(
                            uid, tomaId, medicamentoId, independente, instanteMillis, estado,
                            "Sem permissão para guardar este registo no servidor."
                        )
                    }
                FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                    falhar(
                        uid, tomaId, medicamentoId, independente, instanteMillis, estado,
                        "Os dados do registo são inválidos."
                    )
                FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                    falhar(
                        uid, tomaId, medicamentoId, independente, instanteMillis, estado,
                        "A toma não está no estado esperado para ser sincronizada."
                    )
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    falhar(
                        uid, tomaId, medicamentoId, independente, instanteMillis, estado,
                        "A toma ou o medicamento já não existe no servidor."
                    )
                else -> Result.retry()
            }
        }
    }

    private fun falhar(
        uid: String,
        tomaId: String,
        medicamentoId: String?,
        independente: Boolean,
        instanteMillis: Long,
        estado: EstadoRegistoToma,
        motivo: String
    ): Result {
        if (FirebaseAuth.getInstance().currentUser?.uid == uid) {
            NotificacoesHelper.mostrar(applicationContext, "erro-$tomaId".hashCode(),
                "Registo de toma", RegistoTomaPendente.MENSAGEM_ERRO)
        }
        return Result.failure(
            workDataOf(
                RegistoTomaPendente.TOMA to tomaId,
                RegistoTomaPendente.MEDICAMENTO to medicamentoId,
                RegistoTomaPendente.INDEPENDENTE to independente,
                RegistoTomaPendente.INSTANTE to instanteMillis,
                RegistoTomaPendente.ESTADO to estado.name,
                RegistoTomaPendente.MOTIVO to motivo
            )
        )
    }
}
