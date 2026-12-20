package pt.upcacare.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal class Ferramenta(val rota: String, val titulo: String, val grupo: String, val conteudo: @Composable () -> Unit)

internal val ferramentas = listOf(
    Ferramenta("stock", "Stock de medicamentos", "Medicação") { pt.upcacare.app.ui.stock.StockView() },
    Ferramenta("receitas", "Renovação de receitas", "Medicação") { pt.upcacare.app.ui.stock.ReceitasView() },
    Ferramenta("fotos", "Fotografias das embalagens", "Medicação") { pt.upcacare.app.ui.fotos.FotosView() },
    Ferramenta("farmacias", "Farmácias", "Medicação") { Farmacias() },
    Ferramenta("adesao", "Estatísticas de adesão", "Acompanhamento") { pt.upcacare.app.ui.estatisticas.EstatisticasView() },
    Ferramenta("historico", "Histórico", "Acompanhamento") { pt.upcacare.app.ui.historico.HistoricoView() },
    Ferramenta("relatorio", "Relatório em PDF", "Acompanhamento") { pt.upcacare.app.ui.relatorio.RelatorioView() },
    Ferramenta("saude", "Health Connect", "Acompanhamento") { SaudeView() },
    Ferramenta("cartao", "Cartão de emergência", "Dados pessoais") { pt.upcacare.app.ui.emergencia.EmergenciaView() },
    Ferramenta("cofre", "Cofre de documentos", "Dados pessoais") { pt.upcacare.app.ui.cofre.CofreView() }
)

@Composable
internal fun Mais(protecao: Protecao, navegar: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        ferramentas.groupBy { it.grupo }.forEach { (grupo, itens) ->
            item {
                Text(grupo, Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
                Card(Modifier.fillMaxWidth()) {
                    itens.forEachIndexed { index, f ->
                        if (index > 0) HorizontalDivider()
                        ListItem(headlineContent = { Text(f.titulo) }, trailingContent = { Text("›") },
                            modifier = Modifier.clickable { navegar("mais/" + f.rota) })
                    }
                }
            }
        }
        item { protecao.Definicoes() }
    }
}

@Composable
private fun Farmacias() {
    val context = LocalContext.current
    var local by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf(false) }
    fun abrir(uri: String) {
        erro = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }.isFailure
    }
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Procure no mapa ou consulte as escalas de serviço em Portugal.")
        OutlinedTextField(local, { local = it.take(100) }, label = { Text("Localidade (opcional)") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            val pesquisa = "farmácias " + local.trim().ifEmpty { "perto de mim" }
            abrir("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(pesquisa))
        }) { Text("Abrir no Google Maps") }
        OutlinedButton(onClick = { abrir("https://farmaciasdeservico.net/") }) { Text("Ver farmácias de serviço") }
        if (erro) Text("Não foi possível abrir o endereço.", color = MaterialTheme.colorScheme.error)
    }
}
