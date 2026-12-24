package pt.upcacare.app.ui.login

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import pt.upcacare.app.repositories.LoginRepository
import pt.upcacare.app.repositories.ResultWrapper
import javax.inject.Inject

data class LoginViewState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val resetLoading: Boolean = false,
    val resetMessage: String? = null,
    val resetError: String? = null
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginRepository: LoginRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginViewState())
    val uiState: StateFlow<LoginViewState> = _uiState

    fun updateEmail(email: String) {
        _uiState.value = _uiState.value.copy(email = email)
    }

    fun updatePassword(password: String) {
        _uiState.value = _uiState.value.copy(password = password)
    }

    fun login(onSuccess: () -> Unit) {
        if (_uiState.value.email.isBlank()) {
            _uiState.value = _uiState.value.copy(error = "preencha o email")
            return
        }
        if (_uiState.value.password.isBlank()) {
            _uiState.value = _uiState.value.copy(error = "preencha a password")
            return
        }

        loginRepository.login(_uiState.value.email.trim(), _uiState.value.password).onEach { result ->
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
                        error = result.message ?: "Não foi possível iniciar sessão."
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun limparEstadoRecuperacao() {
        _uiState.value = _uiState.value.copy(resetMessage = null, resetError = null)
    }

    fun enviarRecuperacaoPassword(email: String) {
        val limpo = email.trim()
        if (limpo.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(limpo).matches()) {
            _uiState.value = _uiState.value.copy(resetError = "Introduza um endereço de email válido.", resetMessage = null)
            return
        }
        loginRepository.recuperarPassword(limpo).onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(resetLoading = true, resetError = null, resetMessage = null)
                }
                is ResultWrapper.Success -> {
                    _uiState.value = _uiState.value.copy(
                        resetLoading = false,
                        resetError = null,
                        resetMessage = "Se existir uma conta associada a $limpo, enviámos um link para redefinir a palavra-passe."
                    )
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        resetLoading = false,
                        resetError = result.message ?: "Não foi possível enviar o email de recuperação."
                    )
                }
            }
        }.launchIn(viewModelScope)
    }
}
