package pt.upcacare.app.repositories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class MedicamentosRepositoryTest {

    private fun dataLocal(
        ano: Int,
        mes: Int,
        dia: Int,
        hora: Int = 0,
        minuto: Int = 0,
        fuso: TimeZone = TimeZone.getDefault()
    ): Date =
        Calendar.getInstance(fuso).apply {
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
        val renovadas = gerarDatasDasTomas(horarios, inicio, null, amanha.time, primeiras.last().time + 1)
        val reabertura = dataLocal(2026, Calendar.DECEMBER, 30)
        val retomadas = gerarDatasDasTomas(horarios, inicio, null, reabertura.time, renovadas.last().time + 1)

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

    @Test
    fun geraTomasApenasNosDiasDaSemanaSelecionados() {
        // 2026-12-07 é Segunda-feira (1), 09 Quarta (3), 11 Sexta (5), 13 Domingo (7)
        val inicio = dataLocal(2026, Calendar.DECEMBER, 7)
        val fim = dataLocal(2026, Calendar.DECEMBER, 13)

        val tomas = gerarDatasDasTomas(
            horarios = listOf("09:00"),
            dataInicio = inicio,
            dataFim = fim,
            agoraMillis = inicio.time,
            diasSemana = listOf(1, 3, 5)
        )

        assertEquals(
            listOf(
                dataLocal(2026, Calendar.DECEMBER, 7, 9, 0),
                dataLocal(2026, Calendar.DECEMBER, 9, 9, 0),
                dataLocal(2026, Calendar.DECEMBER, 11, 9, 0)
            ),
            tomas
        )
    }

    @Test
    fun geraTomasEmDiasAlternadosMesmoComMudancaDeHora() {
        val fusoLisboa = TimeZone.getTimeZone("Europe/Lisbon")
        // Mudança para hora de verão em 2026-03-29 (dia de 23 horas)
        val inicio = dataLocal(2026, Calendar.MARCH, 27, fuso = fusoLisboa)
        val fim = dataLocal(2026, Calendar.APRIL, 2, fuso = fusoLisboa)

        val tomas = gerarDatasDasTomas(
            horarios = listOf("08:00"),
            dataInicio = inicio,
            dataFim = fim,
            agoraMillis = inicio.time,
            fuso = fusoLisboa,
            intervaloDias = 2
        )

        assertEquals(
            listOf(
                dataLocal(2026, Calendar.MARCH, 27, 8, 0, fusoLisboa),
                dataLocal(2026, Calendar.MARCH, 29, 8, 0, fusoLisboa),
                dataLocal(2026, Calendar.MARCH, 31, 8, 0, fusoLisboa),
                dataLocal(2026, Calendar.APRIL, 2, 8, 0, fusoLisboa)
            ),
            tomas
        )
    }

    @Test
    fun geraTomasComIntervaloSemanal() {
        val inicio = dataLocal(2026, Calendar.DECEMBER, 1)
        val fim = dataLocal(2026, Calendar.DECEMBER, 22)

        val tomas = gerarDatasDasTomas(
            horarios = listOf("20:00"),
            dataInicio = inicio,
            dataFim = fim,
            agoraMillis = inicio.time,
            intervaloDias = 7
        )

        assertEquals(
            listOf(
                dataLocal(2026, Calendar.DECEMBER, 1, 20, 0),
                dataLocal(2026, Calendar.DECEMBER, 8, 20, 0),
                dataLocal(2026, Calendar.DECEMBER, 15, 20, 0),
                dataLocal(2026, Calendar.DECEMBER, 22, 20, 0)
            ),
            tomas
        )
    }

    @Test
    fun mantemRetrocompatibilidadeSemPersonalizacaoDeDias() {
        val inicio = dataLocal(2026, Calendar.DECEMBER, 9)
        val fim = dataLocal(2026, Calendar.DECEMBER, 12)

        val padrao = gerarDatasDasTomas(listOf("08:00", "20:00"), inicio, fim, inicio.time)
        val explicito = gerarDatasDasTomas(
            horarios = listOf("08:00", "20:00"),
            dataInicio = inicio,
            dataFim = fim,
            agoraMillis = inicio.time,
            diasSemana = emptyList(),
            intervaloDias = 1
        )

        assertEquals(padrao, explicito)
        assertEquals(8, padrao.size)
    }

    @Test
    fun geraTomasComHorariosDiferentesPorDiaDaSemana() {
        // 2026-12-07 é Segunda (1), 09 Quarta (3), 11 Sexta (5), 13 Domingo (7)
        val inicio = dataLocal(2026, Calendar.DECEMBER, 7)
        val fim = dataLocal(2026, Calendar.DECEMBER, 13)

        val tomas = gerarDatasDasTomas(
            horarios = listOf("08:00"),
            dataInicio = inicio,
            dataFim = fim,
            agoraMillis = inicio.time,
            horariosPorDia = mapOf(
                1 to listOf("08:00"),
                3 to listOf("10:30", "20:00"),
                5 to listOf("19:15")
            )
        )

        assertEquals(
            listOf(
                dataLocal(2026, Calendar.DECEMBER, 7, 8, 0),
                dataLocal(2026, Calendar.DECEMBER, 9, 10, 30),
                dataLocal(2026, Calendar.DECEMBER, 9, 20, 0),
                dataLocal(2026, Calendar.DECEMBER, 11, 19, 15)
            ),
            tomas
        )
    }

    @Test
    fun lerHorariosPorDiaIgnoraChavesInvalidasEOrdena() {
        val lido = lerHorariosPorDia(
            mapOf(
                "5" to listOf("20:00", "08:00", "08:00"),
                "1" to listOf("09:00"),
                "9" to listOf("10:00"),
                "invalido" to listOf("10:00"),
                "3" to emptyList<String>()
            )
        )

        assertEquals(
            mapOf(
                1 to listOf("09:00"),
                5 to listOf("08:00", "20:00")
            ),
            lido
        )
    }
}
