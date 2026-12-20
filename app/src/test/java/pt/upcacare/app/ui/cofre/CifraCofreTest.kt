package pt.upcacare.app.ui.cofre

import java.io.ByteArrayInputStream
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CifraCofreTest {
    private val chave = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val dados = "Documento confidencial".toByteArray()

    @Test
    fun recuperaDocumentoEUsaUmNonceNovoPorCifragem() {
        val primeiro = cifrarCofre(chave, dados, "documento/conteudo")
        val segundo = cifrarCofre(chave, dados, "documento/conteudo")

        assertFalse(primeiro.copyOf(12).contentEquals(segundo.copyOf(12)))
        assertArrayEquals(dados, decifrarCofre(chave, primeiro, "documento/conteudo"))
        assertArrayEquals(dados, decifrarCofre(chave, segundo, "documento/conteudo"))
    }

    @Test(expected = AEADBadTagException::class)
    fun rejeitaDocumentoAlterado() {
        val cifrado = cifrarCofre(chave, dados, "documento/conteudo")
        cifrado[cifrado.lastIndex] = (cifrado.last().toInt() xor 1).toByte()
        decifrarCofre(chave, cifrado, "documento/conteudo")
    }

    @Test(expected = AEADBadTagException::class)
    fun rejeitaConteudoDeOutroDocumento() {
        val cifrado = cifrarCofre(chave, dados, "primeiro/conteudo")
        decifrarCofre(chave, cifrado, "segundo/conteudo")
    }

    @Test(expected = AEADBadTagException::class)
    fun rejeitaChaveDeOutraConta() {
        val outraChave = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val cifrado = cifrarCofre(chave, dados, "documento/conteudo")
        decifrarCofre(outraChave, cifrado, "documento/conteudo")
    }

    @Test
    fun aceitaFicheiroNoLimite() {
        assertArrayEquals(dados, ByteArrayInputStream(dados).lerAte(dados.size))
    }

    @Test(expected = LimiteCofreException::class)
    fun rejeitaFicheiroAcimaDoLimite() {
        ByteArrayInputStream(dados).lerAte(dados.size - 1)
    }
}
