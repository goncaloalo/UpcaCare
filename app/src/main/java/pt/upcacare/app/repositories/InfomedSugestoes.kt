package pt.upcacare.app.repositories

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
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
private const val INFOMED_PESQUISA_URL = "$INFOMED_ORIGIN${INFOMED_PATH_PREFIX}pesquisa-avancada.xhtml"
private const val TABELA_MEDICAMENTOS = "mainForm:dt-medicamentos"
private const val BOTAO_PESQUISA = "mainForm:btnDoSearch"
private const val RESULTADOS_POR_PAGINA = 100
private val TOTAL_REGISTOS_REGEX = Regex("""total de\s+(\d+)\s+registos?""", RegexOption.IGNORE_CASE)

data class ApresentacaoInfomed(
    val nome: String,
    val dosagem: String,
    val principioAtivo: String,
    val forma: String
)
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

    /**
     * Pesquisa o formulário oficial e devolve todas as apresentações do nome exato
     * ou a apresentação identificada pelo CNP.
     */
    suspend fun consultarApresentacoes(termo: String, porRegisto: Boolean): List<ApresentacaoInfomed> =
        withContext(Dispatchers.IO) {
            val consulta = termo.trim()
            require(if (porRegisto) consulta.matches(Regex("[0-9]{7}")) else consulta.length in 3..160)
            val cookies = CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER)
            val html = pedidoPesquisaInfomed(INFOMED_PESQUISA_URL, cookies)
            val documento = Jsoup.parse(html, INFOMED_PESQUISA_URL)
            val formulario = documento.getElementById("mainForm")
                ?: throw IOException("Formulário INFOMED indisponível.")
            val sessao = formulario.absUrl("action").takeIf { it.isNotBlank() }
                ?: throw IOException("Destino do formulário INFOMED ausente.")
            val parametros = parametrosFormularioInfomed(formulario)
            val estado = parametros["javax.faces.ViewState"]
            if (estado.isNullOrBlank()) throw IOException("Sessão INFOMED indisponível.")

            parametros.putAll(
                mapOf(
                    "javax.faces.partial.ajax" to "true",
                    "javax.faces.source" to BOTAO_PESQUISA,
                    "javax.faces.partial.execute" to "mainForm:pnlCriterios $BOTAO_PESQUISA",
                    "javax.faces.partial.render" to
                        "messages minLenghtMessage $TABELA_MEDICAMENTOS mainForm:dg-medicamentos " +
                        "mainForm:dciMessage mainForm:nomeMessage mainForm:taimMessage " +
                        "mainForm:numProcessoMessage mainForm:nrRegistoMessage mainForm:cnpemMessage " +
                        "mainForm:chnmMessage mainForm:data-invertida-message",
                    BOTAO_PESQUISA to BOTAO_PESQUISA,
                    "mainForm" to "mainForm",
                    "javax.faces.ViewState" to estado,
                    (if (porRegisto) "mainForm:numero-registro" else "mainForm:medicamento_input") to consulta
                )
            )

            val resposta = Jsoup.parse(pedidoPesquisaInfomed(sessao, cookies, parametros), "", Parser.xmlParser())
            val tabela = Jsoup.parseBodyFragment(conteudoAtualizacao(resposta, TABELA_MEDICAMENTOS))
                .getElementById(TABELA_MEDICAMENTOS)
                ?: throw IOException("Tabela de medicamentos INFOMED ausente.")
            val contagem = tabela.selectFirst(".ui-paginator-current")?.text().orEmpty()
            val total = TOTAL_REGISTOS_REGEX.find(contagem)?.groupValues?.get(1)?.toIntOrNull()
                ?: throw IOException("Contagem de resultados INFOMED indisponível.")
            if (total == 0 || (porRegisto && total != 1)) return@withContext emptyList()

            val cabecalhos = tabela.select("thead th").map { it.id() }
            val primeirasLinhas = tabela.select("tbody > tr[data-ri]")
            if (primeirasLinhas.size > total) throw IOException("Contagem de medicamentos inesperada.")
            val linhas = if (primeirasLinhas.size == total) {
                primeirasLinhas.toList()
            } else {
                val encontradas = mutableListOf<Element>()
                var viewState = conteudoEstadoInfomed(resposta)
                for (primeiro in 0 until total step RESULTADOS_POR_PAGINA) {
                    currentCoroutineContext().ensureActive()
                    val pagina = mapOf(
                        "javax.faces.partial.ajax" to "true",
                        "javax.faces.source" to TABELA_MEDICAMENTOS,
                        "javax.faces.partial.execute" to TABELA_MEDICAMENTOS,
                        "javax.faces.partial.render" to TABELA_MEDICAMENTOS,
                        TABELA_MEDICAMENTOS to TABELA_MEDICAMENTOS,
                        "${TABELA_MEDICAMENTOS}_pagination" to "true",
                        "${TABELA_MEDICAMENTOS}_first" to primeiro.toString(),
                        "${TABELA_MEDICAMENTOS}_rows" to RESULTADOS_POR_PAGINA.toString(),
                        "${TABELA_MEDICAMENTOS}_encodeFeature" to "true",
                        "${TABELA_MEDICAMENTOS}_rppDD" to RESULTADOS_POR_PAGINA.toString(),
                        "mainForm" to "mainForm",
                        "javax.faces.ViewState" to viewState
                    )
                    val respostaPagina = Jsoup.parse(
                        pedidoPesquisaInfomed(sessao, cookies, pagina), "", Parser.xmlParser()
                    )
                    val htmlLinhas = conteudoAtualizacao(respostaPagina, TABELA_MEDICAMENTOS)
                    val linhasPagina = Jsoup.parseBodyFragment("<table><tbody>$htmlLinhas</tbody></table>")
                        .select("tr[data-ri]")
                    if (linhasPagina.size != minOf(RESULTADOS_POR_PAGINA, total - primeiro)) {
                        throw IOException("Página INFOMED incompleta.")
                    }
                    encontradas.addAll(linhasPagina)
                    viewState = conteudoEstadoInfomed(respostaPagina)
                }
                encontradas
            }

            val apresentacoes = linhas.map { linha ->
                val nome = linha.selectFirst("a[id$=\":linkNome\"]")?.text()?.trim().orEmpty()
                fun coluna(sufixo: String): String {
                    val indice = cabecalhos.indexOfFirst { it.endsWith(sufixo) }
                    return linha.children().getOrNull(indice)?.text()?.trim().orEmpty()
                }
                ApresentacaoInfomed(
                    nome = nome,
                    dosagem = coluna(":dosSort"),
                    principioAtivo = coluna(":dciMedSort"),
                    forma = coluna(":ffSort")
                )
            }.filter {
                porRegisto || normalizarTexto(it.nome).replace(Regex("\\s+"), " ") ==
                    normalizarTexto(consulta).replace(Regex("\\s+"), " ")
            }

            if (apresentacoes.any {
                    it.nome.length !in 1..160 || it.dosagem.length !in 1..120 ||
                        it.principioAtivo.length !in 1..160 || it.forma.length > 160
                }) {
                throw IOException("Dados incompletos na apresentação INFOMED.")
            }
            apresentacoes.distinctBy {
                listOf(normalizarTexto(it.nome), it.dosagem, it.principioAtivo, it.forma)
            }
        }

    private fun parametrosFormularioInfomed(formulario: Element): MutableMap<String, String> {
        val parametros = mutableMapOf<String, String>()
        formulario.select("input[name], select[name], textarea[name]").forEach { campo ->
            val tipo = campo.attr("type")
            if (!campo.hasAttr("disabled") && tipo !in listOf("submit", "button", "reset", "file") &&
                (tipo !in listOf("checkbox", "radio") || campo.hasAttr("checked"))) {
                parametros[campo.attr("name")] = campo.`val`()
            }
        }
        return parametros
    }

    private fun pedidoPesquisaInfomed(
        url: String,
        cookies: CookieManager,
        parametros: Map<String, String>? = null
    ): String {
        val conn = abrirLigacao(url, cookies)
        try {
            if (parametros != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                conn.setRequestProperty("Faces-Request", "partial/ajax")
                conn.setRequestProperty("X-Requested-With", "XMLHttpRequest")
                val corpo = parametros.entries.joinToString("&") { (chave, valor) ->
                    "${URLEncoder.encode(chave, "UTF-8")}=${URLEncoder.encode(valor, "UTF-8")}"
                }
                conn.outputStream.use { it.write(corpo.toByteArray(Charsets.UTF_8)) }
            } else {
                conn.requestMethod = "GET"
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("INFOMED devolveu HTTP ${conn.responseCode}.")
            }
            guardarCookies(cookies, conn)
            return lerTexto(conn)
        } finally {
            conn.disconnect()
        }
    }

    private fun conteudoAtualizacao(resposta: Element, id: String): String =
        resposta.select("update").firstOrNull { it.id() == id }
            ?.childNodes()?.filterIsInstance<TextNode>()?.joinToString("") { it.wholeText }
            ?: throw IOException("Resposta INFOMED incompleta.")

    private fun conteudoEstadoInfomed(resposta: Element): String =
        resposta.select("update").firstOrNull { it.id().contains("javax.faces.ViewState") }
            ?.text()?.takeIf { it.isNotBlank() }
            ?: throw IOException("Sessão INFOMED expirada.")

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
