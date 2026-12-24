package pt.upcacare.app.repositories

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class LoginRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val auditoria: AuditoriaRepository
) {

    // UC02 – Iniciar sessão
    // Nota: ao contrário do AnyList, NÃO se escreve o documento do utilizador aqui,
    // senão cada login apagava o perfil (nome, telefone, nº utente...) criado no registo.
    fun login(email: String, password: String): Flow<ResultWrapper<FirebaseUser>> = flow {
        try {
            emit(ResultWrapper.Loading())
            val authResult = auth.signInWithEmailAndPassword(email, password).await()
            val user = authResult.user
            if (user != null) {
                auditoria.registar(user.uid, "login", "users", user.uid)
                emit(ResultWrapper.Success(user))
            } else {
                emit(ResultWrapper.Error("Não foi possível iniciar sessão."))
            }
        } catch (e: Exception) {
            emit(ResultWrapper.Error(AuthErrorMapper.mensagem(e, "Não foi possível iniciar sessão.")))
        }
    }.flowOn(Dispatchers.IO)

    fun recuperarPassword(email: String): Flow<ResultWrapper<Unit>> = flow {
        try {
            emit(ResultWrapper.Loading())
            auth.sendPasswordResetEmail(email).await()
            emit(ResultWrapper.Success(Unit))
        } catch (e: Exception) {
            emit(ResultWrapper.Error(AuthErrorMapper.mensagem(e, "Não foi possível enviar o email de recuperação.")))
        }
    }.flowOn(Dispatchers.IO)
}
