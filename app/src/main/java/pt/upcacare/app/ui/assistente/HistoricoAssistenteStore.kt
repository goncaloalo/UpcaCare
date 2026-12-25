package pt.upcacare.app.ui.assistente

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Mantém o histórico da conversa do Assistente em memória enquanto a aplicação
 * permanecer aberta (separado por conta e limpo ao terminar sessão).
 */
object HistoricoAssistenteStore {
    private var uidAtual: String? = null
    private val _mensagens = MutableStateFlow<List<MensagemAssistente>>(emptyList())
    val mensagens: StateFlow<List<MensagemAssistente>> = _mensagens.asStateFlow()

    @Synchronized
    fun garantirSessao(uid: String?, nome: String?) {
        if (uidAtual != uid || _mensagens.value.isEmpty()) {
            uidAtual = uid
            _mensagens.value = listOf(
                MensagemAssistente(doUtilizador = false, texto = mensagemBoasVindas(nome))
            )
        }
    }

    @Synchronized
    fun atualizarBoasVindasSeInicial(uid: String?, nome: String?) {
        if (uidAtual != uid || nome.isNullOrBlank()) return
        val atual = _mensagens.value
        if (atual.size == 1 && !atual[0].doUtilizador && !atual[0].geradaPorIa) {
            _mensagens.value = listOf(atual[0].copy(texto = mensagemBoasVindas(nome)))
        }
    }

    @Synchronized
    fun acrescentar(uid: String?, vararg novas: MensagemAssistente) {
        if (uidAtual != uid) {
            garantirSessao(uid, null)
        }
        _mensagens.update { it + novas }
    }

    @Synchronized
    fun limparPara(uid: String?, nome: String?) {
        uidAtual = uid
        _mensagens.value = listOf(
            MensagemAssistente(doUtilizador = false, texto = mensagemBoasVindas(nome))
        )
    }

    @Synchronized
    fun limpar() {
        uidAtual = null
        _mensagens.value = emptyList()
    }
}
