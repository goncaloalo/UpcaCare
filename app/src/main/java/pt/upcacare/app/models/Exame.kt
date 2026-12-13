package pt.upcacare.app.models

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class Exame(
    @DocumentId var id: String? = null,
    var nome: String? = null,
    var dataHora: Timestamp? = null,
    var local: String? = null,
    var preparacao: String? = null,
    var estado: String? = "agendado",
    var lembrete: Boolean = false
)