package pt.upcacare.app.ui.medicamentos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.repositories.Medicamento

class AgendaMedicamentoTest {

    @Test
    fun diarioComHorariosSincronizaRotuloFrequenciaAutomaticamente() {
        val estado = EstadoAgendaMedicamento(
            modo = ModoAgenda.DIARIO,
            horariosComuns = listOf("18:00", "08:00")
        )

        val guardar = estado.paraGuardar()

        assertTrue(estado.ehValida)
        assertEquals("2x por dia", guardar.frequencia)
        assertEquals(listOf("08:00", "18:00"), guardar.horarios)
        assertTrue(guardar.diasSemana.isEmpty())
        assertEquals(1, guardar.intervaloDias)
        assertTrue(guardar.horariosPorDia.isEmpty())
    }

    @Test
    fun intervaloSincronizaFrequenciaEValidaMinimo() {
        val estado = EstadoAgendaMedicamento(
            modo = ModoAgenda.INTERVALO,
            intervaloDias = 4,
            horariosComuns = listOf("08:00", "18:00")
        )

        val guardar = estado.paraGuardar()

        assertTrue(estado.ehValida)
        assertEquals("A cada 4 dias (2x)", guardar.frequencia)
        assertEquals(4, guardar.intervaloDias)
        assertEquals(listOf("08:00", "18:00"), guardar.horarios)
        assertTrue(guardar.diasSemana.isEmpty())

        val invalido = estado.copy(intervaloDias = 1)
        assertFalse(invalido.ehValida)
    }

    @Test
    fun horasDiferentesPorDiaGuardaMapaEAlimentaCompatibilidade() {
        val estado = EstadoAgendaMedicamento(
            modo = ModoAgenda.SEMANA,
            diasSemana = listOf(1, 3, 5)
        )
            .comHorasPorDia(true)
            .atualizarHorarioDoDia(1, 0, "08:00")
            .atualizarHorarioDoDia(3, 0, "10:30")
            .atualizarHorarioDoDia(3, null, "20:00")
            .atualizarHorarioDoDia(5, 0, "19:00")

        val guardar = estado.paraGuardar()

        assertTrue(estado.ehValida)
        assertEquals("Horários por dia", guardar.frequencia)
        assertEquals(listOf(1, 3, 5), guardar.diasSemana)
        assertEquals(listOf("08:00", "10:30", "19:00", "20:00"), guardar.horarios)
        assertEquals(
            mapOf(
                1 to listOf("08:00"),
                3 to listOf("10:30", "20:00"),
                5 to listOf("19:00")
            ),
            guardar.horariosPorDia
        )

        // Round-trip a partir de Medicamento
        val med = Medicamento(
            id = "m1",
            nome = "Vitamina D",
            dosagem = "1000 UI",
            ativo = true,
            frequencia = guardar.frequencia,
            horarios = guardar.horarios,
            diasSemana = guardar.diasSemana,
            intervaloDias = guardar.intervaloDias,
            horariosPorDia = guardar.horariosPorDia
        )
        val restaurado = EstadoAgendaMedicamento.deMedicamento(med)
        assertEquals(ModoAgenda.SEMANA, restaurado.modo)
        assertTrue(restaurado.horasPorDiaAtivo)
        assertEquals(guardar.horariosPorDia, restaurado.horariosPorDia)
        assertEquals("Seg 08:00 · Qua 10:30/20:00 · Sex 19:00", formatarResumoAgendaMedicamento(med))
    }

    @Test
    fun seTodosOsDiasTiveremAsMesmasHorasSimplificaMapa() {
        val estado = EstadoAgendaMedicamento(
            modo = ModoAgenda.DIARIO,
            horariosComuns = listOf("09:00")
        ).comHorasPorDia(true)

        val guardar = estado.paraGuardar()

        assertTrue(guardar.horariosPorDia.isEmpty())
        assertTrue(guardar.diasSemana.isEmpty())
        assertEquals("1x por dia", guardar.frequencia)
        assertEquals(listOf("09:00"), guardar.horarios)
    }

    @Test
    fun modoSosNaoExigeHorariosENaoGeraErro() {
        val estado = EstadoAgendaMedicamento(modo = ModoAgenda.SOS)
        val guardar = estado.paraGuardar()

        assertTrue(estado.ehValida)
        assertNull(estado.mensagemErro)
        assertEquals("SOS", guardar.frequencia)
        assertTrue(guardar.horarios.isEmpty())
    }

    @Test
    fun sugerirProximoHorarioEvitaRepetidos() {
        assertEquals("20:00", sugerirProximoHorario(listOf("08:00")))
        assertEquals("14:00", sugerirProximoHorario(listOf("08:00", "20:00")))
    }
}
