package pt.upcacare.app.models

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

const val ORIGEM_PREPARACAO_DOCUMENTO = "documento"
const val ORIGEM_PREPARACAO_CATALOGO = "catalogo"
const val ORIGEM_PREPARACAO_IA = "ia"
const val ORIGEM_PREPARACAO_MANUAL = "manual"

data class Exame(
    @DocumentId var id: String? = null,
    var nome: String? = null,
    var dataHora: Timestamp? = null,
    var local: String? = null,
    var preparacao: String? = null,
    var preparacaoSimplificada: String? = null,
    var origemPreparacao: String? = null,
    var passosPreparacaoConcluidos: List<Int> = emptyList(),
    var estado: String? = "agendado",
    // Indica se o exame tem pelo menos um aviso (mantido por compatibilidade com versões anteriores)
    var lembrete: Boolean = false,
    // Antecedência de cada aviso, em minutos (ex.: 30 = 30 minutos antes; 1440 = 1 dia antes)
    var lembretesMinutos: List<Long> = emptyList(),
    // Avisos já enviados (para não repetir a notificação)
    var lembretesEnviados: List<Long> = emptyList()
)

// Antecedências que o utilizador pode escolher para os avisos de um exame (em minutos).
val OPCOES_LEMBRETE_EXAME: List<Long> =
    listOf(5L, 10L, 15L, 30L, 60L, 120L, 180L, 480L, 720L, 1440L, 2880L, 10080L)

// Avisos efetivos de um exame; os exames antigos com lembrete ativo avisavam 1 dia antes.
fun minutosDosAvisos(exame: Exame): List<Long> =
    exame.lembretesMinutos.ifEmpty { if (exame.lembrete) listOf(1440L) else emptyList() }

fun rotuloAntecedencia(minutos: Long): String {
    fun plural(n: Long, singular: String, plural: String) = if (n == 1L) "1 $singular" else "$n $plural"
    return when {
        minutos >= 10080L && minutos % 10080L == 0L -> plural(minutos / 10080L, "semana", "semanas")
        minutos >= 1440L && minutos % 1440L == 0L -> plural(minutos / 1440L, "dia", "dias")
        minutos >= 60L && minutos % 60L == 0L -> plural(minutos / 60L, "hora", "horas")
        else -> plural(minutos, "minuto", "minutos")
    }
}
