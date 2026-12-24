package pt.upcacare.app.ui.alertas

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import pt.upcacare.app.repositories.NotificacoesRepository
import pt.upcacare.app.repositories.RegistoAlertas
import javax.inject.Inject

@HiltViewModel
class AlertasViewModel @Inject constructor(
    private val repositorio: NotificacoesRepository,
    private val auth: FirebaseAuth
) : ViewModel() {
    private val utenteId = auth.currentUser?.uid
    val uid: String? get() = utenteId
    val temSessao = utenteId != null

    val registo = utenteId?.let(repositorio::observar)?.catch {
        emit(RegistoAlertas(erro = "Não foi possível carregar os alertas. Volte a abrir o ecrã para tentar novamente."))
    } ?: flowOf(RegistoAlertas())

    suspend fun atualizarPreferencias(notificacoesAtivas: Boolean, alertasPendentes: Boolean) {
        repositorio.atualizarPreferencias(sessaoAtual(), notificacoesAtivas, alertasPendentes)
    }

    suspend fun marcarComoLida(id: String) {
        repositorio.marcarComoLida(sessaoAtual(), id)
    }

    suspend fun marcarTodasComoLidas() {
        repositorio.marcarTodasComoLidas(sessaoAtual())
    }

    suspend fun apagar(id: String) {
        repositorio.apagar(sessaoAtual(), id)
    }

    suspend fun apagarTodas() {
        repositorio.apagarTodas(sessaoAtual())
    }

    private fun sessaoAtual(): String {
        check(utenteId != null && auth.currentUser?.uid == utenteId)
        return utenteId
    }
}
