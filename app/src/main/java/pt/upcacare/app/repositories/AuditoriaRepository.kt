package pt.upcacare.app.repositories

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

// Regista ações do utilizador em users/{uid}/auditoria (RegistoAuditoria do diagrama de classes).
class AuditoriaRepository @Inject constructor(private val db: FirebaseFirestore) {

    // A auditoria nunca deve impedir a ação principal (login/logout): falhas são ignoradas.
    suspend fun registar(uid: String, acao: String, entidade: String, idEntidade: String) {
        try {
            db.collection("users").document(uid).collection("auditoria").add(
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to acao,
                    "entidade" to entidade,
                    "idEntidade" to idEntidade
                )
            ).await()
        } catch (_: Exception) {
        }
    }
}
