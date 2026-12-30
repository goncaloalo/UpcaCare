package pt.upcacare.app.ui.cronic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Calendar
import java.util.TimeZone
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
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.SinaisVitaisRepository
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.sinais.validarRegistoSinal

data class CronicasEstado(
    val aCarregar: Boolean = true,
    val doencas: List<String> = emptyList(),
    val registos: List<RegistoSinalVital> = emptyList(),
    val aGuardar: Boolean = false,
    val erro: String? = null,
    val mensagem: String? = null
)

internal fun estadoDeExemplo() = CronicasEstado(
    aCarregar = false,
    doencas = listOf(DoencaCronica.DIABETES.id, DoencaCronica.HIPERTENSAO.id),
    registos = listOf(
        RegistoSinalVital(
            id = "1",
            tipo = TipoSinalVital.GLICEMIA,
            valorPrincipal = 95.0,
            momento = "Em jejum",
            dataHora = System.currentTimeMillis()
        ),
        RegistoSinalVital(
            id = "2",
            tipo = TipoSinalVital.PESO,
            valorPrincipal = 70.5,
            dataHora = System.currentTimeMillis()
        )
    )
)

// Doenças crónicas configuráveis no perfil e medições unificadas com Sinais Vitais
enum class DoencaCronica(
    val id: String,
    val nome: String,
    val medicoes: List<TipoSinalVital>
) {
    DIABETES(
        "diabetes",
        "Diabetes",
        listOf(TipoSinalVital.GLICEMIA, TipoSinalVital.PESO)
    ),
    HIPERTENSAO(
        "hipertensao",
        "Hipertensão arterial",
        listOf(TipoSinalVital.TENSAO_ARTERIAL)
    ),
    INSUFICIENCIA_CARDIACA(
        "insuficiencia_cardiaca",
        "Insuficiência cardíaca",
        listOf(TipoSinalVital.TENSAO_ARTERIAL, TipoSinalVital.FREQUENCIA_CARDIACA, TipoSinalVital.PESO)
    ),
    ASMA(
        "asma",
        "Asma",
        listOf(TipoSinalVital.DEBITO_EXPIRATORIO)
    ),
    DPOC(
        "dpoc",
        "DPOC (doença pulmonar obstrutiva crónica)",
        listOf(TipoSinalVital.SATURACAO_OXIGENIO, TipoSinalVital.FREQUENCIA_CARDIACA)
    ),
    DOENCA_RENAL(
        "doenca_renal",
        "Doença renal crónica",
        listOf(TipoSinalVital.TENSAO_ARTERIAL, TipoSinalVital.PESO)
    ),
    OBESIDADE(
        "obesidade",
        "Obesidade",
        listOf(TipoSinalVital.PESO)
    );

    companion object {
        fun deId(id: String?): DoencaCronica? = entries.firstOrNull { it.id == id }
    }
}

private val ORDEM_MEDICOES_CRONICAS = listOf(
    TipoSinalVital.GLICEMIA,
    TipoSinalVital.TENSAO_ARTERIAL,
    TipoSinalVital.PESO,
    TipoSinalVital.FREQUENCIA_CARDIACA,
    TipoSinalVital.SATURACAO_OXIGENIO,
    TipoSinalVital.DEBITO_EXPIRATORIO
)

// Registos a mostrar para as doenças do perfil, sem repetidos e sempre pela mesma ordem
fun medicoesParaDoencas(doencas: Collection<String>): List<TipoSinalVital> {
    val pedidas = DoencaCronica.entries
        .filter { it.id in doencas }
        .flatMap { it.medicoes }
        .toSet()
    return ORDEM_MEDICOES_CRONICAS.filter { it in pedidas }
}

fun nomesDoencasCronicas(ids: Collection<String>): List<String> =
    DoencaCronica.entries.filter { it.id in ids }.map { it.nome }

fun normalizarIdsDoencas(ids: Collection<String>): List<String> {
    val validos = ids.toSet()
    return DoencaCronica.entries.filter { it.id in validos }.map { it.id }
}

internal fun campoPrincipalDe(tipo: TipoSinalVital): String = when (tipo) {
    TipoSinalVital.TENSAO_ARTERIAL -> "Sistólica (máxima)"
    TipoSinalVital.GLICEMIA -> "Glicemia"
    TipoSinalVital.PESO -> "Peso"
    TipoSinalVital.TEMPERATURA -> "Temperatura"
    TipoSinalVital.FREQUENCIA_CARDIACA -> "Batimentos por minuto"
    TipoSinalVital.SATURACAO_OXIGENIO -> "SpO₂"
    TipoSinalVital.DEBITO_EXPIRATORIO -> "Débito (PEF)"
}

internal fun exemploDe(tipo: TipoSinalVital): String = when (tipo) {
    TipoSinalVital.TENSAO_ARTERIAL -> "120"
    TipoSinalVital.GLICEMIA -> "95"
    TipoSinalVital.PESO -> "70,5"
    TipoSinalVital.TEMPERATURA -> "36,6"
    TipoSinalVital.FREQUENCIA_CARDIACA -> "72"
    TipoSinalVital.SATURACAO_OXIGENIO -> "97"
    TipoSinalVital.DEBITO_EXPIRATORIO -> "400"
}

internal fun aceitaDecimal(tipo: TipoSinalVital): Boolean =
    tipo == TipoSinalVital.PESO || tipo == TipoSinalVital.TEMPERATURA || tipo == TipoSinalVital.GLICEMIA

fun lerNumero(texto: String): Double? = texto.trim().replace(',', '.').toDoubleOrNull()

fun filtrarEntradaNumerica(novo: String, decimal: Boolean, maxCaracteres: Int = 6): String {
    var temSeparador = false
    val resultado = StringBuilder()
    for (c in novo) {
        if (resultado.length >= maxCaracteres) break
        when {
            c.isDigit() -> resultado.append(c)
            decimal && (c == ',' || c == '.') && !temSeparador -> {
                temSeparador = true
                resultado.append(c)
            }
        }
    }
    return resultado.toString()
}

fun erroDeValoresMedicao(
    tipo: TipoSinalVital,
    valor: String,
    valor2: String = "",
    pulsacao: String = ""
): String? {
    val campo = campoPrincipalDe(tipo)
    if (valor.isBlank()) return "Preencha o campo \"$campo\"."
    val v = lerNumero(valor) ?: return "Indique um valor numérico válido para \"$campo\"."
    if (!aceitaDecimal(tipo) && v % 1.0 != 0.0) {
        return "Indique um número inteiro para \"$campo\"."
    }
    val secundaria = if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
        if (valor2.isBlank()) return "Preencha a tensão diastólica (mínima)."
        val d = valor2.trim().toIntOrNull()
            ?: return "Indique um valor inteiro válido para a tensão diastólica."
        d.toDouble()
    } else {
        null
    }
    val pulso = if (tipo == TipoSinalVital.TENSAO_ARTERIAL && pulsacao.isNotBlank()) {
        pulsacao.trim().toIntOrNull() ?: return "Indique um valor inteiro válido para a pulsação."
    } else {
        null
    }
    return validarRegistoSinal(
        RegistoSinalVital(
            tipo = tipo,
            valorPrincipal = v,
            valorSecundario = secundaria,
            pulso = pulso
        )
    )
}

fun feitaHoje(
    registo: RegistoSinalVital?,
    agoraMillis: Long = System.currentTimeMillis(),
    fuso: TimeZone = TimeZone.getDefault()
): Boolean {
    val instante = registo?.dataHora ?: return false
    if (instante <= 0L) return false
    val calHoje = Calendar.getInstance(fuso).apply { timeInMillis = agoraMillis }
    val calRegisto = Calendar.getInstance(fuso).apply { timeInMillis = instante }
    return calHoje.get(Calendar.YEAR) == calRegisto.get(Calendar.YEAR) &&
        calHoje.get(Calendar.DAY_OF_YEAR) == calRegisto.get(Calendar.DAY_OF_YEAR)
}

class DoencasCronicasRepository @Inject constructor(
    private val db: FirebaseFirestore
) {
    private fun utilizador(uid: String) = db.collection("users").document(uid)

    fun observar(uid: String): Flow<List<String>> = callbackFlow {
        val listener = utilizador(uid).addSnapshotListener { doc, erro ->
            if (erro != null) {
                close(erro)
            } else {
                val ids = (doc?.get("doencasCronicas") as? List<*>)
                    .orEmpty()
                    .filterIsInstance<String>()
                trySend(normalizarIdsDoencas(ids))
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun guardar(uid: String, doencas: List<String>) {
        val normalizadas = normalizarIdsDoencas(doencas)
        val userRef = utilizador(uid)
        val lote = db.batch()
        lote.update(userRef, "doencasCronicas", normalizadas)
        lote.set(
            userRef.collection("auditoria").document(),
            mapOf(
                "dataHora" to FieldValue.serverTimestamp(),
                "acao" to "editar doenças crónicas",
                "entidade" to "users",
                "idEntidade" to uid
            )
        )
        lote.commit().await()
    }
}

@HiltViewModel
class CronicasViewModel @Inject constructor(
    private val doencasRepository: DoencasCronicasRepository,
    private val sinaisVitaisRepository: SinaisVitaisRepository,
    private val auth: FirebaseAuth
) : ViewModel() {

    private val uid = auth.currentUser?.uid
    private val _estado = MutableStateFlow(CronicasEstado(aCarregar = uid != null))
    val estado = _estado.asStateFlow()

    init {
        if (uid == null) {
            _estado.update {
                it.copy(aCarregar = false, erro = "Inicie sessão para gerir as suas doenças crónicas.")
            }
        } else {
            combine(
                doencasRepository.observar(uid),
                sinaisVitaisRepository.observar(uid)
            ) { doencas, registos -> doencas to registos }
                .onEach { (doencas, registos) ->
                    _estado.update {
                        it.copy(aCarregar = false, doencas = doencas, registos = registos, erro = null)
                    }
                }
                .catch {
                    _estado.update {
                        it.copy(
                            aCarregar = false,
                            erro = "Não foi possível carregar os dados. Volte a abrir a página."
                        )
                    }
                }
                .launchIn(viewModelScope)
        }
    }

    fun limparAvisos() = _estado.update { it.copy(erro = null, mensagem = null) }

    fun guardarDoencas(doencas: List<String>, onGuardado: () -> Unit) =
        executar("Doenças guardadas.", onGuardado) { conta ->
            doencasRepository.guardar(conta, doencas)
        }

    fun adicionar(registo: RegistoSinalVital, onGuardado: () -> Unit) =
        executar("Medição guardada.", onGuardado) { conta ->
            sinaisVitaisRepository.adicionar(conta, registo)
        }

    fun remover(id: String) = executar("Registo eliminado.") { conta ->
        sinaisVitaisRepository.remover(conta, id)
    }

    private fun executar(
        sucesso: String,
        depois: () -> Unit = {},
        acao: suspend (String) -> Unit
    ) {
        if (_estado.value.aGuardar) return
        val conta = uid
        if (conta == null || auth.currentUser?.uid != conta) {
            _estado.update { it.copy(erro = "Sessão inválida. Volte a iniciar sessão.") }
            return
        }
        _estado.update { it.copy(aGuardar = true, erro = null, mensagem = null) }
        viewModelScope.launch {
            try {
                acao(conta)
                _estado.update { it.copy(aGuardar = false, mensagem = sucesso) }
                depois()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _estado.update {
                    it.copy(aGuardar = false, erro = "Não foi possível guardar. Tente novamente.")
                }
            }
        }
    }
}
