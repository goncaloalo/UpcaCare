package pt.upcacare.app.ui.assistente

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.NotificacoesRepository
import pt.upcacare.app.ui.sinais.SinaisVitaisRepository
import pt.upcacare.app.ui.stock.ReceitasRepository
import pt.upcacare.app.ui.stock.StockRepository
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class MensagemAssistente(
    val id: String = UUID.randomUUID().toString(),
    val doUtilizador: Boolean,
    val texto: String,
    val atalho: AtalhoAssistente? = null,
    val geradaPorIa: Boolean = false,
    val acoesExecutadas: List<ResultadoAcaoAssistente> = emptyList()
)

@HiltViewModel
class AssistenteViewModel @Inject constructor(
    medicamentosRepository: MedicamentosRepository,
    exameRepository: ExameRepository,
    notificacoesRepository: NotificacoesRepository,
    stockRepository: StockRepository,
    receitasRepository: ReceitasRepository,
    sinaisVitaisRepository: SinaisVitaisRepository,
    private val acoesExecutor: AssistenteAcoesExecutor,
    db: FirebaseFirestore,
    auth: FirebaseAuth
) : ViewModel() {
    private val uid = auth.currentUser?.uid

    private val dadosBase = if (uid == null) {
        MutableStateFlow(DadosAssistente(aCarregar = false, erro = "Inicie sessão para consultar os seus dados."))
    } else {
        combine(
            combine(
                medicamentosRepository.observar(uid),
                exameRepository.observarExames(uid),
                notificacoesRepository.observar(uid),
                stockRepository.observar(uid).catch { emit(emptyList()) },
                receitasRepository.observar(uid).catch { emit(emptyList()) }
            ) { registo, exames, alertas, stock, receitas ->
                DadosAssistente(
                    medicamentos = registo.medicamentos,
                    tomas = registo.tomas,
                    exames = exames,
                    alertas = alertas.alertas,
                    stock = stock,
                    receitas = receitas,
                    aCarregar = false
                )
            },
            sinaisVitaisRepository.observar(uid).catch { emit(emptyList()) }
        ) { base, sinaisVitais ->
            base.copy(sinaisVitais = sinaisVitais)
        }.catch {
            emit(DadosAssistente(aCarregar = false, erro = "Verifique a ligação e tente novamente."))
        }
    }

    private val nomeFlow = if (uid == null) {
        MutableStateFlow<String?>(null)
    } else {
        flow {
            emit(
                db.collection("users").document(uid).get().await()
                    .getString("nome")?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }
            )
        }.catch { emit(null) }
    }

    val dados: StateFlow<DadosAssistente> = combine(
        dadosBase,
        nomeFlow.onStart { emit(null) }
    ) { base, nome ->
        base.copy(nome = nome)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DadosAssistente())

    val mensagens: StateFlow<List<MensagemAssistente>> = HistoricoAssistenteStore.mensagens

    private val _aResponder = MutableStateFlow(false)
    val aResponder: StateFlow<Boolean> = _aResponder.asStateFlow()

    private val _eventosNavegacao = MutableSharedFlow<AtalhoAssistente>(extraBufferCapacity = 2)
    val eventosNavegacao: SharedFlow<AtalhoAssistente> = _eventosNavegacao.asSharedFlow()

    init {
        HistoricoAssistenteStore.garantirSessao(uid, dados.value.nome)
        nomeFlow
            .onEach { nome -> HistoricoAssistenteStore.atualizarBoasVindasSeInicial(uid, nome) }
            .launchIn(viewModelScope)
    }

    fun enviar(perguntaRaw: String, usarAtalhoLocal: Boolean = false) {
        val pergunta = perguntaRaw.trim()
        if (pergunta.isEmpty() || _aResponder.value) return

        val dadosAtuais = dados.value
        val respostaLocal = responderPergunta(pergunta, dadosAtuais)

        // Os chips rápidos respondem instantaneamente offline; perguntas livres vão para a IA Gemini
        // (com fallback automático para o motor local caso não haja sessão ou internet).
        val usarIa = !usarAtalhoLocal &&
            uid != null &&
            !dadosAtuais.aCarregar &&
            dadosAtuais.erro == null

        if (!usarIa) {
            HistoricoAssistenteStore.acrescentar(
                uid,
                MensagemAssistente(doUtilizador = true, texto = pergunta),
                MensagemAssistente(doUtilizador = false, texto = respostaLocal.texto, atalho = respostaLocal.atalho)
            )
            return
        }

        val historicoRecente = mensagens.value
            .drop(1) // ignora a mensagem fixa de boas-vindas
            .takeLast(10)
            .map { msg ->
                mapOf(
                    "autor" to if (msg.doUtilizador) "utilizador" else "assistente",
                    "texto" to msg.texto.take(450)
                )
            }

        HistoricoAssistenteStore.acrescentar(
            uid,
            MensagemAssistente(doUtilizador = true, texto = pergunta)
        )
        _aResponder.value = true

        viewModelScope.launch {
            try {
                val payload = buildMap<String, Any> {
                    put("pergunta", pergunta)
                    put("contexto", construirContextoAssistente(dadosAtuais))
                    if (historicoRecente.isNotEmpty()) {
                        put("historico", historicoRecente)
                    }
                }
                val callable = FirebaseFunctions.getInstance("europe-west1")
                    .getHttpsCallable("perguntarAssistente")
                callable.setTimeout(45, TimeUnit.SECONDS)
                val resultado = callable.call(payload).await()

                val mapa = resultado.getData() as? Map<*, *>
                val textoIa = (mapa?.get("resposta") as? String)?.trim()?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Resposta vazia")
                val atalhoIa = atalhoDeNome(mapa["atalho"] as? String)
                val acoes = extrairAcoesAssistente(mapa["acoes"])

                val resultadosAcoes = if (acoes.isNotEmpty()) {
                    acoes.map { acao -> acoesExecutor.executar(uid, acao, dados.value) }
                } else {
                    emptyList()
                }
                val ecraParaAbrir = resultadosAcoes.firstNotNullOfOrNull { it.abrirEcra }

                HistoricoAssistenteStore.acrescentar(
                    uid,
                    MensagemAssistente(
                        doUtilizador = false,
                        texto = textoIa,
                        atalho = atalhoIa ?: ecraParaAbrir,
                        geradaPorIa = true,
                        acoesExecutadas = resultadosAcoes
                    )
                )

                ecraParaAbrir?.let { _eventosNavegacao.tryEmit(it) }
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (erro: Exception) {
                Log.w("UpcaCare", "Falha ao chamar perguntarAssistente", erro)
                val mensagemErro = (erro as? FirebaseFunctionsException)?.let { fe ->
                    when (fe.code) {
                        FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                            fe.message?.takeIf { it.isNotBlank() }
                                ?: "Limite temporário de perguntas atingido. Tente novamente dentro de 1 minuto."
                        FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                            "O assistente demorou demasiado a responder. Tente novamente dentro de instantes."
                        FirebaseFunctionsException.Code.UNAVAILABLE ->
                            fe.message?.takeIf { it.isNotBlank() && !it.equals("UNAVAILABLE", ignoreCase = true) }
                                ?: "Não foi possível contactar a IA neste momento. Tente novamente dentro de segundos."
                        else -> null
                    }
                }
                HistoricoAssistenteStore.acrescentar(
                    uid,
                    MensagemAssistente(
                        doUtilizador = false,
                        texto = mensagemErro ?: respostaLocal.texto,
                        atalho = if (mensagemErro != null) null else respostaLocal.atalho
                    )
                )
            } finally {
                _aResponder.value = false
            }
        }
    }

    fun limpar() {
        _aResponder.value = false
        HistoricoAssistenteStore.limparPara(uid, dados.value.nome)
    }
}
