package pt.upcacare.app.ui.historico

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTeal
import pt.upcacare.app.ui.theme.UpcaTealSoft
import pt.upcacare.app.ui.theme.UpcaTitle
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

    Box(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
    ) {
        when {
            dados == null -> CircularProgressIndicator(color = UpcaBlue, modifier = Modifier.align(Alignment.Center))
            dados.erro != null -> Text(dados.erro, color = UpcaError, modifier = Modifier.padding(20.dp))
            else -> {
                val eventos = remember(dados, agora) {
                    construirHistorico(dados.registo, dados.exames, agora)
                }
                if (eventos.isEmpty()) {
                    UpcaCard(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text(
                            "Ainda não há eventos no histórico.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    ListaHistorico(eventos)
                }
            }
        }
    }
}

@Composable
private fun ListaHistorico(eventos: List<EventoHistorico>) {
    val formato = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("pt-PT")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(eventos, key = { it.id }) { evento ->
            val isExame = evento.tipo.contains("exame", ignoreCase = true)
            UpcaCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    UpcaStatusBadge(
                        text = "${evento.tipo} · ${formato.format(Date(evento.dataHora))}",
                        textColor = if (isExame) UpcaTeal else UpcaBlue,
                        containerColor = if (isExame) UpcaTealSoft else UpcaBlueSoft
                    )
                    Text(evento.titulo, style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                    Text(evento.detalhe, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
                }
            }
        }
    }
}
