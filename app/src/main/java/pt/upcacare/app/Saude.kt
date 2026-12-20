package pt.upcacare.app

import android.content.ActivityNotFoundException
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
import pt.upcacare.app.ui.theme.UpcaCareTheme

private const val PERMISSAO_PASSOS = "android.permission.health.READ_STEPS"

@Composable
fun SaudeView() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Passos de hoje", style = MaterialTheme.typography.titleLarge)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            PassosHealthConnect()
        } else {
            Text("Esta funcionalidade requer Android 14 ou posterior.")
        }
    }
}

private sealed interface EstadoPassos {
    data object SemPermissao : EstadoPassos
    data object ACarregar : EstadoPassos
    data object Indisponivel : EstadoPassos
    data object Erro : EstadoPassos
    data class Resultado(val total: Long?) : EstadoPassos
}

@RequiresApi(34)
@Composable
private fun PassosHealthConnect() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val gestor = remember(context) { context.getSystemService(HealthConnectManager::class.java) }
    if (gestor == null) {
        Text("O Health Connect está indisponível neste dispositivo.")
        return
    }

    var estado by remember { mutableStateOf<EstadoPassos>(EstadoPassos.ACarregar) }
    var pediuPermissao by rememberSaveable { mutableStateOf(false) }
    var emPrimeiroPlano by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var pedido by remember { mutableIntStateOf(0) }
    var erroDefinicoes by remember { mutableStateOf(false) }

    DisposableEffect(lifecycle) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                estado = EstadoPassos.ACarregar
                pedido++
                emPrimeiroPlano = true
            }
            if (evento == Lifecycle.Event.ON_PAUSE) emPrimeiroPlano = false
        }
        lifecycle.addObserver(observador)
        onDispose { lifecycle.removeObserver(observador) }
    }

    val permissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedida ->
        estado = if (concedida) EstadoPassos.ACarregar else EstadoPassos.SemPermissao
        pedido++
    }

    LaunchedEffect(gestor, emPrimeiroPlano, pedido) {
        if (!emPrimeiroPlano) return@LaunchedEffect
        if (context.checkSelfPermission(PERMISSAO_PASSOS) != PackageManager.PERMISSION_GRANTED) {
            estado = EstadoPassos.SemPermissao
            return@LaunchedEffect
        }
        estado = EstadoPassos.ACarregar
        estado = try {
            EstadoPassos.Resultado(lerPassosDeHoje(gestor, context))
        } catch (_: SecurityException) {
            EstadoPassos.SemPermissao
        } catch (e: HealthConnectException) {
            when (e.errorCode) {
                HealthConnectException.ERROR_SECURITY -> EstadoPassos.SemPermissao
                HealthConnectException.ERROR_UNSUPPORTED_OPERATION -> EstadoPassos.Indisponivel
                else -> EstadoPassos.Erro
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IllegalStateException) {
            EstadoPassos.Indisponivel
        }
    }

    when (val atual = estado) {
        EstadoPassos.SemPermissao -> {
            Text(
                if (pediuPermissao) "A permissão para ler os passos não foi concedida."
                else "Autorize a leitura dos passos para ver o total de hoje."
            )
            Button(onClick = {
                pediuPermissao = true
                permissao.launch(PERMISSAO_PASSOS)
            }) { Text("Pedir permissão") }
        }
        EstadoPassos.ACarregar -> CircularProgressIndicator()
        EstadoPassos.Indisponivel -> Text("O Health Connect está indisponível neste dispositivo.")
        EstadoPassos.Erro -> Text("Não foi possível carregar os passos de hoje.")
        is EstadoPassos.Resultado -> {
            val total = atual.total
            if (total == null) {
                Text("Ainda não há passos registados hoje.")
            } else {
                val numero = NumberFormat.getIntegerInstance().format(total)
                Text(
                    if (total == 1L) "$numero passo" else "$numero passos",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }
    }

    if (estado == EstadoPassos.Erro || estado == EstadoPassos.Indisponivel || estado is EstadoPassos.Resultado) {
        Button(onClick = { pedido++ }) { Text("Atualizar") }
    }

    TextButton(onClick = {
        erroDefinicoes = false
        try {
            context.startActivity(
                Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS)
                    .putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
            )
        } catch (_: ActivityNotFoundException) {
            erroDefinicoes = true
        } catch (_: SecurityException) {
            erroDefinicoes = true
        }
    }) { Text("Gerir permissões") }
    if (erroDefinicoes) Text("Não foi possível abrir as permissões do Health Connect.")
}

@RequiresApi(26)
internal fun inicioDiaDosPassos(agora: Instant, zona: ZoneId): Instant =
    agora.atZone(zona).toLocalDate().atStartOfDay(zona).toInstant()

@RequiresApi(34)
private suspend fun lerPassosDeHoje(gestor: HealthConnectManager, context: Context): Long? {
    val agora = Instant.now()
    val inicio = inicioDiaDosPassos(agora, ZoneId.systemDefault())
    if (inicio == agora) return null
    val intervalo = TimeInstantRangeFilter.Builder().setStartTime(inicio).setEndTime(agora).build()
    val pedido = AggregateRecordsRequest.Builder<Long>(intervalo)
        .addAggregationType(StepsRecord.STEPS_COUNT_TOTAL)
        .build()
    return suspendCancellableCoroutine { continuacao ->
        gestor.aggregate(
            pedido,
            context.mainExecutor,
            object : OutcomeReceiver<AggregateRecordsResponse<Long>, HealthConnectException> {
                override fun onResult(result: AggregateRecordsResponse<Long>) {
                    continuacao.resume(result.get(StepsRecord.STEPS_COUNT_TOTAL))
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
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Privacidade no Health Connect", style = MaterialTheme.typography.titleLarge)
                        Text("A UpcaCare pede acesso aos passos para apresentar o total de hoje neste dispositivo.")
                        Text("A UpcaCare não guarda, envia ou partilha o total de passos nem altera dados no Health Connect.")
                        Text("Pode retirar a autorização nas permissões do Health Connect a qualquer momento.")
                        TextButton(onClick = { finish() }) { Text("Fechar") }
                    }
                }
            }
        }
    }
}
