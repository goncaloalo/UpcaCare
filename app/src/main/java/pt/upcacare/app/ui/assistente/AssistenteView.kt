package pt.upcacare.app.ui.assistente

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.delay
import pt.upcacare.app.ui.components.MicIcon
import pt.upcacare.app.ui.components.SpeakerIcon
import pt.upcacare.app.ui.components.StopAudioIcon
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.VozHelper
import pt.upcacare.app.ui.components.rememberVozHelper
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaBrandBlue
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle

@Composable
fun AssistenteView(
    onAtalho: (AtalhoAssistente) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val viewModel: AssistenteViewModel = hiltViewModel()
    val mensagens by viewModel.mensagens.collectAsState()
    val confirmacao by viewModel.confirmacao.collectAsState()
    var textoParaSelecionar by remember { mutableStateOf<String?>(null) }
    confirmacao?.let { resumo ->
        AlertDialog(
            containerColor = UpcaSurface,
            titleContentColor = UpcaTitle,
            textContentColor = UpcaTitle,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { viewModel.confirmar(false) },
            title = {
                Text(
                    "Confirmar alteração",
                    style = MaterialTheme.typography.titleLarge,
                    color = UpcaTitle
                )
            },
            text = {
                Text(
                    resumo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaTitle,
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                UpcaPrimaryButton(onClick = { viewModel.confirmar(true) }) {
                    Text("Confirmar", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmar(false) }) {
                    Text("Cancelar", color = UpcaMuted)
                }
            }
        )
    }
    val aResponder by viewModel.aResponder.collectAsState()
    val listState = rememberLazyListState()
    var pergunta by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val vozHelper = rememberVozHelper()
    val microfoneDisponivel = remember(context) {
        try {
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null
        } catch (_: Exception) {
            false
        }
    }
    val ditadoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val textoReconhecido = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull { !it.isNullOrBlank() }
                ?.trim()
            if (!textoReconhecido.isNullOrEmpty()) {
                pergunta = if (pergunta.isBlank()) {
                    textoReconhecido.take(400)
                } else {
                    "${pergunta.trimEnd()} $textoReconhecido".take(400)
                }
            }
        }
    }


    LaunchedEffect(mensagens.size, aResponder) {
        val total = mensagens.size + if (aResponder) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val enviar = {
        val atual = pergunta.trim()
        if (atual.isNotEmpty() && !aResponder) {
            viewModel.enviar(atual)
            pergunta = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .imePadding()
    ) {
        // Aviso discreto + ação de limpar conversa
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(UpcaBlueSoft)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Consulta os seus dados e executa ações na app com apoio de IA. Não substitui aconselhamento médico.",
                style = MaterialTheme.typography.bodySmall,
                color = UpcaBlue,
                modifier = Modifier.weight(1f)
            )
            if (mensagens.size > 1) {
                TextButton(
                    onClick = { viewModel.limpar() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Limpar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = UpcaBlue)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(mensagens, key = { it.id }) { mensagem ->
                BolhaMensagem(
                    mensagem = mensagem,
                    onAtalho = onAtalho,
                    vozHelper = vozHelper,
                    onSelecionarTexto = { textoParaSelecionar = it }
                )
            }
            if (aResponder) {
                item(key = "a_responder") {
                    BolhaAProcessar()
                }
            }
        }

        // Sugestões rápidas
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SUGESTOES_ASSISTENTE) { sugestao ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = UpcaSurface,
                    border = BorderStroke(1.dp, UpcaBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !aResponder) { viewModel.enviar(sugestao, usarAtalhoLocal = true) }
                ) {
                    Text(
                        text = sugestao,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = UpcaBlue,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = UpcaBorder)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(UpcaSurface)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = pergunta,
                onValueChange = { pergunta = it.take(400) },
                placeholder = { Text("Pergunte ou peça uma ação…") },
                singleLine = true,
                enabled = !aResponder,
                shape = UpcaControlShape,
                colors = upcaTextFieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { enviar() }),
                modifier = Modifier.weight(1f)
            )
            if (microfoneDisponivel) {
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-PT")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale a sua pergunta ou pedido")
                        }
                        try {
                            ditadoLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                "Reconhecimento de voz indisponível neste dispositivo.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    enabled = !aResponder,
                    modifier = Modifier
                        .size(48.dp)
                        .background(UpcaBlueSoft, UpcaControlShape)
                ) {
                    Icon(
                        imageVector = MicIcon,
                        contentDescription = "Ditar pergunta por voz",
                        tint = UpcaBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            val podeEnviar = pergunta.isNotBlank() && !aResponder
            IconButton(
                onClick = enviar,
                enabled = podeEnviar,
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        if (podeEnviar) UpcaBrandBlue else UpcaBrandBlue.copy(alpha = 0.35f),
                        UpcaControlShape
                    )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Enviar",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    textoParaSelecionar?.let { texto ->
        DialogoSelecionarTextoMensagem(
            texto = texto,
            onCopiarTudo = {
                copiarParaAreaTransferencia(context, texto)
                Toast.makeText(context, "Texto copiado.", Toast.LENGTH_SHORT).show()
                textoParaSelecionar = null
            },
            onFechar = { textoParaSelecionar = null }
        )
    }
}

private fun copiarParaAreaTransferencia(context: Context, texto: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Mensagem UpcaCare", texto))
}

@Composable
private fun DialogoSelecionarTextoMensagem(
    texto: String,
    onCopiarTudo: () -> Unit,
    onFechar: () -> Unit
) {
    val coresSelecao = TextSelectionColors(
        handleColor = UpcaBlue,
        backgroundColor = UpcaBlue.copy(alpha = 0.28f)
    )
    AlertDialog(
        containerColor = UpcaSurface,
        titleContentColor = UpcaTitle,
        textContentColor = UpcaTitle,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = onFechar,
        title = {
            Text(
                "Selecionar texto",
                style = MaterialTheme.typography.titleLarge,
                color = UpcaTitle
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Mantenha premido qualquer palavra abaixo para selecionar exatamente o que pretende copiar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = UpcaFieldBackground,
                    border = BorderStroke(1.dp, UpcaBorder)
                ) {
                    CompositionLocalProvider(LocalTextSelectionColors provides coresSelecao) {
                        SelectionContainer {
                            Text(
                                text = texto,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = UpcaTitle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            UpcaPrimaryButton(onClick = onCopiarTudo) {
                Text("Copiar tudo", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onFechar) {
                Text("Fechar", color = UpcaMuted)
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BolhaMensagem(
    mensagem: MensagemAssistente,
    onAtalho: (AtalhoAssistente) -> Unit,
    vozHelper: VozHelper? = null,
    onSelecionarTexto: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var copiado by remember(mensagem.id) { mutableStateOf(false) }

    LaunchedEffect(copiado) {
        if (copiado) {
            delay(2_000L)
            copiado = false
        }
    }

    val alinhamento = if (mensagem.doUtilizador) Alignment.End else Alignment.Start
    val forma = if (mensagem.doUtilizador) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alinhamento,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = forma,
            color = if (mensagem.doUtilizador) UpcaBrandBlue else UpcaSurface,
            border = if (mensagem.doUtilizador) null else BorderStroke(1.dp, UpcaBorder),
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(forma)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { onSelecionarTexto(mensagem.texto) }
                )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (mensagem.geradaPorIa && !mensagem.doUtilizador) {
                    Text(
                        text = "Assistente IA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = UpcaBlue
                    )
                }
                Text(
                    text = mensagem.texto,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = if (mensagem.doUtilizador) Color.White else UpcaTitle
                )
                if (mensagem.acoesExecutadas.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        mensagem.acoesExecutadas.forEach { res ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (res.sucesso) UpcaSuccessSoft else UpcaErrorSoft)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (res.sucesso) Icons.Default.Check else Icons.Default.Info,
                                    contentDescription = null,
                                    tint = if (res.sucesso) UpcaSuccess else UpcaError,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = res.resumo,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (res.sucesso) UpcaSuccess else UpcaError
                                )
                            }
                        }
                    }
                }
                mensagem.atalho?.let { atalho ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(UpcaBlueSoft)
                            .clickable { onAtalho(atalho) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = atalho.rotulo,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = UpcaBlue
                        )
                        Spacer(Modifier.size(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = UpcaBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            AcaoBolhaBotao(
                icone = if (copiado) Icons.Default.Check else CopyIcon,
                rotulo = if (copiado) "Copiado" else "Copiar",
                descricao = if (copiado) "Copiado" else "Copiar mensagem",
                cor = if (copiado) UpcaSuccess else UpcaMuted,
                onClick = {
                    copiarParaAreaTransferencia(context, mensagem.texto)
                    copiado = true
                }
            )

            if (!mensagem.doUtilizador) {
                AcaoBolhaBotao(
                    icone = Icons.Default.Share,
                    rotulo = "Partilhar",
                    descricao = "Partilhar mensagem",
                    cor = UpcaMuted,
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, mensagem.texto)
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, "Partilhar resposta")) }
                    }
                )
                if (vozHelper != null && vozHelper.disponivel) {
                    val aFalar = vozHelper.aFalarId == mensagem.id
                    AcaoBolhaBotao(
                        icone = if (aFalar) StopAudioIcon else SpeakerIcon,
                        rotulo = if (aFalar) "Parar" else "Ouvir",
                        descricao = if (aFalar) "Parar leitura" else "Ouvir mensagem",
                        cor = if (aFalar) UpcaBlue else UpcaMuted,
                        onClick = { vozHelper.alternar(mensagem.id, mensagem.texto) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AcaoBolhaBotao(
    icone: ImageVector,
    rotulo: String,
    descricao: String,
    cor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icone,
            contentDescription = descricao,
            tint = cor,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = rotulo,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = cor
        )
    }
}

private val CopyIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M9 9h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V11a2 2 0 0 1 2-2Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()


@Composable
private fun BolhaAProcessar() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp),
            color = UpcaSurface,
            border = BorderStroke(1.dp, UpcaBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = UpcaBlue
                )
                Text(
                    text = "A pensar…",
                    fontSize = 14.sp,
                    color = UpcaTitle
                )
            }
        }
    }
}
