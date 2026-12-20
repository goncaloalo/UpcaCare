package pt.upcacare.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import pt.upcacare.app.ui.stock.AlertasStockEReceitas
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Página inicial: resumo do dia (tomas, próximos exames e alertas) com atalhos para as funcionalidades.
@Composable
fun HomeView(
    modifier: Modifier = Modifier,
    onExames: () -> Unit = {},
    onMedicamentos: () -> Unit = {},
    onCalendario: () -> Unit = {},
    onAlertas: () -> Unit = {},
    onPerfil: () -> Unit = {},
    onStock: () -> Unit = {},
    onReceitas: () -> Unit = {}
) {
    val viewModel: HomeViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    val formatoHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val formatoData = remember { SimpleDateFormat("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-PT")) }
    val formatoExame = remember { SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text(
                if (estado.nome != null) "Olá, ${estado.nome}!" else "Olá!",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(formatoData.format(Date()).replaceFirstChar { it.uppercase() })
        }

        estado.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        // --- Tomas de hoje ---
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tomas de hoje", style = MaterialTheme.typography.titleMedium)
                if (estado.tomasHoje.isEmpty()) {
                    Text(if (estado.aCarregar) "A carregar…" else "Sem tomas previstas para hoje.")
                } else {
                    Text("${estado.tomasFeitas} de ${estado.tomasHoje.size} tomadas")
                    LinearProgressIndicator(
                        progress = { estado.tomasFeitas.toFloat() / estado.tomasHoje.size },
                        modifier = Modifier.fillMaxWidth()
                    )
                    estado.tomasHoje.take(6).forEach { toma ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(formatoHora.format(Date(toma.hora)), fontWeight = FontWeight.Bold)
                            Text(toma.nome, modifier = Modifier.weight(1f))
                            Text(
                                when (toma.estado) {
                                    "realizada" -> "tomada"
                                    "nao_realizada" -> "não tomada"
                                    else -> "por confirmar"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                TextButton(onClick = onMedicamentos) { Text("Ver medicamentos") }
            }
        }

        // --- Próximos exames ---
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Próximos exames", style = MaterialTheme.typography.titleMedium)
                if (estado.proximosExames.isEmpty()) {
                    Text(if (estado.aCarregar) "A carregar…" else "Sem exames agendados.")
                } else {
                    estado.proximosExames.forEach { exame ->
                        Column {
                            Text(exame.nome ?: "Exame", fontWeight = FontWeight.Bold)
                            Text(
                                listOfNotNull(
                                    exame.dataHora?.toDate()?.let { formatoExame.format(it) },
                                    exame.local?.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                TextButton(onClick = onExames) { Text("Ver exames") }
            }
        }

        // --- Alertas ---
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onAlertas() },
            colors = if (estado.alertasPorLer > 0)
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            else CardDefaults.cardColors()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Alertas e lembretes", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (estado.alertasPorLer) {
                            0 -> "Sem alertas por ler"
                            1 -> "1 alerta por ler"
                            else -> "${estado.alertasPorLer} alertas por ler"
                        }
                    )
                }
                Text("›", style = MaterialTheme.typography.headlineMedium)
            }
        }

        AlertasStockEReceitas(onStock = onStock, onReceitas = onReceitas)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onCalendario, modifier = Modifier.weight(1f)) { Text("Abrir calendário") }
            TextButton(onClick = onPerfil, modifier = Modifier.weight(1f)) { Text("O meu perfil") }
        }
    }
}
