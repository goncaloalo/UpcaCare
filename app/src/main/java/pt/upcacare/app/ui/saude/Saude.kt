package pt.upcacare.app

import pt.upcacare.app.widget.WidgetPassos
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import com.google.firebase.auth.FirebaseAuth
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import android.health.connect.datatypes.AggregationType
import android.health.connect.datatypes.DistanceRecord
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Row
import java.util.Locale
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.health.connect.AggregateRecordsRequest
import android.health.connect.AggregateRecordsResponse
import android.health.connect.HealthConnectException
import android.health.connect.HealthConnectManager
import android.health.connect.TimeInstantRangeFilter
import android.health.connect.datatypes.StepsRecord
import android.os.Build
import android.os.Bundle
import android.os.OutcomeReceiver
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaCareTheme
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle

private const val PERMISSAO_PASSOS = "android.permission.health.READ_STEPS"
private const val PERMISSAO_DISTANCIA = "android.permission.health.READ_DISTANCE"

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
            Text("Esta funcionalidade requer Android 14 ou posterior.", color = UpcaMuted)
        }
    }
}

private data class Atividade(
    val temPassos: Boolean,
    val temDistancia: Boolean,
    val passos: Long? = null,
    val metros: Double? = null,
    val semana: List<Pair<String, Long?>> = emptyList(),
    val metrosSemana: Double? = null,
    val erro: Boolean = false
)

// Cartão com os passos e os quilómetros de hoje (usado na página inicial e no ecrã Health Connect)
@RequiresApi(34)
@Composable
fun CartaoPassos(mostrarSemana: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var atividade by remember { mutableStateOf<Atividade?>(null) }
    var pedido by remember { mutableIntStateOf(0) }
    var erroDefinicoes by remember { mutableStateOf(false) }

    // Volta a ler sempre que o ecrã regressa (por exemplo, depois das definições)
    DisposableEffect(lifecycle) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) pedido++
        }
        lifecycle.addObserver(observador)
        onDispose { lifecycle.removeObserver(observador) }
    }
    val permissoes = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { pedido++ }

    // Objetivo pessoal: guardado neste telemóvel, separado por utilizador
    val prefs = remember { context.getSharedPreferences("objetivo_passos", Context.MODE_PRIVATE) }
    val conta = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    var objetivo by remember(conta) { mutableIntStateOf(prefs.getInt(conta, 8000)) }
    var aEditar by remember { mutableStateOf(false) }
    var texto by remember { mutableStateOf("") }

    if (aEditar) {
        val novo = texto.toIntOrNull()?.takeIf { it in 100..100_000 }
        AlertDialog(
            onDismissRequest = { aEditar = false },
            title = { Text("Objetivo diário de passos") },
            text = {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { v -> texto = v.filter { it.isDigit() }.take(6) },
                    label = { Text("Entre 100 e 100000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(enabled = novo != null, onClick = {
                    objetivo = novo ?: return@TextButton
                    prefs.edit().putInt(conta, objetivo).apply()
                    WidgetPassos.atualizar(context)
                    aEditar = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { aEditar = false }) { Text("Cancelar") } }
        )
    }

    LaunchedEffect(pedido) {
        atividade = lerAtividade(context)
        atividade?.let { a -> a.passos?.let { WidgetPassos.guardar(context, it, a.metros) } }
    }

    atividade?.takeIf { mostrarSemana && it.temPassos }?.let { PainelPassos(it, objetivo) }

    UpcaCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (mostrarSemana) "Objetivo e histórico" else "Atividade de hoje", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
            val atual = atividade
            if (atual == null) {
                CircularProgressIndicator(color = UpcaBlue)
                return@Column
            }
            if (!mostrarSemana && (atual.temPassos || atual.temDistancia)) {
                Row(Modifier.fillMaxWidth()) {
                    Valor(atual.passos?.let { NumberFormat.getIntegerInstance().format(it) } ?: "—", "passos", Modifier.weight(1f))
                    Valor(atual.metros?.let { String.format(Locale.getDefault(), "%.2f", it / 1000) } ?: "—", "km", Modifier.weight(1f))
                }
            }
            if (atual.temPassos) {
                if (!mostrarSemana) LinearProgressIndicator(
                    progress = { ((atual.passos ?: 0L).toFloat() / objetivo).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = UpcaBlue,
                    trackColor = UpcaBlueSoft
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if ((atual.passos ?: 0L) >= objetivo) "Objetivo de $objetivo passos atingido!"
                        else "Objetivo: $objetivo passos",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { texto = objetivo.toString(); aEditar = true }) { Text("Alterar", color = UpcaBlue) }
                }
            }
            if (mostrarSemana && atual.semana.isNotEmpty()) {
                Text("Últimos 7 dias", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                GraficoSemana(atual.semana)
                atual.metrosSemana?.let {
                    Text(
                        "Distância nos 7 dias: " + String.format(Locale.getDefault(), "%.2f km", it / 1000),
                        style = MaterialTheme.typography.bodyMedium,
                        color = UpcaTitle
                    )
                }
            }
            if (atual.erro) {
                Text("Não foi possível ler os dados.", color = UpcaError, style = MaterialTheme.typography.bodySmall)
            }
            if (!atual.temPassos || !atual.temDistancia) {
                UpcaPrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { permissoes.launch(arrayOf(PERMISSAO_PASSOS, PERMISSAO_DISTANCIA)) }
                ) { Text("Ligar ao Health Connect", fontWeight = FontWeight.Medium) }
            }
            val segundoPlano = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"
            if (mostrarSemana && atual.temPassos &&
                context.checkSelfPermission(segundoPlano) != PackageManager.PERMISSION_GRANTED
            ) {
                TextButton(onClick = { permissoes.launch(arrayOf(segundoPlano)) }) {
                    Text("Atualizar o widget com a app fechada", color = UpcaBlue)
                }
            }
            TextButton(onClick = { erroDefinicoes = !abrirPermissoesSaude(context) }) {
                Text("Gerir permissões", color = UpcaBlue, fontWeight = FontWeight.SemiBold)
            }
            if (erroDefinicoes) {
                Text("Não foi possível abrir as definições.", color = UpcaError, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private val TextoForte: Color @Composable @ReadOnlyComposable get() = UpcaTitle
private val TextoSuave: Color @Composable @ReadOnlyComposable get() = UpcaMuted
private val Destaque: Color @Composable @ReadOnlyComposable get() = UpcaBlue

@Composable
private fun PainelPassos(dados: Atividade, objetivo: Int) {
    val passos = dados.passos ?: 0L
    val km = dados.metros?.div(1000)
    val corFundoArco = UpcaBlueSoft
    val corDestaque = Destaque
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(UpcaSurface)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val progresso = (passos.toFloat() / objetivo).coerceIn(0f, 1f) * 360f
                drawArc(corFundoArco, 0f, 360f, false, style = Stroke(8.dp.toPx()))
                drawArc(corDestaque.copy(alpha = 0.15f), -90f, progresso, false, style = Stroke(20.dp.toPx(), cap = StrokeCap.Round))
                drawArc(corDestaque, -90f, progresso, false, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(NumberFormat.getIntegerInstance().format(passos), color = TextoForte, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Text("passos", color = TextoSuave, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("≈ ${(passos * 0.04).toInt()} kcal", color = TextoSuave, fontSize = 13.sp)
                    Text(km?.let { String.format(Locale.getDefault(), "%.2f km", it) } ?: "— km", color = TextoSuave, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun GraficoSemana(semana: List<Pair<String, Long?>>) {
    val valores = semana.map { it.second ?: 0L }
    val corDestaque = Destaque
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            val maximo = maxOf(valores.maxOrNull() ?: 0L, 1L).toFloat()
            val coluna = size.width / valores.size
            // Cada ponto fica centrado por cima do respetivo dia
            fun x(i: Int) = coluna * (i + 0.5f)
            fun y(i: Int) = size.height - 6.dp.toPx() - valores[i] / maximo * (size.height - 12.dp.toPx())
            val linha = Path().apply {
                moveTo(x(0), y(0))
                for (i in 1 until valores.size) {
                    val meio = (x(i - 1) + x(i)) / 2
                    cubicTo(meio, y(i - 1), meio, y(i), x(i), y(i))
                }
            }
            val area = Path().apply {
                addPath(linha)
                lineTo(x(valores.lastIndex), size.height)
                lineTo(x(0), size.height)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(corDestaque.copy(alpha = 0.35f), Color.Transparent)))
            drawPath(linha, corDestaque, style = Stroke(3.dp.toPx()))
            valores.indices.forEach { drawCircle(corDestaque, 4.dp.toPx(), Offset(x(it), y(it))) }
        }
        Row(Modifier.fillMaxWidth()) {
            semana.forEach { (dia, passos) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(passos?.toString() ?: "—", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextoForte)
                    Text(dia, fontSize = 10.sp, color = TextoSuave, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

// Atalho pequeno da página inicial: passos de hoje, abre a página com os detalhes
@RequiresApi(34)
@Composable
fun AtalhoPassos(onClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var passos by remember { mutableStateOf<Long?>(null) }
    var pedido by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycle) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) pedido++
        }
        lifecycle.addObserver(observador)
        onDispose { lifecycle.removeObserver(observador) }
    }
    LaunchedEffect(pedido) {
        passos = lerPassosDeHoje(context)
        passos?.let { WidgetPassos.guardar(context, it) }
    }

    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = UpcaBlueSoft) {
        Text(
            passos?.let { NumberFormat.getIntegerInstance().format(it) + " passos" } ?: "Passos",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = UpcaBlue,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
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
        agregar(gestor, context, intervalo, StepsRecord.STEPS_COUNT_TOTAL)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun Valor(numero: String, unidade: String, modifier: Modifier) {
    Column(modifier) {
        Text(numero, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = UpcaBlue)
        Text(unidade, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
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
private suspend fun lerAtividade(context: Context): Atividade {
    fun tem(permissao: String) = context.checkSelfPermission(permissao) == PackageManager.PERMISSION_GRANTED
    val base = Atividade(temPassos = tem(PERMISSAO_PASSOS), temDistancia = tem(PERMISSAO_DISTANCIA))
    val gestor = context.getSystemService(HealthConnectManager::class.java) ?: return base.copy(erro = true)
    val agora = Instant.now()
    val zona = ZoneId.systemDefault()
    val hoje = agora.atZone(zona).toLocalDate()
    // Abreviaturas fixas (segunda a domingo): em pt-PT o formato "EEE" pode devolver o nome comprido
    val diasDaSemana = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    fun intervalo(inicio: Instant, fim: Instant) =
        TimeInstantRangeFilter.Builder().setStartTime(inicio).setEndTime(fim).build()
    return try {
        val semana = if (base.temPassos) (6L downTo 0L).map { atras ->
            val dia = hoje.minusDays(atras)
            val inicio = dia.atStartOfDay(zona).toInstant()
            val fim = minOf(dia.plusDays(1).atStartOfDay(zona).toInstant(), agora)
            val passos = if (fim > inicio) {
                agregar(gestor, context, intervalo(inicio, fim), StepsRecord.STEPS_COUNT_TOTAL)
            } else null
            diasDaSemana[dia.dayOfWeek.value - 1] to passos
        } else emptyList()

        suspend fun metrosDesde(inicio: Instant): Double? =
            if (base.temDistancia && agora > inicio) {
                agregar(gestor, context, intervalo(inicio, agora), DistanceRecord.DISTANCE_TOTAL)?.inMeters
            } else null

        base.copy(
            passos = semana.lastOrNull()?.second,
            metros = metrosDesde(inicioDiaDosPassos(agora, zona)),
            semana = semana,
            metrosSemana = metrosDesde(hoje.minusDays(6).atStartOfDay(zona).toInstant())
        )
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        base.copy(erro = true)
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
                        Text("Privacidade no Health Connect", style = MaterialTheme.typography.headlineSmall, color = UpcaTitle)
                        UpcaCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("A UpcaCare pede acesso aos passos e à distância para apresentar os totais de hoje neste dispositivo.", style = MaterialTheme.typography.bodyMedium)
                                Text("A UpcaCare não guarda, envia ou partilha esses totais nem altera dados no Health Connect.", style = MaterialTheme.typography.bodyMedium)
                                Text("Pode retirar a autorização nas permissões do Health Connect a qualquer momento.", style = MaterialTheme.typography.bodyMedium)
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