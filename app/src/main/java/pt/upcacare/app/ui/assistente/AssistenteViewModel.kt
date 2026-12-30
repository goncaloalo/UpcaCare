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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
import pt.upcacare.app.ui.cronic.DoencasCronicasRepository
import pt.upcacare.app.ui.cronic.nomesDoencasCronicas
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
    doencasCronicasRepository: DoencasCronicasRepository,
    private val acoesExecutor: AssistenteAcoesExecutor,
    db: FirebaseFirestore,
    @param:dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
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
            sinaisVitaisRepository.observar(uid).catch { emit(emptyList()) },
            doencasCronicasRepository.observar(uid).catch { emit(emptyList()) }
        ) { base, sinaisVitais, doencasIds ->
            base.copy(
                sinaisVitais = sinaisVitais,
                doencasCronicas = nomesDoencasCronicas(doencasIds)
            )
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


    init {
        HistoricoAssistenteStore.garantirSessao(uid, dados.value.nome)
        nomeFlow
            .onEach { nome -> HistoricoAssistenteStore.atualizarBoasVindasSeInicial(uid, nome) }
            .launchIn(viewModelScope)
    }

    private var pedido: kotlinx.coroutines.Job? = null
    private var decisao: kotlinx.coroutines.CompletableDeferred<Boolean>? = null
    private val _confirmacao = MutableStateFlow<String?>(null)
    val confirmacao = _confirmacao.asStateFlow()

    fun confirmar(aceitar: Boolean) {
        val atual = decisao
        decisao = null
        _confirmacao.value = null
        atual?.complete(aceitar)
    }

    private suspend fun executarComConfirmacao(conta: String, acao: AcaoAssistente): ResultadoAcaoAssistente {
        val antes = dados.value
        val alvo = when (acao) {
            is AcaoAssistente.RegistarToma -> encontrarTomaPendenteAlvo(acao.medicamentoNome, antes)
            is AcaoAssistente.AdiarToma -> encontrarTomaPendenteAlvo(acao.medicamentoNome, antes)
            else -> null
        }
        if (alvo != null && antes.tomas.any {
            it.id != alvo.first.id && it.estado == "pendente" && it.prevista == alvo.first.prevista &&
                (when (acao) {
                    is AcaoAssistente.RegistarToma -> acao.medicamentoNome
                    is AcaoAssistente.AdiarToma -> acao.medicamentoNome
                    else -> null
                } == null || it.medicamentoId == alvo.second.id)
        }) return ResultadoAcaoAssistente(false, "Há várias tomas à mesma hora. Escolha a toma na aba Medicamentos.")
        val detalhe = when (acao) {
            is AcaoAssistente.AbrirEcra -> return acoesExecutor.executar(conta, acao, antes)
            is AcaoAssistente.RegistarToma -> if (acao.realizada) "Marcar como tomada" else "Marcar como não tomada"
            is AcaoAssistente.AdiarToma -> acao.hora?.let { "Adiar para as $it" } ?: "Adiar ${acao.minutos} minutos"
            is AcaoAssistente.AdicionarMedicamento -> {
                val cabecalho = listOfNotNull(
                    acao.nome.takeIf { it.isNotBlank() },
                    acao.dosagem.takeIf { it.isNotBlank() },
                    acao.principioAtivo.takeIf { it.isNotBlank() }?.let { "($it)" }
                ).joinToString(" ")
                val agendaTexto = if (acao.sos) {
                    "SOS"
                } else {
                    val regraDias = when {
                        acao.diasSemana.isNotEmpty() -> pt.upcacare.app.ui.medicamentos.DIAS_SEMANA_AGENDA
                            .filter { it.first in acao.diasSemana }
                            .joinToString(", ") { it.second }
                        acao.intervaloDias > 1 -> "A cada ${acao.intervaloDias} dias"
                        else -> "Todos os dias"
                    }
                    val duracao = acao.duracaoDias?.let { "$it dias" } ?: "contínuo"
                    "${acao.horarios.joinToString(", ")} · $regraDias · $duracao"
                }
                "Adicionar $cabecalho a partir de hoje.\n$agendaTexto"
            }
            is AcaoAssistente.AdicionarExame -> {
                val base = "Agendar ${acao.nome} para ${acao.data} às ${acao.hora}"
                val catalogo = if (acao.preparacao.isBlank()) {
                    pt.upcacare.app.ui.exames.encontrarExameCatalogo(acao.nome)
                } else null
                val extras = listOfNotNull(
                    acao.local.takeIf { it.isNotBlank() }?.let { "Local: $it" },
                    acao.preparacao.takeIf { it.isNotBlank() }?.let { "Preparação: $it" }
                        ?: catalogo?.let { "Preparação habitual incluída (editável): ${it.resumoCurto}" }
                )
                if (extras.isEmpty()) base else "$base\n${extras.joinToString("\n")}"
            }
            is AcaoAssistente.AtualizarStock ->
                "Definir stock de ${acao.medicamentoNome} para ${acao.quantidade} doses" +
                    (acao.limite?.let { " (alerta com $it)" } ?: "")
            is AcaoAssistente.AtualizarReceita ->
                "Definir validade da receita de ${acao.medicamentoNome} até ${acao.validade}"
            is AcaoAssistente.RegistarSinalVital -> {
                val previa = pt.upcacare.app.ui.sinais.RegistoSinalVital(
                    tipo = acao.tipo,
                    valorPrincipal = acao.valorPrincipal,
                    valorSecundario = acao.valorSecundario,
                    pulso = acao.pulso,
                    nota = acao.nota,
                    momento = acao.momento
                )
                val valorFmt = pt.upcacare.app.ui.sinais.formatarValorSinal(previa)
                val momentoFmt = acao.momento?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                val notaFmt = acao.nota.takeIf { it.isNotBlank() }?.let { "\nNota: $it" }.orEmpty()
                "Registar ${acao.tipo.rotulo}: $valorFmt$momentoFmt$notaFmt"
            }
            is AcaoAssistente.DefinirTema -> "Alterar tema para ${acao.tema.rotulo}"
            is AcaoAssistente.DefinirEscalaTexto -> "Alterar tamanho do texto para ${acao.escala.rotulo}"
            is AcaoAssistente.DefinirObjetivoPassos ->
                "Definir objetivo diário para ${pt.upcacare.app.ui.saude.formatarNumeroPassos(acao.objetivo.toLong())} passos"
            is AcaoAssistente.AtualizarDoencasCronicas -> {
                val partes = buildList {
                    nomesDoencasCronicas(acao.adicionar).takeIf { it.isNotEmpty() }?.let {
                        add("Adicionar doenças crónicas ao perfil: ${it.joinToString(", ")}")
                    }
                    nomesDoencasCronicas(acao.remover).takeIf { it.isNotEmpty() }?.let {
                        add("Remover doenças crónicas do perfil: ${it.joinToString(", ")}")
                    }
                }
                partes.joinToString("\n").ifBlank { "Atualizar doenças crónicas do perfil" }
            }
            AcaoAssistente.MarcarAlertasLidos -> "Marcar todos os alertas como lidos"
        }
        if ((acao is AcaoAssistente.RegistarToma || acao is AcaoAssistente.AdiarToma) && alvo == null)
            return ResultadoAcaoAssistente(false, "Indique uma toma pendente sem ambiguidades na aba Medicamentos.")
        val nome = when (acao) {
            is AcaoAssistente.AtualizarStock -> acao.medicamentoNome
            is AcaoAssistente.AtualizarReceita -> acao.medicamentoNome
            else -> null
        }
        val med = if (nome != null) encontrarMedicamentoPorNome(nome, antes.medicamentos)
            ?: return ResultadoAcaoAssistente(false, "Não identifiquei um único medicamento.") else alvo?.second
        val resposta = kotlinx.coroutines.CompletableDeferred<Boolean>()
        decisao = resposta
        _confirmacao.value = detalhe + (med?.let {
            "\n" + listOf(it.nome, it.dosagem).filter { parte -> parte.isNotBlank() }.joinToString(" · ")
        } ?: "") + (alvo?.let {
            " · " + java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.ROOT).format(java.util.Date(it.first.prevista!!))
        } ?: "")
        if (!resposta.await()) return ResultadoAcaoAssistente(false, "Ação cancelada.")
        val atual = dados.value
        if (FirebaseAuth.getInstance().currentUser?.uid != conta ||
            (med != null && med !in atual.medicamentos) || (alvo != null && alvo.first !in atual.tomas))
            return ResultadoAcaoAssistente(false, "Os dados mudaram. Reveja a ação.")
        val selecionados = atual.copy(
            medicamentos = med?.let { listOf(it) } ?: atual.medicamentos,
            tomas = alvo?.let { listOf(it.first) } ?: atual.tomas)
        return acoesExecutor.executar(conta, acao, selecionados)
    }

    fun enviar(perguntaRaw: String, usarAtalhoLocal: Boolean = false) {
        val pergunta = perguntaRaw.trim()
        if (pergunta.isEmpty() || _aResponder.value) return

        if (uid != null && perguntaPassosHoje(pergunta)) {
            HistoricoAssistenteStore.acrescentar(uid, MensagemAssistente(doUtilizador = true, texto = pergunta))
            _aResponder.value = true
            pedido = viewModelScope.launch {
                try {
                    val objetivo = context.getSharedPreferences("objetivo_passos", android.content.Context.MODE_PRIVATE)
                        .getInt(uid, pt.upcacare.app.ui.saude.OBJETIVO_PASSOS_PADRAO)
                    val disponivel = android.os.Build.VERSION.SDK_INT >= 34
                    val autorizado = disponivel && context.checkSelfPermission("android.permission.health.READ_STEPS") ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    val passos = if (android.os.Build.VERSION.SDK_INT >= 34 && autorizado) {
                        kotlinx.coroutines.withTimeoutOrNull(5000L) { pt.upcacare.app.lerPassosDeHoje(context) }
                    } else null
                    val texto = when {
                        !disponivel -> "A leitura de passos requer Android 14 ou superior."
                        !autorizado -> "Autorize a leitura de passos no Health Connect para consultar o total de hoje."
                        passos == null -> "Não consegui consultar os passos agora. Tente novamente."
                        else -> resumoPassosHoje(passos, objetivo)
                    }
                    if (FirebaseAuth.getInstance().currentUser?.uid == uid)
                        HistoricoAssistenteStore.acrescentar(uid, MensagemAssistente(doUtilizador = false,
                            texto = texto, atalho = AtalhoAssistente.PASSOS))
                } finally {
                    if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == true)
                        _aResponder.value = false
                }
            }
            return
        }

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

        pedido = viewModelScope.launch {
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
                val propostas = extrairAcoesAssistente(mapa["acoes"])
                val acoes = propostas.filterNot { it is AcaoAssistente.AbrirEcra }

                val resultadosAcoes = if (acoes.isNotEmpty()) {
                    acoes.map { acao -> executarComConfirmacao(uid, acao) }
                } else {
                    emptyList()
                }
                val ecraParaAbrir = propostas.filterIsInstance<AcaoAssistente.AbrirEcra>().firstOrNull()?.ecra

                HistoricoAssistenteStore.acrescentar(
                    uid,
                    MensagemAssistente(
                        doUtilizador = false,
                        texto = when {
                            acoes.isNotEmpty() && resultadosAcoes.all { it.sucesso } -> textoIa
                            acoes.isNotEmpty() && resultadosAcoes.all { it.resumo == "Ação cancelada." } ->
                                "Ação cancelada. Nenhuma alteração foi guardada."
                            acoes.isNotEmpty() -> "Não foi possível concluir todas as alterações:"
                            ecraParaAbrir != null && respostaLocal.atalho == ecraParaAbrir -> respostaLocal.texto
                            ecraParaAbrir != null && textoIa.startsWith("A abrir", true) -> "Pode consultar os detalhes no botão abaixo."
                            else -> textoIa
                        },
                        atalho = ecraParaAbrir ?: atalhoIa,
                        geradaPorIa = true,
                        acoesExecutadas = resultadosAcoes
                    )
                )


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
                if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == true) _aResponder.value = false
            }
        }
    }

    fun limpar() {
        pedido?.cancel()
        confirmar(false)
        _aResponder.value = false
        HistoricoAssistenteStore.limparPara(uid, dados.value.nome)
    }
}
