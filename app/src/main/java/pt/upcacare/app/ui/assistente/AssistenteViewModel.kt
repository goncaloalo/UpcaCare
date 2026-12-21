package pt.upcacare.app.ui.assistente

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.repositories.ExameRepository
import pt.upcacare.app.repositories.MedicamentosRepository
import pt.upcacare.app.repositories.NotificacoesRepository
import pt.upcacare.app.ui.stock.ReceitasRepository
import pt.upcacare.app.ui.stock.StockRepository
import java.util.UUID
import javax.inject.Inject

data class MensagemAssistente(
    val id: String = UUID.randomUUID().toString(),
    val doUtilizador: Boolean,
    val texto: String,
    val atalho: AtalhoAssistente? = null
)

@HiltViewModel
class AssistenteViewModel @Inject constructor(
    medicamentosRepository: MedicamentosRepository,
    exameRepository: ExameRepository,
    notificacoesRepository: NotificacoesRepository,
    stockRepository: StockRepository,
    receitasRepository: ReceitasRepository,
    db: FirebaseFirestore,
    auth: FirebaseAuth
) : ViewModel() {
    private val uid = auth.currentUser?.uid

    private val dadosBase = if (uid == null) {
        MutableStateFlow(DadosAssistente(aCarregar = false, erro = "Inicie sessão para consultar os seus dados."))
    } else {
        combine(
            medicamentosRepository.observar(uid),
            exameRepository.observarExames(uid),
            notificacoesRepository.observar(uid),
            stockRepository.observar(uid).catch { emit(emptyList()) },
            receitasRepository.observar(uid).catch { emit(emptyList()) }
        ) { registo, exames, alertas, stock, receitas ->
            DadosAssistente(
                medicamentos = registo.medicamentos,
                tomas = registo.tomas,
                exames = exames,
                alertas = alertas.alertas,
                stock = stock,
                receitas = receitas,
                aCarregar = false
            )
        }.catch {
            emit(DadosAssistente(aCarregar = false, erro = "Verifique a ligação e tente novamente."))
        }
    }

    private val nomeFlow = if (uid == null) {
        MutableStateFlow<String?>(null)
    } else {
        flow {
            emit(
                db.collection("users").document(uid).get().await()
                    .getString("nome")?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() }
            )
        }.catch { emit(null) }
    }

    val dados: StateFlow<DadosAssistente> = combine(
        dadosBase,
        nomeFlow.onStart { emit(null) }
    ) { base, nome ->
        base.copy(nome = nome)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DadosAssistente())

    private val _mensagens = MutableStateFlow(
        listOf(MensagemAssistente(doUtilizador = false, texto = mensagemBoasVindas(null)))
    )
    val mensagens: StateFlow<List<MensagemAssistente>> = _mensagens.asStateFlow()

    fun enviar(perguntaRaw: String) {
        val pergunta = perguntaRaw.trim()
        if (pergunta.isEmpty()) return
        val resposta = responderPergunta(pergunta, dados.value)
        _mensagens.update { lista ->
            lista +
                MensagemAssistente(doUtilizador = true, texto = pergunta) +
                MensagemAssistente(doUtilizador = false, texto = resposta.texto, atalho = resposta.atalho)
        }
    }

    fun limpar() {
        _mensagens.value = listOf(
            MensagemAssistente(doUtilizador = false, texto = mensagemBoasVindas(dados.value.nome))
        )
    }
}
