package pt.upcacare.app.ui.cronic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.TipoSinalVital
import java.util.Calendar
import java.util.TimeZone

class CronicasTest {
    private val fuso = TimeZone.getTimeZone("Europe/Lisbon")

    private fun instante(dia: Int, hora: Int): Long =
        Calendar.getInstance(fuso).apply {
            clear()
            set(2026, Calendar.DECEMBER, dia, hora, 0, 0)
        }.timeInMillis

    @Test
    fun medicoesParaDoencasRemoveDuplicadosEMantemOrdem() {
        val tipos = medicoesParaDoencas(
            listOf("obesidade", "hipertensao", "diabetes", "insuficiencia_cardiaca", "desconhecida")
        )
        assertEquals(
            listOf(
                TipoSinalVital.GLICEMIA,
                TipoSinalVital.TENSAO_ARTERIAL,
                TipoSinalVital.PESO,
                TipoSinalVital.FREQUENCIA_CARDIACA
            ),
            tipos
        )
        assertTrue(medicoesParaDoencas(emptyList()).isEmpty())
        assertTrue(medicoesParaDoencas(listOf("inexistente")).isEmpty())
    }

    @Test
    fun normalizarENomesDeDoencasIgnoramDesconhecidas() {
        assertEquals(
            listOf("diabetes", "asma"),
            normalizarIdsDoencas(listOf("asma", "diabetes", "asma", "outra"))
        )
        assertEquals(
            listOf("Diabetes", "Asma"),
            nomesDoencasCronicas(listOf("asma", "diabetes", "outra"))
        )
    }

    @Test
    fun filtrarEntradaNumericaBloqueiaMultiplosSeparadores() {
        assertEquals("70,52", filtrarEntradaNumerica("70,5,2", decimal = true))
        assertEquals("70.5", filtrarEntradaNumerica("70..5", decimal = true))
        assertEquals("1205", filtrarEntradaNumerica("120,5", decimal = false))
        assertEquals("123456", filtrarEntradaNumerica("123456789", decimal = false))
    }

    @Test
    fun erroDeValoresMedicaoValidaTodosOsTipos() {
        assertNull(erroDeValoresMedicao(TipoSinalVital.GLICEMIA, "98"))
        assertNull(erroDeValoresMedicao(TipoSinalVital.PESO, "72,5"))
        assertNull(erroDeValoresMedicao(TipoSinalVital.TENSAO_ARTERIAL, "120", "80", "70"))
        assertNull(erroDeValoresMedicao(TipoSinalVital.FREQUENCIA_CARDIACA, "68"))
        assertNull(erroDeValoresMedicao(TipoSinalVital.SATURACAO_OXIGENIO, "98"))
        assertNull(erroDeValoresMedicao(TipoSinalVital.DEBITO_EXPIRATORIO, "420"))

        assertNotNull(erroDeValoresMedicao(TipoSinalVital.PESO, ""))
        assertNotNull(erroDeValoresMedicao(TipoSinalVital.PESO, "70..5"))
        assertNotNull(erroDeValoresMedicao(TipoSinalVital.FREQUENCIA_CARDIACA, "70.5"))
        assertNotNull(erroDeValoresMedicao(TipoSinalVital.TENSAO_ARTERIAL, "120", "125"))
        assertNotNull(erroDeValoresMedicao(TipoSinalVital.SATURACAO_OXIGENIO, "105"))
        assertNotNull(erroDeValoresMedicao(TipoSinalVital.DEBITO_EXPIRATORIO, "10"))
    }

    @Test
    fun feitaHojeComparaMesmoDiaLocal() {
        val hoje = instante(30, 14)
        val registoHoje = RegistoSinalVital(tipo = TipoSinalVital.PESO, valorPrincipal = 70.0, dataHora = instante(30, 8))
        val registoOntem = RegistoSinalVital(tipo = TipoSinalVital.PESO, valorPrincipal = 70.0, dataHora = instante(29, 23))

        assertTrue(feitaHoje(registoHoje, hoje, fuso))
        assertFalse(feitaHoje(registoOntem, hoje, fuso))
        assertFalse(feitaHoje(null, hoje, fuso))
    }
}
