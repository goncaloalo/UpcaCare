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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.delay
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaSegmentedTabs
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaPlaceholder
import pt.upcacare.app.ui.theme.UpcaTitle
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

    Column(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        UpcaSegmentedTabs(
            options = PeriodoAdesao.entries.map { "${it.dias} dias" },
            selectedIndex = indicePeriodo,
            onSelect = { indicePeriodo = it }
        )

        val registo = estado
        when {
            registo == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = UpcaBlue)
            }
            registo.erro != null -> Text(registo.erro, color = UpcaError, style = MaterialTheme.typography.bodyMedium)
            else -> {
                val resumo = remember(registo.tomas, periodo, agora) {
                    resumirAdesao(registo.tomas, periodo, agora)
                }
                if (resumo.total == 0) {
                    UpcaCard(Modifier.fillMaxWidth()) {
                        Text(
                            "Sem tomas previstas neste período.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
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
    val resultados = listOf(
        ResultadoTomas("Tomadas", resumo.tomadas, UpcaBlue),
        ResultadoTomas("Não tomadas", resumo.naoTomadas, UpcaError),
        ResultadoTomas("Sem registo", resumo.semRegisto, UpcaPlaceholder)
    )
    Column(
        Modifier.verticalScroll(rememberScrollState())
    ) {
        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Adesão", style = MaterialTheme.typography.titleMedium, color = UpcaMuted)
                if (adesao == null) {
                    Text("Sem tomas confirmadas.", style = MaterialTheme.typography.bodyMedium, color = UpcaMuted)
                } else {
                    Text(adesao, fontSize = 36.sp, fontWeight = FontWeight.Bold, color = UpcaBlue)
                    Text(
                        "Percentagem de tomas previstas confirmadas como tomadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(10.dp).background(resultado.cor, CircleShape))
                            Text(resultado.rotulo, style = MaterialTheme.typography.bodyMedium, color = UpcaTitle)
                        }
                        Text(resultado.quantidade.toString(), fontWeight = FontWeight.SemiBold, color = UpcaTitle)
                    }
                }
            }
        }
    }
}

private data class ResultadoTomas(val rotulo: String, val quantidade: Int, val cor: Color)
