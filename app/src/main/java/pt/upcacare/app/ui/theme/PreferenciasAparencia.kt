package pt.upcacare.app.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ModoTema(val rotulo: String) {
    SISTEMA("Sistema"),
    CLARO("Claro"),
    ESCURO("Escuro")
}

enum class EscalaTexto(val rotulo: String, val multiplicador: Float) {
    NORMAL("Normal", 1.0f),
    GRANDE("Grande", 1.15f),
    MUITO_GRANDE("Muito grande", 1.30f)
}

data class ConfiguracaoAparencia(
    val modoTema: ModoTema = ModoTema.SISTEMA,
    val escalaTexto: EscalaTexto = EscalaTexto.NORMAL
)

internal fun lerModoTema(valor: String?): ModoTema =
    ModoTema.entries.firstOrNull { it.name == valor } ?: ModoTema.SISTEMA

internal fun lerEscalaTexto(valor: String?): EscalaTexto =
    EscalaTexto.entries.firstOrNull { it.name == valor } ?: EscalaTexto.NORMAL

object PreferenciasAparencia {
    private const val PREFS = "aparencia_app"
    private const val CHAVE_TEMA = "modo_tema"
    private const val CHAVE_ESCALA = "escala_texto"

    private var inicializado = false
    private val _configuracao = MutableStateFlow(ConfiguracaoAparencia())
    val configuracao: StateFlow<ConfiguracaoAparencia> = _configuracao.asStateFlow()

    fun iniciar(context: Context) {
        if (inicializado) return
        inicializado = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _configuracao.value = ConfiguracaoAparencia(
            modoTema = lerModoTema(prefs.getString(CHAVE_TEMA, null)),
            escalaTexto = lerEscalaTexto(prefs.getString(CHAVE_ESCALA, null))
        )
    }

    fun definirModoTema(context: Context, modo: ModoTema) {
        inicializado = true
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(CHAVE_TEMA, modo.name)
            .apply()
        _configuracao.value = _configuracao.value.copy(modoTema = modo)
    }

    fun definirEscalaTexto(context: Context, escala: EscalaTexto) {
        inicializado = true
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(CHAVE_ESCALA, escala.name)
            .apply()
        _configuracao.value = _configuracao.value.copy(escalaTexto = escala)
    }
}
