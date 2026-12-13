package pt.upcacare.app.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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

    // Guarda um novo exame
    fun addExame(exame: Exame): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val uid = auth.currentUser?.uid
            if (uid == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            val ref = exames(uid).add(exame).await()
            db.collection("users").document(uid).collection("auditoria").add(
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to "criar exame",
                    "entidade" to "exames",
                    "idEntidade" to ref.id
                )
            ).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível guardar o exame"))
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
            db.collection("users").document(uid).collection("auditoria").add(
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to "remover exame",
                    "entidade" to "exames",
                    "idEntidade" to id
                )
            ).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(e.localizedMessage ?: "Não foi possível remover o exame"))
        }
    }.flowOn(Dispatchers.IO)
}