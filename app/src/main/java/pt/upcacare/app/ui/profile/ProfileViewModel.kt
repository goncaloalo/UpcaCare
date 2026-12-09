package pt.upcacare.app.ui.profile

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import pt.upcacare.app.repositories.ProfileRepository
import pt.upcacare.app.repositories.ResultWrapper
import java.util.Date
import javax.inject.Inject

data class ProfileViewState(
    val nome: String = "",
    val email: String = "",
    val emailOriginal: String = "",
    val telefone: String = "",
    val dataNascimento: Long? = null,   // milissegundos UTC
    val numeroUtente: String = "",
    val passwordAtual: String = "",     // só necessária se o email for alterado
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val message: String? = null
) {
    val emailAlterado: Boolean get() = email.trim() != emailOriginal
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileViewState())
    val uiState: StateFlow<ProfileViewState> = _uiState

    init {
        loadProfile()
    }

    fun updateNome(value: String) { _uiState.value = _uiState.value.copy(nome = value, message = null) }
    fun updateEmail(value: String) { _uiState.value = _uiState.value.copy(email = value, message = null) }
    fun updateTelefone(value: String) { _uiState.value = _uiState.value.copy(telefone = value, message = null) }
    fun updateDataNascimento(value: Long?) { _uiState.value = _uiState.value.copy(dataNascimento = value, message = null) }
    fun updateNumeroUtente(value: String) { _uiState.value = _uiState.value.copy(numeroUtente = value, message = null) }
    fun updatePasswordAtual(value: String) { _uiState.value = _uiState.value.copy(passwordAtual = value, message = null) }

    private fun setError(message: String) {
        _uiState.value = _uiState.value.copy(error = message, message = null)
    }

    private fun loadProfile() {
        profileRepository.getUser().onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                }
                is ResultWrapper.Success -> {
                    val u = result.data!!
                    _uiState.value = _uiState.value.copy(
                        nome = u.nome ?: "",
                        email = u.email ?: "",
                        emailOriginal = u.email ?: "",
                        telefone = u.telefone ?: "",
                        dataNascimento = u.dataNascimento?.toDate()?.time,
                        numeroUtente = u.numeroUtente ?: "",
                        isLoading = false,
                        error = null
                    )
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = result.message ?: "Não foi possível carregar o perfil"
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun save() {
        val s = _uiState.value

        if (s.nome.isBlank()) return setError("preencha o nome")
        if (!Patterns.EMAIL_ADDRESS.matcher(s.email.trim()).matches()) return setError("email inválido")
        if (!s.telefone.trim().matches(Regex("\\d{9}"))) return setError("o telefone deve ter 9 dígitos")

        val dataMillis = s.dataNascimento ?: return setError("escolha a data de nascimento")
        val data = Date(dataMillis)
        if (data.after(Date())) return setError("a data de nascimento não pode ser no futuro")

        if (!s.numeroUtente.trim().matches(Regex("\\d{9}"))) return setError("o nº de utente deve ter 9 dígitos")
        if (s.emailAlterado && s.passwordAtual.isBlank()) {
            return setError("para alterar o email indique a password atual")
        }

        profileRepository.updateProfile(
            nome = s.nome.trim(),
            telefone = s.telefone.trim(),
            dataNascimento = Timestamp(data),
            numeroUtente = s.numeroUtente.trim(),
            novoEmail = if (s.emailAlterado) s.email.trim() else null,
            passwordAtual = if (s.emailAlterado) s.passwordAtual else null
        ).onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isSaving = true, error = null, message = null)
                }
                is ResultWrapper.Success -> {
                    val emailPendente = result.data == true
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        error = null,
                        passwordAtual = "",
                        // O email só muda depois de confirmado; até lá mostra-se o atual
                        email = if (emailPendente) _uiState.value.emailOriginal else _uiState.value.email,
                        message = if (emailPendente)
                            "Dados guardados. Enviámos um link de confirmação para ${s.email.trim()}; o email só muda depois de o abrir."
                        else
                            "Alterações guardadas."
                    )
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        error = result.message ?: "Não foi possível guardar as alterações"
                    )
                }
            }
        }.launchIn(viewModelScope)
    }
}
