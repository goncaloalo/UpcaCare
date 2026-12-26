package pt.upcacare.app.ui.saude

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

const val OBJETIVO_PASSOS_PADRAO = 8_000
const val OBJETIVO_PASSOS_MIN = 100
const val OBJETIVO_PASSOS_MAX = 100_000

data class ObjetivoSugerido(
    val passos: Int,
    val rotulo: String
)

val OBJETIVOS_PASSOS_SUGERIDOS = listOf(
    ObjetivoSugerido(3_000, "Leve"),
    ObjetivoSugerido(5_000, "Moderado"),
    ObjetivoSugerido(8_000, "Recomendado"),
    ObjetivoSugerido(10_000, "Ativo")
)

data class DiaPassos(
    val dataIso: String,
    val rotuloCurto: String,
    val rotuloData: String,
    val passos: Long?
)

data class PeriodoDiaPassos(
    val rotulo: String,
    val faixaHoraria: String,
    val passos: Long
)

data class ResumoPeriodoPassos(
    val totalPassos: Long,
    val mediaDiaria: Long,
    val melhorDia: DiaPassos?,
    val diasObjetivoCumprido: Int,
    val diasComRegisto: Int,
    val sequenciaAtual: Int
)

fun progressoObjetivo(passos: Long, objetivo: Int): Float {
    if (objetivo <= 0) return 0f
    return (passos.coerceAtLeast(0L).toFloat() / objetivo.toFloat()).coerceIn(0f, 1f)
}

fun calcularPercentagemObjetivo(passos: Long, objetivo: Int): Int {
    if (objetivo <= 0) return 0
    return ((passos.coerceAtLeast(0L) * 100.0) / objetivo.toDouble()).roundToInt()
}

// Estimativa média de ~0,04 kcal por passo em caminhada regular
fun estimarCalorias(passos: Long): Int = (passos.coerceAtLeast(0L) * 0.04).toInt()

// Estimativa média de passada (0,74 m) usada apenas quando a permissão de distância não está ativa
fun estimarDistanciaMetros(passos: Long): Double = passos.coerceAtLeast(0L) * 0.74

// Ritmo médio de caminhada (~100 passos por minuto)
fun estimarMinutosAtivos(passos: Long): Int = (passos.coerceAtLeast(0L) / 100.0).roundToInt()

fun formatarPassosCompacto(passos: Long): String = passos.coerceAtLeast(0L).toString()

fun formatarNumeroPassos(valor: Long, locale: Locale = Locale.forLanguageTag("pt-PT")): String =
    NumberFormat.getIntegerInstance(locale).format(valor.coerceAtLeast(0L))

fun formatarDistanciaKm(
    metros: Double,
    estimada: Boolean = false,
    locale: Locale = Locale.forLanguageTag("pt-PT")
): String {
    val km = String.format(locale, "%.2f km", metros.coerceAtLeast(0.0) / 1000.0)
    return if (estimada) "≈ $km" else km
}

fun formatarTempoAtivo(minutos: Int): String {
    val m = minutos.coerceAtLeast(0)
    if (m < 60) return "$m min"
    val horas = m / 60
    val resto = m % 60
    return if (resto == 0) "${horas}h" else "${horas}h ${resto}m"
}

fun calcularResumoPeriodo(dias: List<DiaPassos>, objetivo: Int): ResumoPeriodoPassos {
    if (dias.isEmpty()) {
        return ResumoPeriodoPassos(
            totalPassos = 0L,
            mediaDiaria = 0L,
            melhorDia = null,
            diasObjetivoCumprido = 0,
            diasComRegisto = 0,
            sequenciaAtual = 0
        )
    }

    val total = dias.sumOf { (it.passos ?: 0L).coerceAtLeast(0L) }
    val diasComRegisto = dias.count { (it.passos ?: 0L) > 0L }
    val media = if (diasComRegisto > 0) total / diasComRegisto else 0L
    val melhor = dias
        .filter { (it.passos ?: 0L) > 0L }
        .fold<DiaPassos, DiaPassos?>(null) { atual, candidato ->
            if (atual == null || (candidato.passos ?: 0L) >= (atual.passos ?: 0L)) candidato else atual
        }
    val cumpridos = if (objetivo > 0) dias.count { (it.passos ?: 0L) >= objetivo } else 0

    // Sequência consecutiva: se hoje ainda não atingiu a meta, preserva a sequência concluída até ontem
    var sequencia = 0
    if (objetivo > 0) {
        val hojeCumprido = (dias.last().passos ?: 0L) >= objetivo
        var indice = if (hojeCumprido) dias.lastIndex else dias.lastIndex - 1
        while (indice >= 0 && (dias[indice].passos ?: 0L) >= objetivo) {
            sequencia++
            indice--
        }
    }

    return ResumoPeriodoPassos(
        totalPassos = total,
        mediaDiaria = media,
        melhorDia = melhor,
        diasObjetivoCumprido = cumpridos,
        diasComRegisto = diasComRegisto,
        sequenciaAtual = sequencia
    )
}

fun mensagemMotivacionalPassos(
    passos: Long,
    objetivo: Int,
    locale: Locale = Locale.forLanguageTag("pt-PT")
): String {
    val atuais = passos.coerceAtLeast(0L)
    if (objetivo <= 0) return "Defina um objetivo diário para acompanhar o seu progresso."
    if (atuais == 0L) return "Cada passo conta — comece com uma pequena caminhada hoje."
    if (atuais >= objetivo) {
        return "Parabéns! Atingiu o objetivo diário de ${formatarNumeroPassos(objetivo.toLong(), locale)} passos."
    }
    val faltam = objetivo - atuais
    val mins = estimarMinutosAtivos(faltam).coerceAtLeast(1)
    val progresso = progressoObjetivo(atuais, objetivo)
    val faltamTexto = formatarNumeroPassos(faltam, locale)
    return when {
        progresso >= 0.75f -> "Quase lá! Faltam apenas $faltamTexto passos (~${formatarTempoAtivo(mins)})."
        progresso >= 0.50f -> "Já passou de metade! Faltam $faltamTexto passos (~${formatarTempoAtivo(mins)})."
        else -> "Bom ritmo! Faltam $faltamTexto passos (~${formatarTempoAtivo(mins)} de caminhada)."
    }
}
