package pt.upcacare.app.models

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

data class User(
    @DocumentId var id: String? = null,
    var nome: String? = null,
    var email: String? = null,
    var telefone: String? = null,
    var dataNascimento: Timestamp? = null,
    var numeroUtente: String? = null,
    var estado: String? = null,
    var doencasCronicas: List<String> = emptyList(),
    @ServerTimestamp var criadoEm: Timestamp? = null
)
