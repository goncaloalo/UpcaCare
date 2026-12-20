package pt.upcacare.app.ui.calendario

import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.RegistoMedicamentos
import java.util.Calendar

enum class TipoEvento { MEDICAMENTO, EXAME }

enum class FiltroCalendario(val rotulo: String) {
    TODOS("Todos"),
    MEDICAMENTOS("Medicamentos"),
    EXAMES("Exames")
}

data class EventoCalendario(
    val id: String,
    val tipo: TipoEvento,
    val titulo: String,
    val detalhe: String,
    val quando: Long
)

// Identifica um dia como aaaaMMdd (ex.: 20261220), no fuso horário do telemóvel.
fun chaveDoDia(millis: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
}

fun construirEventos(registo: RegistoMedicamentos, exames: List<Exame>): List<EventoCalendario> {
    val medicamentos = registo.medicamentos.associateBy { it.id }
    val tomas = registo.tomas.mapNotNull { toma ->
        if (toma.estado == "cancelada") return@mapNotNull null
        val medicamento = medicamentos[toma.medicamentoId] ?: return@mapNotNull null
        val prevista = toma.prevista ?: return@mapNotNull null
        val estado = when (toma.estado) {
            "realizada" -> "tomada"
            "nao_realizada" -> "não tomada"
            else -> "por confirmar"
        }
        EventoCalendario(
            id = "toma-${toma.id}",
            tipo = TipoEvento.MEDICAMENTO,
            titulo = medicamento.nome,
            detalhe = listOf("Toma", medicamento.dosagem.takeIf { it.isNotBlank() }, estado)
                .filterNotNull().joinToString(" · "),
            quando = prevista
        )
    }
    val eventosExames = exames.mapNotNull { exame ->
        val quando = exame.dataHora?.toDate()?.time ?: return@mapNotNull null
        EventoCalendario(
            id = "exame-${exame.id}",
            tipo = TipoEvento.EXAME,
            titulo = exame.nome ?: "Exame",
            detalhe = listOf("Exame", exame.local?.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" · "),
            quando = quando
        )
    }
    return (tomas + eventosExames).sortedBy { it.quando }
}

fun filtrarEventos(eventos: List<EventoCalendario>, filtro: FiltroCalendario): List<EventoCalendario> =
    when (filtro) {
        FiltroCalendario.TODOS -> eventos
        FiltroCalendario.MEDICAMENTOS -> eventos.filter { it.tipo == TipoEvento.MEDICAMENTO }
        FiltroCalendario.EXAMES -> eventos.filter { it.tipo == TipoEvento.EXAME }
    }
