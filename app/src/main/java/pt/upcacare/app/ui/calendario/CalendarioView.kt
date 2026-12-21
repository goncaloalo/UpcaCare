package pt.upcacare.app.ui.calendario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaSegmentedTabs
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTeal
import pt.upcacare.app.ui.theme.UpcaTitle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DIAS_DA_SEMANA = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

private fun inicioDoDia(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun inicioDoMes(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = inicioDoDia(millis)
    set(Calendar.DAY_OF_MONTH, 1)
}.timeInMillis

private fun somarMeses(millis: Long, meses: Int): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    add(Calendar.MONTH, meses)
}.timeInMillis

// Calendário mensal com os medicamentos (tomas) e os exames, com filtro por tipo.
@Composable
fun CalendarioView(modifier: Modifier = Modifier) {
    val viewModel: CalendarioViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()

    var mes by rememberSaveable { mutableStateOf(inicioDoMes(System.currentTimeMillis())) }
    var diaSelecionado by rememberSaveable { mutableStateOf(inicioDoDia(System.currentTimeMillis())) }
    var indiceFiltro by rememberSaveable { mutableStateOf(0) }
    val filtro = FiltroCalendario.entries[indiceFiltro]

    val eventos = remember(estado.eventos, filtro) { filtrarEventos(estado.eventos, filtro) }
    val porDia = remember(eventos) { eventos.groupBy { chaveDoDia(it.quando) } }
    val eventosDoDia = porDia[chaveDoDia(diaSelecionado)].orEmpty()

    val formatoMes = remember { SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("pt-PT")) }
    val formatoDia = remember { SimpleDateFormat("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-PT")) }
    val formatoHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UpcaSegmentedTabs(
            options = FiltroCalendario.entries.map { it.rotulo },
            selectedIndex = indiceFiltro,
            onSelect = { indiceFiltro = it },
            modifier = Modifier.padding(top = 16.dp)
        )

        UpcaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { mes = somarMeses(mes, -1) }) {
                        Text("‹ Anterior", color = UpcaBlue, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        formatoMes.format(Date(mes)).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                    TextButton(onClick = { mes = somarMeses(mes, 1) }) {
                        Text("Seguinte ›", color = UpcaBlue, fontWeight = FontWeight.Medium)
                    }
                }

                Row(Modifier.fillMaxWidth()) {
                    DIAS_DA_SEMANA.forEach {
                        Text(
                            it,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = UpcaMuted
                        )
                    }
                }

                GrelhaDoMes(
                    mes = mes,
                    diaSelecionado = diaSelecionado,
                    porDia = porDia,
                    onDia = { diaSelecionado = it }
                )

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ponto(UpcaBlue)
                        Text("Medicamentos", style = MaterialTheme.typography.labelMedium, color = UpcaMuted)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Ponto(UpcaTeal)
                        Text("Exames", style = MaterialTheme.typography.labelMedium, color = UpcaMuted)
                    }
                }
            }
        }

        Text(
            formatoDia.format(Date(diaSelecionado)).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleMedium,
            color = UpcaTitle
        )
        estado.erro?.let {
            Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
        }

        if (eventosDoDia.isEmpty()) {
            UpcaCard(Modifier.fillMaxWidth()) {
                Text(
                    if (estado.aCarregar) "A carregar…" else "Sem eventos neste dia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaMuted,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(eventosDoDia, key = { it.id }) { evento ->
                    val cor = if (evento.tipo == TipoEvento.MEDICAMENTO) UpcaBlue else UpcaTeal
                    UpcaCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Ponto(cor)
                            Text(
                                formatoHora.format(Date(evento.quando)),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = cor
                            )
                            Column(Modifier.weight(1f)) {
                                Text(evento.titulo, style = MaterialTheme.typography.titleSmall, color = UpcaTitle)
                                Text(evento.detalhe, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Ponto(cor: Color) {
    Box(Modifier.size(8.dp).background(cor, CircleShape))
}

@Composable
private fun GrelhaDoMes(
    mes: Long,
    diaSelecionado: Long,
    porDia: Map<Int, List<EventoCalendario>>,
    onDia: (Long) -> Unit
) {
    val cal = Calendar.getInstance().apply { timeInMillis = mes }
    val ano = cal.get(Calendar.YEAR)
    val indiceMes = cal.get(Calendar.MONTH)
    val primeiro = Calendar.getInstance().apply { clear(); set(ano, indiceMes, 1) }
    val deslocamento = (primeiro.get(Calendar.DAY_OF_WEEK) + 5) % 7   // segunda-feira = 0
    val diasNoMes = primeiro.getActualMaximum(Calendar.DAY_OF_MONTH)
    val linhas = (deslocamento + diasNoMes + 6) / 7
    val chaveHoje = chaveDoDia(System.currentTimeMillis())
    val chaveSelecionada = chaveDoDia(diaSelecionado)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (linha in 0 until linhas) {
            Row(Modifier.fillMaxWidth()) {
                for (coluna in 0 until 7) {
                    val dia = linha * 7 + coluna - deslocamento + 1
                    if (dia < 1 || dia > diasNoMes) {
                        Box(Modifier.weight(1f).height(44.dp))
                    } else {
                        val millis = Calendar.getInstance().apply { clear(); set(ano, indiceMes, dia) }.timeInMillis
                        val chave = ano * 10000 + (indiceMes + 1) * 100 + dia
                        val eventosDoDia = porDia[chave].orEmpty()
                        val temMedicamentos = eventosDoDia.any { it.tipo == TipoEvento.MEDICAMENTO }
                        val temExames = eventosDoDia.any { it.tipo == TipoEvento.EXAME }
                        val selecionado = chave == chaveSelecionada
                        val hoje = chave == chaveHoje
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .then(
                                    if (selecionado) Modifier.background(UpcaBlue, CircleShape)
                                    else if (hoje) Modifier.border(1.5.dp, UpcaBlue, CircleShape)
                                    else Modifier
                                )
                                .clickable { onDia(millis) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                dia.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selecionado || hoje) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selecionado) Color.White else if (hoje) UpcaBlue else UpcaTitle
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(7.dp)) {
                                if (temMedicamentos) {
                                    Box(Modifier.size(5.dp).background(if (selecionado) Color.White else UpcaBlue, CircleShape))
                                }
                                if (temExames) {
                                    Box(Modifier.size(5.dp).background(if (selecionado) Color.White.copy(alpha = 0.85f) else UpcaTeal, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
