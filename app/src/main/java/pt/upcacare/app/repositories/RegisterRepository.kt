package pt.upcacare.app.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.models.User
import javax.inject.Inject

class RegisterRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {

    // UC01 – Registar conta
    fun register(user: User, password: String): Flow<ResultWrapper<FirebaseUser>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val authResult = auth.createUserWithEmailAndPassword(user.email!!, password).await()
            val firebaseUser = authResult.user
            if (firebaseUser == null) {
                emit(ResultWrapper.Error("Não foi possível criar a conta."))
                return@flow
            }

            val userRef = db.collection("users").document(firebaseUser.uid)
            userRef.set(user).await()
            userRef.collection("preferenciasNotificacao").document("config")
                .set(
                    mapOf(
                        "notificacoesAtivas" to true,
                        "alertasPendentes" to true,
                        "canal" to "push"
                    )
                ).await()
            userRef.collection("auditoria").add(
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to "criar conta",
                    "entidade" to "users",
                    "idEntidade" to firebaseUser.uid
                )
            ).await()
            emit(ResultWrapper.Success(firebaseUser))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(AuthErrorMapper.mensagem(e, "Não foi possível criar a conta.")))
        }
    }.flowOn(Dispatchers.IO)
}
