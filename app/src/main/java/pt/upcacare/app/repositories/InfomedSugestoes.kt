package pt.upcacare.app.repositories

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private const val INFOMED_ORIGIN = "https://extranet.infarmed.pt"
private const val INFOMED_PATH_PREFIX = "/INFOMED-fo/"
private const val INFOMED_INDEX_URL = "$INFOMED_ORIGIN${INFOMED_PATH_PREFIX}index.xhtml"
private const val INFOMED_TIMEOUT_MS = 8000

internal data class SessaoFormularioInfomed(
    val actionPath: String,
    val viewState: String
)

private class SessaoInfomed(
    val actionUrl: String,
    val viewState: String,
    val cookies: CookieManager
)

@Singleton
class InfomedSugestoes @Inject constructor() {
    private val mutex = Mutex()
    private var sessaoAtual: SessaoInfomed? = null

    /**
     * Consulta o preenchimento automático público do INFOMED para [termo] (mínimo 3 caracteres).
     */
    suspend fun pesquisar(termo: String): List<String> {
        val limpo = termo.trim()
        if (limpo.length < 3) return emptyList()

        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val sessao = sessaoAtual ?: iniciarSessao().also { sessaoAtual = it }
                val primeiraResposta = consultarAutocomplete(sessao, limpo)
                val sugestoes = extrairSugestoesInfomed(primeiraResposta)
                if (sugestoes != null) {
                    return@withLock ordenarSugestoesInfomed(sugestoes, limpo)
                }

                // A sessão JSF pode ter expirado; renova uma vez e volta a tentar.
                sessaoAtual = null
                val novaSessao = iniciarSessao().also { sessaoAtual = it }
                val segundaResposta = consultarAutocomplete(novaSessao, limpo)
                val novasSugestoes = extrairSugestoesInfomed(segundaResposta)
                    ?: throw IOException("Resposta inesperada do INFOMED.")
                ordenarSugestoesInfomed(novasSugestoes, limpo)
            }
        }
    }

    private fun iniciarSessao(): SessaoInfomed {
        val cookies = CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER)
        val conn = abrirLigacao(INFOMED_INDEX_URL, cookies)
        try {
            conn.requestMethod = "GET"
            val codigo = conn.responseCode
            if (codigo != HttpURLConnection.HTTP_OK) {
                throw IOException("INFOMED devolveu HTTP $codigo ao iniciar sessão.")
            }
            guardarCookies(cookies, conn)
            val html = lerTexto(conn)
            val formulario = extrairSessaoInfomed(html)
                ?: throw IOException("Não foi possível ler o formulário do INFOMED.")
            return SessaoInfomed(
                actionUrl = "$INFOMED_ORIGIN${formulario.actionPath}",
                viewState = formulario.viewState,
                cookies = cookies
            )
        } catch (cancelamento: CancellationException) {
            throw cancelamento
        } finally {
            conn.disconnect()
        }
    }

    private fun consultarAutocomplete(sessao: SessaoInfomed, termo: String): String {
        val conn = abrirLigacao(sessao.actionUrl, sessao.cookies)
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            conn.setRequestProperty("Faces-Request", "partial/ajax")
            conn.setRequestProperty("X-Requested-With", "XMLHttpRequest")

            val corpo = listOf(
                "javax.faces.partial.ajax" to "true",
                "javax.faces.source" to "mainForm:acMinLength",
                "javax.faces.partial.execute" to "mainForm:acMinLength",
                "javax.faces.partial.render" to "mainForm:acMinLength",
                "mainForm:acMinLength" to "mainForm:acMinLength",
                "mainForm:acMinLength_query" to termo,
                "mainForm" to "mainForm",
                "mainForm:acMinLength_input" to termo,
                "mainForm:chkAutorizadoComercializado_input" to "on",
                "javax.faces.ViewState" to sessao.viewState
            ).joinToString("&") { (chave, valor) ->
                "${URLEncoder.encode(chave, "UTF-8")}=${URLEncoder.encode(valor, "UTF-8")}"
            }

            conn.outputStream.use { it.write(corpo.toByteArray(Charsets.UTF_8)) }
            val codigo = conn.responseCode
            if (codigo != HttpURLConnection.HTTP_OK) {
                throw IOException("INFOMED devolveu HTTP $codigo na pesquisa.")
            }
            guardarCookies(sessao.cookies, conn)
            return lerTexto(conn)
        } catch (cancelamento: CancellationException) {
            throw cancelamento
        } finally {
            conn.disconnect()
        }
    }

    private fun abrirLigacao(url: String, cookies: CookieManager): HttpURLConnection {
        val destino = URL(url)
        require(destino.protocol == "https" && destino.host == "extranet.infarmed.pt")
        val conn = (destino.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = INFOMED_TIMEOUT_MS
            readTimeout = INFOMED_TIMEOUT_MS
            setRequestProperty("User-Agent", "UpcaCare-Android")
        }
        val cabecalhoCookies = cookies.get(URI.create(url), emptyMap())["Cookie"]
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString("; ")
        if (cabecalhoCookies != null) {
            conn.setRequestProperty("Cookie", cabecalhoCookies)
        }
        return conn
    }

    private fun guardarCookies(cookies: CookieManager, conn: HttpURLConnection) {
        val cabecalhos = conn.headerFields.filterKeys { it != null }
        cookies.put(conn.url.toURI(), cabecalhos)
    }

    private fun lerTexto(conn: HttpURLConnection): String =
        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
}

private val FORM_MAIN_REGEX = Regex("""<form\b[^>]*id="mainForm"[^>]*>""", RegexOption.IGNORE_CASE)
private val ACTION_ATTR_REGEX = Regex("""\baction="([^"]+)"""", RegexOption.IGNORE_CASE)
private val VIEW_STATE_INPUT_REGEX = Regex("""<input\b[^>]*name="javax\.faces\.ViewState"[^>]*>""", RegexOption.IGNORE_CASE)
private val VALUE_ATTR_REGEX = Regex("""\bvalue="([^"]+)"""", RegexOption.IGNORE_CASE)
private val ITEM_VALUE_REGEX = Regex("""data-item-value="([^"]+)"""")
private val ENTITY_REGEX = Regex("""&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);""")
private val DIACRITICS_REGEX = Regex("""\p{M}+""")
private val WORD_SPLIT_REGEX = Regex("""[\s\-/+()]+""")

internal fun extrairSessaoInfomed(html: String): SessaoFormularioInfomed? {
    val formTag = FORM_MAIN_REGEX.find(html)?.value ?: return null
    val actionRaw = ACTION_ATTR_REGEX.find(formTag)?.groupValues?.get(1) ?: return null
    val action = descodificarEntidadesHtml(actionRaw).trim()
    if (!action.startsWith(INFOMED_PATH_PREFIX)) return null

    val inputTag = VIEW_STATE_INPUT_REGEX.find(html)?.value ?: return null
    val viewStateRaw = VALUE_ATTR_REGEX.find(inputTag)?.groupValues?.get(1) ?: return null
    val viewState = descodificarEntidadesHtml(viewStateRaw).trim()
    if (viewState.isBlank()) return null

    return SessaoFormularioInfomed(action, viewState)
}

internal fun extrairSugestoesInfomed(xml: String): List<String>? {
    if (xml.contains("<redirect", ignoreCase = true)) return null
    if (!xml.contains("""id="mainForm:acMinLength"""")) return null
    return ITEM_VALUE_REGEX.findAll(xml)
        .map { descodificarEntidadesHtml(it.groupValues[1]).trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .toList()
}

internal fun ordenarSugestoesInfomed(sugestoes: List<String>, termo: String): List<String> {
    val termoNorm = normalizarTexto(termo)
    if (termoNorm.isBlank()) return sugestoes
    return sugestoes.sortedWith(
        compareBy<String>(
            { item ->
                val norm = normalizarTexto(item)
                when {
                    norm.startsWith(termoNorm) -> 0
                    norm.split(WORD_SPLIT_REGEX).any { it.startsWith(termoNorm) } -> 1
                    else -> 2
                }
            },
            { normalizarTexto(it) }
        )
    )
}

private fun normalizarTexto(texto: String): String {
    val decomposto = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
    return DIACRITICS_REGEX.replace(decomposto, "").lowercase(Locale.ROOT)
}

internal fun descodificarEntidadesHtml(texto: String): String =
    ENTITY_REGEX.replace(texto) { match ->
        when (val codigo = match.groupValues[1]) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            else -> {
                val valor = when {
                    codigo.startsWith("#x", ignoreCase = true) -> codigo.drop(2).toIntOrNull(16)
                    codigo.startsWith("#") -> codigo.drop(1).toIntOrNull(10)
                    else -> null
                }
                if (valor != null && Character.isValidCodePoint(valor)) {
                    String(Character.toChars(valor))
                } else {
                    match.value
                }
            }
        }
    }
