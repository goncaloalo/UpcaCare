package pt.upcacare.app.ui.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import pt.upcacare.app.models.User
import pt.upcacare.app.repositories.RegisterRepository
import pt.upcacare.app.repositories.ResultWrapper
import java.util.Date
import javax.inject.Inject

data class RegisterViewState(
    val nome: String = "",
    val email: String = "",
    val telefone: String = "",
    val dataNascimento: Long? = null,   // data escolhida no calendário (milissegundos UTC)
    val numeroUtente: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerRepository: RegisterRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterViewState())
    val uiState: StateFlow<RegisterViewState> = _uiState

    fun updateNome(value: String) { _uiState.value = _uiState.value.copy(nome = value) }
    fun updateEmail(value: String) { _uiState.value = _uiState.value.copy(email = value) }
    fun updateTelefone(value: String) { _uiState.value = _uiState.value.copy(telefone = value) }
    fun updateDataNascimento(value: Long?) { _uiState.value = _uiState.value.copy(dataNascimento = value) }
    fun updateNumeroUtente(value: String) { _uiState.value = _uiState.value.copy(numeroUtente = value) }
    fun updatePassword(value: String) { _uiState.value = _uiState.value.copy(password = value) }
    fun updateConfirmPassword(value: String) { _uiState.value = _uiState.value.copy(confirmPassword = value) }

    private fun setError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }

    fun register(onSuccess: () -> Unit) {
        val s = _uiState.value

        if (s.nome.isBlank()) return setError("preencha o nome")
        if (s.email.isBlank()) return setError("preencha o email")
        if (!s.telefone.trim().matches(Regex("\\d{9}"))) return setError("o telefone deve ter 9 dígitos")

        val dataMillis = s.dataNascimento ?: return setError("escolha a data de nascimento")
        val data = Date(dataMillis)
        if (data.after(Date())) return setError("a data de nascimento não pode ser no futuro")

        if (!s.numeroUtente.trim().matches(Regex("\\d{9}"))) return setError("o nº de utente deve ter 9 dígitos")
        if (s.password.length < 6) return setError("a password deve ter pelo menos 6 caracteres")
        if (s.password != s.confirmPassword) return setError("as passwords não coincidem")

        val user = User(
            nome = s.nome.trim(),
            email = s.email.trim(),
            telefone = s.telefone.trim(),
            dataNascimento = Timestamp(data),
            numeroUtente = s.numeroUtente.trim(),
            estado = "ativo"
        )

        registerRepository.register(user, s.password).onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                }
                is ResultWrapper.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = null)
                    onSuccess()
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = result.message ?: "Registration failed."
                    )
                }
            }
        }.launchIn(viewModelScope)
    }
}