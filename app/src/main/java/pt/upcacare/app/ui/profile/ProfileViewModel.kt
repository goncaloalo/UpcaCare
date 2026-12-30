package pt.upcacare.app.ui.profile

import android.content.Context
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import pt.upcacare.app.repositories.ProfileRepository
import pt.upcacare.app.repositories.ResultWrapper
import pt.upcacare.app.ui.cronic.DoencasCronicasRepository
import pt.upcacare.app.ui.cronic.nomesDoencasCronicas
import java.util.Date
import javax.inject.Inject

data class ProfileViewState(
    val nome: String = "",
    val email: String = "",
    val emailOriginal: String = "",
    val telefone: String = "",
    val dataNascimento: Long? = null,   // milissegundos UTC
    val numeroUtente: String = "",
    val doencasCronicas: List<String> = emptyList(),
    val passwordAtual: String = "",     // só necessária se o email for alterado
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val isUpdatingSecurity: Boolean = false,
    val securityError: String? = null,
    val securityMessage: String? = null
) {
    val emailAlterado: Boolean get() = email.trim() != emailOriginal
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val doencasCronicasRepository: DoencasCronicasRepository,
    private val auth: FirebaseAuth,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileViewState())
    val uiState: StateFlow<ProfileViewState> = _uiState

    init {
        loadProfile()
        observarDoencas()
    }

    private fun observarDoencas() {
        val uid = auth.currentUser?.uid ?: return
        doencasCronicasRepository.observar(uid)
            .catch { /* O erro principal do perfil já é tratado em loadProfile */ }
            .onEach { ids ->
                _uiState.value = _uiState.value.copy(doencasCronicas = nomesDoencasCronicas(ids))
            }
            .launchIn(viewModelScope)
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
                        doencasCronicas = nomesDoencasCronicas(u.doencasCronicas),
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
                        error = result.message ?: "Não foi possível guardar as alterações."
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun limparEstadoSeguranca() {
        _uiState.value = _uiState.value.copy(securityError = null, securityMessage = null)
    }

    fun alterarPassword(passwordAtual: String, novaPassword: String, confirmarNova: String, onSuccess: () -> Unit) {
        if (passwordAtual.isBlank()) {
            _uiState.value = _uiState.value.copy(securityError = "Introduza a palavra-passe atual.")
            return
        }
        if (novaPassword.length < 6) {
            _uiState.value = _uiState.value.copy(securityError = "A nova palavra-passe deve ter pelo menos 6 caracteres.")
            return
        }
        if (novaPassword != confirmarNova) {
            _uiState.value = _uiState.value.copy(securityError = "As novas palavras-passe não coincidem.")
            return
        }
        profileRepository.alterarPassword(passwordAtual, novaPassword).onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isUpdatingSecurity = true, securityError = null, securityMessage = null)
                }
                is ResultWrapper.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isUpdatingSecurity = false,
                        securityError = null,
                        message = "Palavra-passe alterada com sucesso."
                    )
                    onSuccess()
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isUpdatingSecurity = false,
                        securityError = result.message ?: "Não foi possível alterar a palavra-passe."
                    )
                }
            }
        }.launchIn(viewModelScope)
    }

    fun eliminarConta(passwordAtual: String, onDeleted: () -> Unit) {
        if (passwordAtual.isBlank()) {
            _uiState.value = _uiState.value.copy(securityError = "Confirme com a sua palavra-passe atual.")
            return
        }
        profileRepository.eliminarConta(context, passwordAtual).onEach { result ->
            when (result) {
                is ResultWrapper.Loading -> {
                    _uiState.value = _uiState.value.copy(isUpdatingSecurity = true, securityError = null)
                }
                is ResultWrapper.Success -> {
                    _uiState.value = _uiState.value.copy(isUpdatingSecurity = false, securityError = null)
                    onDeleted()
                }
                is ResultWrapper.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isUpdatingSecurity = false,
                        securityError = result.message ?: "Não foi possível eliminar a conta."
                    )
                }
            }
        }.launchIn(viewModelScope)
    }
}
