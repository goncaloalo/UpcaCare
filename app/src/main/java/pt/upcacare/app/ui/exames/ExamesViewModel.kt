package pt.upcacare.app.ui.exames

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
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
import pt.upcacare.app.models.minutosDosAvisos
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.LembretesExames
import pt.upcacare.app.repositories.ResultWrapper
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import javax.inject.Inject

data class ExamesViewState(
    val exames: List<Exame> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val erroLista: String? = null,   // erro ao carregar / remover
    // formulário de exame (novo ou em edição)
    val editandoId: String? = null,
    val nome: String = "",
    val local: String = "",
    val preparacao: String = "",
    val dataMillis: Long? = null,   // data escolhida no calendário (UTC)
    val hora: Int? = null,
    val minuto: Int? = null,
    val lembrete: Boolean = true,
    val lembretesMinutos: Set<Long> = setOf(1440L),
    val error: String? = null,
    val simplificandoId: String? = null,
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

    init {
        carregarExames()
    }

    fun updateNome(value: String) { _uiState.value = _uiState.value.copy(nome = value) }
    fun updateLocal(value: String) { _uiState.value = _uiState.value.copy(local = value) }
    fun updatePreparacao(value: String) { _uiState.value = _uiState.value.copy(preparacao = value) }
    fun updateData(value: Long?) { _uiState.value = _uiState.value.copy(dataMillis = value) }
    fun updateHora(hora: Int, minuto: Int) { _uiState.value = _uiState.value.copy(hora = hora, minuto = minuto) }
    fun updateLembrete(value: Boolean) { _uiState.value = _uiState.value.copy(lembrete = value) }

    // Marca ou desmarca uma antecedência de aviso (5 minutos, 1 hora, 1 dia, ...)
    fun alternarAviso(minutos: Long) {
        val atuais = _uiState.value.lembretesMinutos
        _uiState.value = _uiState.value.copy(
            lembretesMinutos = if (minutos in atuais) atuais - minutos else atuais + minutos
        )
    }

    fun limparFormulario() {
        _uiState.value = _uiState.value.copy(
            editandoId = null,
            nome = "", local = "", preparacao = "",
            dataMillis = null, hora = null, minuto = null,
            lembrete = true, lembretesMinutos = setOf(1440L), error = null
        )
    }

    // Preenche o formulário com os dados de um exame existente (RF21 – editar exame)
    fun iniciarEdicao(exame: Exame) {
        val dataHora = Calendar.getInstance().apply { time = exame.dataHora?.toDate() ?: Date() }
        // O calendário trabalha em UTC: guardamos o dia local como meia-noite UTC
        val dataUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(dataHora.get(Calendar.YEAR), dataHora.get(Calendar.MONTH), dataHora.get(Calendar.DAY_OF_MONTH))
        }
        val avisos = minutosDosAvisos(exame)
        _uiState.value = _uiState.value.copy(
            editandoId = exame.id,
            nome = exame.nome.orEmpty(),
            local = exame.local.orEmpty(),
            preparacao = exame.preparacao.orEmpty(),
            dataMillis = dataUtc.timeInMillis,
            hora = dataHora.get(Calendar.HOUR_OF_DAY),
            minuto = dataHora.get(Calendar.MINUTE),
            lembrete = avisos.isNotEmpty(),
            lembretesMinutos = if (avisos.isEmpty()) setOf(1440L) else avisos.toSet(),
            error = null
        )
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

        if (s.nome.isBlank()) return setError("preencha o nome do exame")
        val dataMillis = s.dataMillis ?: return setError("escolha a data do exame")
        val hora = s.hora ?: return setError("escolha a hora do exame")
        val minuto = s.minuto ?: return setError("escolha a hora do exame")
        if (s.lembrete && s.lembretesMinutos.isEmpty()) return setError("escolha pelo menos um aviso")

        // O calendário devolve a data em UTC; converte para a data local + hora escolhida
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dataMillis }
        val local = Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), hora, minuto)
        }

        val avisos = if (s.lembrete) s.lembretesMinutos.sorted() else emptyList()
        // Sem id: é o Firestore que o gera ao guardar
        val exame = Exame(
            nome = s.nome.trim(),
            dataHora = Timestamp(local.time),
            local = s.local.trim(),
            preparacao = s.preparacao.trim(),
            lembrete = avisos.isNotEmpty(),
            lembretesMinutos = avisos
        )

        val fluxo = s.editandoId?.let { exameRepository.updateExame(it, exame) }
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
