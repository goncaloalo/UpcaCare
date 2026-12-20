package pt.upcacare.app.ui.emergencia

import pt.upcacare.app.repositories.Medicamento

internal data class CartaoEmergencia(
    val alergias: String = "",
    val condicoes: String = "",
    val contacto: String = "",
    val incluirMedicacao: Boolean = false
) {
    fun normalizado() = copy(
        alergias = alergias.trim(),
        condicoes = condicoes.trim(),
        contacto = contacto.trim()
    )

    fun medicacaoVisivel(medicamentos: List<Medicamento>): List<String> =
        if (incluirMedicacao) {
            medicamentos.filter { it.ativo }.map {
                listOf(it.nome, it.dosagem).filter(String::isNotBlank).joinToString(" · ")
            }
        } else {
            emptyList()
        }
}
