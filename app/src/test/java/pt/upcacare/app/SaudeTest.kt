package pt.upcacare.app

import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.ui.saude.DiaPassos
import pt.upcacare.app.ui.saude.calcularPercentagemObjetivo
import pt.upcacare.app.ui.saude.calcularResumoPeriodo
import pt.upcacare.app.ui.saude.estimarCalorias
import pt.upcacare.app.ui.saude.estimarDistanciaMetros
import pt.upcacare.app.ui.saude.estimarMinutosAtivos
import pt.upcacare.app.ui.saude.formatarDistanciaKm
import pt.upcacare.app.ui.saude.formatarPassosCompacto
import pt.upcacare.app.ui.saude.formatarTempoAtivo
import pt.upcacare.app.ui.saude.mensagemMotivacionalPassos
import pt.upcacare.app.ui.saude.progressoObjetivo

class SaudeTest {
    @Test
    fun duranteHorarioDeVeraoComecaNaMeiaNoiteLocal() {
        val agora = Instant.parse("2026-07-12T19:00:00Z")
        val inicio = inicioDiaDosPassos(agora, ZoneId.of("Europe/Lisbon"))

        assertEquals(Instant.parse("2026-07-11T23:00:00Z"), inicio)
    }

    @Test
    fun usaOFusoValidoNaMeiaNoiteMesmoQuandoAjustaAHoraNesseDia() {
        val agora = Instant.parse("2026-03-29T11:00:00Z")
        val inicio = inicioDiaDosPassos(agora, ZoneId.of("Europe/Lisbon"))

        assertEquals(Instant.parse("2026-03-29T00:00:00Z"), inicio)
    }

    @Test
    fun resumoPeriodoCalculaTotalMediaMelhorDiaESequenciaComHojeAtingido() {
        val dias = listOf(
            DiaPassos("2026-12-20", "Dom", "Dom, 20/12", 4_000L),
            DiaPassos("2026-12-21", "Seg", "Seg, 21/12", 8_200L),
            DiaPassos("2026-12-22", "Ter", "Ter, 22/12", 9_500L),
            DiaPassos("2026-12-23", "Qua", "Hoje, 23/12", 8_300L)
        )

        val resumo = calcularResumoPeriodo(dias, objetivo = 8_000)

        assertEquals(30_000L, resumo.totalPassos)
        assertEquals(7_500L, resumo.mediaDiaria)
        assertEquals("Ter, 22/12", resumo.melhorDia?.rotuloData)
        assertEquals(9_500L, resumo.melhorDia?.passos)
        assertEquals(3, resumo.diasObjetivoCumprido)
        assertEquals(4, resumo.diasComRegisto)
        assertEquals(3, resumo.sequenciaAtual)
    }

    @Test
    fun sequenciaPreservaDiasAteOntemEnquantoHojeAindaEstaEmProgresso() {
        val dias = listOf(
            DiaPassos("2026-12-20", "Dom", "Dom, 20/12", 3_000L),
            DiaPassos("2026-12-21", "Seg", "Seg, 21/12", 8_500L),
            DiaPassos("2026-12-22", "Ter", "Ter, 22/12", 8_100L),
            DiaPassos("2026-12-23", "Qua", "Hoje, 23/12", 1_408L)
        )

        val resumo = calcularResumoPeriodo(dias, objetivo = 8_000)

        assertEquals(2, resumo.sequenciaAtual)
        assertEquals(2, resumo.diasObjetivoCumprido)
    }

    @Test
    fun resumoPeriodoVazioOuSemRegistosDevolveZerosSemErro() {
        val vazio = calcularResumoPeriodo(emptyList(), objetivo = 8_000)
        assertEquals(0L, vazio.totalPassos)
        assertEquals(0L, vazio.mediaDiaria)
        assertNull(vazio.melhorDia)
        assertEquals(0, vazio.sequenciaAtual)

        val semDados = calcularResumoPeriodo(
            listOf(DiaPassos("2026-12-23", "Qua", "Hoje, 23/12", null)),
            objetivo = 8_000
        )
        assertEquals(0L, semDados.mediaDiaria)
        assertNull(semDados.melhorDia)
        assertEquals(0, semDados.diasComRegisto)
    }

    @Test
    fun metricasEFormatacoesSaoConsistentesEProtegemNegativos() {
        assertEquals("1408", formatarPassosCompacto(1_408L))
        assertEquals("0", formatarPassosCompacto(-50L))
        assertEquals(0.1408f, progressoObjetivo(1_408L, 10_000), 0.0001f)
        assertEquals(1f, progressoObjetivo(12_000L, 10_000), 0.0001f)
        assertEquals(14, calcularPercentagemObjetivo(1_408L, 10_000))
        assertEquals(120, calcularPercentagemObjetivo(12_000L, 10_000))
        assertEquals(56, estimarCalorias(1_408L))
        assertEquals(1_041.92, estimarDistanciaMetros(1_408L), 0.01)
        assertEquals(14, estimarMinutosAtivos(1_408L))
        assertEquals("14 min", formatarTempoAtivo(14))
        assertEquals("1h 25m", formatarTempoAtivo(85))
        assertEquals("2h", formatarTempoAtivo(120))
        assertEquals("≈ 1,04 km", formatarDistanciaKm(1_041.92, estimada = true, locale = Locale.forLanguageTag("pt-PT")))
    }

    @Test
    fun mensagensMotivacionaisCobremTodosOsEstados() {
        val pt = Locale.forLanguageTag("pt-PT")
        assertTrue(mensagemMotivacionalPassos(0L, 8_000, pt).contains("comece"))
        assertTrue(mensagemMotivacionalPassos(2_000L, 8_000, pt).contains("Bom ritmo"))
        assertTrue(mensagemMotivacionalPassos(4_500L, 8_000, pt).contains("metade"))
        assertTrue(mensagemMotivacionalPassos(7_000L, 8_000, pt).contains("Quase lá"))
        assertTrue(mensagemMotivacionalPassos(8_500L, 8_000, pt).contains("Parabéns"))
    }
}
