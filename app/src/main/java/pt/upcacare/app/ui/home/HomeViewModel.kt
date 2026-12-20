package pt.upcacare.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.NotificacoesRepository
import pt.upcacare.app.ui.calendario.chaveDoDia
import javax.inject.Inject

data class TomaDeHoje(val id: String, val hora: Long, val nome: String, val estado: String)

data class HomeState(
    val nome: String? = null,
    val tomasHoje: List<TomaDeHoje> = emptyList(),
    val proximosExames: List<Exame> = emptyList(),
    val alertasPorLer: Int = 0,
    val aCarregar: Boolean = true,
    val erro: String? = null
) {
    val tomasFeitas: Int get() = tomasHoje.count { it.estado == "realizada" }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    medicamentosRepository: MedicamentosRepository,
    exameRepository: ExameRepository,
    notificacoesRepository: NotificacoesRepository,
    db: FirebaseFirestore,
    auth: FirebaseAuth
) : ViewModel() {
    private val uid = auth.currentUser?.uid

    val estado: StateFlow<HomeState> = (
        if (uid == null) {
            MutableStateFlow(HomeState(aCarregar = false))
        } else {
            combine(
                medicamentosRepository.observar(uid),
                exameRepository.observarExames(uid),
                notificacoesRepository.observar(uid),
                flow {
                    emit(db.collection("users").document(uid).get().await().getString("nome"))
                }.catch { emit(null) }
            ) { registo, exames, alertas, nome ->
                val agora = System.currentTimeMillis()
                val hoje = chaveDoDia(agora)
                val nomes = registo.medicamentos.associate { it.id to it.nome }
                HomeState(
                    nome = nome?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() },
                    tomasHoje = registo.tomas
                        .filter { it.estado != "cancelada" && it.prevista != null && chaveDoDia(it.prevista) == hoje && nomes.containsKey(it.medicamentoId) }
                        .map { TomaDeHoje(it.id, it.prevista!!, nomes.getValue(it.medicamentoId), it.estado) }
                        .sortedBy { it.hora },
                    proximosExames = exames
                        .filter { (it.dataHora?.toDate()?.time ?: 0L) >= agora && it.estado == "agendado" }
                        .take(3),
                    alertasPorLer = alertas.alertas.count { !it.lida },
                    aCarregar = false
                )
            }.catch {
                emit(HomeState(aCarregar = false, erro = "Não foi possível carregar os dados."))
            }
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())
}
