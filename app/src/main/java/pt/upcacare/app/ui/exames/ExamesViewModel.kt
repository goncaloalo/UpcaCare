package pt.upcacare.app.ui.exames

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.models.Exame
import pt.upcacare.app.models.ORIGEM_PREPARACAO_CATALOGO
import pt.upcacare.app.models.ORIGEM_PREPARACAO_DOCUMENTO
import pt.upcacare.app.models.ORIGEM_PREPARACAO_IA
import pt.upcacare.app.models.ORIGEM_PREPARACAO_MANUAL
import pt.upcacare.app.models.minutosDosAvisos
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.LembretesExames
import pt.upcacare.app.repositories.ResultWrapper
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class ExamesViewState(
    val exames: List<Exame> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val erroLista: String? = null,   // erro ao carregar / remover
    // formulário de exame (novo ou em edição)
    val editandoId: String? = null,
    val preparacaoOriginalEdicao: String = "",
    val nome: String = "",
    val local: String = "",
    val preparacao: String = "",
    val origemPreparacao: String? = null,
    val preparacaoEditadaManualmente: Boolean = false,
    val avisosEditadosManualmente: Boolean = false,
    val sugestoesCatalogo: List<ExameCatalogo> = sugerirExamesCatalogo(""),
    val sugestoesAbertas: Boolean = true,
    val exameCatalogoCorrespondente: ExameCatalogo? = null,
    val aSugerirPreparacao: Boolean = false,
    val erroSugestaoPreparacao: String? = null,
    val dataMillis: Long? = null,   // data escolhida no calendário (UTC)
    val hora: Int? = null,
    val minuto: Int? = null,
    val lembrete: Boolean = true,
    val lembretesMinutos: Set<Long> = setOf(1440L),
    val error: String? = null,
    val simplificandoId: String? = null,
    val sugerindoCartaoId: String? = null,
    val erroSimplificacao: String? = null
)

@HiltViewModel
class ExamesViewModel @Inject constructor(
    private val exameRepository: ExameRepository,
    private val auth: FirebaseAuth,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamesViewState())
    val uiState: StateFlow<ExamesViewState> = _uiState
    private var observacaoJob: Job? = null
    private var sugestaoFormJob: Job? = null

    init {
        carregarExames()
    }

    fun updateNome(value: String) {
        val s = _uiState.value
        val nomeLimitado = value.take(160)
        val sugestoes = sugerirExamesCatalogo(nomeLimitado)
        val corresponde = encontrarExameCatalogo(nomeLimitado)

        val podePreencherAuto = !s.preparacaoEditadaManualmente &&
            s.origemPreparacao != ORIGEM_PREPARACAO_DOCUMENTO &&
            s.origemPreparacao != ORIGEM_PREPARACAO_IA

        var novaPreparacao = s.preparacao
        var novaOrigem = s.origemPreparacao
        var novosAvisos = s.lembretesMinutos

        if (podePreencherAuto) {
            if (corresponde != null) {
                novaPreparacao = corresponde.preparacao
                novaOrigem = ORIGEM_PREPARACAO_CATALOGO
                if (s.editandoId == null && !s.avisosEditadosManualmente) {
                    novosAvisos = corresponde.lembretesSugeridosMinutos.toSet()
                }
            } else if (s.origemPreparacao == ORIGEM_PREPARACAO_CATALOGO) {
                novaPreparacao = ""
                novaOrigem = null
                if (s.editandoId == null && !s.avisosEditadosManualmente) {
                    novosAvisos = setOf(1440L)
                }
            }
        }

        _uiState.value = s.copy(
            nome = nomeLimitado,
            preparacao = novaPreparacao,
            origemPreparacao = novaOrigem,
            lembretesMinutos = novosAvisos,
            sugestoesCatalogo = sugestoes,
            sugestoesAbertas = true,
            exameCatalogoCorrespondente = corresponde,
            erroSugestaoPreparacao = null
        )
    }

    fun selecionarExameCatalogo(exame: ExameCatalogo) {
        sugestaoFormJob?.cancel()
        val s = _uiState.value
        val preencherPrep = (!s.preparacaoEditadaManualmente &&
            s.origemPreparacao != ORIGEM_PREPARACAO_DOCUMENTO) || s.preparacao.isBlank()
        val novosAvisos = if (s.editandoId == null && !s.avisosEditadosManualmente) {
            exame.lembretesSugeridosMinutos.toSet()
        } else {
            s.lembretesMinutos
        }

        _uiState.value = s.copy(
            nome = exame.nome,
            preparacao = if (preencherPrep) exame.preparacao else s.preparacao,
            origemPreparacao = if (preencherPrep) ORIGEM_PREPARACAO_CATALOGO else s.origemPreparacao,
            preparacaoEditadaManualmente = if (preencherPrep) false else s.preparacaoEditadaManualmente,
            lembrete = if (s.editandoId == null && !s.avisosEditadosManualmente) true else s.lembrete,
            lembretesMinutos = novosAvisos,
            sugestoesCatalogo = emptyList(),
            sugestoesAbertas = false,
            exameCatalogoCorrespondente = exame,
            aSugerirPreparacao = false,
            erroSugestaoPreparacao = null
        )
    }

    fun aplicarPreparacaoCatalogo() {
        val s = _uiState.value
        val corresponde = s.exameCatalogoCorrespondente ?: encontrarExameCatalogo(s.nome) ?: return
        sugestaoFormJob?.cancel()
        val novosAvisos = if (s.editandoId == null && !s.avisosEditadosManualmente) {
            corresponde.lembretesSugeridosMinutos.toSet()
        } else {
            s.lembretesMinutos
        }
        _uiState.value = s.copy(
            preparacao = corresponde.preparacao,
            origemPreparacao = ORIGEM_PREPARACAO_CATALOGO,
            preparacaoEditadaManualmente = false,
            lembretesMinutos = novosAvisos,
            aSugerirPreparacao = false,
            erroSugestaoPreparacao = null
        )
    }

    fun fecharSugestoes() {
        _uiState.value = _uiState.value.copy(sugestoesAbertas = false)
    }

    fun updateLocal(value: String) {
        _uiState.value = _uiState.value.copy(local = value.take(160))
    }

    fun updatePreparacao(value: String) {
        val s = _uiState.value
        val limitada = value.take(2000)
        if (limitada == s.preparacao) return
        _uiState.value = s.copy(
            preparacao = limitada,
            preparacaoEditadaManualmente = true,
            origemPreparacao = if (limitada.isBlank()) null else ORIGEM_PREPARACAO_MANUAL,
            erroSugestaoPreparacao = null
        )
    }

    fun updateData(value: Long?) { _uiState.value = _uiState.value.copy(dataMillis = value) }
    fun updateHora(hora: Int, minuto: Int) { _uiState.value = _uiState.value.copy(hora = hora, minuto = minuto) }
    fun updateLembrete(value: Boolean) {
        _uiState.value = _uiState.value.copy(lembrete = value, avisosEditadosManualmente = true)
    }

    // Marca ou desmarca uma antecedência de aviso (5 minutos, 1 hora, 1 dia, ...)
    fun alternarAviso(minutos: Long) {
        val atuais = _uiState.value.lembretesMinutos
        _uiState.value = _uiState.value.copy(
            lembretesMinutos = if (minutos in atuais) atuais - minutos else atuais + minutos,
            avisosEditadosManualmente = true
        )
    }

    fun limparFormulario() {
        sugestaoFormJob?.cancel()
        _uiState.value = _uiState.value.copy(
            editandoId = null,
            preparacaoOriginalEdicao = "",
            nome = "",
            local = "",
            preparacao = "",
            origemPreparacao = null,
            preparacaoEditadaManualmente = false,
            avisosEditadosManualmente = false,
            sugestoesCatalogo = sugerirExamesCatalogo(""),
            sugestoesAbertas = true,
            exameCatalogoCorrespondente = null,
            aSugerirPreparacao = false,
            erroSugestaoPreparacao = null,
            dataMillis = null,
            hora = null,
            minuto = null,
            lembrete = true,
            lembretesMinutos = setOf(1440L),
            error = null
        )
    }

    // Preenche o formulário com os dados de um exame existente (RF21 – editar exame)
    fun iniciarEdicao(exame: Exame) {
        sugestaoFormJob?.cancel()
        val dataHora = Calendar.getInstance().apply { time = exame.dataHora?.toDate() ?: Date() }
        // O calendário trabalha em UTC: guardamos o dia local como meia-noite UTC
        val dataUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(dataHora.get(Calendar.YEAR), dataHora.get(Calendar.MONTH), dataHora.get(Calendar.DAY_OF_MONTH))
        }
        val avisos = minutosDosAvisos(exame)
        val prepExistente = exame.preparacao.orEmpty()
        _uiState.value = _uiState.value.copy(
            editandoId = exame.id,
            preparacaoOriginalEdicao = prepExistente.trim(),
            nome = exame.nome.orEmpty(),
            local = exame.local.orEmpty(),
            preparacao = prepExistente,
            origemPreparacao = exame.origemPreparacao,
            preparacaoEditadaManualmente = prepExistente.isNotBlank(),
            avisosEditadosManualmente = true,
            sugestoesCatalogo = emptyList(),
            sugestoesAbertas = false,
            exameCatalogoCorrespondente = encontrarExameCatalogo(exame.nome.orEmpty()),
            aSugerirPreparacao = false,
            erroSugestaoPreparacao = null,
            dataMillis = dataUtc.timeInMillis,
            hora = dataHora.get(Calendar.HOUR_OF_DAY),
            minuto = dataHora.get(Calendar.MINUTE),
            lembrete = avisos.isNotEmpty(),
            lembretesMinutos = if (avisos.isEmpty()) setOf(1440L) else avisos.toSet(),
            error = null
        )
    }

    fun sugerirPreparacaoIa() {
        val s = _uiState.value
        val nomeExame = s.nome.trim()
        if (nomeExame.length < 3) {
            _uiState.value = s.copy(
                erroSugestaoPreparacao = "Escreva o nome do exame (pelo menos 3 letras) para sugerir a preparação."
            )
            return
        }
        if (s.aSugerirPreparacao) return

        sugestaoFormJob?.cancel()
        _uiState.value = s.copy(
            aSugerirPreparacao = true,
            erroSugestaoPreparacao = null,
            sugestoesAbertas = false
        )

        sugestaoFormJob = viewModelScope.launch {
            try {
                val texto = chamarSugerirPreparacaoIa(nomeExame)
                val atual = _uiState.value
                _uiState.value = atual.copy(
                    preparacao = texto,
                    origemPreparacao = ORIGEM_PREPARACAO_IA,
                    preparacaoEditadaManualmente = false,
                    aSugerirPreparacao = false,
                    erroSugestaoPreparacao = null
                )
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (erro: Exception) {
                _uiState.value = _uiState.value.copy(
                    aSugerirPreparacao = false,
                    erroSugestaoPreparacao = mensagemErroSugestao(erro)
                )
            }
        }
    }

    private suspend fun chamarSugerirPreparacaoIa(nomeExame: String): String {
        val callable = FirebaseFunctions.getInstance("europe-west1")
            .getHttpsCallable("sugerirPreparacaoExame")
        callable.setTimeout(35, TimeUnit.SECONDS)
        val resultado = callable.call(mapOf("nomeExame" to nomeExame)).await()
        return ((resultado.getData() as? Map<*, *>)?.get("preparacao") as? String)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Resposta vazia")
    }

    private fun mensagemErroSugestao(erro: Exception): String {
        val fe = erro as? FirebaseFunctionsException
        return when (fe?.code) {
            FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                "Limite de sugestões atingido. Tente novamente mais tarde."
            FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                "A sugestão demorou demasiado tempo. Tente novamente."
            FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                "Inicie sessão para obter sugestões por IA."
            else ->
                "Não foi possível sugerir a preparação agora. Verifique a ligação à internet ou escreva manualmente."
        }
    }

    private fun setError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }

    // Observa os exames do Firestore em tempo real através do Repository
    fun carregarExames() {
        observacaoJob?.cancel()
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _uiState.value = _uiState.value.copy(
                exames = emptyList(),
                isLoading = false,
                erroLista = "Sessão não iniciada"
            )
            return
        }
        _uiState.value = _uiState.value.copy(isLoading = true, erroLista = null)
        observacaoJob = exameRepository.observarExames(uid)
            .onEach { lista ->
                _uiState.value = _uiState.value.copy(
                    exames = lista,
                    isLoading = false,
                    erroLista = null
                )
            }
            .catch { erro ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    erroLista = erro.localizedMessage ?: "Não foi possível carregar os exames"
                )
            }
            .launchIn(viewModelScope)
    }

    // Guarda um exame novo ou as alterações de um exame em edição
    fun guardarExame(onSuccess: () -> Unit) {
        val s = _uiState.value
        if (s.isSaving) return

        if (s.nome.isBlank()) return setError("Preencha o nome do exame.")
        val dataMillis = s.dataMillis ?: return setError("Escolha a data do exame.")
        val hora = s.hora ?: return setError("Escolha a hora do exame.")
        val minuto = s.minuto ?: return setError("Escolha a hora do exame.")
        if (s.lembrete && s.lembretesMinutos.isEmpty()) return setError("Escolha pelo menos um aviso.")

        // O calendário devolve a data em UTC; converte para a data local + hora escolhida
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dataMillis }
        val local = Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), hora, minuto)
        }

        val avisos = if (s.lembrete) s.lembretesMinutos.sorted() else emptyList()
        val preparacaoLimpa = s.preparacao.trim()
        val origemFinal = if (preparacaoLimpa.isEmpty()) {
            null
        } else {
            s.origemPreparacao ?: ORIGEM_PREPARACAO_MANUAL
        }
        val preparacaoAlterada = s.editandoId == null || preparacaoLimpa != s.preparacaoOriginalEdicao

        // Sem id: é o Firestore que o gera ao guardar
        val exame = Exame(
            nome = s.nome.trim(),
            dataHora = Timestamp(local.time),
            local = s.local.trim(),
            preparacao = preparacaoLimpa,
            origemPreparacao = origemFinal,
            lembrete = avisos.isNotEmpty(),
            lembretesMinutos = avisos
        )

        val fluxo = s.editandoId?.let { exameRepository.updateExame(it, exame, preparacaoAlterada) }
            ?: exameRepository.addExame(exame)

        fluxo.onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isSaving = true, error = null)
                }
                is ResultWrapper.Success -> {
                    result.data?.let { id -> LembretesExames.agendar(context, id, local.timeInMillis, avisos) }
                    _uiState.value = _uiState.value.copy(isSaving = false)
                    limparFormulario()
                    onSuccess()
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        error = result.message ?: "Não foi possível guardar o exame"
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun removerExame(id: String?) {
        if (id == null) return
        exameRepository.deleteExame(id).onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {}
                is ResultWrapper.Success -> {
                    LembretesExames.cancelar(context, id)
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        erroLista = result.message ?: "Não foi possível remover o exame"
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun alternarPassoPreparacao(exame: Exame, indice: Int) {
        val id = exame.id ?: return
        if (indice < 0) return
        val atuais = exame.passosPreparacaoConcluidos.toSet()
        val novos = (if (indice in atuais) atuais - indice else atuais + indice).sorted()

        _uiState.value = _uiState.value.copy(
            exames = _uiState.value.exames.map {
                if (it.id == id) it.copy(passosPreparacaoConcluidos = novos) else it
            }
        )

        exameRepository.atualizarPassosConcluidos(id, novos).onEach { res ->
            if (res is ResultWrapper.Error) {
                _uiState.value = _uiState.value.copy(
                    erroSimplificacao = res.message ?: "Não foi possível atualizar os cuidados concluídos."
                )
            }
        }.launchIn(viewModelScope)
    }

    fun sugerirPreparacaoCartao(exame: Exame) {
        val id = exame.id ?: return
        val nomeExame = exame.nome?.trim().orEmpty()
        if (nomeExame.length < 3 || _uiState.value.sugerindoCartaoId != null) return

        val doCatalogo = encontrarExameCatalogo(nomeExame)
        if (doCatalogo != null) {
            _uiState.value = _uiState.value.copy(sugerindoCartaoId = id, erroSimplificacao = null)
            exameRepository.atualizarPreparacao(id, doCatalogo.preparacao, ORIGEM_PREPARACAO_CATALOGO)
                .onEach { res ->
                    when (res) {
                        is ResultWrapper.Loading -> Unit
                        is ResultWrapper.Success -> {
                            _uiState.value = _uiState.value.copy(
                                sugerindoCartaoId = null,
                                exames = _uiState.value.exames.map {
                                    if (it.id == id) it.copy(
                                        preparacao = doCatalogo.preparacao,
                                        origemPreparacao = ORIGEM_PREPARACAO_CATALOGO,
                                        preparacaoSimplificada = null,
                                        passosPreparacaoConcluidos = emptyList()
                                    ) else it
                                }
                            )
                        }
                        is ResultWrapper.Error -> {
                            _uiState.value = _uiState.value.copy(
                                sugerindoCartaoId = null,
                                erroSimplificacao = res.message ?: "Não foi possível guardar a preparação."
                            )
                        }
                    }
                }.launchIn(viewModelScope)
            return
        }

        _uiState.value = _uiState.value.copy(sugerindoCartaoId = id, erroSimplificacao = null)
        viewModelScope.launch {
            try {
                val texto = chamarSugerirPreparacaoIa(nomeExame)
                exameRepository.atualizarPreparacao(id, texto, ORIGEM_PREPARACAO_IA)
                    .onEach { res ->
                        when (res) {
                            is ResultWrapper.Loading -> Unit
                            is ResultWrapper.Success -> {
                                _uiState.value = _uiState.value.copy(
                                    sugerindoCartaoId = null,
                                    exames = _uiState.value.exames.map {
                                        if (it.id == id) it.copy(
                                            preparacao = texto,
                                            origemPreparacao = ORIGEM_PREPARACAO_IA,
                                            preparacaoSimplificada = null,
                                            passosPreparacaoConcluidos = emptyList()
                                        ) else it
                                    }
                                )
                            }
                            is ResultWrapper.Error -> {
                                _uiState.value = _uiState.value.copy(
                                    sugerindoCartaoId = null,
                                    erroSimplificacao = res.message ?: "Não foi possível guardar a preparação."
                                )
                            }
                        }
                    }.launchIn(viewModelScope)
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (erro: Exception) {
                _uiState.value = _uiState.value.copy(
                    sugerindoCartaoId = null,
                    erroSimplificacao = mensagemErroSugestao(erro)
                )
            }
        }
    }

    fun simplificarPreparacao(exame: Exame) {
        val id = exame.id ?: return
        val preparacao = exame.preparacao?.trim().orEmpty()
        if (preparacao.length < 10) {
            _uiState.value = _uiState.value.copy(
                erroSimplificacao = "Escreva instruções mais detalhadas para poder simplificar."
            )
            return
        }
        if (_uiState.value.simplificandoId != null) return

        _uiState.value = _uiState.value.copy(simplificandoId = id, erroSimplificacao = null)
        viewModelScope.launch {
            try {
                val resultado = FirebaseFunctions.getInstance("europe-west1")
                    .getHttpsCallable("simplificarPreparacaoExame")
                    .call(
                        mapOf(
                            "nomeExame" to exame.nome.orEmpty(),
                            "preparacao" to preparacao
                        )
                    )
                    .await()
                val texto = ((resultado.getData() as? Map<*, *>)?.get("simplificada") as? String)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Resposta vazia")

                exameRepository.guardarPreparacaoSimplificada(id, texto).onEach { res ->
                    when (res) {
                        is ResultWrapper.Loading -> Unit
                        is ResultWrapper.Success -> {
                            _uiState.value = _uiState.value.copy(
                                simplificandoId = null,
                                exames = _uiState.value.exames.map {
                                    if (it.id == id) it.copy(preparacaoSimplificada = texto) else it
                                }
                            )
                        }
                        is ResultWrapper.Error -> {
                            _uiState.value = _uiState.value.copy(
                                simplificandoId = null,
                                erroSimplificacao = res.message ?: "Não foi possível guardar a versão simplificada."
                            )
                        }
                    }
                }.launchIn(viewModelScope)
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    simplificandoId = null,
                    erroSimplificacao = "Não foi possível simplificar as instruções agora. Verifique a ligação à internet e tente novamente."
                )
            }
        }
    }
}
