package pt.upcacare.app.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.models.Exame
import javax.inject.Inject

class ExameRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {

    private fun exames(uid: String) =
        db.collection("users").document(uid).collection("exames")

    private suspend fun auditar(uid: String, acao: String, idEntidade: String) {
        db.collection("users").document(uid).collection("auditoria").add(
            mapOf(
                "dataHora" to FieldValue.serverTimestamp(),
                "acao" to acao,
                "entidade" to "exames",
                "idEntidade" to idEntidade
            )
        ).await()
    }

    // Lista os exames do utilizador autenticado (ordenados por data)
    fun getExames(): Flow<ResultWrapper<List<Exame>>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            val lista = exames(uid).get().await()
                .toObjects(Exame::class.java)
                .sortedBy { it.dataHora?.seconds ?: Long.MAX_VALUE }
            emit(ResultWrapper.Success(lista))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível carregar os exames"))
        }
    }.flowOn(Dispatchers.IO)

    // Observa os exames em tempo real (usado pelo calendário e pela página inicial)
    fun observarExames(uid: String): Flow<List<Exame>> = callbackFlow<List<Exame>> {
        val listener = exames(uid).addSnapshotListener { snapshot, erro ->
            if (erro != null) {
                close(erro)
            } else {
                trySend(
                    snapshot?.toObjects(Exame::class.java).orEmpty()
                        .sortedBy { it.dataHora?.seconds ?: Long.MAX_VALUE }
                )
            }
        }
        awaitClose { listener.remove() }
    }

    // Guarda um novo exame e devolve o id gerado
    fun addExame(exame: Exame): Flow<ResultWrapper<String>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            val ref = exames(uid).add(exame).await()
            auditar(uid, "criar exame", ref.id)
            emit(ResultWrapper.Success(ref.id))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível guardar o exame"))
        }
    }.flowOn(Dispatchers.IO)

    // RF21 – edita um exame; os avisos já enviados são repostos porque a data ou as antecedências podem ter mudado
    fun updateExame(
        id: String,
        exame: Exame,
        preparacaoAlterada: Boolean = true
    ): Flow<ResultWrapper<String>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            val atualizacoes = mutableMapOf<String, Any?>(
                "nome" to exame.nome,
                "dataHora" to exame.dataHora,
                "local" to exame.local,
                "preparacao" to exame.preparacao,
                "origemPreparacao" to exame.origemPreparacao,
                "lembrete" to exame.lembrete,
                "lembretesMinutos" to exame.lembretesMinutos,
                "lembretesEnviados" to emptyList<Long>(),
                "lembreteEnviadoEm" to FieldValue.delete()
            )
            if (preparacaoAlterada) {
                atualizacoes["preparacaoSimplificada"] = FieldValue.delete()
                atualizacoes["passosPreparacaoConcluidos"] = emptyList<Int>()
            }
            exames(uid).document(id).update(atualizacoes).await()
            auditar(uid, "editar exame", id)
            emit(ResultWrapper.Success(id))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível editar o exame"))
        }
    }.flowOn(Dispatchers.IO)

    // Remove um exame
    fun deleteExame(id: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            exames(uid).document(id).delete().await()
            auditar(uid, "remover exame", id)
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível remover o exame"))
        }
    }.flowOn(Dispatchers.IO)

    fun guardarPreparacaoSimplificada(id: String, simplificada: String): Flow<ResultWrapper<String>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            exames(uid).document(id).update("preparacaoSimplificada", simplificada).await()
            emit(ResultWrapper.Success(simplificada))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível guardar a versão simplificada"))
        }
    }.flowOn(Dispatchers.IO)

    fun atualizarPreparacao(
        id: String,
        preparacao: String,
        origem: String
    ): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            exames(uid).document(id).update(
                mapOf(
                    "preparacao" to preparacao,
                    "origemPreparacao" to origem,
                    "preparacaoSimplificada" to FieldValue.delete(),
                    "passosPreparacaoConcluidos" to emptyList<Int>()
                )
            ).await()
            auditar(uid, "atualizar preparacao exame", id)
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível guardar a preparação"))
        }
    }.flowOn(Dispatchers.IO)

    fun atualizarPassosConcluidos(
        id: String,
        passos: List<Int>
    ): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            exames(uid).document(id).update(
                "passosPreparacaoConcluidos",
                passos.filter { it >= 0 }.distinct().sorted()
            ).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível atualizar os cuidados concluídos"))
        }
    }.flowOn(Dispatchers.IO)
}
