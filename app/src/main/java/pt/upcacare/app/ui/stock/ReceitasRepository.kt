package pt.upcacare.app.ui.stock

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

data class ReceitaMedicamento(
    val id: String,
    val nome: String,
    val dosagem: String,
    val validade: Long?
)

enum class ValidadeReceita { SEM_VALIDADE, VALIDA, A_EXPIRAR, EXPIRADA }

fun estadoReceita(validade: Long?, hoje: Long = diaLocal()): ValidadeReceita = when {
    validade == null -> ValidadeReceita.SEM_VALIDADE
    validade < hoje -> ValidadeReceita.EXPIRADA
    validade <= hoje + 7 -> ValidadeReceita.A_EXPIRAR
    else -> ValidadeReceita.VALIDA
}

private const val DURACAO_DIA_MS = 86_400_000L
private val utc = TimeZone.getTimeZone("UTC")
private val formatoData = Regex("[0-9]{2}/[0-9]{2}/[0-9]{4}")

private fun formatador() = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
    timeZone = utc
    isLenient = false
}

internal fun lerDataReceita(valor: String): Long? =
    valor.takeIf(formatoData::matches)
        ?.let { runCatching { formatador().parse(it)?.time?.div(DURACAO_DIA_MS) }.getOrNull() }

internal fun formatarDataReceita(dia: Long): String =
    formatador().format(Date(dia * DURACAO_DIA_MS))

fun diaLocal(): Long {
    val agora = Calendar.getInstance()
    return Calendar.getInstance(utc).apply {
        clear()
        set(agora.get(Calendar.YEAR), agora.get(Calendar.MONTH), agora.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis / DURACAO_DIA_MS
}

class ReceitasRepository @Inject constructor(private val db: FirebaseFirestore) {
    private fun medicamentos(uid: String) = db.collection("users").document(uid).collection("medicamentos")

    fun observar(uid: String) = observarColecao(medicamentos(uid)).map { documentos ->
        documentos.mapNotNull { medicamento ->
            val dados = medicamento.data
            if (dados["estado"] in listOf("removido", "inativo", "concluido")) return@mapNotNull null
            val nome = dados["nome"] as? String ?: return@mapNotNull null
            ReceitaMedicamento(
                id = medicamento.id,
                nome = nome,
                dosagem = dados["dosagem"] as? String ?: "",
                validade = dados["receitaValidadeDia"] as? Long
            )
        }.sortedBy { it.nome.lowercase() }
    }

    suspend fun guardar(uid: String, medicamentoId: String, validade: Long) {
        val medicamento = medicamentos(uid).document(medicamentoId)
        db.runTransaction { transacao ->
            val atual = transacao.get(medicamento)
            check(atual.exists() && atual.getString("estado") !in listOf("removido", "inativo", "concluido"))
            transacao.update(medicamento, "receitaValidadeDia", validade)
            Unit
        }.await()
    }
}
