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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import org.json.JSONObject

private const val INFOMED_URL = "https://extranet.infarmed.pt/INFOMED-fo/"
private const val PESQUISA_PATH = "/INFOMED-fo/pesquisa-avancada.xhtml"
private const val DETALHES_PATH = "/INFOMED-fo/detalhes-medicamento.xhtml"
private const val PESQUISA_URL = "https://extranet.infarmed.pt$PESQUISA_PATH"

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
    onUsarMedicamento: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }

    val numeroRegisto = registo?.takeIf { it.matches(Regex("[0-9]{7}")) }
    val destino = if (numeroRegisto == null) INFOMED_URL else PESQUISA_URL
    var pendente by remember(numeroRegisto) { mutableStateOf(numeroRegisto) }
    var consultaManual by remember { mutableStateOf(false) }
    var emDetalhes by remember { mutableStateOf(false) }
    var erroImportacao by remember { mutableStateOf(false) }

    fun openInBrowser(uri: Uri) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Não foi possível abrir o navegador.", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = canGoBack) {
        webView?.goBack()
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (consultaManual && numeroRegisto != null) {
            SelectionContainer(modifier = Modifier.padding(12.dp)) {
                Text("Pesquise pelo número de registo $numeroRegisto.")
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
                                val numero = pendente ?: return
                                if (loadFailed) return
                                pendente = null
                                if (pagina != PESQUISA_PATH) {
                                    consultaManual = true
                                    return
                                }
                                // shortcut: usa o formulário público; se os campos mudarem, mostra o número para pesquisa manual.
                                view.evaluateJavascript("""
    (() => {
        if (location.origin !== 'https://extranet.infarmed.pt' ||
            location.pathname.split(';')[0] !== '/INFOMED-fo/pesquisa-avancada.xhtml') return false;
        const campo = document.getElementById('mainForm:numero-registro');
        const pesquisar = document.getElementById('mainForm:btnDoSearch');
        if (!campo || !pesquisar || pesquisar.disabled) return false;
        campo.value = '$numero';
        pesquisar.click();
        return true;
    })()
                                """.trimIndent()) { resultado ->
                                    consultaManual = resultado != "true"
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
                update = { it.visibility = if (!loadFailed) View.VISIBLE else View.INVISIBLE },
                onRelease = { it.destroy() }
            )

            if (loading) {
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
                        pendente = numeroRegisto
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
