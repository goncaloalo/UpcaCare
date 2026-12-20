package pt.upcacare.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class ProximasTomasTest {
    @Test
    fun ordenaTomasFuturasELimitaALista() {
        val tomas = listOf(400L, 300L, 500L, 200L, 100L).map { TomaWidget(it, null, "pendente") }
        assertEquals(listOf(200L, 300L, 400L), proximasTomas(tomas, 100L))
    }

    @Test
    fun usaHoraDoAdiamentoEPermiteTomasSimultaneas() {
        val tomas = listOf(
            TomaWidget(90L, 120L, "pendente"),
            TomaWidget(120L, null, "pendente"),
            TomaWidget(130L, 95L, "pendente")
        )
        assertEquals(listOf(120L, 120L), proximasTomas(tomas, 100L))
    }

    @Test
    fun excluiTomasSemHoraOuQueDeixaramDeEstarPendentes() {
        val tomas = listOf(
            TomaWidget(null, null, "pendente"),
            TomaWidget(200L, null, "realizada"),
            TomaWidget(210L, null, "cancelada"),
            TomaWidget(90L, null, "pendente")
        )
        assertEquals(emptyList<Long>(), proximasTomas(tomas, 100L))
    }
}
