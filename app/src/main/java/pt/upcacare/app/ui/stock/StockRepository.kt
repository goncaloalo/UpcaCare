package pt.upcacare.app.ui.stock

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QueryDocumentSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class StockMedicamento(
    val id: String,
    val nome: String,
    val dosagem: String,
    val disponivel: Long?,
    val limite: Long
) {
    val repor: Boolean get() = disponivel != null && disponivel <= limite
}

internal fun calcularStock(quantidade: Long, desde: Timestamp, tomas: List<Timestamp>): Long =
    (quantidade - tomas.count { it > desde }).coerceAtLeast(0)

class StockRepository @Inject constructor(private val db: FirebaseFirestore) {
    fun observar(uid: String) = combine(
        observarColecao(db.collection("users").document(uid).collection("medicamentos")),
        observarColecao(
            db.collection("users").document(uid).collection("tomas")
                .whereEqualTo("estado", "realizada")
        )
    ) { medicamentos, tomas ->
        val tomasPorMedicamento = tomas.mapNotNull { toma ->
            val id = toma.data["medicamentoId"] as? String ?: return@mapNotNull null
            val data = toma.data["dataHoraRealizada"] as? Timestamp ?: return@mapNotNull null
            id to data
        }.groupBy({ it.first }, { it.second })

        medicamentos.mapNotNull { medicamento ->
            val dados = medicamento.data
            if (dados["estado"] in listOf("removido", "inativo", "concluido")) return@mapNotNull null
            val nome = dados["nome"] as? String ?: return@mapNotNull null
            val quantidade = (dados["stockQuantidade"] as? Long)?.takeIf { it >= 0 }
            val desde = dados["stockDataInventario"] as? Timestamp
            StockMedicamento(
                id = medicamento.id,
                nome = nome,
                dosagem = dados["dosagem"] as? String ?: "",
                disponivel = if (quantidade != null && desde != null) {
                    calcularStock(quantidade, desde, tomasPorMedicamento[medicamento.id].orEmpty())
                } else null,
                limite = (dados["stockLimite"] as? Long)?.takeIf { it >= 0 } ?: 3L
            )
        }.sortedBy { it.nome.lowercase() }
    }

    suspend fun guardar(uid: String, medicamentoId: String, quantidade: Long, limite: Long) {
        require(quantidade >= 0 && limite >= 0)
        val medicamento = db.collection("users").document(uid)
            .collection("medicamentos").document(medicamentoId)
        val inventario = Timestamp.now()
        db.runTransaction { transacao ->
            val atual = transacao.get(medicamento)
            check(atual.exists() && atual.getString("estado") !in listOf("removido", "inativo", "concluido"))
            transacao.update(
                medicamento,
                mapOf(
                    "stockQuantidade" to quantidade,
                    "stockLimite" to limite,
                    "stockDataInventario" to inventario
                )
            )
            Unit
        }.await()
    }

}

internal fun observarColecao(query: Query) = callbackFlow<List<QueryDocumentSnapshot>> {
    val registo = query.addSnapshotListener { snapshot, erro ->
        if (erro != null) {
            close(erro)
        } else if (snapshot != null) {
            trySend(snapshot.toList())
        }
    }
    awaitClose { registo.remove() }
}
