package pt.upcacare.app.ui.cronic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

data class CronicasEstado(
    val aCarregar: Boolean = true,
    val doencas: List<String> = emptyList(),
    val medicoes: List<Medicao> = emptyList(),
    val aGuardar: Boolean = false,
    val erro: String? = null,
    val mensagem: String? = null
)

internal fun estadoDeExemplo() = CronicasEstado(
    aCarregar = false,
    doencas = listOf("diabetes", "hipertensao"),
    medicoes = listOf(
        Medicao(id = "1", tipo = "glicemia", valor = 95.0, momento = "Em jejum", dataHora = Timestamp.now()),
        Medicao(id = "2", tipo = "peso", valor = 70.5, dataHora = Timestamp.now())
    )
)

@HiltViewModel
class CronicasViewModel @Inject constructor(
    private val repository: MedicoesRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(CronicasEstado())
    val estado = _estado.asStateFlow()

    init {
        combine(repository.observarDoencas(), repository.observarMedicoes()) { d, m -> d to m }
            .onEach { (d, m) -> _estado.update { it.copy(aCarregar = false, doencas = d, medicoes = m) } }
            .catch {
                _estado.update {
                    it.copy(aCarregar = false, erro = "Não foi possível carregar os dados. Volte a abrir a página.")
                }
            }
            .launchIn(viewModelScope)
    }

    fun limparAvisos() = _estado.update { it.copy(erro = null, mensagem = null) }

    fun guardarDoencas(doencas: List<String>, onGuardado: () -> Unit) =
        executar("Doenças guardadas.", onGuardado) { repository.guardarDoencas(doencas) }

    fun adicionar(medicao: Medicao, onGuardado: () -> Unit) =
        executar("Medição guardada.", onGuardado) { repository.adicionar(medicao) }

    fun remover(id: String) = executar("Registo eliminado.") { repository.remover(id) }

    private fun executar(sucesso: String, depois: () -> Unit = {}, acao: suspend () -> Boolean) {
        if (_estado.value.aGuardar) return
        _estado.update { it.copy(aGuardar = true, erro = null, mensagem = null) }
        viewModelScope.launch {
            try {
                val sincronizado = acao()
                _estado.update {
                    it.copy(
                        aGuardar = false,
                        mensagem = if (sincronizado) sucesso
                        else "$sucesso Será sincronizado quando houver ligação."
                    )
                }
                depois()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _estado.update { it.copy(aGuardar = false, erro = "Não foi possível guardar. Tente novamente.") }
            }
        }
    }
}

// Tipos de registo. O "id" é o valor guardado no Firestore e usado nas rotas.
enum class TipoMedicao(
    val id: String,
    val titulo: String,
    val unidade: String,
    val campo: String,
    val exemplo: String,
    val intervalo: ClosedFloatingPointRange<Double>,
    val decimal: Boolean = false
) {
    GLICEMIA("glicemia", "Glicemia", "mg/dL", "Glicemia", "95", 10.0..1000.0),
    TENSAO("tensao", "Tensão arterial", "mmHg", "Sistólica (máxima)", "120", 50.0..300.0),
    PESO("peso", "Peso", "kg", "Peso", "70,5", 2.0..400.0, decimal = true),
    FREQUENCIA("frequencia", "Frequência cardíaca", "bpm", "Batimentos por minuto", "72", 20.0..300.0),
    SATURACAO("saturacao", "Saturação de oxigénio", "%", "SpO₂", "97", 50.0..100.0),
    DEBITO("debito", "Débito expiratório máximo", "L/min", "Débito (PEF)", "400", 30.0..900.0);

    companion object {
        fun deId(id: String?) = entries.firstOrNull { it.id == id }
    }
}

// Doenças que se podem indicar no perfil e os registos que cada uma pede
enum class DoencaCronica(val id: String, val nome: String, val medicoes: List<TipoMedicao>) {
    DIABETES("diabetes", "Diabetes", listOf(TipoMedicao.GLICEMIA, TipoMedicao.PESO)),
    HIPERTENSAO("hipertensao", "Hipertensão arterial", listOf(TipoMedicao.TENSAO)),
    INSUFICIENCIA_CARDIACA(
        "insuficiencia_cardiaca", "Insuficiência cardíaca",
        listOf(TipoMedicao.TENSAO, TipoMedicao.FREQUENCIA, TipoMedicao.PESO)
    ),
    ASMA("asma", "Asma", listOf(TipoMedicao.DEBITO)),
    DPOC("dpoc", "DPOC (doença pulmonar obstrutiva crónica)", listOf(TipoMedicao.SATURACAO, TipoMedicao.FREQUENCIA)),
    DOENCA_RENAL("doenca_renal", "Doença renal crónica", listOf(TipoMedicao.TENSAO, TipoMedicao.PESO)),
    OBESIDADE("obesidade", "Obesidade", listOf(TipoMedicao.PESO))
}

// Registos a mostrar para as doenças do perfil, sem repetidos e sempre pela mesma ordem
fun medicoesPara(doencas: Collection<String>): List<TipoMedicao> {
    val pedidas = DoencaCronica.entries.filter { it.id in doencas }.flatMap { it.medicoes }.toSet()
    return TipoMedicao.entries.filter { it in pedidas }
}

val MOMENTOS_GLICEMIA = listOf("Em jejum", "Antes da refeição", "Depois da refeição", "Ao deitar")

data class Medicao(
    @DocumentId var id: String? = null,
    var tipo: String = "",
    var valor: Double = 0.0,
    var valor2: Double? = null,     // diastólica
    var pulsacao: Int? = null,      // opcional, na tensão arterial
    var momento: String? = null,    // só na glicemia
    var notas: String = "",
    var dataHora: Timestamp? = null
)

fun lerNumero(texto: String): Double? = texto.trim().replace(',', '.').toDoubleOrNull()

// Devolve a mensagem de erro, ou null se os valores puderem ser guardados.
// Os limites servem apenas para apanhar erros de escrita, não são valores de referência clínicos.
fun erroDeValores(tipo: TipoMedicao, valor: String, valor2: String = "", pulsacao: String = ""): String? {
    val v = lerNumero(valor) ?: return "Preencha o campo \"${tipo.campo}\"."
    if (v !in tipo.intervalo || (!tipo.decimal && v % 1 != 0.0)) {
        return "Confirme o valor de \"${tipo.campo}\"."
    }
    if (tipo == TipoMedicao.TENSAO) {
        val d = valor2.trim().toIntOrNull() ?: return "Preencha a tensão diastólica (mínima)."
        if (d !in 30..200 || d >= v) return "Confirme a tensão: a mínima tem de ser inferior à máxima."
        if (pulsacao.isNotBlank() && pulsacao.trim().toIntOrNull()?.takeIf { it in 20..300 } == null) {
            return "Confirme a pulsação."
        }
    }
    return null
}

class MedicoesRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    private fun utilizador(): DocumentReference? {
        val uid = auth.currentUser?.uid ?: return null
        return db.collection("users").document(uid)
    }

    fun observarDoencas(): Flow<List<String>> = callbackFlow {
        val userRef = utilizador()
        if (userRef == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userRef.addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) {
                trySend((doc.get("doencasCronicas") as? List<*>).orEmpty().filterIsInstance<String>())
            } else {
                trySend(emptyList())
            }
        }
        awaitClose { listener.remove() }
    }

    fun observarMedicoes(): Flow<List<Medicao>> = callbackFlow {
        val userRef = utilizador()
        if (userRef == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val listener = userRef.collection("medicoes").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                trySend(
                    snapshot.toObjects(Medicao::class.java)
                        .sortedByDescending { it.dataHora?.seconds ?: 0L }
                )
            } else {
                trySend(emptyList())
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun guardarDoencas(doencas: List<String>): Boolean {
        val userRef = utilizador() ?: return false
        return gravar("editar doenças crónicas", "users", userRef.id) {
            update(userRef, "doencasCronicas", doencas)
        }
    }

    suspend fun adicionar(medicao: Medicao): Boolean {
        val userRef = utilizador() ?: return false
        val ref = userRef.collection("medicoes").document()
        return gravar("criar medição", "medicoes", ref.id) { set(ref, medicao) }
    }

    suspend fun remover(id: String): Boolean {
        val userRef = utilizador() ?: return false
        val ref = userRef.collection("medicoes").document(id)
        return gravar("remover medição", "medicoes", id) { delete(ref) }
    }

    // Grava os dados e a auditoria juntos. Devolve false se o servidor ainda não respondeu:
    // o Firestore mantém a escrita no telemóvel e sincroniza quando houver ligação.
    private suspend fun gravar(
        acao: String,
        entidade: String,
        idEntidade: String,
        operacao: WriteBatch.() -> Unit
    ): Boolean {
        val userRef = utilizador() ?: return false
        val lote = db.batch()
        lote.operacao()
        lote.set(
            userRef.collection("auditoria").document(),
            mapOf(
                "dataHora" to FieldValue.serverTimestamp(),
                "acao" to acao,
                "entidade" to entidade,
                "idEntidade" to idEntidade
            )
        )
        return try {
            withTimeoutOrNull(4000.milliseconds) {
                lote.commit().await()
                true
            } == true
        } catch (_: Exception) {
            false
        }
    }
}
