package pt.upcacare.app.ui.relatorio

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DadosRelatorioTest {
    private val fuso = TimeZone.getTimeZone("Europe/Lisbon")

    private fun instante(dia: Int, hora: Int) = Calendar.getInstance(fuso).apply {
        clear()
        set(2026, Calendar.MARCH, dia, hora, 0)
    }.timeInMillis

    @Test
    fun incluiDiasCompletosQuandoMudaAHora() {
        val periodo = criarPeriodo(instante(29, 12), instante(29, 16), fuso)
        assertTrue(instante(29, 0) in periodo)
        assertTrue(instante(29, 23) in periodo)
        assertFalse(instante(28, 23) in periodo)
        assertFalse(instante(30, 0) in periodo)
        assertEquals(23 * 60 * 60 * 1000L, periodo.fimExclusivo - periodo.inicio)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejeitaPeriodoInvertido() {
        criarPeriodo(instante(30, 12), instante(29, 16), fuso)
    }

    @Test
    fun usaDataRealizadaERecorreAPrevista() {
        assertEquals(2L, instanteDaToma(1L, 2L))
        assertEquals(2L, instanteDaToma(null, 2L))
        assertEquals(1L, instanteDaToma(1L, null))
        assertNull(instanteDaToma(null, null))
    }
}
