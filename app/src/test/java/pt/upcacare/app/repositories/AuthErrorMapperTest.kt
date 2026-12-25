package pt.upcacare.app.repositories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthErrorMapperTest {
    @Test
    fun `traduz codigos comuns do Firebase Auth para portugues`() {
        assertEquals(
            "Email ou palavra-passe incorretos.",
            AuthErrorMapper.mensagemPorCodigoAuth("ERROR_WRONG_PASSWORD")
        )
        assertEquals(
            "Email ou palavra-passe incorretos.",
            AuthErrorMapper.mensagemPorCodigoAuth("ERROR_INVALID_CREDENTIAL")
        )
        assertEquals(
            "O endereço de email não é válido.",
            AuthErrorMapper.mensagemPorCodigoAuth("ERROR_INVALID_EMAIL")
        )
        assertEquals(
            "Já existe uma conta registada com este email.",
            AuthErrorMapper.mensagemPorCodigoAuth("ERROR_EMAIL_ALREADY_IN_USE")
        )
        assertEquals(
            "A palavra-passe é demasiado fraca. Use pelo menos 6 caracteres.",
            AuthErrorMapper.mensagemPorCodigoAuth("ERROR_WEAK_PASSWORD")
        )
        assertEquals(
            "Sem ligação à internet. Verifique a rede e tente novamente.",
            AuthErrorMapper.mensagemPorCodigoAuth("ERROR_NETWORK_REQUEST_FAILED")
        )
    }

    @Test
    fun `devolve null para codigo desconhecido e usa fallback na excecao generica`() {
        assertNull(AuthErrorMapper.mensagemPorCodigoAuth("ERROR_UNKNOWN_CODE"))
        assertEquals(
            "Erro genérico",
            AuthErrorMapper.mensagem(IllegalStateException("raw english"), "Erro genérico")
        )
    }
}
