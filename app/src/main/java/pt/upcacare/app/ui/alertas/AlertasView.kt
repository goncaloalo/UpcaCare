package pt.upcacare.app.ui.alertas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

// RF23 – consultar alertas e lembretes e configurar as preferências de notificação.
@Composable
fun AlertasView(modifier: Modifier = Modifier) {
    val viewModel: AlertasViewModel = hiltViewModel()
    val registo by viewModel.registo.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val formato = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    var erro by remember { mutableStateOf<String?>(null) }

    val alertas = registo?.alertas.orEmpty()
    val preferencias = registo?.preferencias
    val naoLidas = alertas.count { !it.lida }

    fun executar(acao: suspend () -> Unit) {
        erro = null
        scope.launch {
            try {
                acao()
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                erro = "Não foi possível guardar a alteração. Tente novamente."
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Preferências de notificação", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Notificações ativas", Modifier.weight(1f))
            Switch(
                enabled = viewModel.temSessao && preferencias != null,
                checked = preferencias?.notificacoesAtivas ?: true,
                onCheckedChange = { ativo ->
                    executar { viewModel.atualizarPreferencias(ativo, preferencias?.alertasPendentes ?: true) }
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Alertar tomas pendentes", Modifier.weight(1f))
            Switch(
                enabled = viewModel.temSessao && preferencias != null && preferencias.notificacoesAtivas,
                checked = preferencias?.alertasPendentes ?: true,
                onCheckedChange = { alertar ->
                    executar { viewModel.atualizarPreferencias(preferencias?.notificacoesAtivas ?: true, alertar) }
                }
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Alertas e lembretes", style = MaterialTheme.typography.titleMedium)
            TextButton(
                enabled = naoLidas > 0,
                onClick = { executar { viewModel.marcarTodasComoLidas() } }
            ) { Text("Marcar todas como lidas") }
        }

        registo?.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        if (alertas.isEmpty()) {
            Text("Ainda não existem alertas ou lembretes.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(alertas, key = { it.id }) { alerta ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !alerta.lida) { executar { viewModel.marcarComoLida(alerta.id) } }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            alerta.mensagem,
                            fontWeight = if (alerta.lida) FontWeight.Normal else FontWeight.Bold
                        )
                        Text(
                            listOfNotNull(
                                when (alerta.tipo) {
                                    "toma" -> "Toma"
                                    "toma_pendente" -> "Toma pendente"
                                    "exame" -> "Exame"
                                    else -> null
                                },
                                alerta.data?.let { formato.format(Date(it)) },
                                if (alerta.lida) "lida" else "por ler"
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall
                        )
                        HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}
