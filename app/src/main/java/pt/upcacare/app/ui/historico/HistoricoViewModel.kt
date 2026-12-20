package pt.upcacare.app.ui.historico

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.RegistoMedicamentos
import javax.inject.Inject

internal data class EstadoHistorico(
    val registo: RegistoMedicamentos = RegistoMedicamentos(),
    val exames: List<Exame> = emptyList(),
    val erro: String? = null
)

@HiltViewModel
class HistoricoViewModel @Inject constructor(
    medicamentosRepository: MedicamentosRepository,
    exameRepository: ExameRepository,
    auth: FirebaseAuth
) : ViewModel() {
    private val dados = auth.currentUser?.uid?.let { uid ->
        combine(medicamentosRepository.observar(uid), exameRepository.observarExames(uid)) { registo, exames ->
            EstadoHistorico(registo, exames, registo.erro)
        }
    } ?: flowOf(EstadoHistorico(erro = "Sessão não iniciada."))

    internal val estado = dados.catch {
        emit(EstadoHistorico(erro = "Não foi possível carregar o histórico."))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
