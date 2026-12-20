package pt.upcacare.app.ui.estatisticas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.upcacare.app.repositories.Toma
import java.util.TimeZone

class ResumoAdesaoTest {
    private val dia = 86_400_000L
    private val agora = 100 * dia + 12 * 3_600_000L
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun distingueTomasSemRegistoDeTomasNaoTomadas() {
        val tomas = listOf(
            Toma("1", "m", agora, agora, "realizada"),
            Toma("2", "m", agora - dia, null, "nao_realizada"),
            Toma("3", "m", agora - dia, null, "pendente"),
            Toma("4", "m", agora - dia, null, "cancelada"),
            Toma("5", "m", agora + 1, null, "pendente"),
            Toma("6", "m", null, agora, "realizada")
        )

        val resumo = resumirAdesao(tomas, PeriodoAdesao.SEMANA, agora, utc)

        assertEquals(ResumoAdesao(1, 1, 1), resumo)
        assertEquals(1.0 / 3, resumo.adesao!!, 0.0001)
    }

    @Test
    fun incluiInicioDoPrimeiroDiaSegundoOPeriodo() {
        val inicioDaSemana = 94 * dia
        val tomas = listOf(
            Toma("1", "m", inicioDaSemana, null, "pendente"),
            Toma("2", "m", inicioDaSemana - 1, null, "pendente")
        )

        assertEquals(1, resumirAdesao(tomas, PeriodoAdesao.SEMANA, agora, utc).total)
        assertEquals(2, resumirAdesao(tomas, PeriodoAdesao.MES, agora, utc).total)
        assertEquals(2, resumirAdesao(tomas, PeriodoAdesao.TRIMESTRE, agora, utc).total)
    }

    @Test
    fun periodoSemTomasPrevistasNaoTemPercentagem() {
        assertNull(resumirAdesao(emptyList(), PeriodoAdesao.SEMANA, agora, utc).adesao)
    }
}
