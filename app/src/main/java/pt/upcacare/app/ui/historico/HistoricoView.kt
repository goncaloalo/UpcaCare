package pt.upcacare.app.ui.historico

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoricoView() {
    val viewModel: HistoricoViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    val agora by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }
    val dados = estado

    when {
        dados == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        dados.erro != null -> Text(dados.erro, Modifier.padding(16.dp))
        else -> {
            val eventos = remember(dados, agora) {
                construirHistorico(dados.registo, dados.exames, agora)
            }
            if (eventos.isEmpty()) {
                Text("Ainda não há eventos no histórico.", Modifier.padding(16.dp))
            } else {
                ListaHistorico(eventos)
            }
        }
    }
}

@Composable
private fun ListaHistorico(eventos: List<EventoHistorico>) {
    val formato = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("pt-PT")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(eventos, key = { it.id }) { evento ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${evento.tipo} · ${formato.format(Date(evento.dataHora))}", style = MaterialTheme.typography.labelMedium)
                    Text(evento.titulo, style = MaterialTheme.typography.titleMedium)
                    Text(evento.detalhe, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
