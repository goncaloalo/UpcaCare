package pt.upcacare.app.ui.calendario

import org.junit.Assert.assertEquals
import org.junit.Test
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.RegistoMedicamentos
import pt.upcacare.app.repositories.Toma
import java.util.Calendar

class EventosCalendarioTest {
    private fun instante(dia: Int, hora: Int) =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, dia, hora, 0) }.timeInMillis

    private val registo = RegistoMedicamentos(
        medicamentos = listOf(Medicamento(id = "m1", nome = "Brufen", dosagem = "400 mg", ativo = true)),
        tomas = listOf(
            Toma("t1", "m1", instante(20, 20), null, "pendente"),
            Toma("t2", "m1", instante(20, 8), instante(20, 8), "realizada"),
            Toma("t3", "removido", instante(20, 12), null, "pendente")
        )
    )

    @Test
    fun ordenaPorHoraEIgnoraTomasDeMedicamentosRemovidos() {
        val eventos = construirEventos(registo, emptyList())
        assertEquals(listOf("toma-t2", "toma-t1"), eventos.map { it.id })
        assertEquals("Toma · 400 mg · tomada", eventos.first().detalhe)
    }

    @Test
    fun naoApresentaCancelamentosComoPendentes() {
        val cancelada = Toma("t4", "m1", instante(20, 10), null, "cancelada")
        val agenda = registo.copy(tomas = registo.tomas + cancelada)
        assertEquals(construirEventos(registo, emptyList()), construirEventos(agenda, emptyList()))
    }

    @Test
    fun filtraPorTipo() {
        val eventos = construirEventos(registo, emptyList())
        assertEquals(2, filtrarEventos(eventos, FiltroCalendario.MEDICAMENTOS).size)
        assertEquals(0, filtrarEventos(eventos, FiltroCalendario.EXAMES).size)
        assertEquals(2, filtrarEventos(eventos, FiltroCalendario.TODOS).size)
    }

    @Test
    fun chaveDoDiaUsaAnoMesEDia() {
        assertEquals(20261220, chaveDoDia(instante(20, 23)))
    }
}
