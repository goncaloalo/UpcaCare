package pt.upcacare.app.ui.estatisticas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale

@Composable
fun EstatisticasView() {
    val viewModel: EstatisticasViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    var indicePeriodo by rememberSaveable { mutableIntStateOf(0) }
    val periodo = PeriodoAdesao.entries[indicePeriodo]
    val agora by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = indicePeriodo) {
            PeriodoAdesao.entries.forEachIndexed { indice, opcao ->
                Tab(
                    selected = indice == indicePeriodo,
                    onClick = { indicePeriodo = indice },
                    text = { Text("${opcao.dias} dias") }
                )
            }
        }

        val registo = estado
        when {
            registo == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            registo.erro != null -> Text(registo.erro, Modifier.padding(16.dp))
            else -> {
                val resumo = remember(registo.tomas, periodo, agora) {
                    resumirAdesao(registo.tomas, periodo, agora)
                }
                if (resumo.total == 0) {
                    Text("Sem tomas previstas neste período.", Modifier.padding(16.dp))
                } else {
                    CartaoAdesao(resumo)
                }
            }
        }
    }
}

@Composable
private fun CartaoAdesao(resumo: ResumoAdesao) {
    val adesao = resumo.adesao?.let { NumberFormat.getPercentInstance(Locale.forLanguageTag("pt-PT")).format(it) }
    val cores = MaterialTheme.colorScheme
    val resultados = listOf(
        ResultadoTomas("Tomadas", resumo.tomadas, cores.primary),
        ResultadoTomas("Não tomadas", resumo.naoTomadas, cores.error),
        ResultadoTomas("Sem registo", resumo.semRegisto, cores.outline)
    )
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Adesão", style = MaterialTheme.typography.titleLarge)
                if (adesao == null) {
                    Text("Sem tomas confirmadas.")
                } else {
                    Text(adesao, style = MaterialTheme.typography.headlineMedium)
                    Text("Percentagem de tomas previstas confirmadas como tomadas.")
                }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    var inicio = 0f
                    resultados.forEach { resultado ->
                        val largura = size.width * resultado.quantidade / resumo.total
                        drawRect(resultado.cor, Offset(inicio, 0f), Size(largura, size.height))
                        inicio += largura
                    }
                }
                resultados.forEach { resultado ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(10.dp).background(resultado.cor, CircleShape))
                            Text(resultado.rotulo)
                        }
                        Text(resultado.quantidade.toString())
                    }
                }
            }
        }
    }
}

private data class ResultadoTomas(val rotulo: String, val quantidade: Int, val cor: Color)
