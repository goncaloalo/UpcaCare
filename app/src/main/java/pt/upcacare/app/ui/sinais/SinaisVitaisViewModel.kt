package pt.upcacare.app.ui.sinais

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class EstadoSinaisVitais(
    val aCarregar: Boolean = true,
    val registos: List<RegistoSinalVital> = emptyList(),
    val erro: String? = null
)

@HiltViewModel
class SinaisVitaisViewModel @Inject constructor(
    private val repositorio: SinaisVitaisRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    private val uid = auth.currentUser?.uid

    val temSessao: Boolean
        get() = auth.currentUser?.uid != null

    val registos: StateFlow<EstadoSinaisVitais> = (
        uid?.let(repositorio::observar)
            ?.map { EstadoSinaisVitais(aCarregar = false, registos = it) }
            ?.catch {
                emit(
                    EstadoSinaisVitais(
                        aCarregar = false,
                        erro = "Não foi possível carregar os sinais vitais. Tente novamente."
                    )
                )
            }
            ?: flowOf(
                EstadoSinaisVitais(
                    aCarregar = false,
                    erro = "Inicie sessão para consultar e registar sinais vitais."
                )
            )
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = EstadoSinaisVitais(aCarregar = uid != null)
        )

    suspend fun adicionar(registo: RegistoSinalVital): String {
        val utente = checkNotNull(uid) { "Sessão não iniciada." }
        check(auth.currentUser?.uid == utente) { "Sessão alterada." }
        return repositorio.adicionar(utente, registo)
    }

    suspend fun remover(id: String) {
        val utente = checkNotNull(uid) { "Sessão não iniciada." }
        check(auth.currentUser?.uid == utente) { "Sessão alterada." }
        repositorio.remover(utente, id)
    }
}
