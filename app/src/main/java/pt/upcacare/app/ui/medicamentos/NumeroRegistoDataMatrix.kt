package pt.upcacare.app.ui.medicamentos

private const val GS = '\u001D'

internal fun numeroRegistoDataMatrix(codigo: String): String? {
    var dados = codigo.removePrefix("]d2").removePrefix("]C1").removePrefix(GS.toString())
    if (!dados.startsWith("01")) return null

    var registo: String? = null
    while (dados.isNotEmpty()) {
        val ai = dados.take(if (dados.startsWith("71")) 3 else 2)
        dados = dados.drop(ai.length)
        dados = when (ai) {
            "01", "17" -> {
                val comprimento = if (ai == "01") 14 else 6
                val valor = dados.take(comprimento)
                if (valor.length != comprimento || valor.any { it !in '0'..'9' }) return null
                dados.drop(comprimento)
            }
            "10", "21", "712", "714" -> {
                val valor = dados.substringBefore(GS)
                if (valor.isEmpty() || valor.length > 20) return null
                if (ai == "714") {
                    if (registo != null || valor.length != 7 || valor.any { it !in '0'..'9' }) return null
                    registo = valor
                }
                dados.drop(valor.length).removePrefix(GS.toString())
            }
            // shortcut: lê os campos dos identificadores de Portugal e Espanha; alargar se houver outros mercados.
            else -> return null
        }
    }
    return registo
}
