package pt.upcacare.app.repositories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MedicamentoDuplicadoTest {
    private val ativos = listOf(
        Medicamento(id = "1", nome = "Brufen", dosagem = "400 mg", ativo = true, principioAtivo = "Ibuprofeno"),
        Medicamento(id = "2", nome = "Ben-u-ron", dosagem = "1 g", ativo = true, principioAtivo = "Paracetamol")
    )

    @Test
    fun detetaOMesmoNomeIgnorandoMaiusculasEEspacos() {
        assertEquals("1", encontrarDuplicado(ativos, "  brufen ", "")?.id)
    }

    @Test
    fun detetaOMesmoPrincipioAtivoComOutroNome() {
        assertEquals("2", encontrarDuplicado(ativos, "Panadol", "paracetamol")?.id)
    }

    @Test
    fun naoConsideraDuplicadoQuandoNomeEPrincipioAtivoSaoDiferentes() {
        assertNull(encontrarDuplicado(ativos, "Aspirina", "Ácido acetilsalicílico"))
    }

    @Test
    fun principioAtivoVazioNaoGeraFalsosDuplicados() {
        val semPrincipio = listOf(Medicamento(id = "3", nome = "Xarope", dosagem = "", ativo = true))
        assertNull(encontrarDuplicado(semPrincipio, "Outro", ""))
    }
}
