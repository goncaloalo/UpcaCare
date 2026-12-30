package pt.upcacare.app.ui.relatorio

import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.sinais.classificarSinal
import pt.upcacare.app.ui.sinais.formatarValorSinal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private val localeRelatorio = Locale.forLanguageTag("pt-PT")

private val NOMES_DIAS_RELATORIO = listOf(
    1 to "Seg",
    2 to "Ter",
    3 to "Qua",
    4 to "Qui",
    5 to "Sex",
    6 to "Sáb",
    7 to "Dom"
)

internal data class PeriodoRelatorio(val inicio: Long, val fimExclusivo: Long) {
    init {
        require(inicio < fimExclusivo)
    }

    operator fun contains(instante: Long): Boolean = instante >= inicio && instante < fimExclusivo
}

internal fun criarPeriodo(
    inicio: Long,
    fim: Long,
    fuso: TimeZone = TimeZone.getDefault()
): PeriodoRelatorio {
    val primeiroDia = Calendar.getInstance(fuso).apply {
        timeInMillis = inicio
        inicioDoDia()
    }
    val ultimoDia = Calendar.getInstance(fuso).apply {
        timeInMillis = fim
        inicioDoDia()
        add(Calendar.DAY_OF_MONTH, 1)
    }
    return PeriodoRelatorio(primeiroDia.timeInMillis, ultimoDia.timeInMillis)
}

private fun Calendar.inicioDoDia() {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}

internal fun formatarData(
    instante: Long,
    formato: String = "dd/MM/yyyy",
    fuso: TimeZone = TimeZone.getDefault()
): String = SimpleDateFormat(formato, localeRelatorio).apply {
    timeZone = fuso
}.format(Date(instante))

internal fun instanteDaToma(prevista: Long?, realizada: Long?): Long? = realizada ?: prevista

internal sealed interface LinhaRelatorio {
    val data: Long

    data class Toma(
        val nome: String,
        val prevista: Long?,
        val realizada: Long?,
        val estado: String?,
        override val data: Long
    ) : LinhaRelatorio

    data class Exame(
        val nome: String,
        val local: String?,
        val estado: String?,
        override val data: Long
    ) : LinhaRelatorio

    data class SinalVital(
        val tipo: TipoSinalVital,
        val valorPrincipal: Double,
        val valorSecundario: Double?,
        val pulso: Int?,
        val nota: String,
        override val data: Long,
        val momento: String? = null
    ) : LinhaRelatorio
}

internal data class DadosCabecalhoRelatorio(
    val nomeUtente: String? = null,
    val numeroUtente: String? = null,
    val doencasCronicas: List<String> = emptyList(),
    val medicamentosAtivos: List<Medicamento> = emptyList()
)

internal data class ResumoAdesaoRelatorio(
    val tomadas: Int,
    val naoTomadas: Int,
    val semRegisto: Int
) {
    val total: Int get() = tomadas + naoTomadas + semRegisto

    val percentagem: Int?
        get() = if (total == 0) null else ((tomadas * 100.0) / total).roundToInt()
}

internal fun calcularResumoAdesaoRelatorio(tomas: List<LinhaRelatorio.Toma>, agora: Long = System.currentTimeMillis()): ResumoAdesaoRelatorio {
    var tomadas = 0
    var naoTomadas = 0
    var semRegisto = 0
    for (toma in tomas) {
        if (toma.prevista == null || toma.prevista > agora) continue
        when (toma.estado) {
            "cancelada" -> Unit
            "realizada" -> tomadas++
            "nao_realizada" -> naoTomadas++
            else -> semRegisto++
        }
    }
    return ResumoAdesaoRelatorio(
        tomadas = tomadas,
        naoTomadas = naoTomadas,
        semRegisto = semRegisto
    )
}

internal fun formatarRegraDiasRelatorio(diasSemana: List<Int>, intervaloDias: Int): String? {
    val partes = mutableListOf<String>()
    if (diasSemana.isNotEmpty()) {
        val nomes = NOMES_DIAS_RELATORIO.filter { it.first in diasSemana }.joinToString(", ") { it.second }
        if (nomes.isNotEmpty()) partes.add(nomes)
    }
    if (intervaloDias > 1) {
        partes.add("A cada $intervaloDias dias")
    }
    return partes.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

internal data class ResumoCuidadorDados(
    val nomeUtente: String? = null,
    val doencasCronicas: List<String> = emptyList(),
    val medicamentosAtivos: List<Medicamento> = emptyList(),
    val tomasHoje: List<Toma> = emptyList(),
    val proximaToma: Toma? = null,
    val alertasStock: List<String> = emptyList(),
    val alertasReceitas: List<String> = emptyList(),
    val ultimoSinalVital: RegistoSinalVital? = null,
    val agoraMillis: Long = System.currentTimeMillis(),
    val fuso: TimeZone = TimeZone.getDefault()
)

internal fun gerarResumoCuidador(dados: ResumoCuidadorDados): String {
    val linhas = mutableListOf<String>()
    val dataHoje = formatarData(dados.agoraMillis, "dd/MM/yyyy", dados.fuso)
    linhas += "UpcaCare · Resumo de hoje ($dataHoje)"
    dados.nomeUtente?.trim()?.takeIf { it.isNotEmpty() }?.let {
        linhas += "Utente: $it"
    }
    dados.doencasCronicas.map(String::trim).filter(String::isNotEmpty).takeIf { it.isNotEmpty() }?.let {
        linhas += "Doenças crónicas: ${it.joinToString(", ")}"
    }

    val nomesPorId = dados.medicamentosAtivos.associate { it.id to it.nome }
    val medAtivos = dados.medicamentosAtivos.filter { it.ativo }
    linhas += ""
    linhas += if (medAtivos.isEmpty()) {
        "Medicação ativa: sem medicação ativa."
    } else {
        "Medicação ativa: ${medAtivos.size} ${if (medAtivos.size == 1) "medicamento" else "medicamentos"}"
    }

    val tomasValidas = dados.tomasHoje
        .filter { it.estado != "cancelada" }
        .sortedBy { it.prevista ?: it.realizada ?: Long.MAX_VALUE }
    if (tomasValidas.isEmpty()) {
        linhas += "Tomas de hoje: nenhuma toma registada para hoje."
    } else {
        val feitas = tomasValidas.count { it.estado == "realizada" }
        linhas += "Tomas de hoje ($feitas/${tomasValidas.size} tomadas):"
        for (toma in tomasValidas.take(12)) {
            val hora = (toma.prevista ?: toma.realizada)?.let { formatarData(it, "HH:mm", dados.fuso) } ?: "--:--"
            val nome = toma.medicamentoNome?.takeIf { it.isNotBlank() }
                ?: nomesPorId[toma.medicamentoId]
                ?: "Medicamento"
            val estado = when {
                toma.estado == "realizada" -> "tomada"
                toma.estado == "nao_realizada" -> "não tomada"
                toma.estado == "pendente" && toma.prevista != null && toma.prevista < dados.agoraMillis -> "atrasada"
                toma.estado == "pendente" && toma.adiada -> "adiada"
                else -> "pendente"
            }
            linhas += "• $hora — $nome ($estado)"
        }
        if (tomasValidas.size > 12) {
            linhas += "• … e mais ${tomasValidas.size - 12}"
        }
    }

    val proxima = dados.proximaToma?.takeIf { it.prevista != null }
    if (proxima != null) {
        val nomeProxima = proxima.medicamentoNome?.takeIf { it.isNotBlank() }
            ?: nomesPorId[proxima.medicamentoId]
            ?: "Medicamento"
        val quando = formatarDiaRelativo(proxima.prevista!!, dados.agoraMillis, dados.fuso)
        linhas += "Próxima toma: $nomeProxima ($quando)"
    } else {
        linhas += "Próxima toma: sem tomas pendentes agendadas."
    }

    val alertas = buildList {
        dados.alertasStock.filter { it.isNotBlank() }.forEach { add("Stock baixo: ${it.trim()}") }
        dados.alertasReceitas.filter { it.isNotBlank() }.forEach { add("Receita: ${it.trim()}") }
    }
    if (alertas.isEmpty()) {
        linhas += "Alertas: sem alertas de stock ou receitas."
    } else {
        linhas += "Alertas (${alertas.size}):"
        alertas.forEach { linhas += "• $it" }
    }

    val sinal = dados.ultimoSinalVital
    if (sinal != null) {
        val nivel = classificarSinal(sinal)?.rotulo?.let { " ($it)" }.orEmpty()
        val dataSinal = formatarData(sinal.dataHora, "dd/MM HH:mm", dados.fuso)
        linhas += "Último sinal vital: ${sinal.tipo.rotulo} — ${formatarValorSinal(sinal)}$nivel em $dataSinal"
    } else {
        linhas += "Último sinal vital: sem registos."
    }

    return linhas.joinToString("\n")
}

private fun formatarDiaRelativo(instanteMillis: Long, agoraMillis: Long, fuso: TimeZone): String {
    val diaInstante = diaCalendario(instanteMillis, fuso)
    val diaAgora = diaCalendario(agoraMillis, fuso)
    val calAmanha = Calendar.getInstance(fuso).apply {
        timeInMillis = agoraMillis
        add(Calendar.DAY_OF_MONTH, 1)
    }
    val diaAmanha = diaCalendario(calAmanha.timeInMillis, fuso)
    return when (diaInstante) {
        diaAgora -> "hoje às ${formatarData(instanteMillis, "HH:mm", fuso)}"
        diaAmanha -> "amanhã às ${formatarData(instanteMillis, "HH:mm", fuso)}"
        else -> formatarData(instanteMillis, "dd/MM 'às' HH:mm", fuso)
    }
}

private fun diaCalendario(instanteMillis: Long, fuso: TimeZone): Long {
    val local = Calendar.getInstance(fuso).apply { timeInMillis = instanteMillis }
    val utcMillis = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
    return utcMillis / 86_400_000L
}
