package pt.upcacare.app.repositories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class MedicamentosRepositoryTest {

    private fun dataLocal(ano: Int, mes: Int, dia: Int, hora: Int = 0, minuto: Int = 0): Date =
        Calendar.getInstance().apply {
            clear()
            set(ano, mes, dia, hora, minuto, 0)
        }.time

    @Test
    fun geraTomasFuturasDentroDoPeriodoOrdenadas() {
        val inicio = dataLocal(2026, Calendar.DECEMBER, 9)
        val fim = dataLocal(2026, Calendar.DECEMBER, 10)
        val agora = dataLocal(2026, Calendar.DECEMBER, 9, 12, 0).time

        val tomas = gerarDatasDasTomas(
            horarios = listOf("20:00", "08:00", "08:00", "invalido"),
            dataInicio = inicio,
            dataFim = fim,
            agoraMillis = agora
        )

        assertEquals(
            listOf(
                dataLocal(2026, Calendar.DECEMBER, 9, 20, 0),
                dataLocal(2026, Calendar.DECEMBER, 10, 8, 0),
                dataLocal(2026, Calendar.DECEMBER, 10, 20, 0)
            ),
            tomas
        )
    }

    @Test
    fun tratamentoDeSessentaDiasTemAsCentoEOitentaTomas() {
        val inicio = dataLocal(2026, Calendar.DECEMBER, 9)
        val fim = dataLocal(2027, Calendar.FEBRUARY, 6)
        val tomas = gerarDatasDasTomas(listOf("08:00", "12:00", "20:00"), inicio, fim, inicio.time)

        assertEquals(180, tomas.size)
        assertEquals(dataLocal(2027, Calendar.FEBRUARY, 6, 20), tomas.last())
    }

    @Test
    fun segundoLoteContinuaAteAoFimSemRepetirTomas() {
        val inicio = dataLocal(2026, Calendar.JANUARY, 1)
        val fim = dataLocal(2026, Calendar.JULY, 1)
        val horarios = listOf("08:00", "12:00", "20:00")
        val primeiro = gerarDatasDasTomas(horarios, inicio, fim, inicio.time)
        val segundo = gerarDatasDasTomas(horarios, inicio, fim, primeiro.last().time + 1)

        assertEquals(400, primeiro.size)
        assertEquals(546, (primeiro + segundo).distinct().size)
        assertEquals(dataLocal(2026, Calendar.JULY, 1, 20), segundo.last())
    }

    @Test
    fun tratamentoContinuoRenovaAJanelaERetomaAposInterrupcao() {
        val inicio = dataLocal(2026, Calendar.DECEMBER, 9)
        val horarios = listOf("08:00", "20:00")
        val primeiras = gerarDatasDasTomas(horarios, inicio, null, inicio.time)
        val amanha = dataLocal(2026, Calendar.DECEMBER, 10)
        val renovadas = gerarDatasDasTomas(horarios, inicio, null, primeiras.last().time + 1, amanha.time)
        val reabertura = dataLocal(2026, Calendar.DECEMBER, 30)
        val retomadas = gerarDatasDasTomas(horarios, inicio, null, renovadas.last().time + 1, reabertura.time)

        assertEquals(28, primeiras.size)
        assertEquals(listOf(dataLocal(2026, Calendar.DECEMBER, 23, 8), dataLocal(2026, Calendar.DECEMBER, 23, 20)), renovadas)
        assertEquals(dataLocal(2026, Calendar.DECEMBER, 24, 8), retomadas.first())
        assertEquals(dataLocal(2027, Calendar.JANUARY, 12, 20), retomadas.last())
    }

    @Test
    fun devolveVazioSemHorariosOuComPeriodoInvalido() {
        val inicio = dataLocal(2026, Calendar.DECEMBER, 10)
        val fimAnterior = dataLocal(2026, Calendar.DECEMBER, 9)

        assertTrue(gerarDatasDasTomas(emptyList(), inicio, null, inicio.time).isEmpty())
        assertTrue(gerarDatasDasTomas(listOf("08:00"), inicio, fimAnterior, inicio.time).isEmpty())
    }
}
