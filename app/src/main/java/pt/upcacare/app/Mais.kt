package pt.upcacare.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSegmentedTabs
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.EscalaTexto
import pt.upcacare.app.ui.theme.ModoTema
import pt.upcacare.app.ui.theme.PreferenciasAparencia
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaLabel
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTitle

internal class Ferramenta(val rota: String, val titulo: String, val grupo: String, val conteudo: @Composable ((String) -> Unit) -> Unit)

internal val ferramentas = listOf(
    Ferramenta("stock", "Stock de medicamentos", "Medicação") { _ -> pt.upcacare.app.ui.stock.StockView() },
    Ferramenta("receitas", "Renovação de receitas", "Medicação") { navegar ->
        pt.upcacare.app.ui.stock.ReceitasView(onDigitalizar = { navegar(Screen.DigitalizarDocumento.route) })
    },
    Ferramenta("fotos", "Fotografias das embalagens", "Medicação") { _ -> pt.upcacare.app.ui.fotos.FotosView() },
    Ferramenta("farmacias", "Farmácias", "Medicação") { _ -> Farmacias() },
    Ferramenta("adesao", "Estatísticas de adesão", "Acompanhamento") { _ -> pt.upcacare.app.ui.estatisticas.EstatisticasView() },
    Ferramenta("historico", "Histórico", "Acompanhamento") { _ -> pt.upcacare.app.ui.historico.HistoricoView() },
    Ferramenta("sinais", "Sinais vitais", "Acompanhamento") { _ -> pt.upcacare.app.ui.sinais.SinaisVitaisView() },
    Ferramenta("cronicas", "Doenças crónicas", "Acompanhamento") { navegar ->
        pt.upcacare.app.ui.cronic.CronicasView(
            onAbrirDoencas = { navegar("mais/cronicas/doencas") },
            onAbrirMedicao = { tipo -> navegar("mais/cronicas/medicao/${tipo.chave}") },
            onVerSinaisVitais = { navegar("mais/sinais") }
        )
    },
    Ferramenta("relatorio", "Relatório em PDF", "Acompanhamento") { _ -> pt.upcacare.app.ui.relatorio.RelatorioView() },
    Ferramenta("saude", "Passos e atividade", "Acompanhamento") { _ -> SaudeView() },
    Ferramenta("cartao", "Cartão de emergência", "Dados pessoais") { _ -> pt.upcacare.app.ui.emergencia.EmergenciaView() },
    Ferramenta("cofre", "Cofre de documentos", "Dados pessoais") { _ -> pt.upcacare.app.ui.cofre.CofreView() }
)

@Composable
internal fun Mais(protecao: Protecao, navegar: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(UpcaBackground),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ferramentas.groupBy { it.grupo }.forEach { (grupo, itens) ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        grupo.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        color = UpcaLabel,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    )
                    UpcaCard(Modifier.fillMaxWidth()) {
                        itens.forEachIndexed { index, f ->
                            if (index > 0) HorizontalDivider(color = UpcaBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { navegar("mais/" + f.rota) }
                                    .padding(horizontal = 16.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    f.titulo,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = UpcaTitle,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = UpcaMuted
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            val context = LocalContext.current
            val aparencia by PreferenciasAparencia.configuracao.collectAsState()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "APARÊNCIA E ACESSIBILIDADE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    color = UpcaLabel,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
                UpcaCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Tema", style = MaterialTheme.typography.titleSmall, color = UpcaTitle)
                        UpcaSegmentedTabs(
                            options = ModoTema.entries.map { it.rotulo },
                            selectedIndex = ModoTema.entries.indexOf(aparencia.modoTema),
                            onSelect = { idx ->
                                PreferenciasAparencia.definirModoTema(context, ModoTema.entries[idx])
                            }
                        )
                        HorizontalDivider(color = UpcaBorder)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Tamanho do texto", style = MaterialTheme.typography.titleSmall, color = UpcaTitle)
                            Text(
                                "Aumente as letras para facilitar a leitura em toda a aplicação.",
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                        }
                        UpcaSegmentedTabs(
                            options = EscalaTexto.entries.map { it.rotulo },
                            selectedIndex = EscalaTexto.entries.indexOf(aparencia.escalaTexto),
                            onSelect = { idx ->
                                PreferenciasAparencia.definirEscalaTexto(context, EscalaTexto.entries[idx])
                            }
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "SEGURANÇA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    color = UpcaLabel,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
                protecao.Definicoes()
            }
        }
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
    Column(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Procure no mapa ou consulte as escalas de serviço em Portugal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaMuted
                )
                OutlinedTextField(
                    value = local,
                    onValueChange = { local = it.take(100) },
                    label = { Text("Localidade (opcional)") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = upcaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                UpcaPrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val pesquisa = "farmácias " + local.trim().ifEmpty { "perto de mim" }
                        abrir("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(pesquisa))
                    }
                ) { Text("Abrir no Google Maps", fontWeight = FontWeight.Medium) }
                UpcaSecondaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    contentColor = UpcaBlue,
                    onClick = { abrir("https://farmaciasdeservico.net/") }
                ) { Text("Ver farmácias de serviço", fontWeight = FontWeight.Medium) }
                if (erro) {
                    Text(
                        "Não foi possível abrir o endereço.",
                        color = UpcaError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
