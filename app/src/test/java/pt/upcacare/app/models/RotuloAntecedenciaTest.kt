package pt.upcacare.app.models

import org.junit.Assert.assertEquals
import org.junit.Test

class RotuloAntecedenciaTest {
    @Test
    fun descreveMinutosHorasDiasESemanas() {
        assertEquals("5 minutos", rotuloAntecedencia(5))
        assertEquals("30 minutos", rotuloAntecedencia(30))
        assertEquals("1 hora", rotuloAntecedencia(60))
        assertEquals("2 horas", rotuloAntecedencia(120))
        assertEquals("1 dia", rotuloAntecedencia(1440))
        assertEquals("2 dias", rotuloAntecedencia(2880))
        assertEquals("1 semana", rotuloAntecedencia(10080))
    }

    @Test
    fun examesAntigosComLembreteAvisamUmDiaAntes() {
        assertEquals(listOf(1440L), minutosDosAvisos(Exame(lembrete = true)))
        assertEquals(emptyList<Long>(), minutosDosAvisos(Exame(lembrete = false)))
        assertEquals(listOf(10L, 60L), minutosDosAvisos(Exame(lembrete = true, lembretesMinutos = listOf(10L, 60L))))
    }
}
