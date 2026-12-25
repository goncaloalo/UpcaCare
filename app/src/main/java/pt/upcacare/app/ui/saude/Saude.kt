package pt.upcacare.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.AggregateRecordsResponse
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.AggregationType
import android.health.connect.datatypes.DistanceRecord
import android.health.connect.datatypes.StepsRecord
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.OutcomeReceiver
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.auth.FirebaseAuth
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSegmentedTabs
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.saude.DiaPassos
import pt.upcacare.app.ui.saude.OBJETIVOS_PASSOS_SUGERIDOS
import pt.upcacare.app.ui.saude.OBJETIVO_PASSOS_MAX
import pt.upcacare.app.ui.saude.OBJETIVO_PASSOS_MIN
import pt.upcacare.app.ui.saude.OBJETIVO_PASSOS_PADRAO
import pt.upcacare.app.ui.saude.PeriodoDiaPassos
import pt.upcacare.app.ui.saude.calcularPercentagemObjetivo
import pt.upcacare.app.ui.saude.calcularResumoPeriodo
import pt.upcacare.app.ui.saude.estimarCalorias
import pt.upcacare.app.ui.saude.estimarDistanciaMetros
import pt.upcacare.app.ui.saude.estimarMinutosAtivos
import pt.upcacare.app.ui.saude.formatarDistanciaKm
import pt.upcacare.app.ui.saude.formatarNumeroPassos
import pt.upcacare.app.ui.saude.formatarPassosCompacto
import pt.upcacare.app.ui.saude.formatarTempoAtivo
import pt.upcacare.app.ui.saude.mensagemMotivacionalPassos
import pt.upcacare.app.ui.saude.progressoObjetivo
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaCareTheme
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTabsBackground
import pt.upcacare.app.ui.theme.UpcaTitle
import pt.upcacare.app.widget.PassosWidgetProvider
import pt.upcacare.app.widget.WidgetPassos

private const val PERMISSAO_PASSOS = "android.permission.health.READ_STEPS"
private const val PERMISSAO_DISTANCIA = "android.permission.health.READ_DISTANCE"
private const val PERMISSAO_SEGUNDO_PLANO = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

// Paleta de vitalidade alinhada com o cartão/widget de passos
private val CorVitalidadeCoral = Color(0xFFFF5A52)
private val CorVitalidadeCoralSuave = Color(0xFFFF8268)
private val CorVitalidadeBorgonha = Color(0xFF7C2526)
private val CorPillEscuro = Color(0xFF0A0C10)
private val CorPillBorda = Color(0x28FFFFFF)
private val CorPillTextoSecundario = Color(0xFFA2AAB8)
private val CorVitalidadeSucesso = Color(0xFF34D399)

internal enum class JanelaPassos(val dias: Int, val rotulo: String) {
    SETE_DIAS(7, "7 dias"),
    TRINTA_DIAS(30, "30 dias")
}

internal data class EstadoAtividadePassos(
    val aCarregar: Boolean = false,
    val temPassos: Boolean = false,
    val temDistancia: Boolean = false,
    val temSegundoPlano: Boolean = false,
    val passosHoje: Long? = null,
    val metrosHoje: Double? = null,
    val blocosHoje: List<PeriodoDiaPassos> = emptyList(),
    val diasPeriodo: List<DiaPassos> = emptyList(),
    val metrosPeriodo: Double? = null,
    val horaAtualizacao: String? = null,
    val erro: Boolean = false
)

@Composable
fun SaudeView() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            CartaoPassos(mostrarSemana = true)
        } else {
            UpcaCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Passos e atividade",
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                    Text(
                        "A integração nativa com o Health Connect requer Android 14 ou posterior.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = UpcaMuted
                    )
                }
            }
        }
    }
}

@RequiresApi(34)
@Composable
fun CartaoPassos(mostrarSemana: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var janela by remember { mutableStateOf(JanelaPassos.SETE_DIAS) }
    var estado by remember { mutableStateOf(EstadoAtividadePassos(aCarregar = true)) }
    var pedido by remember { mutableIntStateOf(0) }
    var erroDefinicoes by remember { mutableStateOf(false) }
    var avisoWidget by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycle) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) pedido++
        }
        lifecycle.addObserver(observador)
        onDispose { lifecycle.removeObserver(observador) }
    }
    val permissoes = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { pedido++ }

    val prefs = remember { context.getSharedPreferences("objetivo_passos", Context.MODE_PRIVATE) }
    val conta = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    var objetivo by remember(conta) { mutableIntStateOf(prefs.getInt(conta, OBJETIVO_PASSOS_PADRAO)) }
    var aEditarObjetivo by remember { mutableStateOf(false) }

    val suportaFixarWidget = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }
                .getOrDefault(false)
    }

    LaunchedEffect(pedido, janela) {
        estado = estado.copy(aCarregar = true, erro = false)
        val lido = lerAtividade(context, if (mostrarSemana) janela.dias else 1)
        estado = lido
        lido.passosHoje?.let { WidgetPassos.guardar(context, it, lido.metrosHoje) }
    }

    SaudeConteudo(
        estado = estado,
        objetivo = objetivo,
        janela = janela,
        mostrarDetalhes = mostrarSemana,
        suportaFixarWidget = suportaFixarWidget,
        avisoWidget = avisoWidget,
        erroDefinicoes = erroDefinicoes,
        onSelecionarJanela = { janela = it },
        onAtualizar = { pedido++ },
        onEditarObjetivo = { aEditarObjetivo = true },
        onPedirPermissoes = {
            permissoes.launch(arrayOf(PERMISSAO_PASSOS, PERMISSAO_DISTANCIA))
        },
        onPedirSegundoPlano = {
            permissoes.launch(arrayOf(PERMISSAO_SEGUNDO_PLANO))
        },
        onGerirPermissoes = {
            erroDefinicoes = !abrirPermissoesSaude(context)
        },
        onFixarWidget = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = AppWidgetManager.getInstance(context)
                val provider = ComponentName(context, PassosWidgetProvider::class.java)
                val sucesso = runCatching { manager.requestPinAppWidget(provider, null, null) }
                    .getOrDefault(false)
                avisoWidget = if (sucesso) {
                    "Pedido enviado para adicionar o widget ao ecrã principal."
                } else {
                    "O seu ecrã principal não permite fixar widgets automaticamente. Adicione «Passos UpcaCare» a partir dos widgets do telemóvel."
                }
            }
        }
    )

    if (aEditarObjetivo) {
        DialogoObjetivoPassos(
            objetivoAtual = objetivo,
            onGuardar = { novo ->
                objetivo = novo
                prefs.edit().putInt(conta, novo).apply()
                WidgetPassos.atualizar(context)
                aEditarObjetivo = false
            },
            onCancelar = { aEditarObjetivo = false }
        )
    }
}

@Composable
internal fun SaudeConteudo(
    estado: EstadoAtividadePassos,
    objetivo: Int,
    janela: JanelaPassos,
    mostrarDetalhes: Boolean = true,
    suportaFixarWidget: Boolean = false,
    avisoWidget: String? = null,
    erroDefinicoes: Boolean = false,
    onSelecionarJanela: (JanelaPassos) -> Unit = {},
    onAtualizar: () -> Unit = {},
    onEditarObjetivo: () -> Unit = {},
    onPedirPermissoes: () -> Unit = {},
    onPedirSegundoPlano: () -> Unit = {},
    onGerirPermissoes: () -> Unit = {},
    onFixarWidget: () -> Unit = {}
) {
    if (estado.erro) {
        UpcaCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = UpcaErrorSoft,
            borderColor = UpcaError.copy(alpha = 0.25f)
        ) {
            Text(
                "Não foi possível ler os dados do Health Connect. Tente atualizar ou rever as permissões.",
                color = UpcaError,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp)
            )
        }
    }

    if (estado.temPassos) {
        PainelPassosHero(
            estado = estado,
            objetivo = objetivo,
            onAtualizar = onAtualizar,
            onEditarObjetivo = onEditarObjetivo
        )

        if (mostrarDetalhes && estado.blocosHoje.isNotEmpty()) {
            CartaoRitmoHoje(blocos = estado.blocosHoje)
        }

        if (mostrarDetalhes) {
            CartaoHistoricoPassos(
                dias = estado.diasPeriodo,
                metrosPeriodo = estado.metrosPeriodo,
                objetivo = objetivo,
                janela = janela,
                aCarregar = estado.aCarregar,
                onSelecionarJanela = onSelecionarJanela
            )
        }
    } else if (estado.aCarregar) {
        UpcaCard(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 3.dp,
                    color = CorVitalidadeCoral
                )
                Text(
                    "A ler a sua atividade de hoje…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaMuted
                )
            }
        }
    }

    CartaoLigacaoSaude(
        estado = estado,
        suportaFixarWidget = suportaFixarWidget,
        avisoWidget = avisoWidget,
        erroDefinicoes = erroDefinicoes,
        onPedirPermissoes = onPedirPermissoes,
        onPedirSegundoPlano = onPedirSegundoPlano,
        onGerirPermissoes = onGerirPermissoes,
        onFixarWidget = onFixarWidget
    )
}

/**
 * Emblema geométrico de vitalidade (dois corações espelhados: borgonha em baixo e coral em cima),
 * alinhado com o widget de passos do ecrã principal.
 */
@Composable
internal fun IconeVitalidadePassos(
    modifier: Modifier = Modifier,
    objetivoAtingido: Boolean = false
) {
    val corFrenteTopo = if (objetivoAtingido) Color(0xFF34D399) else CorVitalidadeCoral
    val corFrenteBase = if (objetivoAtingido) Color(0xFF10B981) else Color(0xFFFF4640)
    val corTras = if (objetivoAtingido) Color(0xFF14533C) else CorVitalidadeBorgonha

    Canvas(modifier = modifier) {
        val sx = size.width / 48f
        val sy = size.height / 48f

        val coracaoInvertido = Path().apply {
            moveTo(24f * sx, 10.5f * sy)
            cubicTo(19f * sx, 15f * sy, 6f * sx, 23f * sy, 6f * sx, 31.5f * sy)
            cubicTo(6f * sx, 37.5f * sy, 10.6f * sx, 41.5f * sy, 15.8f * sx, 41.5f * sy)
            cubicTo(19.4f * sx, 41.5f * sy, 22.3f * sx, 39.5f * sy, 24f * sx, 36.4f * sy)
            cubicTo(25.7f * sx, 39.5f * sy, 28.6f * sx, 41.5f * sy, 32.2f * sx, 41.5f * sy)
            cubicTo(37.4f * sx, 41.5f * sy, 42f * sx, 37.5f * sy, 42f * sx, 31.5f * sy)
            cubicTo(42f * sx, 23f * sy, 29f * sx, 15f * sy, 24f * sx, 10.5f * sy)
            close()
        }
        drawPath(coracaoInvertido, color = corTras)

        val coracaoDireito = Path().apply {
            moveTo(24f * sx, 37.5f * sy)
            cubicTo(19f * sx, 33f * sy, 6f * sx, 25f * sy, 6f * sx, 16.5f * sy)
            cubicTo(6f * sx, 10.5f * sy, 10.6f * sx, 6.5f * sy, 15.8f * sx, 6.5f * sy)
            cubicTo(19.4f * sx, 6.5f * sy, 22.3f * sx, 8.5f * sy, 24f * sx, 11.6f * sy)
            cubicTo(25.7f * sx, 8.5f * sy, 28.6f * sx, 6.5f * sy, 32.2f * sx, 6.5f * sy)
            cubicTo(37.4f * sx, 6.5f * sy, 42f * sx, 10.5f * sy, 42f * sx, 16.5f * sy)
            cubicTo(42f * sx, 25f * sy, 29f * sx, 33f * sy, 24f * sx, 37.5f * sy)
            close()
        }
        drawPath(
            coracaoDireito,
            brush = Brush.verticalGradient(listOf(corFrenteTopo, corFrenteBase))
        )
    }
}

@Composable
private fun PainelPassosHero(
    estado: EstadoAtividadePassos,
    objetivo: Int,
    onAtualizar: () -> Unit,
    onEditarObjetivo: () -> Unit
) {
    val passos = (estado.passosHoje ?: 0L).coerceAtLeast(0L)
    val progressoAlvo = progressoObjetivo(passos, objetivo)
    val progressoAnimado by animateFloatAsState(
        targetValue = progressoAlvo,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "progressoPassosHero"
    )
    val percentagem = calcularPercentagemObjetivo(passos, objetivo)
    val atingido = passos >= objetivo && objetivo > 0
    val corAnelInicio = if (atingido) UpcaSuccess else CorVitalidadeCoral
    val corAnelFim = if (atingido) CorVitalidadeSucesso else CorVitalidadeCoralSuave
    val corTrilha = UpcaTabsBackground
    val corBadgeTexto = if (atingido) UpcaSuccess else CorVitalidadeCoral
    val corBadgeFundo = if (atingido) UpcaSuccessSoft else CorVitalidadeCoral.copy(alpha = 0.14f)

    val metrosReais = estado.metrosHoje
    val distanciaTexto = if (metrosReais != null) {
        formatarDistanciaKm(metrosReais, estimada = false)
    } else {
        formatarDistanciaKm(estimarDistanciaMetros(passos), estimada = true)
    }
    val rotuloDistancia = if (metrosReais != null) "Distância" else "Distância (est.)"

    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Atividade de hoje",
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                    estado.horaAtualizacao?.let {
                        Text(
                            "Atualizado às $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onEditarObjetivo,
                        shape = RoundedCornerShape(50),
                        color = UpcaFieldBackground,
                        border = BorderStroke(1.dp, UpcaBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Meta: ${formatarNumeroPassos(objetivo.toLong())}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = UpcaTitle
                            )
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Alterar objetivo diário",
                                tint = UpcaBlue,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onAtualizar,
                        modifier = Modifier.size(36.dp)
                    ) {
                        if (estado.aCarregar) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = CorVitalidadeCoral
                            )
                        } else {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "Atualizar passos",
                                tint = UpcaMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.size(226.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    val angulo = progressoAnimado * 360f
                    val larguraAnel = 13.dp.toPx()
                    drawArc(
                        color = corTrilha,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = larguraAnel)
                    )
                    if (angulo > 0.5f) {
                        drawArc(
                            color = corAnelInicio.copy(alpha = 0.16f),
                            startAngle = -90f,
                            sweepAngle = angulo,
                            useCenter = false,
                            style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to corAnelInicio,
                                0.5f to corAnelFim,
                                1.0f to corAnelInicio
                            ),
                            startAngle = -90f,
                            sweepAngle = angulo,
                            useCenter = false,
                            style = Stroke(width = larguraAnel, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconeVitalidadePassos(
                        modifier = Modifier.size(30.dp),
                        objetivoAtingido = atingido
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatarNumeroPassos(passos),
                        color = UpcaTitle,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "/ ${formatarNumeroPassos(objetivo.toLong())} passos",
                        color = UpcaMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    UpcaStatusBadge(
                        text = if (atingido) "$percentagem% · Meta atingida" else "$percentagem% do objetivo",
                        textColor = corBadgeTexto,
                        containerColor = corBadgeFundo
                    )
                }
            }

            Text(
                text = mensagemMotivacionalPassos(passos, objetivo),
                style = MaterialTheme.typography.bodySmall,
                color = UpcaMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CartaoMetricaPassos(
                    valor = distanciaTexto,
                    rotulo = rotuloDistancia,
                    modifier = Modifier.weight(1f)
                )
                CartaoMetricaPassos(
                    valor = "≈ ${estimarCalorias(passos)} kcal",
                    rotulo = "Calorias",
                    modifier = Modifier.weight(1f)
                )
                CartaoMetricaPassos(
                    valor = "≈ ${formatarTempoAtivo(estimarMinutosAtivos(passos))}",
                    rotulo = "Tempo ativo",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CartaoMetricaPassos(
    valor: String,
    rotulo: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(UpcaFieldBackground)
            .border(1.dp, UpcaBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = valor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = UpcaTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = rotulo,
            fontSize = 11.sp,
            color = UpcaMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CartaoRitmoHoje(blocos: List<PeriodoDiaPassos>) {
    val maximo = blocos.maxOfOrNull { it.passos }?.coerceAtLeast(1L) ?: 1L
    val pico = blocos.filter { it.passos > 0L }.maxByOrNull { it.passos }

    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Ritmo ao longo do dia", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                pico?.let {
                    UpcaStatusBadge(
                        text = "Pico: ${it.rotulo}",
                        textColor = CorVitalidadeCoral,
                        containerColor = CorVitalidadeCoral.copy(alpha = 0.14f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                blocos.forEach { bloco ->
                    val proporcao = (bloco.passos.toFloat() / maximo.toFloat()).coerceIn(0f, 1f)
                    val ehPico = pico != null && bloco.rotulo == pico.rotulo && bloco.passos > 0L
                    val corBarra = when {
                        bloco.passos == 0L -> UpcaTabsBackground
                        ehPico -> CorVitalidadeCoral
                        else -> UpcaBlue.copy(alpha = 0.72f)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (bloco.passos > 0L) formatarNumeroPassos(bloco.passos) else "0",
                            fontSize = 11.sp,
                            fontWeight = if (ehPico) FontWeight.Bold else FontWeight.Medium,
                            color = if (ehPico) CorVitalidadeCoral else UpcaTitle,
                            maxLines = 1
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height((6f + proporcao * 54f).dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                    .background(corBarra)
                            )
                        }
                        Text(
                            text = bloco.rotulo,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = UpcaTitle,
                            maxLines = 1
                        )
                        Text(
                            text = bloco.faixaHoraria,
                            fontSize = 10.sp,
                            color = UpcaMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CartaoHistoricoPassos(
    dias: List<DiaPassos>,
    metrosPeriodo: Double?,
    objetivo: Int,
    janela: JanelaPassos,
    aCarregar: Boolean,
    onSelecionarJanela: (JanelaPassos) -> Unit
) {
    val resumo = remember(dias, objetivo) { calcularResumoPeriodo(dias, objetivo) }
    var indiceSelecionado by remember(dias) { mutableIntStateOf((dias.size - 1).coerceAtLeast(0)) }
    val diaSelecionado = dias.getOrNull(indiceSelecionado)

    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Histórico e tendências", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                if (aCarregar) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CorVitalidadeCoral
                    )
                }
            }

            UpcaSegmentedTabs(
                options = JanelaPassos.entries.map { it.rotulo },
                selectedIndex = JanelaPassos.entries.indexOf(janela),
                onSelect = { idx -> onSelecionarJanela(JanelaPassos.entries[idx]) }
            )

            if (dias.isNotEmpty()) {
                diaSelecionado?.let { dia ->
                    val p = (dia.passos ?: 0L).coerceAtLeast(0L)
                    val pct = calcularPercentagemObjetivo(p, objetivo)
                    val atingido = p >= objetivo && objetivo > 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(UpcaFieldBackground)
                            .border(1.dp, UpcaBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                dia.rotuloData,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = UpcaMuted
                            )
                            Text(
                                if (dia.passos != null) "${formatarNumeroPassos(p)} passos" else "Sem registo",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = UpcaTitle
                            )
                        }
                        if (dia.passos != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                UpcaStatusBadge(
                                    text = "$pct% da meta",
                                    textColor = if (atingido) UpcaSuccess else CorVitalidadeCoral,
                                    containerColor = if (atingido) UpcaSuccessSoft else CorVitalidadeCoral.copy(alpha = 0.14f)
                                )
                                Text(
                                    formatarDistanciaKm(estimarDistanciaMetros(p), estimada = true),
                                    fontSize = 11.sp,
                                    color = UpcaMuted,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }

                GraficoBarrasPassos(
                    dias = dias,
                    objetivo = objetivo,
                    indiceSelecionado = indiceSelecionado,
                    onSelecionarDia = { indiceSelecionado = it }
                )

                Text(
                    "Toque numa barra para ver os detalhes desse dia.",
                    fontSize = 11.sp,
                    color = UpcaMuted
                )

                HorizontalDivider(color = UpcaBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TileResumoPassos(
                        titulo = "Sequência",
                        valor = when (resumo.sequenciaAtual) {
                            1 -> "1 dia"
                            else -> "${resumo.sequenciaAtual} dias"
                        },
                        subtitulo = if (resumo.sequenciaAtual > 0) "Meta cumprida" else "Comece hoje",
                        destaque = resumo.sequenciaAtual > 0,
                        modifier = Modifier.weight(1f)
                    )
                    TileResumoPassos(
                        titulo = "Média diária",
                        valor = formatarNumeroPassos(resumo.mediaDiaria),
                        subtitulo = "passos / dia ativo",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TileResumoPassos(
                        titulo = "Melhor dia",
                        valor = resumo.melhorDia?.passos?.let { formatarNumeroPassos(it) } ?: "—",
                        subtitulo = resumo.melhorDia?.rotuloData ?: "Sem dados",
                        modifier = Modifier.weight(1f)
                    )
                    TileResumoPassos(
                        titulo = "Dias cumpridos",
                        valor = "${resumo.diasObjetivoCumprido} / ${dias.size}",
                        subtitulo = metrosPeriodo?.let { formatarDistanciaKm(it, estimada = false) }
                            ?: formatarDistanciaKm(estimarDistanciaMetros(resumo.totalPassos), estimada = true),
                        destaque = resumo.diasObjetivoCumprido == dias.size && dias.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else if (!aCarregar) {
                Text(
                    "Ainda não existem passos registados neste período.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
            }
        }
    }
}

@Composable
private fun TileResumoPassos(
    titulo: String,
    valor: String,
    subtitulo: String,
    modifier: Modifier = Modifier,
    destaque: Boolean = false
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(UpcaFieldBackground)
            .border(
                1.dp,
                if (destaque) UpcaSuccess.copy(alpha = 0.4f) else UpcaBorder,
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(titulo, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = UpcaMuted)
        Text(
            valor,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = if (destaque) UpcaSuccess else UpcaTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            subtitulo,
            fontSize = 11.sp,
            color = UpcaMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GraficoBarrasPassos(
    dias: List<DiaPassos>,
    objetivo: Int,
    indiceSelecionado: Int,
    onSelecionarDia: (Int) -> Unit
) {
    val corSucesso = UpcaSuccess
    val corCoral = CorVitalidadeCoral
    val corVazio = UpcaTabsBackground
    val corLinhaMeta = UpcaMuted.copy(alpha = 0.55f)
    val corSelecao = UpcaTitle
    val maximo = maxOf(
        dias.maxOfOrNull { it.passos ?: 0L } ?: 0L,
        objetivo.toLong(),
        100L
    ).toFloat()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(dias) {
                        detectTapGestures { toque ->
                            if (dias.isNotEmpty() && size.width > 0) {
                                val larguraColuna = size.width.toFloat() / dias.size
                                val idx = (toque.x / larguraColuna).toInt().coerceIn(0, dias.lastIndex)
                                onSelecionarDia(idx)
                            }
                        }
                    }
            ) {
                val topo = 14.dp.toPx()
                val base = size.height - 6.dp.toPx()
                val alturaUtil = (base - topo).coerceAtLeast(1f)
                val larguraColuna = size.width / dias.size
                val larguraBarra = (larguraColuna * if (dias.size <= 7) 0.52f else 0.64f)
                    .coerceIn(3.dp.toPx(), 28.dp.toPx())

                // Linha tracejada do objetivo diário
                val yMeta = base - (objetivo.toFloat() / maximo).coerceIn(0f, 1f) * alturaUtil
                drawLine(
                    color = corLinhaMeta,
                    start = Offset(0f, yMeta),
                    end = Offset(size.width, yMeta),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )

                dias.forEachIndexed { index, dia ->
                    val passos = (dia.passos ?: 0L).coerceAtLeast(0L)
                    val atingido = passos >= objetivo && objetivo > 0
                    val selecionado = index == indiceSelecionado
                    val corBase = when {
                        passos == 0L -> corVazio
                        atingido -> corSucesso
                        else -> corCoral
                    }
                    val corFinal = if (selecionado || passos == 0L) corBase else corBase.copy(alpha = 0.62f)
                    val alturaBarra = if (passos == 0L) {
                        4.dp.toPx()
                    } else {
                        ((passos.toFloat() / maximo) * alturaUtil).coerceAtLeast(6.dp.toPx())
                    }
                    val x = larguraColuna * index + (larguraColuna - larguraBarra) / 2f
                    val y = base - alturaBarra
                    val raio = (larguraBarra / 2f).coerceAtMost(8.dp.toPx())

                    drawRoundRect(
                        color = corFinal,
                        topLeft = Offset(x, y),
                        size = Size(larguraBarra, alturaBarra),
                        cornerRadius = CornerRadius(raio, raio)
                    )

                    if (selecionado) {
                        drawCircle(
                            color = corSelecao,
                            radius = 3.dp.toPx(),
                            center = Offset(x + larguraBarra / 2f, (y - 6.dp.toPx()).coerceAtLeast(4.dp.toPx()))
                        )
                    }
                }
            }

            Text(
                text = "Meta ${formatarNumeroPassos(objetivo.toLong())}",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = UpcaMuted,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(UpcaSurface.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        if (dias.size <= 7) {
            Row(Modifier.fillMaxWidth()) {
                dias.forEachIndexed { index, dia ->
                    val selecionado = index == indiceSelecionado
                    Text(
                        text = dia.rotuloCurto,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelecionarDia(index) }
                            .padding(vertical = 2.dp),
                        fontSize = 11.sp,
                        fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium,
                        color = if (selecionado) UpcaTitle else UpcaMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val marcas = listOf(0, dias.size / 3, (dias.size * 2) / 3, dias.lastIndex).distinct()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                marcas.forEach { idx ->
                    val texto = if (idx == dias.lastIndex) "Hoje" else dias[idx].rotuloCurto
                    Text(texto, fontSize = 10.sp, color = UpcaMuted)
                }
            }
        }
    }
}

@Composable
private fun CartaoLigacaoSaude(
    estado: EstadoAtividadePassos,
    suportaFixarWidget: Boolean,
    avisoWidget: String?,
    erroDefinicoes: Boolean,
    onPedirPermissoes: () -> Unit,
    onPedirSegundoPlano: () -> Unit,
    onGerirPermissoes: () -> Unit,
    onFixarWidget: () -> Unit
) {
    UpcaCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Health Connect e Widget", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)

            LinhaEstadoPermissao("Contagem de passos", estado.temPassos)
            LinhaEstadoPermissao("Distância percorrida", estado.temDistancia)
            LinhaEstadoPermissao("Widget em segundo plano", estado.temSegundoPlano)

            if (!estado.temPassos || !estado.temDistancia) {
                UpcaPrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onPedirPermissoes
                ) {
                    Text(
                        if (estado.temPassos) "Ativar leitura de distância" else "Ligar ao Health Connect",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (estado.temPassos && !estado.temSegundoPlano) {
                UpcaSecondaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    contentColor = UpcaBlue,
                    onClick = onPedirSegundoPlano
                ) {
                    Text("Atualizar widget com a app fechada", fontWeight = FontWeight.Medium)
                }
            }

            if (suportaFixarWidget) {
                UpcaSecondaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    contentColor = UpcaTitle,
                    onClick = onFixarWidget
                ) {
                    Text("Adicionar widget ao ecrã principal", fontWeight = FontWeight.Medium)
                }
            }

            avisoWidget?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
            }

            TextButton(onClick = onGerirPermissoes) {
                Text("Gerir permissões no Health Connect", color = UpcaBlue, fontWeight = FontWeight.SemiBold)
            }

            if (erroDefinicoes) {
                Text(
                    "Não foi possível abrir as definições de permissões.",
                    color = UpcaError,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun LinhaEstadoPermissao(titulo: String, ativo: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(titulo, style = MaterialTheme.typography.bodyMedium, color = UpcaTitle)
        UpcaStatusBadge(
            text = if (ativo) "Ativo" else "Por ativar",
            textColor = if (ativo) UpcaSuccess else UpcaMuted,
            containerColor = if (ativo) UpcaSuccessSoft else UpcaTabsBackground
        )
    }
}

@Composable
private fun DialogoObjetivoPassos(
    objetivoAtual: Int,
    onGuardar: (Int) -> Unit,
    onCancelar: () -> Unit
) {
    var texto by remember(objetivoAtual) { mutableStateOf(objetivoAtual.toString()) }
    val valorValido = texto.toIntOrNull()?.takeIf { it in OBJETIVO_PASSOS_MIN..OBJETIVO_PASSOS_MAX }

    AlertDialog(
        containerColor = UpcaSurface,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = onCancelar,
        title = {
            Text(
                "Objetivo diário de passos",
                style = MaterialTheme.typography.titleLarge,
                color = UpcaTitle
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Escolha uma meta sugerida ou introduza um valor personalizado:",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )

                OBJETIVOS_PASSOS_SUGERIDOS.chunked(2).forEach { linha ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        linha.forEach { sugestao ->
                            val selecionado = valorValido == sugestao.passos
                            Surface(
                                onClick = { texto = sugestao.passos.toString() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selecionado) CorVitalidadeCoral.copy(alpha = 0.14f) else UpcaFieldBackground,
                                border = BorderStroke(
                                    width = if (selecionado) 1.5.dp else 1.dp,
                                    color = if (selecionado) CorVitalidadeCoral else UpcaBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        formatarNumeroPassos(sugestao.passos.toLong()),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selecionado) CorVitalidadeCoral else UpcaTitle
                                    )
                                    Text(
                                        sugestao.rotulo,
                                        fontSize = 11.sp,
                                        color = UpcaMuted
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = texto,
                    onValueChange = { v -> texto = v.filter { it.isDigit() }.take(6) },
                    label = { Text("Passos por dia (100 a 100 000)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = upcaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            UpcaPrimaryButton(
                enabled = valorValido != null,
                onClick = { valorValido?.let(onGuardar) }
            ) {
                Text("Guardar", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) {
                Text("Cancelar", color = UpcaMuted)
            }
        }
    )
}

/**
 * Cartão compacto em cápsula na página inicial (inspirado no widget do ecrã principal),
 * com o emblema coral de vitalidade, contador `passos/objetivo` e anel de progresso.
 */
@RequiresApi(34)
@Composable
fun AtalhoPassos(onClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var passos by remember { mutableStateOf<Long?>(null) }
    var temPermissao by remember { mutableStateOf(false) }
    var pedido by remember { mutableIntStateOf(0) }

    val prefs = remember { context.getSharedPreferences("objetivo_passos", Context.MODE_PRIVATE) }
    val conta = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    var objetivo by remember(conta) { mutableIntStateOf(prefs.getInt(conta, OBJETIVO_PASSOS_PADRAO)) }

    DisposableEffect(lifecycle) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) pedido++
        }
        lifecycle.addObserver(observador)
        onDispose { lifecycle.removeObserver(observador) }
    }
    LaunchedEffect(pedido, conta) {
        objetivo = prefs.getInt(conta, OBJETIVO_PASSOS_PADRAO)
        temPermissao = context.checkSelfPermission(PERMISSAO_PASSOS) == PackageManager.PERMISSION_GRANTED
        passos = lerPassosDeHoje(context)
        passos?.let { WidgetPassos.guardar(context, it) }
    }

    AtalhoPassosConteudo(
        passos = passos,
        objetivo = objetivo,
        temPermissao = temPermissao,
        onClick = onClick
    )
}

@Composable
internal fun AtalhoPassosConteudo(
    passos: Long?,
    objetivo: Int,
    temPermissao: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val passosAtuais = (passos ?: 0L).coerceAtLeast(0L)
    val progresso = if (passos != null) progressoObjetivo(passosAtuais, objetivo) else 0f
    val progressoAnimado by animateFloatAsState(
        targetValue = progresso,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "atalhoPassosProgresso"
    )
    val atingido = passos != null && passosAtuais >= objetivo && objetivo > 0
    val percentagem = if (passos != null) calcularPercentagemObjetivo(passosAtuais, objetivo) else 0
    val corAnel = if (atingido) CorVitalidadeSucesso else CorVitalidadeCoral
    val corTrilhaAnel = Color(0x2EFFFFFF)

    val descricaoAcessibilidade = if (passos != null) {
        "${formatarPassosCompacto(passosAtuais)} de ${formatarPassosCompacto(objetivo.toLong())} passos hoje. Abrir atividade."
    } else {
        "Passos. Abrir atividade e Health Connect."
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = descricaoAcessibilidade },
        shape = RoundedCornerShape(28.dp),
        color = CorPillEscuro,
        border = BorderStroke(1.dp, CorPillBorda),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconeVitalidadePassos(
                modifier = Modifier.size(42.dp),
                objetivoAtingido = atingido
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        ) {
                            append(passos?.let { formatarPassosCompacto(it) } ?: "—")
                        }
                        withStyle(
                            SpanStyle(
                                color = CorPillTextoSecundario,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            )
                        ) {
                            append("/${formatarPassosCompacto(objetivo.toLong())}")
                        }
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        !temPermissao && passos == null -> "Passos · Ligar Health Connect"
                        atingido -> "Passos · Objetivo atingido"
                        else -> "Passos"
                    },
                    color = if (atingido) CorVitalidadeSucesso else CorPillTextoSecundario,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (passos != null) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            val espessura = 3.dp.toPx()
                            drawArc(
                                color = corTrilhaAnel,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = espessura)
                            )
                            if (progressoAnimado > 0f) {
                                drawArc(
                                    color = corAnel,
                                    startAngle = -90f,
                                    sweepAngle = progressoAnimado * 360f,
                                    useCenter = false,
                                    style = Stroke(width = espessura, cap = StrokeCap.Round)
                                )
                            }
                        }
                        if (atingido) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                tint = CorVitalidadeSucesso,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "${percentagem.coerceAtMost(99)}%",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = CorPillTextoSecundario,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// Devolve null se não houver permissão, dados ou acesso ao Health Connect
@RequiresApi(34)
private suspend fun lerPassosDeHoje(context: Context): Long? {
    if (context.checkSelfPermission(PERMISSAO_PASSOS) != PackageManager.PERMISSION_GRANTED) return null
    val gestor = context.getSystemService(HealthConnectManager::class.java) ?: return null
    val agora = Instant.now()
    val inicio = inicioDiaDosPassos(agora, ZoneId.systemDefault())
    if (inicio >= agora) return null
    val intervalo = TimeInstantRangeFilter.Builder().setStartTime(inicio).setEndTime(agora).build()
    return try {
        agregar(gestor, context, intervalo, StepsRecord.STEPS_COUNT_TOTAL) ?: 0L
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

// Sem o extra com o nome do pacote: essa versão é só para apps do sistema. Se falhar, abre as definições da app.
private fun abrirPermissoesSaude(context: Context): Boolean = listOf(
    Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS"),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
).any { runCatching { context.startActivity(it) }.isSuccess }

@RequiresApi(26)
internal fun inicioDiaDosPassos(agora: Instant, zona: ZoneId): Instant =
    agora.atZone(zona).toLocalDate().atStartOfDay(zona).toInstant()

@RequiresApi(34)
private suspend fun lerAtividade(context: Context, diasJanela: Int): EstadoAtividadePassos {
    fun tem(permissao: String) = context.checkSelfPermission(permissao) == PackageManager.PERMISSION_GRANTED
    val base = EstadoAtividadePassos(
        aCarregar = false,
        temPassos = tem(PERMISSAO_PASSOS),
        temDistancia = tem(PERMISSAO_DISTANCIA),
        temSegundoPlano = tem(PERMISSAO_SEGUNDO_PLANO)
    )
    val gestor = context.getSystemService(HealthConnectManager::class.java) ?: return base.copy(erro = true)
    val agora = Instant.now()
    val zona = ZoneId.systemDefault()
    val hoje = agora.atZone(zona).toLocalDate()
    val horaAtual = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()).format(agora.atZone(zona))
    val diasDaSemana = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    val formatoDiaMes = DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("pt-PT"))

    fun intervalo(inicio: Instant, fim: Instant) =
        TimeInstantRangeFilter.Builder().setStartTime(inicio).setEndTime(fim).build()

    return try {
        val totalDias = diasJanela.coerceAtLeast(1)
        val datas = (totalDias - 1 downTo 0).map { atras -> hoje.minusDays(atras.toLong()) }

        val diasPeriodo = if (base.temPassos) {
            coroutineScope {
                datas.chunked(7).flatMap { lote ->
                    lote.map { dia ->
                        async {
                            val inicio = dia.atStartOfDay(zona).toInstant()
                            val fim = minOf(dia.plusDays(1).atStartOfDay(zona).toInstant(), agora)
                            val passos = if (fim > inicio) {
                                agregar(gestor, context, intervalo(inicio, fim), StepsRecord.STEPS_COUNT_TOTAL)
                            } else null
                            val diaSemana = diasDaSemana[dia.dayOfWeek.value - 1]
                            val dataCurta = dia.format(formatoDiaMes)
                            DiaPassos(
                                dataIso = dia.toString(),
                                rotuloCurto = if (totalDias <= 7) diaSemana else dataCurta,
                                rotuloData = if (dia == hoje) "Hoje, $dataCurta" else "$diaSemana, $dataCurta",
                                passos = passos
                            )
                        }
                    }.awaitAll()
                }
            }
        } else emptyList()

        val blocosHoje = if (base.temPassos) {
            val faixas = listOf(
                Triple("Madrugada", "00–06h", 0 to 6),
                Triple("Manhã", "06–12h", 6 to 12),
                Triple("Tarde", "12–18h", 12 to 18),
                Triple("Noite", "18–24h", 18 to 24)
            )
            coroutineScope {
                faixas.map { (rotulo, legenda, horas) ->
                    async {
                        val inicio = hoje.atTime(LocalTime.of(horas.first, 0)).atZone(zona).toInstant()
                        val fimTeorico = if (horas.second == 24) {
                            hoje.plusDays(1).atStartOfDay(zona).toInstant()
                        } else {
                            hoje.atTime(LocalTime.of(horas.second, 0)).atZone(zona).toInstant()
                        }
                        val fim = minOf(fimTeorico, agora)
                        val passosBloco = if (fim > inicio) {
                            agregar(gestor, context, intervalo(inicio, fim), StepsRecord.STEPS_COUNT_TOTAL) ?: 0L
                        } else 0L
                        PeriodoDiaPassos(rotulo = rotulo, faixaHoraria = legenda, passos = passosBloco)
                    }
                }.awaitAll()
            }
        } else emptyList()

        suspend fun metrosDesde(inicio: Instant): Double? =
            if (base.temDistancia && agora > inicio) {
                agregar(gestor, context, intervalo(inicio, agora), DistanceRecord.DISTANCE_TOTAL)?.inMeters
            } else null

        val inicioHoje = inicioDiaDosPassos(agora, zona)
        val inicioPeriodo = hoje.minusDays((totalDias - 1).toLong()).atStartOfDay(zona).toInstant()

        base.copy(
            passosHoje = diasPeriodo.lastOrNull()?.passos,
            metrosHoje = metrosDesde(inicioHoje),
            blocosHoje = blocosHoje,
            diasPeriodo = diasPeriodo,
            metrosPeriodo = metrosDesde(inicioPeriodo),
            horaAtualizacao = horaAtual
        )
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        base.copy(erro = true, horaAtualizacao = horaAtual)
    }
}

@RequiresApi(34)
private suspend fun <T : Any> agregar(
    gestor: HealthConnectManager,
    context: Context,
    intervalo: TimeInstantRangeFilter,
    tipo: AggregationType<T>
): T? {
    val pedido = AggregateRecordsRequest.Builder<T>(intervalo).addAggregationType(tipo).build()
    return suspendCancellableCoroutine { continuacao ->
        gestor.aggregate(
            pedido,
            context.mainExecutor,
            object : OutcomeReceiver<AggregateRecordsResponse<T>, HealthConnectException> {
                override fun onResult(result: AggregateRecordsResponse<T>) {
                    continuacao.resume(result.get(tipo))
                }

                override fun onError(error: HealthConnectException) {
                    continuacao.resumeWithException(error)
                }
            }
        )
    }
}

class PrivacidadeSaude : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UpcaCareTheme {
                Surface(Modifier.fillMaxSize(), color = UpcaBackground) {
                    Column(
                        modifier = Modifier
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            "Privacidade no Health Connect",
                            style = MaterialTheme.typography.headlineSmall,
                            color = UpcaTitle
                        )
                        UpcaCard(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "A UpcaCare pede acesso aos passos e à distância para apresentar os totais de hoje e o histórico recente neste dispositivo.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    "A UpcaCare não guarda, envia ou partilha esses totais nem altera dados no Health Connect.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    "Pode retirar a autorização nas permissões do Health Connect a qualquer momento.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        UpcaPrimaryButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Fechar", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}
