package pt.upcacare.app.ui.emergencia

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.ui.cronic.DoencasCronicasRepository
import pt.upcacare.app.ui.cronic.nomesDoencasCronicas

internal data class EstadoEmergencia(
    val cartao: CartaoEmergencia = CartaoEmergencia(),
    val medicacao: List<String> = emptyList(),
    val doencasPerfil: List<String> = emptyList(),
    val visivel: Boolean = false,
    val ocupado: Boolean = true,
    val aviso: String? = null
)

@HiltViewModel
class EmergenciaViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val auth: FirebaseAuth,
    private val medicamentosRepository: MedicamentosRepository,
    private val doencasCronicasRepository: DoencasCronicasRepository
) : ViewModel() {
    private val uid = auth.currentUser?.uid
    private val _estado = MutableStateFlow(EstadoEmergencia())
    internal val estado = _estado.asStateFlow()
    private var pedidoVisibilidade = 0

    init {
        viewModelScope.launch {
            if (uid == null) {
                _estado.value = EstadoEmergencia(ocupado = false, aviso = "Sessão não iniciada.")
            } else {
                val cartao = withContext(Dispatchers.IO) {
                    val prefs = preferencias(uid)
                    CartaoEmergencia(
                        alergias = prefs.getString("alergias", "").orEmpty(),
                        condicoes = prefs.getString("condicoes", "").orEmpty(),
                        contacto = prefs.getString("contacto", "").orEmpty(),
                        incluirMedicacao = prefs.getBoolean("incluirMedicacao", false)
                    )
                }
                val doencas = runCatching {
                    nomesDoencasCronicas(doencasCronicasRepository.observar(uid).first())
                }.getOrDefault(emptyList())
                _estado.value = EstadoEmergencia(cartao = cartao, doencasPerfil = doencas, ocupado = false)
            }
        }
    }

    private fun preferencias(uid: String) =
        context.getSharedPreferences("emergencia_$uid", Context.MODE_PRIVATE)

    internal fun guardar(cartao: CartaoEmergencia) {
        val utilizador = uid ?: return
        if (_estado.value.ocupado || auth.currentUser?.uid != utilizador) return
        val dados = cartao.normalizado()
        _estado.value = _estado.value.copy(ocupado = true, aviso = null)
        viewModelScope.launch {
            val guardado = withContext(Dispatchers.IO) {
                preferencias(utilizador).edit()
                    .putString("alergias", dados.alergias)
                    .putString("condicoes", dados.condicoes)
                    .putString("contacto", dados.contacto)
                    .putBoolean("incluirMedicacao", dados.incluirMedicacao)
                    .commit()
            }
            _estado.value = if (guardado) {
                _estado.value.copy(cartao = dados, ocupado = false, aviso = "Cartão guardado.")
            } else {
                _estado.value.copy(ocupado = false, aviso = "Não foi possível guardar o cartão.")
            }
        }
    }

    internal fun mostrar() {
        val utilizador = uid ?: return
        val atual = _estado.value
        if (atual.ocupado || auth.currentUser?.uid != utilizador) return
        val pedido = ++pedidoVisibilidade
        _estado.value = atual.copy(visivel = true, aviso = null)
        if (!atual.cartao.incluirMedicacao) return
        viewModelScope.launch {
            try {
                val registo = medicamentosRepository.observar(utilizador).first()
                if (pedido == pedidoVisibilidade && auth.currentUser?.uid == utilizador) {
                    _estado.value = _estado.value.copy(
                        medicacao = atual.cartao.medicacaoVisivel(registo.medicamentos)
                    )
                }
            } catch (erro: CancellationException) {
                throw erro
            } catch (_: Exception) {
                if (pedido == pedidoVisibilidade) {
                    _estado.value = _estado.value.copy(aviso = "Não foi possível carregar a medicação.")
                }
            }
        }
    }

    internal fun ocultar() {
        pedidoVisibilidade++
        _estado.value = _estado.value.copy(visivel = false, medicacao = emptyList(), aviso = null)
    }
}
