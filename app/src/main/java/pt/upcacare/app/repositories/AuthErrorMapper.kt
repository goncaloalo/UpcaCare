package pt.upcacare.app.repositories

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

object AuthErrorMapper {
    fun mensagem(erro: Throwable, fallback: String): String {
        if (erro is FirebaseNetworkException) {
            return "Sem ligação à internet. Verifique a rede e tente novamente."
        }
        if (erro is FirebaseTooManyRequestsException) {
            return "Demasiadas tentativas seguidas. Aguarde alguns minutos e tente novamente."
        }
        if (erro is FirebaseAuthException) {
            mensagemPorCodigoAuth(erro.errorCode)?.let { return it }
        }
        return when (erro) {
            is FirebaseAuthWeakPasswordException -> "A palavra-passe é demasiado fraca. Use pelo menos 6 caracteres."
            is FirebaseAuthUserCollisionException -> "Já existe uma conta registada com este email."
            is FirebaseAuthInvalidUserException -> "Não foi encontrada nenhuma conta ativa com este email."
            is FirebaseAuthInvalidCredentialsException -> "Email ou palavra-passe incorretos."
            is FirebaseAuthRecentLoginRequiredException -> "Por segurança, volte a iniciar sessão antes de concluir esta alteração."
            else -> fallback
        }
    }

    internal fun mensagemPorCodigoAuth(codigo: String?): String? = when (codigo) {
        "ERROR_INVALID_EMAIL" -> "O endereço de email não é válido."
        "ERROR_WRONG_PASSWORD",
        "ERROR_INVALID_CREDENTIAL",
        "ERROR_INVALID_LOGIN_CREDENTIALS" -> "Email ou palavra-passe incorretos."
        "ERROR_USER_NOT_FOUND" -> "Não foi encontrada nenhuma conta com este email."
        "ERROR_USER_DISABLED" -> "Esta conta encontra-se desativada."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "Já existe uma conta registada com este email."
        "ERROR_WEAK_PASSWORD" -> "A palavra-passe é demasiado fraca. Use pelo menos 6 caracteres."
        "ERROR_REQUIRES_RECENT_LOGIN" -> "Por segurança, volte a iniciar sessão antes de concluir esta alteração."
        "ERROR_TOO_MANY_REQUESTS" -> "Demasiadas tentativas seguidas. Aguarde alguns minutos e tente novamente."
        "ERROR_NETWORK_REQUEST_FAILED" -> "Sem ligação à internet. Verifique a rede e tente novamente."
        "ERROR_OPERATION_NOT_ALLOWED" -> "Esta operação não está disponível neste momento."
        else -> null
    }
}
