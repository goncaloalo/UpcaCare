package pt.upcacare.app.ui.historico

import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.RegistoMedicamentos

internal data class EventoHistorico(
    val id: String,
    val dataHora: Long,
    val tipo: String,
    val titulo: String,
    val detalhe: String
)

internal fun construirHistorico(
    registo: RegistoMedicamentos,
    exames: List<Exame>,
    agora: Long
): List<EventoHistorico> {
    val medicamentosPorId = registo.medicamentos.associateBy { it.id }

    val medicamentos = registo.medicamentos.flatMap { medicamento ->
        listOfNotNull(
            medicamento.dataInicio?.let {
                EventoHistorico("inicio-${medicamento.id}", it, "Medicamento", medicamento.nome, "Início do tratamento")
            },
            medicamento.dataFim?.takeUnless { medicamento.ativo }?.let {
                EventoHistorico("fim-${medicamento.id}", it, "Medicamento", medicamento.nome, "Fim do tratamento")
            }
        )
    }

    val tomas = registo.tomas.mapNotNull { toma ->
        val dataHora = toma.realizada ?: toma.prevista ?: return@mapNotNull null
        val titulo = toma.medicamentoNome?.takeIf { it.isNotBlank() } ?: medicamentosPorId[toma.medicamentoId]?.nome ?: "Medicamento"
        val estado = when (toma.estado) {
            "realizada" -> "Tomada"
            "nao_realizada" -> "Não tomada"
            "cancelada" -> "Cancelada"
            else -> "Sem registo"
        }
        EventoHistorico("toma-${toma.id}", dataHora, "Toma", titulo, estado)
    }

    val eventosExames = exames.mapIndexedNotNull { indice, exame ->
        val dataHora = exame.dataHora?.toDate()?.time ?: return@mapIndexedNotNull null
        val estado = when (exame.estado) {
            "realizado" -> "Realizado"
            "cancelado" -> "Cancelado"
            else -> "Sem confirmação"
        }
        val detalhe = listOfNotNull(estado, exame.local?.takeIf { it.isNotBlank() }).joinToString(" · ")
        EventoHistorico("exame-${exame.id ?: "sem-id-$indice"}", dataHora, "Exame", exame.nome ?: "Exame", detalhe)
    }

    return (medicamentos + tomas + eventosExames)
        .filter { it.dataHora <= agora }
        .sortedWith(compareByDescending<EventoHistorico> { it.dataHora }.thenBy { it.id })
}
