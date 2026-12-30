package pt.upcacare.app.ui.home

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.EstadoRegistoToma
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.NotificacoesRepository
import pt.upcacare.app.repositories.RegistoTomaPendente
import pt.upcacare.app.repositories.TomaAcoes
import pt.upcacare.app.ui.calendario.chaveDoDia
import pt.upcacare.app.ui.cronic.DoencasCronicasRepository
import pt.upcacare.app.ui.cronic.feitaHoje
import pt.upcacare.app.ui.cronic.medicoesParaDoencas
import pt.upcacare.app.ui.cronic.nomesDoencasCronicas
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.SinaisVitaisRepository
import pt.upcacare.app.ui.sinais.TipoSinalVital
import java.util.Date
import javax.inject.Inject

data class TomaDeHoje(
    val id: String,
    val medicamentoId: String,
    val hora: Long,
    val nome: String,
    val estado: String,
    val adiada: Boolean = false
)

data class MedicaoCronicaDeHoje(
    val tipo: TipoSinalVital,
    val ultimoRegistoHoje: RegistoSinalVital? = null
)

data class HomeState(
    val nome: String? = null,
    val tomasHoje: List<TomaDeHoje> = emptyList(),
    val proximosExames: List<Exame> = emptyList(),
    val alertasPorLer: Int = 0,
    val doencasCronicas: List<String> = emptyList(),
    val medicoesCronicasHoje: List<MedicaoCronicaDeHoje> = emptyList(),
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
    doencasCronicasRepository: DoencasCronicasRepository,
    sinaisVitaisRepository: SinaisVitaisRepository,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    private val uid = auth.currentUser?.uid

    val estado: StateFlow<HomeState> = (
        if (uid == null) {
            MutableStateFlow(HomeState(aCarregar = false))
        } else {
            val baseFlow = combine(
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
                        .map { TomaDeHoje(it.id, it.medicamentoId, it.prevista!!, nomes.getValue(it.medicamentoId), it.estado, it.adiada) }
                        .sortedBy { it.hora },
                    proximosExames = exames
                        .filter { (it.dataHora?.toDate()?.time ?: 0L) >= agora && it.estado == "agendado" }
                        .take(3),
                    alertasPorLer = alertas.alertas.count { !it.lida },
                    aCarregar = false
                )
            }
            combine(
                baseFlow,
                doencasCronicasRepository.observar(uid).catch { emit(emptyList()) },
                sinaisVitaisRepository.observar(uid).catch { emit(emptyList()) }
            ) { base, doencasIds, sinais ->
                val agora = System.currentTimeMillis()
                val medicoesHoje = medicoesParaDoencas(doencasIds).map { tipo ->
                    val ultimoHoje = sinais
                        .filter { it.tipo == tipo && feitaHoje(it, agora) }
                        .maxByOrNull { it.dataHora }
                    MedicaoCronicaDeHoje(tipo = tipo, ultimoRegistoHoje = ultimoHoje)
                }
                base.copy(
                    doencasCronicas = nomesDoencasCronicas(doencasIds),
                    medicoesCronicasHoje = medicoesHoje
                )
            }.catch {
                emit(HomeState(aCarregar = false, erro = "Não foi possível carregar os dados."))
            }
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    suspend fun atualizarEstadoToma(toma: TomaDeHoje, realizada: Boolean) {
        val utente = sessaoAtual()
        // Tomas ainda pendentes usam a fila offline do WorkManager, tal como em Medicamentos e nas notificações.
        if (toma.estado == "pendente") {
            RegistoTomaPendente.guardar(
                context = context,
                uid = utente,
                tomaPendenteId = toma.id,
                estado = if (realizada) EstadoRegistoToma.REALIZADA else EstadoRegistoToma.NAO_REALIZADA,
                medicamentoId = toma.medicamentoId
            )
            return
        }
        val novoEstado = if (realizada) "realizada" else "nao_realizada"
        val user = db.collection("users").document(utente)
        val tomaRef = user.collection("tomas").document(toma.id)
        val medRef = user.collection("medicamentos").document(toma.medicamentoId)
        val agora = Timestamp.now()

        db.runTransaction { transacao ->
            val atual = transacao.get(tomaRef)
            val estadoAtual = atual.getString("estado")
            val prevista = atual.getTimestamp("dataHoraPrevista")?.toDate()?.time
            val passadoPendente = estadoAtual == "pendente" && prevista != null && prevista < System.currentTimeMillis()
            val adiadaPendente = estadoAtual == "pendente" && atual.getTimestamp("dataHoraOriginal") != null
            check(atual.exists() && (estadoAtual == "realizada" || estadoAtual == "nao_realizada" || passadoPendente || adiadaPendente))
            val med = transacao.get(medRef)
            check(med.exists() && med.getString("estado") != "removido")

            transacao.update(
                tomaRef,
                mapOf(
                    "estado" to novoEstado,
                    "dataHoraRealizada" to if (realizada) agora else null,
                    "adiadaAte" to FieldValue.delete()
                )
            )
            transacao.update(medRef, "revisaoTomas", FieldValue.increment(1L))
            transacao.set(
                user.collection("auditoria").document(),
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to if (realizada) "toma confirmada" else "toma não realizada",
                    "entidade" to "tomas",
                    "idEntidade" to toma.id
                )
            )
            Unit
        }.await()

        RegistoTomaPendente.cancelarTrabalho(context, utente, toma.id)
        NotificationManagerCompat.from(context).cancel(TomaAcoes.idNotificacao(toma.id))
    }

    suspend fun adiarToma(toma: TomaDeHoje, minutos: Int) {
        require(TomaAcoes.OPCOES_ADIAR.any { it.first == minutos })
        adiarTomaAte(
            toma = toma,
            instanteMillis = System.currentTimeMillis() + minutos * 60_000L,
            acaoAuditoria = "toma adiada $minutos min"
        )
    }

    suspend fun adiarTomaParaHora(toma: TomaDeHoje, hora: Int, minuto: Int) {
        val horaTexto = String.format(java.util.Locale.ROOT, "%02d:%02d", hora.coerceIn(0, 23), minuto.coerceIn(0, 59))
        adiarTomaAte(
            toma = toma,
            instanteMillis = TomaAcoes.proximoInstanteParaHora(hora, minuto),
            acaoAuditoria = "toma adiada até $horaTexto"
        )
    }

    private suspend fun adiarTomaAte(toma: TomaDeHoje, instanteMillis: Long, acaoAuditoria: String) {
        val utente = sessaoAtual()
        val user = db.collection("users").document(utente)
        val tomaRef = user.collection("tomas").document(toma.id)
        val medRef = user.collection("medicamentos").document(toma.medicamentoId)
        val ate = Timestamp(Date(instanteMillis))

        db.runTransaction { transacao ->
            val atual = transacao.get(tomaRef)
            val estadoAtual = atual.getString("estado")
            val prevista = atual.getTimestamp("dataHoraPrevista")?.toDate()?.time
            val passadoPendente = estadoAtual == "pendente" && prevista != null && prevista < System.currentTimeMillis()
            val adiadaPendente = estadoAtual == "pendente" && atual.getTimestamp("dataHoraOriginal") != null
            check(atual.exists() && (estadoAtual == "realizada" || estadoAtual == "nao_realizada" || passadoPendente || adiadaPendente))
            val med = transacao.get(medRef)
            check(med.exists() && med.getString("estado") != "removido")

            val campos = mutableMapOf<String, Any>(
                "estado" to "pendente",
                "dataHoraPrevista" to ate,
                "dataHoraRealizada" to FieldValue.delete(),
                "notificadaEm" to FieldValue.delete(),
                "alertaEm" to FieldValue.delete(),
                "adiadaAte" to FieldValue.delete()
            )
            if (atual.getTimestamp("dataHoraOriginal") == null) {
                atual.getTimestamp("dataHoraPrevista")?.let { campos["dataHoraOriginal"] = it }
            }
            transacao.update(tomaRef, campos)
            transacao.update(medRef, "revisaoTomas", FieldValue.increment(1L))
            transacao.set(
                user.collection("auditoria").document(),
                mapOf(
                    "dataHora" to FieldValue.serverTimestamp(),
                    "acao" to acaoAuditoria,
                    "entidade" to "tomas",
                    "idEntidade" to toma.id
                )
            )
            Unit
        }.await()

        RegistoTomaPendente.cancelarTrabalho(context, utente, toma.id)
        NotificationManagerCompat.from(context).cancel(TomaAcoes.idNotificacao(toma.id))
    }

    private fun sessaoAtual(): String {
        check(uid != null && auth.currentUser?.uid == uid)
        return uid
    }
}
