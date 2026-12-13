package pt.upcacare.app.ui.medicamentos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumeroRegistoDataMatrixTest {
    private val gtin = "0105601234560015"
    private val gs = "\u001D"

    @Test
    fun extraiRegistoPortuguesAposCamposDeComprimentoVariavel() {
        val codigo = "]d2${gtin}21765E321${gs}10LV2001${gs}172901137141234567"
        assertEquals("1234567", numeroRegistoDataMatrix(codigo))
    }

    @Test
    fun aceitaRegistoPortuguesAntesDeOutroCampo() {
        assertEquals("1234567", numeroRegistoDataMatrix("${gtin}7141234567${gs}712654321"))
    }

    @Test
    fun ignoraNumerosDeRegistoAparentesDentroDoLoteOuDaSerie() {
        assertNull(numeroRegistoDataMatrix("${gtin}21XYZ7141234567"))
        assertNull(numeroRegistoDataMatrix("${gtin}10A7141234567${gs}17290113"))
    }

    @Test
    fun rejeitaRegistoMalformadoDuplicadoOuAusente() {
        assertNull(numeroRegistoDataMatrix("${gtin}71412345678"))
        assertNull(numeroRegistoDataMatrix("${gtin}7141234567${gs}7147654321"))
        assertNull(numeroRegistoDataMatrix(gtin))
        assertNull(numeroRegistoDataMatrix("7141234567"))
    }
}
