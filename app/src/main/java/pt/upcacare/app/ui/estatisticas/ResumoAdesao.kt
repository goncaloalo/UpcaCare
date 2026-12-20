package pt.upcacare.app.ui.estatisticas

import pt.upcacare.app.repositories.Toma
import java.util.Calendar
import java.util.TimeZone

internal enum class PeriodoAdesao(val dias: Int) {
    SEMANA(7),
    MES(30),
    TRIMESTRE(90)
}

internal data class ResumoAdesao(
    val tomadas: Int,
    val naoTomadas: Int,
    val semRegisto: Int
) {
    val total: Int get() = tomadas + naoTomadas + semRegisto

    val adesao: Double?
        get() {
            val previstas = total
            return if (previstas == 0) null else tomadas.toDouble() / previstas
        }
}

internal fun resumirAdesao(
    tomas: List<Toma>,
    periodo: PeriodoAdesao,
    agora: Long,
    fusoHorario: TimeZone = TimeZone.getDefault()
): ResumoAdesao {
    val inicio = Calendar.getInstance(fusoHorario).apply {
        timeInMillis = agora
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_MONTH, 1 - periodo.dias)
    }.timeInMillis

    var tomadas = 0
    var naoTomadas = 0
    var semRegisto = 0
    for (toma in tomas) {
        val prevista = toma.prevista ?: continue
        if (prevista !in inicio..agora) continue
        when (toma.estado) {
            "realizada" -> tomadas++
            "nao_realizada" -> naoTomadas++
            "pendente" -> semRegisto++
        }
    }
    return ResumoAdesao(tomadas, naoTomadas, semRegisto)
}
