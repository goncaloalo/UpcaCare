package pt.upcacare.app.ui.relatorio

import pt.upcacare.app.ui.sinais.TipoSinalVital
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val localeRelatorio = Locale.forLanguageTag("pt-PT")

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

internal fun formatarData(instante: Long, formato: String = "dd/MM/yyyy"): String =
    SimpleDateFormat(formato, localeRelatorio).format(Date(instante))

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
        override val data: Long
    ) : LinhaRelatorio
}
