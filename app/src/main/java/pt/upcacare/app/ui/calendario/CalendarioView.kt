package pt.upcacare.app.ui.calendario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = indiceFiltro) {
            FiltroCalendario.entries.forEachIndexed { indice, opcao ->
                Tab(
                    selected = indice == indiceFiltro,
                    onClick = { indiceFiltro = indice },
                    text = { Text(opcao.rotulo) }
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = { mes = somarMeses(mes, -1) }) { Text("‹ Anterior") }
            Text(
                formatoMes.format(Date(mes)).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = { mes = somarMeses(mes, 1) }) { Text("Seguinte ›") }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            DIAS_DA_SEMANA.forEach {
                Text(
                    it,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium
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
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Ponto(MaterialTheme.colorScheme.primary)
            Text("Medicamentos", style = MaterialTheme.typography.labelSmall)
            Ponto(MaterialTheme.colorScheme.tertiary)
            Text("Exames", style = MaterialTheme.typography.labelSmall)
        }

        Text(
            formatoDia.format(Date(diaSelecionado)).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        estado.erro?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
        }

        if (eventosDoDia.isEmpty()) {
            Text(
                if (estado.aCarregar) "A carregar…" else "Sem eventos neste dia.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(eventosDoDia, key = { it.id }) { evento ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Ponto(
                                if (evento.tipo == TipoEvento.MEDICAMENTO) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.tertiary
                            )
                            Text(formatoHora.format(Date(evento.quando)), fontWeight = FontWeight.Bold)
                            Column(Modifier.weight(1f)) {
                                Text(evento.titulo, style = MaterialTheme.typography.titleSmall)
                                Text(evento.detalhe, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Ponto(cor: androidx.compose.ui.graphics.Color) {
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

    Column(Modifier.padding(horizontal = 8.dp)) {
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
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .padding(2.dp)
                                .then(
                                    if (selecionado) Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                    else if (chave == chaveHoje) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    else Modifier
                                )
                                .clickable { onDia(millis) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(dia.toString(), style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.height(8.dp)) {
                                if (temMedicamentos) Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                                if (temExames) Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}
