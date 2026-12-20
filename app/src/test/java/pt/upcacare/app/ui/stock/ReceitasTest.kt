package pt.upcacare.app.ui.stock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceitasTest {
    @Test
    fun distingueValidadeNosLimitesDoPrazo() {
        val hoje = 100L
        assertEquals(ValidadeReceita.SEM_VALIDADE, estadoReceita(null, hoje))
        assertEquals(ValidadeReceita.EXPIRADA, estadoReceita(99L, hoje))
        assertEquals(ValidadeReceita.A_EXPIRAR, estadoReceita(hoje, hoje))
        assertEquals(ValidadeReceita.A_EXPIRAR, estadoReceita(107L, hoje))
        assertEquals(ValidadeReceita.VALIDA, estadoReceita(108L, hoje))
    }

    @Test
    fun aceitaDatasValidasERejeitaDiasInexistentes() {
        val dia = checkNotNull(lerDataReceita("29/02/2028"))
        assertEquals("29/02/2028", formatarDataReceita(dia))
        assertNull(lerDataReceita("29/02/2027"))
        assertNull(lerDataReceita("31/04/2028"))
        assertNull(lerDataReceita("1/04/2028"))
    }
}
