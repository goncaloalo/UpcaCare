package pt.upcacare.app.ui.calendario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.MedicamentosRepository
import javax.inject.Inject

data class CalendarioState(
    val eventos: List<EventoCalendario> = emptyList(),
    val aCarregar: Boolean = true,
    val erro: String? = null
)

@HiltViewModel
class CalendarioViewModel @Inject constructor(
    medicamentosRepository: MedicamentosRepository,
    exameRepository: ExameRepository,
    auth: FirebaseAuth
) : ViewModel() {
    private val uid = auth.currentUser?.uid

    val estado: StateFlow<CalendarioState> = (
        if (uid == null) {
            MutableStateFlow(CalendarioState(aCarregar = false, erro = "Sessão não iniciada"))
        } else {
            combine(
                medicamentosRepository.observar(uid),
                exameRepository.observarExames(uid)
            ) { registo, exames ->
                CalendarioState(eventos = construirEventos(registo, exames), aCarregar = false)
            }.catch {
                emit(CalendarioState(aCarregar = false, erro = "Não foi possível carregar o calendário."))
            }
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarioState())
}
