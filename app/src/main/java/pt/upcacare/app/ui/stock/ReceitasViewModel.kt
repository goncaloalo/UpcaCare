package pt.upcacare.app.ui.stock

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

data class EstadoReceitas(
    val receitas: List<ReceitaMedicamento> = emptyList(),
    val erro: String? = null
)

@HiltViewModel
class ReceitasViewModel @Inject constructor(
    private val repositorio: ReceitasRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    private val uid = auth.currentUser?.uid
    val estado = uid?.let(repositorio::observar)
        ?.map { EstadoReceitas(receitas = it) }
        ?.catch { emit(EstadoReceitas(erro = "Não foi possível carregar as receitas. Volte a abrir o ecrã para tentar novamente.")) }
        ?: flowOf(EstadoReceitas(erro = "Inicie sessão para gerir as receitas."))

    suspend fun guardar(id: String, validade: Long) {
        val utente = checkNotNull(uid)
        check(auth.currentUser?.uid == utente)
        repositorio.guardar(utente, id, validade)
    }
}
