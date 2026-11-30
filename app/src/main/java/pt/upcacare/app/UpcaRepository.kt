package pt.upcacare.app

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import java.util.Date

class UpcaRepository {
    private val auth = Firebase.auth
    private val db = Firebase.firestore

    private fun user() = db.collection("users").document(auth.currentUser!!.uid)

    // UC01 – Registar conta
    fun registar(
        nome: String, email: String, password: String, telefone: String,
        dataNascimento: Date, numeroUtente: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener {
                val uid = auth.currentUser!!.uid
                val perfil = mapOf(
                    "nome" to nome, "email" to email, "telefone" to telefone,
                    "dataNascimento" to Timestamp(dataNascimento),
                    "numeroUtente" to numeroUtente, "estado" to "ativo",
                    "criadoEm" to FieldValue.serverTimestamp()
                )
                user().set(perfil)
                    .addOnSuccessListener {
                        user().collection("preferenciasNotificacao").document("config")
                            .set(mapOf("notificacoesAtivas" to true,
                                "alertasPendentes" to true, "canal" to "push"))
                        registarAuditoria("criar conta", "users", uid)
                        onResult(true, null)
                    }
                    .addOnFailureListener { onResult(false, it.message) }
            }
            .addOnFailureListener { onResult(false, it.message) }
    }

    // UC02 – Iniciar sessão
    fun login(email: String, password: String, onResult: (Boolean, String?) -> Unit) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { onResult(true, null) }
            .addOnFailureListener { onResult(false, it.message) }
    }

    // UC03 – Terminar sessão
    fun logout() = auth.signOut()

    fun sessaoAtiva() = auth.currentUser != null

    // UC12 – Registar medicamento e gerar as tomas
    fun criarMedicamento(
        nome: String, principioAtivo: String, dosagem: String, frequencia: String,
        horarios: List<String>, inicio: Date, fim: Date,
        datasDasTomas: List<Date>, onResult: (Boolean) -> Unit
    ) {
        val medRef = user().collection("medicamentos").document()
        val batch = db.batch()
        batch.set(medRef, mapOf(
            "nome" to nome, "principioAtivo" to principioAtivo, "dosagem" to dosagem,
            "frequencia" to frequencia, "horarios" to horarios,
            "dataInicio" to Timestamp(inicio), "dataFim" to Timestamp(fim),
            "estado" to "ativo"))
        for (data in datasDasTomas) {
            batch.set(user().collection("tomas").document(), mapOf(
                "medicamentoId" to medRef.id, "medicamentoNome" to nome,
                "dataHoraPrevista" to Timestamp(data), "dataHoraRealizada" to null,
                "estado" to "pendente"))
        }
        batch.commit()
            .addOnSuccessListener {
                registarAuditoria("criar medicamento", "medicamentos", medRef.id)
                onResult(true)
            }
            .addOnFailureListener { onResult(false) }
    }

    // UC17 / UC26 – Tomas pendentes
    fun tomasPendentes(
        onResult: (List<Map<String, Any?>>) -> Unit,
        onError: ((String) -> Unit)? = null
    ) {
        user().collection("tomas")
            .whereEqualTo("estado", "pendente")
            .orderBy("dataHoraPrevista")
            .get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.map { (it.data ?: emptyMap()) + ("id" to it.id) })
            }
            .addOnFailureListener {
                Log.e("Upca", "Erro ao ler tomas", it)
                onError?.invoke(it.message ?: "Erro ao ler tomas")
            }
    }

    // UC16 – Registar toma
    fun assinalarToma(tomaId: String, tomou: Boolean, onComplete: (() -> Unit)? = null) {
        val estado = if (tomou) "realizada" else "nao_realizada"
        val dados = mutableMapOf<String, Any>("estado" to estado)
        if (tomou) dados["dataHoraRealizada"] = FieldValue.serverTimestamp()
        user().collection("tomas").document(tomaId).update(dados)
            .addOnCompleteListener { onComplete?.invoke() }
        registarAuditoria("toma $estado", "tomas", tomaId)
    }

    private fun registarAuditoria(acao: String, entidade: String, idEntidade: String) {
        user().collection("auditoria").add(mapOf(
            "dataHora" to FieldValue.serverTimestamp(),
            "acao" to acao, "entidade" to entidade, "idEntidade" to idEntidade))
    }
}