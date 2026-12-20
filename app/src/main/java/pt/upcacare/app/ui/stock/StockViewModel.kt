package pt.upcacare.app.ui.stock

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

data class EstadoStock(
    val medicamentos: List<StockMedicamento> = emptyList(),
    val erro: String? = null
)

@HiltViewModel
class StockViewModel @Inject constructor(
    private val repositorio: StockRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    private val uid = auth.currentUser?.uid
    val estado = uid?.let(repositorio::observar)
        ?.map { EstadoStock(medicamentos = it) }
        ?.catch { emit(EstadoStock(erro = "Não foi possível carregar o stock. Volte a abrir o ecrã para tentar novamente.")) }
        ?: flowOf(EstadoStock(erro = "Inicie sessão para gerir o stock."))

    suspend fun guardar(id: String, quantidade: Long, limite: Long) {
        val utente = checkNotNull(uid)
        check(auth.currentUser?.uid == utente)
        repositorio.guardar(utente, id, quantidade, limite)
    }
}
