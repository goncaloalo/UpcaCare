package pt.upcacare.app.ui.sinais

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject

class SinaisVitaisRepository @Inject constructor(
    private val db: FirebaseFirestore
) {
    private fun colecao(uid: String) =
        db.collection("users").document(uid).collection("registosSaude")

    fun observar(uid: String): Flow<List<RegistoSinalVital>> = callbackFlow {
        val registo = colecao(uid)
            .orderBy("dataHora", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, erro ->
                if (erro != null) {
                    close(erro)
                } else if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull(::paraRegisto))
                }
            }
        awaitClose { registo.remove() }
    }

    suspend fun adicionar(uid: String, registo: RegistoSinalVital): String {
        val normalizado = if (registo.tipo == TipoSinalVital.TENSAO_ARTERIAL) {
            registo
        } else {
            registo.copy(valorSecundario = null, pulso = null)
        }
        validarRegistoSinal(normalizado)?.let { throw IllegalArgumentException(it) }

        val dataHoraMillis = if (normalizado.dataHora > 0L) {
            normalizado.dataHora
        } else {
            System.currentTimeMillis()
        }
        val dados = buildMap<String, Any> {
            put("tipo", normalizado.tipo.chave)
            put("valorPrincipal", normalizado.valorPrincipal)
            normalizado.valorSecundario?.let { put("valorSecundario", it) }
            normalizado.pulso?.let { put("pulso", it) }
            put("dataHora", Timestamp(Date(dataHoraMillis)))
            put("nota", normalizado.nota.trim().take(200))
        }
        val ref = colecao(uid).add(dados).await()
        return ref.id
    }

    suspend fun remover(uid: String, id: String) {
        if (id.isBlank()) return
        colecao(uid).document(id).delete().await()
    }

    suspend fun listarNoPeriodo(
        uid: String,
        inicioMillis: Long,
        fimExclusivoMillis: Long
    ): List<RegistoSinalVital> {
        val snapshot = colecao(uid)
            .whereGreaterThanOrEqualTo("dataHora", Timestamp(Date(inicioMillis)))
            .whereLessThan("dataHora", Timestamp(Date(fimExclusivoMillis)))
            .orderBy("dataHora", Query.Direction.ASCENDING)
            .get()
            .await()
        return snapshot.documents.mapNotNull(::paraRegisto)
    }

    private fun paraRegisto(doc: DocumentSnapshot): RegistoSinalVital? {
        val tipo = TipoSinalVital.deChave(doc.getString("tipo")) ?: return null
        val valorPrincipal = (doc.get("valorPrincipal") as? Number)?.toDouble() ?: return null
        val dataHora = doc.getTimestamp("dataHora")?.toDate()?.time ?: return null
        val valorSecundario = if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
            (doc.get("valorSecundario") as? Number)?.toDouble()
        } else {
            null
        }
        val pulso = if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
            (doc.get("pulso") as? Number)?.toInt()
        } else {
            null
        }
        return RegistoSinalVital(
            id = doc.id,
            tipo = tipo,
            valorPrincipal = valorPrincipal,
            valorSecundario = valorSecundario,
            pulso = pulso,
            dataHora = dataHora,
            nota = doc.getString("nota").orEmpty()
        )
    }
}
