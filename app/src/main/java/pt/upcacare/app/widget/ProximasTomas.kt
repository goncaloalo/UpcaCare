package pt.upcacare.app.widget

internal const val LIMITE_TOMAS_WIDGET = 3

internal data class TomaWidget(
    val prevista: Long?,
    val adiadaAte: Long?,
    val estado: String
)

internal fun proximasTomas(tomas: List<TomaWidget>, agora: Long): List<Long> =
    tomas.asSequence()
        .filter { it.estado == "pendente" }
        .mapNotNull { it.adiadaAte ?: it.prevista }
        .filter { it > agora }
        .sorted()
        .take(LIMITE_TOMAS_WIDGET)
        .toList()
