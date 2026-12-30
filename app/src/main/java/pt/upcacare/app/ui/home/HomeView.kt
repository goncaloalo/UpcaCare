package pt.upcacare.app.ui.home

import android.os.Build
import pt.upcacare.app.AtalhoPassos
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.TomaAcoes
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.cronic.CartaoRegistoMedicaoCronica
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.stock.AlertasStockEReceitas
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTabsBackground
import pt.upcacare.app.ui.theme.UpcaTeal
import pt.upcacare.app.ui.theme.UpcaTealSoft
import pt.upcacare.app.ui.theme.UpcaTitle
import pt.upcacare.app.ui.theme.UpcaWarning
import pt.upcacare.app.ui.theme.UpcaWarningSoft
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Página inicial: resumo do dia (tomas, próximos exames e alertas) com atalhos para as funcionalidades.
@Composable
fun HomeView(
    modifier: Modifier = Modifier,
    onExames: () -> Unit = {},
    onMedicamentos: () -> Unit = {},
    onCalendario: () -> Unit = {},
    onAlertas: () -> Unit = {},
    onPerfil: () -> Unit = {},
    onStock: () -> Unit = {},
    onReceitas: () -> Unit = {},
    onSaude: () -> Unit = {},
    onCronicas: () -> Unit = {},
    onRegistarMedicao: (TipoSinalVital) -> Unit = {}
) {
    val viewModel: HomeViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    val scope = rememberCoroutineScope()
    val formatoHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val formatoData = remember { SimpleDateFormat("EEEE, d 'de' MMMM", Locale.forLanguageTag("pt-PT")) }
    val formatoExame = remember { SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.getDefault()) }

    var tomaSelecionada by remember { mutableStateOf<TomaDeHoje?>(null) }
    var aEscolherAdiar by remember { mutableStateOf(false) }
    var aProcessarToma by remember { mutableStateOf(false) }
    var erroToma by remember { mutableStateOf<String?>(null) }
    val agora by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000L)
            value = System.currentTimeMillis()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (estado.nome != null) "Olá, ${estado.nome}!" else "Olá!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = UpcaTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    formatoData.format(Date()).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                AtalhoPassos(onClick = onSaude)
            }
        }

        estado.erro?.let {
            UpcaCard(containerColor = UpcaErrorSoft, borderColor = UpcaError.copy(alpha = 0.25f)) {
                Text(
                    it,
                    color = UpcaError,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // --- Tomas de hoje ---
        UpcaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UpcaIconBadge(icon = Icons.Filled.Favorite, tint = UpcaBlue, containerColor = UpcaBlueSoft)
                    Column(Modifier.weight(1f)) {
                        Text("Tomas de hoje", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (estado.tomasHoje.isEmpty()) {
                                if (estado.aCarregar) "A carregar…" else "Sem tomas previstas para hoje."
                            } else {
                                "${estado.tomasFeitas} de ${estado.tomasHoje.size} tomadas"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                    }
                    TextButton(onClick = onMedicamentos) {
                        Text("Ver", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpcaBlue)
                    }
                }

                if (estado.tomasHoje.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { estado.tomasFeitas.toFloat() / estado.tomasHoje.size },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = UpcaBlue,
                        trackColor = UpcaBlueSoft
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        estado.tomasHoje.take(6).forEach { toma ->
                            val passadoPorConfirmar = toma.estado == "pendente" && toma.hora < agora
                            val adiada = toma.estado == "pendente" && toma.adiada
                            val podeAlterar = toma.estado == "realizada" || toma.estado == "nao_realizada" || passadoPorConfirmar || adiada
                            val (rotulo, corTexto, corFundo) = when {
                                toma.estado == "realizada" -> Triple("tomada", UpcaSuccess, UpcaSuccessSoft)
                                toma.estado == "nao_realizada" || passadoPorConfirmar -> Triple("não tomada", UpcaError, UpcaErrorSoft)
                                adiada -> Triple("adiada", UpcaWarning, UpcaWarningSoft)
                                else -> Triple("por confirmar", UpcaMuted, UpcaTabsBackground)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(UpcaFieldBackground, RoundedCornerShape(12.dp))
                                    .then(
                                        if (podeAlterar) {
                                            Modifier.clickable(role = Role.Button) {
                                                tomaSelecionada = toma
                                                aEscolherAdiar = false
                                                erroToma = null
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    formatoHora.format(Date(toma.hora)),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = UpcaBlue
                                )
                                Text(
                                    toma.nome,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = UpcaTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                UpcaStatusBadge(text = rotulo, textColor = corTexto, containerColor = corFundo)
                            }
                        }
                    }
                }
            }
        }

        // --- Acompanhamento diário (doenças crónicas indicadas no perfil) ---
        if (estado.medicoesCronicasHoje.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Acompanhamento diário",
                            style = MaterialTheme.typography.titleMedium,
                            color = UpcaTitle
                        )
                        Text(
                            estado.doencasCronicas.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onCronicas) {
                        Text("Gerir", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpcaBlue)
                    }
                }
                estado.medicoesCronicasHoje.forEach { medicao ->
                    CartaoRegistoMedicaoCronica(
                        tipo = medicao.tipo,
                        ultimaHoje = medicao.ultimoRegistoHoje,
                        onClick = { onRegistarMedicao(medicao.tipo) }
                    )
                }
            }
        }

        // --- Próximos exames ---
        UpcaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UpcaIconBadge(icon = Icons.Filled.Info, tint = UpcaTeal, containerColor = UpcaTealSoft)
                    Column(Modifier.weight(1f)) {
                        Text("Próximos exames", style = MaterialTheme.typography.titleMedium)
                        if (estado.proximosExames.isEmpty()) {
                            Text(
                                if (estado.aCarregar) "A carregar…" else "Sem exames agendados.",
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                        }
                    }
                    TextButton(onClick = onExames) {
                        Text("Ver", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UpcaBlue)
                    }
                }

                if (estado.proximosExames.isNotEmpty()) {
                    estado.proximosExames.forEachIndexed { index, exame ->
                        if (index > 0) HorizontalDivider(color = UpcaBorder)
                        Column(
                            modifier = Modifier.padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(exame.nome ?: "Exame", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = UpcaTitle)
                            Text(
                                listOfNotNull(
                                    exame.dataHora?.toDate()?.let { formatoExame.format(it) },
                                    exame.local?.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                        }
                    }
                }
            }
        }

        AlertasStockEReceitas(onStock = onStock, onReceitas = onReceitas)
    }

    tomaSelecionada?.let { toma ->
        DialogAcaoToma(
            toma = toma,
            horaTexto = formatoHora.format(Date(toma.hora)),
            aEscolherAdiar = aEscolherAdiar,
            aProcessar = aProcessarToma,
            erro = erroToma,
            onAbrirAdiar = {
                aEscolherAdiar = true
                erroToma = null
            },
            onVoltar = {
                aEscolherAdiar = false
                erroToma = null
            },
            onFechar = {
                if (!aProcessarToma) {
                    tomaSelecionada = null
                    aEscolherAdiar = false
                    erroToma = null
                }
            },
            onRegistar = { realizada ->
                aProcessarToma = true
                erroToma = null
                scope.launch {
                    try {
                        viewModel.atualizarEstadoToma(toma, realizada)
                        tomaSelecionada = null
                        aEscolherAdiar = false
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (_: Exception) {
                        erroToma = "Não foi possível atualizar a toma. Verifique a ligação à internet e tente novamente."
                    } finally {
                        aProcessarToma = false
                    }
                }
            },
            onAdiar = { minutos ->
                aProcessarToma = true
                erroToma = null
                scope.launch {
                    try {
                        viewModel.adiarToma(toma, minutos)
                        tomaSelecionada = null
                        aEscolherAdiar = false
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (_: Exception) {
                        erroToma = "Não foi possível adiar a toma. Verifique a ligação à internet e tente novamente."
                    } finally {
                        aProcessarToma = false
                    }
                }
            },
            onAdiarHora = { hora, minuto ->
                aProcessarToma = true
                erroToma = null
                scope.launch {
                    try {
                        viewModel.adiarTomaParaHora(toma, hora, minuto)
                        tomaSelecionada = null
                        aEscolherAdiar = false
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (_: Exception) {
                        erroToma = "Não foi possível adiar a toma. Verifique a ligação à internet e tente novamente."
                    } finally {
                        aProcessarToma = false
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogAcaoToma(
    toma: TomaDeHoje,
    horaTexto: String,
    aEscolherAdiar: Boolean,
    aProcessar: Boolean,
    erro: String?,
    onAbrirAdiar: () -> Unit,
    onVoltar: () -> Unit,
    onFechar: () -> Unit,
    onRegistar: (Boolean) -> Unit,
    onAdiar: (Int) -> Unit,
    onAdiarHora: (Int, Int) -> Unit
) {
    var aEscolherHora by remember { mutableStateOf(false) }

    AlertDialog(
        containerColor = UpcaSurface,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = onFechar,
        title = {
            Text(
                if (aEscolherAdiar) "Adiar por quanto tempo?" else toma.nome,
                style = MaterialTheme.typography.titleLarge,
                color = UpcaTitle
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (aEscolherAdiar) "${toma.nome} · $horaTexto"
                    else "Prevista para as $horaTexto. Escolha uma opção:",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )

                if (!aEscolherAdiar) {
                    UpcaPrimaryButton(
                        onClick = { onRegistar(true) },
                        enabled = !aProcessar,
                        containerColor = UpcaSuccess,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tomei", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onAbrirAdiar,
                        enabled = !aProcessar,
                        shape = UpcaControlShape,
                        border = BorderStroke(1.5.dp, UpcaBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = UpcaSurface,
                            contentColor = UpcaBlue
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Adiar", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onRegistar(false) },
                        enabled = !aProcessar,
                        shape = UpcaControlShape,
                        border = BorderStroke(1.5.dp, UpcaError.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = UpcaErrorSoft,
                            contentColor = UpcaError
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Não tomei", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    TomaAcoes.OPCOES_ADIAR.forEach { (minutos, rotulo) ->
                        UpcaPrimaryButton(
                            onClick = { onAdiar(minutos) },
                            enabled = !aProcessar,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(rotulo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = { aEscolherHora = true },
                        enabled = !aProcessar,
                        shape = UpcaControlShape,
                        border = BorderStroke(1.5.dp, UpcaBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = UpcaSurface,
                            contentColor = UpcaBlue
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Hora personalizada", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                erro?.let {
                    Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                enabled = !aProcessar,
                onClick = if (aEscolherAdiar) onVoltar else onFechar
            ) {
                Text(if (aEscolherAdiar) "Voltar" else "Cancelar", color = UpcaMuted)
            }
        }
    )

    if (aEscolherHora) {
        val inicial = remember {
            Calendar.getInstance().apply { add(Calendar.MINUTE, 15) }
        }
        val estadoHora = rememberTimePickerState(
            initialHour = inicial.get(Calendar.HOUR_OF_DAY),
            initialMinute = inicial.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { if (!aProcessar) aEscolherHora = false },
            title = { Text("Escolher hora", style = MaterialTheme.typography.titleLarge, color = UpcaTitle) },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                UpcaPrimaryButton(
                    enabled = !aProcessar,
                    onClick = {
                        aEscolherHora = false
                        onAdiarHora(estadoHora.hour, estadoHora.minute)
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(enabled = !aProcessar, onClick = { aEscolherHora = false }) {
                    Text("Cancelar", color = UpcaMuted)
                }
            }
        )
    }
}