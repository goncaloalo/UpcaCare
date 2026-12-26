package pt.upcacare.app.ui.exames

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import pt.upcacare.app.ui.theme.UpcaBorder
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import pt.upcacare.app.models.Exame
import pt.upcacare.app.models.OPCOES_LEMBRETE_EXAME
import pt.upcacare.app.models.minutosDosAvisos
import pt.upcacare.app.models.rotuloAntecedencia
import pt.upcacare.app.ui.components.SpeakerIcon
import pt.upcacare.app.ui.components.StopAudioIcon
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.VozHelper
import pt.upcacare.app.ui.components.rememberVozHelper
import pt.upcacare.app.ui.components.upcaSwitchColors
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTeal
import pt.upcacare.app.ui.theme.UpcaTealSoft
import pt.upcacare.app.ui.theme.UpcaTitle
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val ScanDocIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M14 2v6h6M9 13h6M9 17h4"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()

@Composable
fun ExamesView(
    modifier: Modifier = Modifier,
    navController: NavController = rememberNavController(),
    onDigitalizar: () -> Unit = {}
) {

    val viewModel: ExamesViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    var showForm by remember { mutableStateOf(false) }
    var exameParaRemover by remember { mutableStateOf<Exame?>(null) }
    val formato = remember { SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.getDefault()) }
    val vozHelper = rememberVozHelper()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
    ) {
        if (uiState.exames.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                UpcaSecondaryButton(
                    onClick = onDigitalizar,
                    contentColor = UpcaBlue,
                    borderColor = UpcaBlue.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(ScanDocIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Digitalizar convocatória/receita", fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when {
                            uiState.isLoading -> "A carregar exames…"
                            uiState.erroLista != null -> "Erro: ${uiState.erroLista}"
                            else -> "Ainda não há exames registados.\nCarregue no + para adicionar."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = UpcaMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    UpcaSecondaryButton(
                        onClick = onDigitalizar,
                        contentColor = UpcaBlue,
                        borderColor = UpcaBlue.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(ScanDocIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Digitalizar convocatória/receita", fontWeight = FontWeight.SemiBold)
                    }
                }
                items(uiState.exames, key = { it.id ?: it.hashCode() }) { exame ->
                    ExameCard(
                        exame = exame,
                        formato = formato,
                        vozHelper = vozHelper,
                        aSimplificar = uiState.simplificandoId == exame.id,
                        onSimplificar = { viewModel.simplificarPreparacao(exame) },
                        onEditar = {
                            viewModel.iniciarEdicao(exame)
                            showForm = true
                        },
                        onRemover = { exameParaRemover = exame }
                    )
                }
                uiState.erroSimplificacao?.let { erroSimp ->
                    item {
                        Text(
                            erroSimp,
                            color = UpcaError,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                viewModel.limparFormulario()
                showForm = true
            },
            containerColor = UpcaBlue,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Adicionar exame")
        }
    }

    if (showForm) {
        ExameFormDialog(
            uiState = uiState,
            viewModel = viewModel,
            onClose = { showForm = false }
        )
    }

    exameParaRemover?.let { exame ->
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { exameParaRemover = null },
            title = { Text("Remover exame", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text("Tem a certeza que pretende remover o exame \"${exame.nome ?: "Exame"}\"? Os avisos agendados também serão cancelados.")
            },
            confirmButton = {
                UpcaPrimaryButton(
                    containerColor = UpcaError,
                    onClick = {
                        viewModel.removerExame(exame.id)
                        exameParaRemover = null
                    }
                ) { Text("Remover") }
            },
            dismissButton = {
                TextButton(onClick = { exameParaRemover = null }) {
                    Text("Cancelar", color = UpcaMuted)
                }
            }
        )
    }
}

@Composable
private fun ExameCard(
    exame: Exame,
    formato: SimpleDateFormat,
    vozHelper: VozHelper,
    aSimplificar: Boolean,
    onSimplificar: () -> Unit,
    onEditar: () -> Unit,
    onRemover: () -> Unit
) {
    var mostrarOriginal by remember(exame.id, exame.preparacaoSimplificada) { mutableStateOf(false) }

    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UpcaIconBadge(icon = Icons.Filled.Info, tint = UpcaTeal, containerColor = UpcaTealSoft)
                Column(Modifier.weight(1f)) {
                    Text(
                        exame.nome ?: "Exame",
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                    Text(
                        exame.dataHora?.toDate()?.let { formato.format(it) } ?: "-",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                }
            }
            if (!exame.local.isNullOrBlank()) {
                Text("Local: ${exame.local}", style = MaterialTheme.typography.bodyMedium)
            }
            if (!exame.preparacao.isNullOrBlank()) {
                val simplificada = exame.preparacaoSimplificada?.takeIf { it.isNotBlank() }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (simplificada != null && !mostrarOriginal) "Preparação simplificada" else "Preparação",
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (simplificada != null) {
                            TextButton(onClick = { mostrarOriginal = !mostrarOriginal }) {
                                Text(
                                    if (mostrarOriginal) "Ver simplificada" else "Ver original",
                                    color = UpcaBlue,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            TextButton(enabled = !aSimplificar, onClick = onSimplificar) {
                                if (aSimplificar) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = UpcaBlue
                                    )
                                } else {
                                    Text(
                                        "Simplificar (IA)",
                                        color = UpcaBlue,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    if (simplificada != null && !mostrarOriginal) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(UpcaBlueSoft)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(simplificada, style = MaterialTheme.typography.bodySmall, color = UpcaTitle)
                            Text(
                                "Resumo automático para facilitar a leitura. Confirme sempre com a clínica ou médico.",
                                style = MaterialTheme.typography.labelSmall,
                                color = UpcaMuted
                            )
                        }
                    } else {
                        Text(exame.preparacao.orEmpty(), style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
                    }
                    if (vozHelper.disponivel) {
                        val vozId = "exame_${exame.id ?: exame.hashCode()}"
                        val textoPreparacao = if (simplificada != null && !mostrarOriginal) {
                            simplificada
                        } else {
                            exame.preparacao.orEmpty()
                        }
                        val aOuvir = vozHelper.aFalarId == vozId
                        TextButton(
                            onClick = { vozHelper.alternar(vozId, textoPreparacao) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (aOuvir) StopAudioIcon else SpeakerIcon,
                                contentDescription = if (aOuvir) "Parar leitura da preparação" else "Ouvir preparação",
                                tint = UpcaBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (aOuvir) "Parar" else "Ouvir",
                                color = UpcaBlue,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            val avisos = minutosDosAvisos(exame)
            if (avisos.isNotEmpty()) {
                UpcaStatusBadge(
                    text = "Avisos: " + avisos.sorted().reversed().joinToString(", ") { rotuloAntecedencia(it) + " antes" },
                    textColor = UpcaBlue,
                    containerColor = UpcaBlueSoft
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEditar) {
                    Text("Editar", color = UpcaBlue, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onRemover) {
                    Text("Remover", color = UpcaError, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// Fica com o scroll que sobra quando a lista chega ao fim, para não arrastar o formulário
private val prenderScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExameFormDialog(
    uiState: ExamesViewState,
    viewModel: ExamesViewModel,
    onClose: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val fieldColors = upcaTextFieldColors()
    // O calendário devolve a data em UTC, por isso formatamos também em UTC
    val formatoData = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    AlertDialog(
        containerColor = UpcaSurface,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = {
            viewModel.limparFormulario()
            onClose()
        },
        title = {
            Text(
                if (uiState.editandoId != null) "Editar exame" else "Novo exame",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.nome,
                    label = { Text("Nome do exame") },
                    onValueChange = { viewModel.updateNome(it) },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                UpcaSecondaryButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        uiState.dataMillis?.let { formatoData.format(it) }
                            ?: "Escolher data"
                    )
                }
                UpcaSecondaryButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val hora = uiState.hora
                    val minuto = uiState.minuto
                    Text(
                        if (hora != null && minuto != null)
                            String.format(Locale.getDefault(), "%02d:%02d", hora, minuto)
                        else "Escolher hora"
                    )
                }
                OutlinedTextField(
                    value = uiState.local,
                    label = { Text("Local (opcional)") },
                    onValueChange = { viewModel.updateLocal(it) },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = uiState.preparacao,
                    label = { Text("Preparação (ex.: jejum de 8 horas)") },
                    onValueChange = { viewModel.updatePreparacao(it) },
                    minLines = 3,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ativar avisos", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = uiState.lembrete,
                        onCheckedChange = { viewModel.updateLembrete(it) },
                        colors = upcaSwitchColors()
                    )
                }
                if (uiState.lembrete) {
                    Text("Avisar-me antes do exame:", style = MaterialTheme.typography.labelLarge)
                    // Caixa com scroll próprio: o resto do formulário não se mexe
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .border(1.dp, UpcaBorder, UpcaControlShape)
                            .nestedScroll(prenderScroll)
                            .verticalScroll(rememberScrollState())
                    ) {
                        OPCOES_LEMBRETE_EXAME.forEach { minutos ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.alternarAviso(minutos) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = minutos in uiState.lembretesMinutos,
                                    onCheckedChange = { viewModel.alternarAviso(minutos) }
                                )
                                Text(rotuloAntecedencia(minutos) + " antes", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                uiState.error?.let {
                    Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            UpcaPrimaryButton(
                enabled = !uiState.isSaving,
                onClick = { viewModel.guardarExame { onClose() } }
            ) {
                Text(if (uiState.isSaving) "A guardar…" else "Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                viewModel.limparFormulario()
                onClose()
            }) {
                Text("Cancelar", color = UpcaMuted)
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.dataMillis,
            selectableDates = object : SelectableDates {
                // Só permite datas de hoje em diante (ao editar, permite qualquer data)
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    uiState.editandoId != null || utcTimeMillis >= System.currentTimeMillis() - 86_400_000L
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateData(datePickerState.selectedDateMillis)
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = uiState.hora ?: 9,
            initialMinute = uiState.minuto ?: 0,
            is24Hour = true
        )
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateHora(timePickerState.hour, timePickerState.minute)
                    showTimePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancelar")
                }
            },
            text = { TimePicker(state = timePickerState) }
        )
    }
}