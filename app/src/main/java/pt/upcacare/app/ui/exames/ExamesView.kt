package pt.upcacare.app.ui.exames

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import pt.upcacare.app.models.Exame
import pt.upcacare.app.models.OPCOES_LEMBRETE_EXAME
import pt.upcacare.app.models.ORIGEM_PREPARACAO_CATALOGO
import pt.upcacare.app.models.ORIGEM_PREPARACAO_DOCUMENTO
import pt.upcacare.app.models.ORIGEM_PREPARACAO_IA
import pt.upcacare.app.models.ORIGEM_PREPARACAO_MANUAL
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
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTabsBackground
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
                        aSugerir = uiState.sugerindoCartaoId == exame.id,
                        onSimplificar = { viewModel.simplificarPreparacao(exame) },
                        onSugerirPreparacao = { viewModel.sugerirPreparacaoCartao(exame) },
                        onAlternarPasso = { indice -> viewModel.alternarPassoPreparacao(exame, indice) },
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
            onDigitalizar = {
                viewModel.limparFormulario()
                showForm = false
                onDigitalizar()
            },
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
private fun BadgeOrigemPreparacao(
    origem: String?,
    modoFormulario: Boolean = false
) {
    val sufixo = if (modoFormulario) " · editável" else ""
    val dados: Triple<String, Color, Color> = when (origem) {
        ORIGEM_PREPARACAO_DOCUMENTO -> Triple("Da convocatória$sufixo", UpcaSuccess, UpcaSuccessSoft)
        ORIGEM_PREPARACAO_CATALOGO -> Triple("Preparação habitual$sufixo", UpcaTeal, UpcaTealSoft)
        ORIGEM_PREPARACAO_IA -> Triple("Sugestão IA$sufixo", UpcaBlue, UpcaBlueSoft)
        ORIGEM_PREPARACAO_MANUAL -> Triple("Personalizada", UpcaMuted, UpcaTabsBackground)
        else -> return
    }
    UpcaStatusBadge(
        text = dados.first,
        textColor = dados.second,
        containerColor = dados.third
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExameCard(
    exame: Exame,
    formato: SimpleDateFormat,
    vozHelper: VozHelper,
    aSimplificar: Boolean,
    aSugerir: Boolean,
    onSimplificar: () -> Unit,
    onSugerirPreparacao: () -> Unit,
    onAlternarPasso: (Int) -> Unit,
    onEditar: () -> Unit,
    onRemover: () -> Unit
) {
    var mostrarOriginal by remember(exame.id, exame.preparacaoSimplificada) { mutableStateOf(false) }

    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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

            // Preparação em destaque em primeiro lugar
            if (!exame.preparacao.isNullOrBlank()) {
                val simplificada = exame.preparacaoSimplificada?.takeIf { it.isNotBlank() }
                val aMostrarSimplificada = simplificada != null && !mostrarOriginal
                val textoPreparacao = if (aMostrarSimplificada) simplificada else exame.preparacao.orEmpty()
                val passos = remember(textoPreparacao) { extrairPassosPreparacao(textoPreparacao) }
                val concluidos = exame.passosPreparacaoConcluidos.toSet()
                val jaFormatadaAutomatica =
                    exame.origemPreparacao == ORIGEM_PREPARACAO_CATALOGO ||
                        exame.origemPreparacao == ORIGEM_PREPARACAO_IA

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            if (aMostrarSimplificada) "Preparação simplificada" else "Preparação",
                            style = MaterialTheme.typography.labelLarge,
                            color = UpcaTitle,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        BadgeOrigemPreparacao(exame.origemPreparacao)
                        if (passos.size >= 2) {
                            val totalConcluidos = passos.indices.count { it in concluidos }
                            Text(
                                "$totalConcluidos/${passos.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (totalConcluidos == passos.size) UpcaSuccess else UpcaMuted,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }

                    val corFundoCaixa = if (aMostrarSimplificada || exame.origemPreparacao == ORIGEM_PREPARACAO_IA) {
                        UpcaBlueSoft
                    } else {
                        UpcaFieldBackground
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(corFundoCaixa)
                            .border(1.dp, UpcaBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (passos.isNotEmpty()) {
                            passos.forEachIndexed { indice, passo ->
                                val concluido = indice in concluidos
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(role = Role.Checkbox) { onAlternarPasso(indice) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Checkbox(
                                        checked = concluido,
                                        onCheckedChange = { onAlternarPasso(indice) },
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        passo,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (concluido) UpcaMuted else UpcaTitle,
                                        textDecoration = if (concluido) TextDecoration.LineThrough else TextDecoration.None,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(top = 6.dp, start = 4.dp, end = 4.dp)
                                    )
                                }
                            }
                        } else {
                            Text(textoPreparacao, style = MaterialTheme.typography.bodySmall, color = UpcaTitle)
                        }

                        if (aMostrarSimplificada) {
                            Text(
                                "Resumo automático para facilitar a leitura. Confirme sempre com a clínica ou médico.",
                                style = MaterialTheme.typography.labelSmall,
                                color = UpcaMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        } else if (jaFormatadaAutomatica) {
                            Text(
                                "Orientações habituais — confirme sempre com a clínica ou médico e ajuste se necessário.",
                                style = MaterialTheme.typography.labelSmall,
                                color = UpcaMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (vozHelper.disponivel) {
                            val vozId = "exame_${exame.id ?: exame.hashCode()}"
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
                        if (simplificada != null) {
                            TextButton(
                                onClick = { mostrarOriginal = !mostrarOriginal },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (mostrarOriginal) "Ver simplificada" else "Ver original",
                                    color = UpcaBlue,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (!jaFormatadaAutomatica && textoPreparacao.length >= 10) {
                            TextButton(
                                enabled = !aSimplificar,
                                onClick = onSimplificar,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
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
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(UpcaFieldBackground)
                        .border(1.dp, UpcaBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Sem preparação registada",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = !aSugerir && !exame.nome.isNullOrBlank(),
                        onClick = onSugerirPreparacao,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        if (aSugerir) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = UpcaBlue
                            )
                        } else {
                            Text(
                                "Sugerir preparação",
                                color = UpcaBlue,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (!exame.local.isNullOrBlank()) {
                Text("Local: ${exame.local}", style = MaterialTheme.typography.bodyMedium, color = UpcaTitle)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExameFormDialog(
    uiState: ExamesViewState,
    viewModel: ExamesViewModel,
    onDigitalizar: () -> Unit,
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
                // 1. Nome do exame + sugestões automáticas ao escrever (tal como nos medicamentos)
                OutlinedTextField(
                    value = uiState.nome,
                    label = { Text("Nome do exame") },
                    placeholder = { Text("Ex.: Análises, Ecografia, TAC…") },
                    onValueChange = { viewModel.updateNome(it) },
                    trailingIcon = {
                        if (uiState.nome.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateNome("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar nome")
                            }
                        }
                    },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                if (uiState.sugestoesAbertas && uiState.sugestoesCatalogo.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (uiState.nome.isBlank()) "Exames mais comuns" else "Sugestões de exames",
                            style = MaterialTheme.typography.labelMedium,
                            color = UpcaMuted
                        )
                        UpcaCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = UpcaFieldBackground
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .nestedScroll(prenderScroll)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                uiState.sugestoesCatalogo.forEachIndexed { index, sugestao ->
                                    if (index > 0) HorizontalDivider(color = UpcaBorder)
                                    ListItem(
                                        headlineContent = {
                                            Text(
                                                sugestao.nome,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = UpcaTitle,
                                                fontWeight = FontWeight.Medium
                                            )
                                        },
                                        supportingContent = {
                                            Text(
                                                sugestao.resumoCurto,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = UpcaMuted
                                            )
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        modifier = Modifier.clickable(role = Role.Button) {
                                            viewModel.selecionarExameCatalogo(sugestao)
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else if (uiState.sugestoesAbertas && uiState.nome.trim().length >= 3) {
                    Text(
                        "Exame fora da lista habitual. Toque em «Sugerir (IA)» abaixo para preencher a preparação.",
                        style = MaterialTheme.typography.labelSmall,
                        color = UpcaMuted
                    )
                }

                // 2. Preparação em destaque logo a seguir ao nome (preenchida automaticamente e editável)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Preparação",
                            style = MaterialTheme.typography.labelLarge,
                            color = UpcaTitle,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        BadgeOrigemPreparacao(uiState.origemPreparacao, modoFormulario = true)
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(
                            enabled = uiState.nome.trim().length >= 3 && !uiState.aSugerirPreparacao,
                            onClick = { viewModel.sugerirPreparacaoIa() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            if (uiState.aSugerirPreparacao) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = UpcaBlue
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("A sugerir…", color = UpcaBlue, style = MaterialTheme.typography.labelMedium)
                            } else {
                                Text(
                                    "Sugerir (IA)",
                                    color = UpcaBlue,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (uiState.exameCatalogoCorrespondente != null && uiState.preparacaoEditadaManualmente) {
                            TextButton(
                                onClick = { viewModel.aplicarPreparacaoCatalogo() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "Repor habitual",
                                    color = UpcaTeal,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        TextButton(
                            onClick = onDigitalizar,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(ScanDocIcon, contentDescription = null, tint = UpcaBlue, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Ler convocatória",
                                color = UpcaBlue,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.preparacao,
                        label = { Text("Instruções de preparação (editável)") },
                        placeholder = { Text("Escolha o exame acima ou toque em Sugerir (IA). Pode editar livremente.") },
                        onValueChange = { viewModel.updatePreparacao(it) },
                        minLines = 4,
                        maxLines = 8,
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (uiState.origemPreparacao == ORIGEM_PREPARACAO_CATALOGO ||
                        uiState.origemPreparacao == ORIGEM_PREPARACAO_IA
                    ) {
                        Text(
                            "Orientações habituais — ajuste se a clínica tiver indicado algo diferente.",
                            style = MaterialTheme.typography.labelSmall,
                            color = UpcaMuted
                        )
                    }

                    uiState.erroSugestaoPreparacao?.let { erroSug ->
                        Text(erroSug, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                    }
                }

                // 3. Data e Hora
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UpcaSecondaryButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text(
                            uiState.dataMillis?.let { formatoData.format(it) }
                                ?: "Escolher data"
                        )
                    }
                    UpcaSecondaryButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(0.8f)
                    ) {
                        val hora = uiState.hora
                        val minuto = uiState.minuto
                        Text(
                            if (hora != null && minuto != null)
                                String.format(Locale.getDefault(), "%02d:%02d", hora, minuto)
                            else "Hora"
                        )
                    }
                }

                // 4. Local
                OutlinedTextField(
                    value = uiState.local,
                    label = { Text("Local (opcional)") },
                    onValueChange = { viewModel.updateLocal(it) },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                // 5. Avisos antes do exame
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
                    if (uiState.origemPreparacao == ORIGEM_PREPARACAO_CATALOGO &&
                        !uiState.avisosEditadosManualmente &&
                        uiState.lembretesMinutos.any { it == 480L || it == 720L || it == 2880L }
                    ) {
                        Text(
                            "Avisos pré-selecionados para ajudar no início da preparação — pode alterar.",
                            style = MaterialTheme.typography.labelSmall,
                            color = UpcaMuted
                        )
                    }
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
