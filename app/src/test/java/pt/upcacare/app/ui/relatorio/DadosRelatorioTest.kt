package pt.upcacare.app.ui.relatorio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.TipoSinalVital
import java.util.Calendar
import java.util.TimeZone

class DadosRelatorioTest {
    private val fuso = TimeZone.getTimeZone("Europe/Lisbon")

    private fun instante(dia: Int, hora: Int, minuto: Int = 0) = Calendar.getInstance(fuso).apply {
        clear()
        set(2026, Calendar.MARCH, dia, hora, minuto)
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

    @Test
    fun calcularResumoAdesaoRelatorioExcluiCanceladasECalculaPercentagem() {
        val tomas = listOf(
            LinhaRelatorio.Toma("Med A", 10L, 11L, "realizada", 11L),
            LinhaRelatorio.Toma("Med A", 20L, 21L, "realizada", 21L),
            LinhaRelatorio.Toma("Med B", 30L, null, "nao_realizada", 30L),
            LinhaRelatorio.Toma("Med C", 40L, null, "pendente", 40L),
            LinhaRelatorio.Toma("Med D", 50L, null, null, 50L),
            LinhaRelatorio.Toma("Med E", 60L, null, "cancelada", 60L),
            LinhaRelatorio.Toma("Med E", 70L, null, "cancelada", 70L)
        )

        val resumo = calcularResumoAdesaoRelatorio(tomas)

        assertEquals(2, resumo.tomadas)
        assertEquals(1, resumo.naoTomadas)
        assertEquals(2, resumo.semRegisto)
        assertEquals(5, resumo.total)
        assertEquals(40, resumo.percentagem)
    }

    @Test
    fun calcularResumoAdesaoRelatorioSemTomasValidasDevolveNullNaPercentagem() {
        val resumo = calcularResumoAdesaoRelatorio(
            listOf(LinhaRelatorio.Toma("Med A", 10L, null, "cancelada", 10L))
        )

        assertEquals(0, resumo.total)
        assertNull(resumo.percentagem)
    }

    @Test
    fun calcularResumoAdesaoRelatorioArredondaPercentagemCorretamente() {
        val tomas = listOf(
            LinhaRelatorio.Toma("Med A", 10L, 10L, "realizada", 10L),
            LinhaRelatorio.Toma("Med A", 20L, 20L, "realizada", 20L),
            LinhaRelatorio.Toma("Med A", 30L, null, "nao_realizada", 30L)
        )

        val resumo = calcularResumoAdesaoRelatorio(tomas)

        assertEquals(67, resumo.percentagem)
    }

    @Test
    fun gerarResumoCuidadorIncluiTodosOsBlocosClinicos() {
        val agora = instante(20, 14, 0)
        val meds = listOf(
            Medicamento(
                id = "m1",
                nome = "Metformina",
                dosagem = "850 mg",
                ativo = true,
                horarios = listOf("08:00", "20:00")
            ),
            Medicamento(
                id = "m2",
                nome = "Losartan",
                dosagem = "50 mg",
                ativo = true,
                horarios = listOf("09:00")
            )
        )
        val tomasHoje = listOf(
            Toma("t1", "m1", instante(20, 8, 0), instante(20, 8, 5), "realizada", "Metformina"),
            Toma("t2", "m2", instante(20, 9, 0), null, "pendente", "Losartan"),
            Toma("t3", "m1", instante(20, 20, 0), null, "pendente", "Metformina"),
            Toma("t4", "m2", instante(20, 12, 0), null, "cancelada", "Losartan")
        )
        val proxima = Toma("t3", "m1", instante(20, 20, 0), null, "pendente", "Metformina")
        val sinal = RegistoSinalVital(
            id = "s1",
            tipo = TipoSinalVital.TENSAO_ARTERIAL,
            valorPrincipal = 128.0,
            valorSecundario = 78.0,
            pulso = 70,
            dataHora = instante(20, 10, 30)
        )

        val texto = gerarResumoCuidador(
            ResumoCuidadorDados(
                nomeUtente = "Maria Silva",
                medicamentosAtivos = meds,
                tomasHoje = tomasHoje,
                proximaToma = proxima,
                alertasStock = listOf("Metformina (2 doses)"),
                alertasReceitas = listOf("Losartan · a expirar"),
                ultimoSinalVital = sinal,
                agoraMillis = agora,
                fuso = fuso
            )
        )

        assertTrue(texto.contains("UpcaCare · Resumo de hoje (20/03/2026)"))
        assertTrue(texto.contains("Utente: Maria Silva"))
        assertTrue(texto.contains("Medicação ativa: 2 medicamentos"))
        assertTrue(texto.contains("Tomas de hoje (1/3 tomadas):"))
        assertTrue(texto.contains("08:00 — Metformina (tomada)"))
        assertTrue(texto.contains("09:00 — Losartan (atrasada)"))
        assertTrue(texto.contains("20:00 — Metformina (pendente)"))
        assertFalse(texto.contains("12:00 — Losartan"))
        assertTrue(texto.contains("Próxima toma: Metformina (hoje às 20:00)"))
        assertTrue(texto.contains("Stock baixo: Metformina (2 doses)"))
        assertTrue(texto.contains("Receita: Losartan · a expirar"))
        assertTrue(texto.contains("Último sinal vital: Tensão arterial — 128/78 mmHg · 70 bpm (Normal)"))
    }

    @Test
    fun gerarResumoCuidadorSemDadosApresentaMensagensClaras() {
        val agora = instante(20, 10, 0)
        val amanha = instante(21, 9, 30)
        val texto = gerarResumoCuidador(
            ResumoCuidadorDados(
                proximaToma = Toma("t1", "m1", amanha, null, "pendente", "Vitamina D"),
                agoraMillis = agora,
                fuso = fuso
            )
        )

        assertTrue(texto.contains("Medicação ativa: sem medicação ativa."))
        assertTrue(texto.contains("Tomas de hoje: nenhuma toma registada para hoje."))
        assertTrue(texto.contains("Próxima toma: Vitamina D (amanhã às 09:30)"))
        assertTrue(texto.contains("Alertas: sem alertas de stock ou receitas."))
        assertTrue(texto.contains("Último sinal vital: sem registos."))
    }

    @Test
    fun formatarRegraDiasRelatorioFormataDiasEIntervalo() {
        assertNull(formatarRegraDiasRelatorio(emptyList(), 1))
        assertEquals("Seg, Qua, Sex", formatarRegraDiasRelatorio(listOf(1, 3, 5), 1))
        assertEquals("A cada 2 dias", formatarRegraDiasRelatorio(emptyList(), 2))
        assertEquals("Ter, Qui · A cada 3 dias", formatarRegraDiasRelatorio(listOf(2, 4), 3))
    }

    @Test
    fun adesaoIgnoraTomasFuturas() {
        val resumo = calcularResumoAdesaoRelatorio(listOf(
            LinhaRelatorio.Toma("A", 8L, 8L, "realizada", 8L),
            LinhaRelatorio.Toma("A", 20L, null, "pendente", 20L)
        ), agora = 12L)
        assertEquals(100, resumo.percentagem)
    }

    @Test
    fun gerarResumoCuidadorIncluiDoencasCronicasQuandoConfiguradas() {
        val texto = gerarResumoCuidador(
            ResumoCuidadorDados(
                nomeUtente = "Maria",
                doencasCronicas = listOf("Diabetes", "Hipertensão arterial"),
                agoraMillis = instante(20, 14, 0),
                fuso = fuso
            )
        )
        assertTrue(texto.contains("Doenças crónicas: Diabetes, Hipertensão arterial"))
    }

}
