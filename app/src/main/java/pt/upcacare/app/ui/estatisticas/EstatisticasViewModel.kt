package pt.upcacare.app.ui.estatisticas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.RegistoMedicamentos
import javax.inject.Inject

@HiltViewModel
class EstatisticasViewModel @Inject constructor(
    medicamentosRepository: MedicamentosRepository,
    auth: FirebaseAuth
) : ViewModel() {
    private val dados = auth.currentUser?.uid?.let(medicamentosRepository::observar)
        ?: flowOf(RegistoMedicamentos(erro = "Sessão não iniciada."))

    val estado = dados.catch {
        emit(RegistoMedicamentos(erro = "Não foi possível carregar as estatísticas."))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
