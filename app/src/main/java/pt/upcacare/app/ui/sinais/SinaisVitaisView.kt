package pt.upcacare.app.ui.sinais

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSegmentedTabs
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTeal
import pt.upcacare.app.ui.theme.UpcaTitle
import pt.upcacare.app.ui.theme.UpcaWarning
import pt.upcacare.app.ui.theme.UpcaWarningSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SinaisVitaisView() {
    val viewModel: SinaisVitaisViewModel = hiltViewModel()
    val estado by viewModel.registos.collectAsState()
    val scope = rememberCoroutineScope()

    var indiceTipo by rememberSaveable { mutableIntStateOf(0) }
    var indicePeriodo by rememberSaveable { mutableIntStateOf(0) }
    var mostrarRegistar by rememberSaveable { mutableStateOf(false) }
    var registoParaRemover by remember { mutableStateOf<RegistoSinalVital?>(null) }
    var aRemover by remember { mutableStateOf(false) }
    var erroAcao by remember { mutableStateOf<String?>(null) }

    val tipoSelecionado = TipoSinalVital.entries[indiceTipo]
    val periodoSelecionado = PeriodoSinais.entries[indicePeriodo]

    SinaisVitaisConteudo(
        estado = estado,
        tipoSelecionado = tipoSelecionado,
        onSelecionarTipo = { tipo -> indiceTipo = TipoSinalVital.entries.indexOf(tipo) },
        periodoSelecionado = periodoSelecionado,
        onSelecionarPeriodo = { periodo -> indicePeriodo = PeriodoSinais.entries.indexOf(periodo) },
        temSessao = viewModel.temSessao,
        erroAcao = erroAcao,
        onAbrirRegisto = {
            erroAcao = null
            mostrarRegistar = true
        },
        onPedirRemocao = { registo ->
            erroAcao = null
            registoParaRemover = registo
        }
    )

    if (mostrarRegistar) {
        DialogRegistarSinalVital(
            tipoInicial = tipoSelecionado,
            onFechar = { mostrarRegistar = false },
            onGuardar = { registo ->
                viewModel.adicionar(registo)
                indiceTipo = TipoSinalVital.entries.indexOf(registo.tipo)
            }
        )
    }

    registoParaRemover?.let { registo ->
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { if (!aRemover) registoParaRemover = null },
            title = { Text("Eliminar registo?", color = UpcaTitle) },
            text = {
                Text(
                    "Pretende eliminar o registo de ${registo.tipo.rotulo.lowercase()} (${formatarValorSinal(registo)})?",
                    color = UpcaMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                UpcaPrimaryButton(
                    enabled = !aRemover,
                    containerColor = UpcaError,
                    onClick = {
                        aRemover = true
                        scope.launch {
                            try {
                                viewModel.remover(registo.id)
                                registoParaRemover = null
                            } catch (cancelamento: CancellationException) {
                                throw cancelamento
                            } catch (_: Exception) {
                                erroAcao = "Não foi possível eliminar o registo."
                                registoParaRemover = null
                            } finally {
                                aRemover = false
                            }
                        }
                    }
                ) { Text(if (aRemover) "A eliminar…" else "Eliminar") }
            },
            dismissButton = {
                TextButton(
                    enabled = !aRemover,
                    onClick = { registoParaRemover = null }
                ) { Text("Cancelar", color = UpcaMuted) }
            }
        )
    }
}

@Composable
internal fun SinaisVitaisConteudo(
    estado: EstadoSinaisVitais,
    tipoSelecionado: TipoSinalVital,
    onSelecionarTipo: (TipoSinalVital) -> Unit,
    periodoSelecionado: PeriodoSinais,
    onSelecionarPeriodo: (PeriodoSinais) -> Unit,
    temSessao: Boolean,
    onAbrirRegisto: () -> Unit,
    onPedirRemocao: (RegistoSinalVital) -> Unit,
    modifier: Modifier = Modifier,
    erroAcao: String? = null,
    agoraMillis: Long = System.currentTimeMillis()
) {
    val filtrados = remember(estado.registos, tipoSelecionado, periodoSelecionado, agoraMillis) {
        filtrarSinaisPorPeriodo(estado.registos, tipoSelecionado, periodoSelecionado, agoraMillis)
    }
    val media = remember(filtrados) { calcularMediaSinais(filtrados) }
    val maisRecente = filtrados.firstOrNull()
    val nivelMaisRecente = maisRecente?.let(::classificarSinal)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TipoSinalVital.entries, key = { it.chave }) { tipo ->
                    val selecionado = tipo == tipoSelecionado
                    FilterChip(
                        selected = selecionado,
                        onClick = { onSelecionarTipo(tipo) },
                        label = {
                            Text(
                                text = tipo.rotulo,
                                fontWeight = if (selecionado) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = UpcaSurface,
                            labelColor = UpcaTitle,
                            selectedContainerColor = UpcaBlueSoft,
                            selectedLabelColor = UpcaBlue
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selecionado,
                            borderColor = UpcaBorder,
                            selectedBorderColor = UpcaBlue
                        )
                    )
                }
            }
        }

        item {
            UpcaSegmentedTabs(
                options = PeriodoSinais.entries.map { it.rotulo },
                selectedIndex = PeriodoSinais.entries.indexOf(periodoSelecionado),
                onSelect = { idx -> onSelecionarPeriodo(PeriodoSinais.entries[idx]) }
            )
        }

        if (temSessao) {
            item {
                UpcaPrimaryButton(
                    onClick = onAbrirRegisto,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Registar sinal vital", fontWeight = FontWeight.Medium)
                }
            }
        }

        erroAcao?.let { mensagem ->
            item {
                Text(mensagem, color = UpcaError, style = MaterialTheme.typography.bodySmall)
            }
        }

        when {
            estado.aCarregar -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = UpcaBlue)
                    }
                }
            }
            estado.erro != null -> {
                item {
                    UpcaCard(Modifier.fillMaxWidth()) {
                        Text(
                            text = estado.erro,
                            color = UpcaError,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            else -> {
                item {
                    CartaoResumoSinais(
                        tipo = tipoSelecionado,
                        periodo = periodoSelecionado,
                        media = media,
                        maisRecente = maisRecente,
                        nivelMaisRecente = nivelMaisRecente
                    )
                }

                item {
                    CartaoGraficoSinais(
                        tipo = tipoSelecionado,
                        registos = filtrados
                    )
                }

                item {
                    Text(
                        text = "Registos (${filtrados.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                }

                if (filtrados.isEmpty()) {
                    item {
                        UpcaCard(Modifier.fillMaxWidth()) {
                            Text(
                                text = "Sem registos de ${tipoSelecionado.rotulo.lowercase()} nos últimos ${periodoSelecionado.dias} dias.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UpcaMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filtrados, key = { it.id.ifBlank { "${it.tipo.chave}_${it.dataHora}" } }) { registo ->
                        CartaoRegistoSinal(
                            registo = registo,
                            onPedirRemocao = { onPedirRemocao(registo) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CartaoResumoSinais(
    tipo: TipoSinalVital,
    periodo: PeriodoSinais,
    media: MediaSinais?,
    maisRecente: RegistoSinalVital?,
    nivelMaisRecente: NivelSinal?
) {
    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Média (${periodo.rotulo})",
                    style = MaterialTheme.typography.titleSmall,
                    color = UpcaMuted
                )
                nivelMaisRecente?.let { nivel ->
                    BadgeNivelSinal(nivel)
                }
            }

            if (media == null) {
                Text(
                    text = "Sem medições neste período.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaTitle
                )
            } else {
                Text(
                    text = formatarMediaSinal(tipo, media),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = UpcaBlue
                )
                val contagemTexto = if (media.contagem == 1) "1 medição" else "${media.contagem} medições"
                val ultimoTexto = maisRecente?.let { " · Última: ${formatarValorSinal(it, incluirPulso = false)}" }.orEmpty()
                Text(
                    text = "$contagemTexto$ultimoTexto",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
            }

            Text(
                text = "Valores meramente informativos. Não substituem avaliação médica.",
                style = MaterialTheme.typography.bodySmall,
                color = UpcaMuted
            )
        }
    }
}

@Composable
private fun CartaoGraficoSinais(
    tipo: TipoSinalVital,
    registos: List<RegistoSinalVital>
) {
    val ordenados = remember(registos) { registos.sortedBy { it.dataHora } }
    val formatoData = remember { SimpleDateFormat("dd/MM", Locale.forLanguageTag("pt-PT")) }

    val corPrincipal = UpcaBlue
    val corSecundaria = UpcaTeal
    val corGrelha = UpcaBorder
    val corSuperficie = UpcaSurface

    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Evolução (${tipo.unidade})",
                    style = MaterialTheme.typography.titleSmall,
                    color = UpcaTitle
                )
                if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendaCor("Sistólica", corPrincipal)
                        LegendaCor("Diastólica", corSecundaria)
                    }
                }
            }

            if (ordenados.isEmpty()) {
                Text(
                    text = "Adicione medições para visualizar o gráfico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
            } else {
                val todosValores = buildList {
                    ordenados.forEach { reg ->
                        add(reg.valorPrincipal)
                        if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
                            reg.valorSecundario?.let(::add)
                        }
                    }
                }
                val minimoBruto = todosValores.minOrNull() ?: 0.0
                val maximoBruto = todosValores.maxOrNull() ?: 1.0
                val amplitude = (maximoBruto - minimoBruto).takeIf { it > 0.0 } ?: 10.0
                val margem = amplitude * 0.12
                val minEscala = minimoBruto - margem
                val maxEscala = maximoBruto + margem

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Máx: ${formatarNumeroSinal(maximoBruto, tipo)} ${tipo.unidade}",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                    Text(
                        text = "Mín: ${formatarNumeroSinal(minimoBruto, tipo)} ${tipo.unidade}",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                ) {
                    val padH = 10.dp.toPx()
                    val padV = 10.dp.toPx()
                    val larguraUtil = (size.width - 2 * padH).coerceAtLeast(1f)
                    val alturaUtil = (size.height - 2 * padV).coerceAtLeast(1f)

                    // Linhas horizontais de referência (dark-mode safe com UpcaBorder)
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val yLinha = padV + alturaUtil * frac
                        drawLine(
                            color = corGrelha,
                            start = Offset(padH, yLinha),
                            end = Offset(size.width - padH, yLinha),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    fun yParaValor(valor: Double): Float {
                        val norm = ((valor - minEscala) / (maxEscala - minEscala)).toFloat().coerceIn(0f, 1f)
                        return padV + alturaUtil * (1f - norm)
                    }

                    fun xParaIndice(indice: Int): Float =
                        if (ordenados.size == 1) {
                            size.width / 2f
                        } else {
                            padH + larguraUtil * indice / (ordenados.size - 1)
                        }

                    val pontosPrincipais = ordenados.mapIndexed { idx, reg ->
                        Offset(xParaIndice(idx), yParaValor(reg.valorPrincipal))
                    }

                    if (pontosPrincipais.size >= 2) {
                        val caminhoPrincipal = Path().apply {
                            moveTo(pontosPrincipais.first().x, pontosPrincipais.first().y)
                            for (i in 1 until pontosPrincipais.size) {
                                lineTo(pontosPrincipais[i].x, pontosPrincipais[i].y)
                            }
                        }
                        drawPath(
                            path = caminhoPrincipal,
                            color = corPrincipal,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
                        val pontosSecundarios = ordenados.mapIndexedNotNull { idx, reg ->
                            reg.valorSecundario?.let { sec -> Offset(xParaIndice(idx), yParaValor(sec)) }
                        }
                        if (pontosSecundarios.size >= 2) {
                            val caminhoSec = Path().apply {
                                moveTo(pontosSecundarios.first().x, pontosSecundarios.first().y)
                                for (i in 1 until pontosSecundarios.size) {
                                    lineTo(pontosSecundarios[i].x, pontosSecundarios[i].y)
                                }
                            }
                            drawPath(
                                path = caminhoSec,
                                color = corSecundaria,
                                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        pontosSecundarios.forEach { pt ->
                            drawCircle(color = corSuperficie, radius = 5.dp.toPx(), center = pt)
                            drawCircle(color = corSecundaria, radius = 3.5.dp.toPx(), center = pt)
                        }
                    }

                    pontosPrincipais.forEach { pt ->
                        drawCircle(color = corSuperficie, radius = 5.dp.toPx(), center = pt)
                        drawCircle(color = corPrincipal, radius = 3.5.dp.toPx(), center = pt)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatoData.format(Date(ordenados.first().dataHora)),
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                    if (ordenados.size > 1) {
                        Text(
                            text = formatoData.format(Date(ordenados.last().dataHora)),
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendaCor(rotulo: String, cor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(cor, CircleShape)
        )
        Text(text = rotulo, fontSize = 11.sp, color = UpcaMuted)
    }
}

@Composable
private fun CartaoRegistoSinal(
    registo: RegistoSinalVital,
    onPedirRemocao: () -> Unit
) {
    val formato = remember { SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.forLanguageTag("pt-PT")) }
    val nivel = remember(registo) { classificarSinal(registo) }

    UpcaCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatarValorSinal(registo),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = UpcaTitle
                    )
                    nivel?.let { BadgeNivelSinal(it) }
                }
                val dataEMomento = listOfNotNull(
                    formato.format(Date(registo.dataHora)),
                    registo.momento?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                Text(
                    text = dataEMomento,
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
                if (registo.nota.isNotBlank()) {
                    Text(
                        text = registo.nota,
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaTitle
                    )
                }
            }
            IconButton(onClick = onPedirRemocao) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Eliminar registo",
                    tint = UpcaMuted
                )
            }
        }
    }
}

@Composable
private fun BadgeNivelSinal(nivel: NivelSinal) {
    val (corTexto, corFundo) = when (nivel) {
        NivelSinal.NORMAL -> UpcaSuccess to UpcaSuccessSoft
        NivelSinal.ATENCAO -> UpcaWarning to UpcaWarningSoft
        NivelSinal.ELEVADO -> UpcaError to UpcaErrorSoft
        NivelSinal.BAIXO -> UpcaBlue to UpcaBlueSoft
    }
    UpcaStatusBadge(text = nivel.rotulo, textColor = corTexto, containerColor = corFundo)
}

@Composable
private fun DialogRegistarSinalVital(
    tipoInicial: TipoSinalVital,
    onFechar: () -> Unit,
    onGuardar: suspend (RegistoSinalVital) -> Unit
) {
    val scope = rememberCoroutineScope()
    var tipo by remember { mutableStateOf(tipoInicial) }
    var valorPrincipalTexto by remember { mutableStateOf("") }
    var valorSecundarioTexto by remember { mutableStateOf("") }
    var pulsoTexto by remember { mutableStateOf("") }
    var momento by remember { mutableStateOf<String?>(null) }
    var nota by remember { mutableStateOf("") }
    var aGuardar by remember { mutableStateOf(false) }
    var erroSubmissao by remember { mutableStateOf<String?>(null) }

    val parseNumero: (String) -> Double? = { raw ->
        raw.trim().replace(',', '.').toDoubleOrNull()
    }

    val principal = parseNumero(valorPrincipalTexto)
    val secundario = if (tipo == TipoSinalVital.TENSAO_ARTERIAL) parseNumero(valorSecundarioTexto) else null
    val pulso = if (tipo == TipoSinalVital.TENSAO_ARTERIAL && pulsoTexto.isNotBlank()) {
        pulsoTexto.trim().toIntOrNull()
    } else {
        null
    }

    val erroPulsoFormato = tipo == TipoSinalVital.TENSAO_ARTERIAL &&
        pulsoTexto.isNotBlank() &&
        pulso == null

    val candidato = principal?.let { p ->
        RegistoSinalVital(
            tipo = tipo,
            valorPrincipal = p,
            valorSecundario = secundario,
            pulso = pulso,
            dataHora = System.currentTimeMillis(),
            nota = nota.trim().take(200),
            momento = if (tipo == TipoSinalVital.GLICEMIA) momento else null
        )
    }

    val erroValidacao = when {
        valorPrincipalTexto.isBlank() -> null
        principal == null -> "Indique um valor numérico válido."
        erroPulsoFormato -> "Indique um pulso inteiro válido (bpm)."
        else -> candidato?.let(::validarRegistoSinal)
    }

    val podeGuardar = !aGuardar &&
        candidato != null &&
        !erroPulsoFormato &&
        validarRegistoSinal(candidato) == null

    val fieldColors = upcaTextFieldColors()

    AlertDialog(
        containerColor = UpcaSurface,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = { if (!aGuardar) onFechar() },
        title = { Text("Registar sinal vital", color = UpcaTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TipoSinalVital.entries, key = { it.chave }) { item ->
                        val selecionado = item == tipo
                        FilterChip(
                            selected = selecionado,
                            enabled = !aGuardar,
                            onClick = {
                                if (tipo != item) {
                                    tipo = item
                                    valorPrincipalTexto = ""
                                    valorSecundarioTexto = ""
                                    pulsoTexto = ""
                                    momento = null
                                    erroSubmissao = null
                                }
                            },
                            label = { Text(item.rotulo, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = UpcaSurface,
                                labelColor = UpcaTitle,
                                selectedContainerColor = UpcaBlueSoft,
                                selectedLabelColor = UpcaBlue
                            )
                        )
                    }
                }

                when (tipo) {
                    TipoSinalVital.TENSAO_ARTERIAL -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = valorPrincipalTexto,
                                onValueChange = { valorPrincipalTexto = it.take(6); erroSubmissao = null },
                                label = { Text("Sistólica (mmHg)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                enabled = !aGuardar,
                                shape = UpcaControlShape,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = valorSecundarioTexto,
                                onValueChange = { valorSecundarioTexto = it.take(6); erroSubmissao = null },
                                label = { Text("Diastólica (mmHg)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                enabled = !aGuardar,
                                shape = UpcaControlShape,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = pulsoTexto,
                            onValueChange = { pulsoTexto = it.filter(Char::isDigit).take(3); erroSubmissao = null },
                            label = { Text("Pulso em bpm (opcional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !aGuardar,
                            shape = UpcaControlShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TipoSinalVital.GLICEMIA -> {
                        OutlinedTextField(
                            value = valorPrincipalTexto,
                            onValueChange = { valorPrincipalTexto = it.take(6); erroSubmissao = null },
                            label = { Text("Glicemia (mg/dL)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            enabled = !aGuardar,
                            shape = UpcaControlShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Momento (opcional)",
                            style = MaterialTheme.typography.labelMedium,
                            color = UpcaMuted
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(MOMENTOS_GLICEMIA, key = { it }) { opcao ->
                                val selecionado = momento == opcao
                                FilterChip(
                                    selected = selecionado,
                                    enabled = !aGuardar,
                                    onClick = { momento = if (selecionado) null else opcao },
                                    label = { Text(opcao, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = UpcaSurface,
                                        labelColor = UpcaTitle,
                                        selectedContainerColor = UpcaBlueSoft,
                                        selectedLabelColor = UpcaBlue
                                    )
                                )
                            }
                        }
                    }
                    TipoSinalVital.PESO -> {
                        OutlinedTextField(
                            value = valorPrincipalTexto,
                            onValueChange = { valorPrincipalTexto = it.take(6); erroSubmissao = null },
                            label = { Text("Peso (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            enabled = !aGuardar,
                            shape = UpcaControlShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TipoSinalVital.TEMPERATURA -> {
                        OutlinedTextField(
                            value = valorPrincipalTexto,
                            onValueChange = { valorPrincipalTexto = it.take(5); erroSubmissao = null },
                            label = { Text("Temperatura (°C)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            enabled = !aGuardar,
                            shape = UpcaControlShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TipoSinalVital.FREQUENCIA_CARDIACA -> {
                        OutlinedTextField(
                            value = valorPrincipalTexto,
                            onValueChange = { valorPrincipalTexto = it.filter(Char::isDigit).take(3); erroSubmissao = null },
                            label = { Text("Frequência cardíaca (bpm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !aGuardar,
                            shape = UpcaControlShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TipoSinalVital.SATURACAO_OXIGENIO -> {
                        OutlinedTextField(
                            value = valorPrincipalTexto,
                            onValueChange = { valorPrincipalTexto = it.filter(Char::isDigit).take(3); erroSubmissao = null },
                            label = { Text("Saturação de oxigénio (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !aGuardar,
                            shape = UpcaControlShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TipoSinalVital.DEBITO_EXPIRATORIO -> {
                        OutlinedTextField(
                            value = valorPrincipalTexto,
                            onValueChange = { valorPrincipalTexto = it.filter(Char::isDigit).take(3); erroSubmissao = null },
                            label = { Text("Débito expiratório (L/min)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !aGuardar,
                            shape = UpcaControlShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = nota,
                    onValueChange = { nota = it.take(200) },
                    label = { Text("Nota (opcional)") },
                    singleLine = true,
                    enabled = !aGuardar,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                val erroVisivel = erroSubmissao ?: erroValidacao
                erroVisivel?.let {
                    Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            UpcaPrimaryButton(
                enabled = podeGuardar,
                onClick = {
                    val pronto = candidato ?: return@UpcaPrimaryButton
                    erroSubmissao = null
                    aGuardar = true
                    scope.launch {
                        try {
                            onGuardar(pronto)
                            onFechar()
                        } catch (cancelamento: CancellationException) {
                            throw cancelamento
                        } catch (_: Exception) {
                            erroSubmissao = "Não foi possível guardar o registo. Tente novamente."
                        } finally {
                            aGuardar = false
                        }
                    }
                }
            ) { Text(if (aGuardar) "A guardar…" else "Guardar") }
        },
        dismissButton = {
            TextButton(
                enabled = !aGuardar,
                onClick = onFechar
            ) { Text("Cancelar", color = UpcaMuted) }
        }
    )
}
