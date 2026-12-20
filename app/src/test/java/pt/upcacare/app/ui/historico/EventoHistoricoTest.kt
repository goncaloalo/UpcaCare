package pt.upcacare.app.ui.historico

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.RegistoMedicamentos
import pt.upcacare.app.repositories.Toma
import java.util.Date

class EventoHistoricoTest {
    @Test
    fun juntaMedicamentosTomasEExamesPorOrdemDecrescente() {
        val registo = RegistoMedicamentos(
            medicamentos = listOf(Medicamento("m", "Medicamento A", "1 mg", true, dataInicio = 100L)),
            tomas = listOf(
                Toma("t", "m", 200L, 400L, "realizada"),
                Toma("futura", "m", 600L, null, "pendente")
            )
        )
        val exame = Exame(id = "e", nome = "Exame B", dataHora = Timestamp(Date(300L)), estado = "agendado")

        val historico = construirHistorico(registo, listOf(exame), agora = 500L)

        assertEquals(listOf("toma-t", "exame-e", "inicio-m"), historico.map { it.id })
        assertEquals(listOf(400L, 300L, 100L), historico.map { it.dataHora })
        assertEquals(listOf("Tomada", "Sem confirmação", "Início do tratamento"), historico.map { it.detalhe })
    }

    @Test
    fun omiteDatasEmFaltaEEventosFuturos() {
        val registo = RegistoMedicamentos(
            medicamentos = listOf(Medicamento("m", "Medicamento A", "1 mg", true, dataInicio = 600L)),
            tomas = listOf(Toma("t", "m", null, null, "pendente"))
        )

        assertTrue(construirHistorico(registo, listOf(Exame()), agora = 500L).isEmpty())
    }

    @Test
    fun conservaTomasDeMedicamentosAusentesEDistingueEstados() {
        val registo = RegistoMedicamentos(
            tomas = listOf(
                Toma("pendente", "m", 300L, null, "pendente"),
                Toma("falhada", "m", 200L, null, "nao_realizada"),
                Toma("cancelada", "m", 100L, null, "cancelada", medicamentoNome = "Medicamento removido")
            )
        )

        val historico = construirHistorico(registo, emptyList(), agora = 500L)

        assertEquals(listOf("Sem registo", "Não tomada", "Cancelada"), historico.map { it.detalhe })
        assertEquals(listOf("Medicamento", "Medicamento", "Medicamento removido"), historico.map { it.titulo })
    }
}
