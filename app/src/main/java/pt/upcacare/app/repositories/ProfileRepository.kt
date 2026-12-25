package pt.upcacare.app.repositories

import android.content.Context
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.models.User
import javax.inject.Inject

class ProfileRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {

    // Carrega o perfil do utilizador autenticado
    fun getUser(): Flow<ResultWrapper<User>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val firebaseUser = auth.currentUser
            if (firebaseUser == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }
            // Atualiza os dados do Auth (o email pode ter sido confirmado entretanto)
            runCatching { firebaseUser.reload().await() }

            val userRef = db.collection("users").document(firebaseUser.uid)
            val user = userRef.get().await().toObject(User::class.java)
            if (user == null) {
                emit(ResultWrapper.Error("Perfil não encontrado"))
                return@flow
            }

            // Mantém o email do perfil igual ao email de login
            val authEmail = firebaseUser.email
            if (authEmail != null && authEmail != user.email) {
                userRef.update("email", authEmail).await()
                user.email = authEmail
            }
            emit(ResultWrapper.Success(user))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(AuthErrorMapper.mensagem(e, "Não foi possível carregar o perfil.")))
        }
    }.flowOn(Dispatchers.IO)

    // Atualiza nome, telefone, data de nascimento e nº de utente.
    // Se novoEmail != null, pede a confirmação por email (exige a password atual).
    fun updateProfile(
        nome: String,
        telefone: String,
        dataNascimento: Timestamp,
        numeroUtente: String,
        novoEmail: String?,
        passwordAtual: String?
    ): Flow<ResultWrapper<Boolean>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val firebaseUser = auth.currentUser
            if (firebaseUser == null) {
                emit(ResultWrapper.Error("Sessão não iniciada"))
                return@flow
            }

            var emailPendente = false
            if (novoEmail != null) {
                val emailAtual = firebaseUser.email ?: ""
                val credencial = EmailAuthProvider.getCredential(emailAtual, passwordAtual ?: "")
                firebaseUser.reauthenticate(credencial).await()
                firebaseUser.verifyBeforeUpdateEmail(novoEmail).await()
                emailPendente = true
            }

            val userRef = db.collection("users").document(firebaseUser.uid)
            userRef.update(
                mapOf(
                    "nome" to nome,
                    "telefone" to telefone,
                    "dataNascimento" to dataNascimento,
                    "numeroUtente" to numeroUtente
                )
            ).await()
            userRef.collection("auditoria").add(
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to "editar perfil",
                    "entidade" to "users",
                    "idEntidade" to firebaseUser.uid
                )
            ).await()
            emit(ResultWrapper.Success(emailPendente))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(AuthErrorMapper.mensagem(e, "Não foi possível guardar as alterações.")))
        }
    }.flowOn(Dispatchers.IO)

    fun alterarPassword(passwordAtual: String, novaPassword: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val firebaseUser = auth.currentUser
            if (firebaseUser == null) {
                emit(ResultWrapper.Error("Sessão não iniciada."))
                return@flow
            }
            val emailAtual = firebaseUser.email ?: ""
            val credencial = EmailAuthProvider.getCredential(emailAtual, passwordAtual)
            firebaseUser.reauthenticate(credencial).await()
            firebaseUser.updatePassword(novaPassword).await()
            db.collection("users").document(firebaseUser.uid).collection("auditoria").add(
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to "alterar password",
                    "entidade" to "users",
                    "idEntidade" to firebaseUser.uid
                )
            ).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(AuthErrorMapper.mensagem(e, "Não foi possível alterar a palavra-passe.")))
        }
    }.flowOn(Dispatchers.IO)

    fun eliminarConta(context: Context, passwordAtual: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val firebaseUser = auth.currentUser
            if (firebaseUser == null) {
                emit(ResultWrapper.Error("Sessão não iniciada."))
                return@flow
            }
            val uid = firebaseUser.uid
            val emailAtual = firebaseUser.email ?: ""
            val credencial = EmailAuthProvider.getCredential(emailAtual, passwordAtual)
            firebaseUser.reauthenticate(credencial).await()

            val userRef = db.collection("users").document(uid)
            // Respeita as regras de produção do Firestore: apaga o que é permitido e faz remoção lógica no restante.
            for (sub in listOf("exames", "notificacoes", "preferenciasNotificacao")) {
                runCatching {
                    val docs = userRef.collection(sub).get().await().documents
                    docs.chunked(450).forEach { lote ->
                        val batch = db.batch()
                        lote.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
            }
            runCatching {
                val pendentes = userRef.collection("tomas").whereEqualTo("estado", "pendente").get().await().documents
                pendentes.chunked(450).forEach { lote ->
                    val batch = db.batch()
                    lote.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            runCatching {
                val meds = userRef.collection("medicamentos").get().await().documents
                meds.chunked(450).forEach { lote ->
                    val batch = db.batch()
                    lote.forEach { batch.update(it.reference, "estado", "removido") }
                    batch.commit().await()
                }
            }
            runCatching { userRef.update("estado", "inativo").await() }
            runCatching {
                userRef.collection("auditoria").add(
                    mapOf(
                        "dataHora" to FieldValue.serverTimestamp(),
                        "acao" to "eliminar conta",
                        "entidade" to "users",
                        "idEntidade" to uid
                    )
                ).await()
            }
            firebaseUser.delete().await()
            SessaoHelper.limparDadosLocaisConta(context, uid)
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(AuthErrorMapper.mensagem(e, "Não foi possível eliminar a conta.")))
        }
    }.flowOn(Dispatchers.IO)
}
