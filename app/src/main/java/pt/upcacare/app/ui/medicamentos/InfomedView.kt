package pt.upcacare.app.ui.medicamentos

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import kotlin.coroutines.resume

private const val INFOMED_URL = "https://extranet.infarmed.pt/INFOMED-fo/"
private const val PESQUISA_PATH = "/INFOMED-fo/pesquisa-avancada.xhtml"
private const val DETALHES_PATH = "/INFOMED-fo/detalhes-medicamento.xhtml"
private const val PESQUISA_URL = "https://extranet.infarmed.pt$PESQUISA_PATH"

private data class ApresentacaoInfomed(
    val nome: String,
    val dosagem: String,
    val principioAtivo: String,
    val forma: String
) {
    val valida: Boolean
        get() = nome.length in 1..160 && dosagem.length in 1..120 &&
            principioAtivo.length in 1..160 && forma.length <= 160
}

private suspend fun WebView.lerResultadoInfomed(
    campoId: String,
    termo: String,
    porNome: Boolean
): String =
    suspendCancellableCoroutine { continuation ->
        evaluateJavascript(
            """
            (() => {
                if (location.origin !== 'https://extranet.infarmed.pt' ||
                    location.pathname.split(';')[0] !== '/INFOMED-fo/pesquisa-avancada.xhtml') return null;
                const busca = window.__upcaCareBusca;
                const corpo = document.getElementById('mainForm:dt-medicamentos_data');
                const campo = document.getElementById(${JSONObject.quote(campoId)});
                const termo = ${JSONObject.quote(termo)};
                const porNome = $porNome;
                // A pesquisa é AJAX: aguarda a tabela correspondente ao termo submetido.
                if (!busca || busca.termo !== termo || busca.campoId !== campo?.id || !corpo ||
                    corpo === busca.corpoAnterior || campo?.value !== termo) return null;
                const pagina = document.getElementById('mainForm:dt-medicamentos_paginator_bottom');
                const contagem = pagina?.querySelector('.ui-paginator-current')?.textContent || '';
                const totalTexto = contagem.match(/total de\s+(\d+)\s+registos?/i);
                if (!totalTexto) return null;
                const total = Number(totalTexto[1]);
                if (!total || (!porNome && total !== 1)) return { estado: 'semCorrespondencia' };

                const linhas = Array.from(corpo.querySelectorAll('tr[data-ri]'));
                if (linhas.length !== total) {
                    const tamanho = pagina?.querySelector('select.ui-paginator-rpp-options');
                    if (!porNome || total > 100 || !tamanho) return { estado: 'semCorrespondencia' };
                    if (!busca.expandiuPagina) {
                        busca.expandiuPagina = true;
                        busca.corpoAnterior = corpo;
                        tamanho.value = '100';
                        tamanho.dispatchEvent(new Event('change', {bubbles: true}));
                    }
                    return null;
                }

                const tabela = document.getElementById('mainForm:dt-medicamentos');
                const cabecalhos = Array.from(tabela?.querySelectorAll('thead th') || []);
                const normalizar = texto => texto.normalize('NFD')
                    .replace(/[\u0300-\u036f]/g, '').replace(/\s+/g, ' ').trim().toLowerCase();
                const medicamentos = [];
                for (const linha of linhas) {
                    const nome = linha.querySelector('a[id$=":linkNome"]')?.textContent.trim() || '';
                    if (!nome) return null;
                    if (porNome && normalizar(nome) !== normalizar(termo)) continue;
                    const valor = sufixo => {
                        const indice = cabecalhos.findIndex(cabecalho => cabecalho.id.endsWith(sufixo));
                        return linha.cells[indice]?.textContent.trim() || '';
                    };
                    const principioAtivo = valor(':dciMedSort');
                    const dosagem = valor(':dosSort');
                    const forma = valor(':ffSort');
                    if (!principioAtivo || !dosagem) return null;
                    medicamentos.push({ nome, dosagem, principioAtivo, forma });
                }

                if (!medicamentos.length) return { estado: 'semCorrespondencia' };
                return { estado: 'encontrado', medicamentos };
            })()
            """.trimIndent()
        ) { resposta ->
            if (continuation.isActive) continuation.resume(resposta)
        }
    }

private fun paginaInfomed(url: String): String? {
    val uri = Uri.parse(url)
    return uri.path?.substringBefore(';').takeIf {
        uri.scheme == "https" && uri.host == "extranet.infarmed.pt" && (uri.port == -1 || uri.port == 443)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InfomedView(
    registo: String?,
    nomePesquisa: String? = null,
    onUsarMedicamento: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }

    val numeroRegisto = registo?.takeIf { it.matches(Regex("[0-9]{7}")) }
    val nomeSelecionado = nomePesquisa?.trim()?.takeIf { it.length in 1..160 }
    val termoPesquisa = numeroRegisto ?: nomeSelecionado
    val porNome = numeroRegisto == null && nomeSelecionado != null
    val campoPesquisa = if (porNome) "mainForm:medicamento_input" else "mainForm:numero-registro"
    val destino = if (termoPesquisa == null) INFOMED_URL else PESQUISA_URL
    var pendente by remember(termoPesquisa) { mutableStateOf(termoPesquisa) }
    var consultaManual by remember { mutableStateOf(false) }
    var importacaoAutomatica by remember(termoPesquisa) { mutableStateOf(termoPesquisa != null) }
    var pesquisaSubmetida by remember(termoPesquisa) { mutableStateOf(false) }
    var apresentacoes by remember(termoPesquisa) { mutableStateOf<List<ApresentacaoInfomed>>(emptyList()) }

    LaunchedEffect(webView, termoPesquisa, importacaoAutomatica) {
        val view = webView ?: return@LaunchedEffect
        val termo = termoPesquisa ?: return@LaunchedEffect
        if (!importacaoAutomatica) return@LaunchedEffect

        repeat(80) {
            delay(250)
            if (webView !== view || loadFailed) return@LaunchedEffect
            if (!pesquisaSubmetida) return@repeat
            val resposta = view.lerResultadoInfomed(campoPesquisa, termo, porNome)
            val dados = runCatching { JSONObject(resposta) }.getOrNull()
            if (dados?.optString("estado") == "semCorrespondencia") {
                importacaoAutomatica = false
                consultaManual = true
                return@LaunchedEffect
            }
            if (dados?.optString("estado") == "encontrado") {
                val medicamentos = dados.optJSONArray("medicamentos") ?: return@repeat
                val opcoes = (0 until medicamentos.length()).mapNotNull { indice ->
                    medicamentos.optJSONObject(indice)?.let {
                        ApresentacaoInfomed(
                            nome = it.optString("nome"),
                            dosagem = it.optString("dosagem"),
                            principioAtivo = it.optString("principioAtivo"),
                            forma = it.optString("forma")
                        )
                    }
                }
                if (opcoes.isEmpty() || opcoes.size != medicamentos.length() ||
                    opcoes.any { !it.valida }) return@repeat
                val distintas = opcoes.distinctBy {
                    listOf(it.nome.lowercase(), it.dosagem, it.principioAtivo, it.forma)
                }
                val unica = distintas.singleOrNull()
                if (unica != null) {
                    importacaoAutomatica = false
                    onUsarMedicamento(unica.nome, unica.dosagem, unica.principioAtivo)
                    return@LaunchedEffect
                }
                if (porNome) {
                    apresentacoes = distintas
                    importacaoAutomatica = false
                    return@LaunchedEffect
                }
            }
        }

        // Se a estrutura do portal mudar, continua a permitir a consulta da ficha no INFOMED.
        importacaoAutomatica = false
        consultaManual = true
    }
    var emDetalhes by remember { mutableStateOf(false) }
    var erroImportacao by remember { mutableStateOf(false) }

    fun openInBrowser(uri: Uri) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Não foi possível abrir o navegador.", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = canGoBack && apresentacoes.isEmpty()) {
        webView?.goBack()
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (consultaManual && termoPesquisa != null) {
            SelectionContainer(modifier = Modifier.padding(12.dp)) {
                val pesquisa = if (porNome) "o medicamento $termoPesquisa" else "o número de registo $termoPesquisa"
                Text("Não foi possível preencher automaticamente. Consulte $pesquisa.")
            }
        }
        if (emDetalhes) {
            Button(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                onClick = {
                    val view = webView ?: return@Button
                    val pagina = view.url ?: return@Button
                    if (paginaInfomed(pagina) != DETALHES_PATH) return@Button
                    // shortcut: lê os campos visíveis da ficha; se o portal mudar, o registo manual continua disponível.
                    view.evaluateJavascript("""
(() => {
    if (location.origin !== 'https://extranet.infarmed.pt' ||
        location.pathname.split(';')[0] !== '/INFOMED-fo/detalhes-medicamento.xhtml') return null;
    const linhas = document.body.innerText.split('\n').map(linha => linha.trim()).filter(Boolean);
    const valor = rotulo => {
        const posicao = linhas.findIndex(linha => linha.startsWith(rotulo));
        if (posicao < 0) return '';
        return linhas[posicao].slice(rotulo.length).trim() || linhas[posicao + 1] || '';
    };
    return {
        nome: valor('Nome do Medicamento:'),
        dosagem: valor('Dosagem:'),
        principioAtivo: valor('Substância Ativa/DCI:') || valor('Substância Ativa:')
    };
})()
                    """.trimIndent()) { resposta ->
                        if (webView !== view || view.url != pagina) return@evaluateJavascript
                        val dados = runCatching { JSONObject(resposta) }.getOrNull()
                        val nome = dados?.optString("nome")?.takeIf { it.isNotBlank() && it.length <= 160 }
                        if (nome == null) {
                            erroImportacao = true
                        } else {
                            onUsarMedicamento(
                                nome,
                                dados.optString("dosagem").take(120),
                                dados.optString("principioAtivo").take(160)
                            )
                        }
                    }
                }
            ) { Text("Usar este medicamento") }
            if (erroImportacao) {
                Text("Volte ao registo e introduza o nome da ficha.", Modifier.padding(12.dp))
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        // O formulário de pesquisa do INFOMED requer JavaScript.
                        settings.javaScriptEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest
                            ): Boolean {
                                val uri = request.url
                                if (uri.scheme != "https") return true
                                if (uri.host == "extranet.infarmed.pt" && (uri.port == -1 || uri.port == 443)) {
                                    return false
                                }
                                if (request.isForMainFrame && request.hasGesture()) openInBrowser(uri)
                                return true
                            }

                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                loading = true
                                loadFailed = false
                                emDetalhes = false
                                erroImportacao = false
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                if (view.url != url) return
                                loading = false
                                canGoBack = view.canGoBack()
                                val pagina = paginaInfomed(url)
                                emDetalhes = pagina == DETALHES_PATH && !loadFailed
                                val termo = pendente ?: return
                                if (loadFailed) return
                                pendente = null
                                if (pagina != PESQUISA_PATH) {
                                    importacaoAutomatica = false
                                    consultaManual = true
                                    return
                                }
                                // shortcut: usa o formulário público; se os campos mudarem, mostra o número para pesquisa manual.
                                view.evaluateJavascript("""
    (() => {
        if (location.origin !== 'https://extranet.infarmed.pt' ||
            location.pathname.split(';')[0] !== '/INFOMED-fo/pesquisa-avancada.xhtml') return false;
        const campo = document.getElementById(${JSONObject.quote(campoPesquisa)});
        const pesquisar = document.getElementById('mainForm:btnDoSearch');
        if (!campo || !pesquisar || pesquisar.disabled) return false;
        const termo = ${JSONObject.quote(termo)};
        campo.value = termo;
        window.__upcaCareBusca = {
            termo: termo,
            campoId: campo.id,
            corpoAnterior: document.getElementById('mainForm:dt-medicamentos_data'),
            expandiuPagina: false
        };
        pesquisar.click();
        return true;
    })()
                                """.trimIndent()) { resultado ->
                                    if (webView !== view || view.url != url) return@evaluateJavascript
                                    pesquisaSubmetida = resultado == "true"
                                    if (!pesquisaSubmetida) {
                                        importacaoAutomatica = false
                                        consultaManual = true
                                    }
                                }
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError
                            ) {
                                if (request.isForMainFrame) {
                                    loadFailed = true
                                    loading = false
                                    importacaoAutomatica = false
                                    pesquisaSubmetida = false
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView,
                                request: WebResourceRequest,
                                errorResponse: WebResourceResponse
                            ) {
                                if (request.isForMainFrame) {
                                    loadFailed = true
                                    loading = false
                                    importacaoAutomatica = false
                                    pesquisaSubmetida = false
                                }
                            }
                        }
                        setDownloadListener { url, _, _, _, _ ->
                            val uri = Uri.parse(url)
                            if (uri.scheme == "https") openInBrowser(uri)
                        }
                        webView = this
                        loadUrl(destino)
                    }
                },
                update = {
                    it.visibility = if (!loadFailed && !importacaoAutomatica && apresentacoes.isEmpty()) View.VISIBLE else View.INVISIBLE
                },
                onRelease = {
                    if (webView === it) webView = null
                    it.destroy()
                }
            )

            if (apresentacoes.isNotEmpty() && !loadFailed) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Escolha a apresentação de $nomeSelecionado", style = MaterialTheme.typography.titleMedium)
                    apresentacoes.forEach { apresentacao ->
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onUsarMedicamento(
                                    apresentacao.nome,
                                    apresentacao.dosagem,
                                    apresentacao.principioAtivo
                                )
                            }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text("${apresentacao.dosagem} · ${apresentacao.forma}")
                                Text(apresentacao.principioAtivo, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            } else if (importacaoAutomatica && !loadFailed) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text("A identificar medicamento...")
                }
            } else if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                )
            }

            if (loadFailed) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Não foi possível carregar a pesquisa do INFOMED.",
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = {
                        loading = true
                        loadFailed = false
                        pendente = termoPesquisa
                        consultaManual = false
                        pesquisaSubmetida = false
                        apresentacoes = emptyList()
                        importacaoAutomatica = termoPesquisa != null
                        webView?.loadUrl(destino)
                    }) {
                        Text("Tentar novamente")
                    }
                    TextButton(onClick = { openInBrowser(Uri.parse(destino)) }) {
                        Text("Abrir INFOMED no navegador")
                    }
                }
            }
        }
    }
}
