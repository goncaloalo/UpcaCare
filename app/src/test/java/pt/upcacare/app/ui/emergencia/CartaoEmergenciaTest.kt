package pt.upcacare.app.ui.emergencia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.repositories.Medicamento

class CartaoEmergenciaTest {
    private val medicamentos = listOf(
        Medicamento(id = "a", nome = "A", dosagem = "10 mg", ativo = true),
        Medicamento(id = "b", nome = "B", dosagem = "20 mg", ativo = false)
    )

    @Test
    fun omiteMedicacaoPorDefeito() {
        assertTrue(CartaoEmergencia().medicacaoVisivel(medicamentos).isEmpty())
    }

    @Test
    fun incluiApenasMedicacaoAtivaComConsentimento() {
        val cartao = CartaoEmergencia(incluirMedicacao = true)
        assertEquals(listOf("A · 10 mg"), cartao.medicacaoVisivel(medicamentos))
        assertTrue(cartao.copy(incluirMedicacao = false).medicacaoVisivel(medicamentos).isEmpty())
    }

    @Test
    fun removeEspacosAvulsosAoGuardar() {
        val cartao = CartaoEmergencia(alergias = "  Pólen ", condicoes = " Asma ", contacto = "  900 000 000 ")
        assertEquals(
            CartaoEmergencia(alergias = "Pólen", condicoes = "Asma", contacto = "900 000 000"),
            cartao.normalizado()
        )
    }
}
