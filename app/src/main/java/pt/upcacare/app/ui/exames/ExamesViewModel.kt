package pt.upcacare.app.ui.exames

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.ResultWrapper
import java.util.Calendar
import java.util.TimeZone
import javax.inject.Inject

data class ExamesViewState(
    val exames: List<Exame> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val erroLista: String? = null,   // erro ao carregar / remover
    // formulário de novo exame
    val nome: String = "",
    val local: String = "",
    val preparacao: String = "",
    val dataMillis: Long? = null,   // data escolhida no calendário (UTC)
    val hora: Int? = null,
    val minuto: Int? = null,
    val lembrete: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class ExamesViewModel @Inject constructor(
    private val exameRepository: ExameRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExamesViewState())
    val uiState: StateFlow<ExamesViewState> = _uiState

    init {
        carregarExames()
    }

    fun updateNome(value: String) { _uiState.value = _uiState.value.copy(nome = value) }
    fun updateLocal(value: String) { _uiState.value = _uiState.value.copy(local = value) }
    fun updatePreparacao(value: String) { _uiState.value = _uiState.value.copy(preparacao = value) }
    fun updateData(value: Long?) { _uiState.value = _uiState.value.copy(dataMillis = value) }
    fun updateHora(hora: Int, minuto: Int) { _uiState.value = _uiState.value.copy(hora = hora, minuto = minuto) }
    fun updateLembrete(value: Boolean) { _uiState.value = _uiState.value.copy(lembrete = value) }

    fun limparFormulario() {
        _uiState.value = _uiState.value.copy(
            nome = "", local = "", preparacao = "",
            dataMillis = null, hora = null, minuto = null,
            lembrete = true, error = null
        )
    }

    private fun setError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }

    // Lê os exames do Firestore através do Repository
    fun carregarExames() {
        exameRepository.getExames().onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isLoading = true, erroLista = null)
                }
                is ResultWrapper.Success -> {
                    _uiState.value = _uiState.value.copy(
                        exames = result.data ?: emptyList(),
                        isLoading = false
                    )
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        erroLista = result.message ?: "Não foi possível carregar os exames"
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun adicionarExame(onSuccess: () -> Unit) {
        val s = _uiState.value
        if (s.isSaving) return

        if (s.nome.isBlank()) return setError("preencha o nome do exame")
        val dataMillis = s.dataMillis ?: return setError("escolha a data do exame")
        val hora = s.hora ?: return setError("escolha a hora do exame")
        val minuto = s.minuto ?: return setError("escolha a hora do exame")

        // O calendário devolve a data em UTC; converte para a data local + hora escolhida
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dataMillis }
        val local = Calendar.getInstance().apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), hora, minuto)
        }

        // Sem id: é o Firestore que o gera ao guardar
        val exame = Exame(
            nome = s.nome.trim(),
            dataHora = Timestamp(local.time),
            local = s.local.trim(),
            preparacao = s.preparacao.trim(),
            lembrete = s.lembrete
        )

        exameRepository.addExame(exame).onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isSaving = true, error = null)
                }
                is ResultWrapper.Success -> {
                    _uiState.value = _uiState.value.copy(isSaving = false)
                    limparFormulario()
                    carregarExames()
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
                is ResultWrapper.Success -> carregarExames()
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        erroLista = result.message ?: "Não foi possível remover o exame"
                    )
                }
            }
        }.launchIn(viewModelScope)
    }
}