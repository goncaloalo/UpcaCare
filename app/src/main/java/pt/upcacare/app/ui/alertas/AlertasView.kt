package pt.upcacare.app.ui.alertas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.NotificacoesHelper
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.upcaSwitchColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTabsBackground
import pt.upcacare.app.ui.theme.UpcaTitle
import java.text.DateFormat
import java.util.Date

// RF23 – consultar alertas e lembretes e configurar as preferências de notificação.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertasView(modifier: Modifier = Modifier) {
    val viewModel: AlertasViewModel = hiltViewModel()
    val registo by viewModel.registo.collectAsState(initial = null)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val formato = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    var erro by remember { mutableStateOf<String?>(null) }
    val uid = viewModel.uid
    var sobreposicaoAtiva by remember(uid) {
        mutableStateOf(uid?.let { NotificacoesHelper.sobreposicaoAtiva(context, it) } ?: true)
    }
    var falarAlarmeAtivo by remember(uid) {
        mutableStateOf(uid?.let { NotificacoesHelper.falarAlarmeAtivo(context, it) } ?: false)
    }

    val alertas = registo?.alertas.orEmpty()
    val preferencias = registo?.preferencias
    val notificacoesAtivas = preferencias?.notificacoesAtivas ?: true
    val naoLidas = alertas.count { !it.lida }

    LaunchedEffect(uid, preferencias?.notificacoesAtivas) {
        val ativas = preferencias?.notificacoesAtivas ?: return@LaunchedEffect
        uid?.let { NotificacoesHelper.definirNotificacoesAtivas(context, it, ativas) }
        if (!ativas && sobreposicaoAtiva) {
            uid?.let { NotificacoesHelper.definirSobreposicaoAtiva(context, it, false) }
            sobreposicaoAtiva = false
        }
    }

    fun executar(acao: suspend () -> Unit) {
        erro = null
        scope.launch {
            try {
                acao()
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                erro = "Não foi possível guardar a alteração. Tente novamente."
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Preferências de notificação", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)

        UpcaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Notificações ativas", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        enabled = viewModel.temSessao && preferencias != null,
                        checked = notificacoesAtivas,
                        colors = upcaSwitchColors(),
                        onCheckedChange = { ativo ->
                            executar {
                                val novoAlertas = if (ativo) (preferencias?.alertasPendentes ?: false) else false
                                viewModel.atualizarPreferencias(ativo, novoAlertas)
                                uid?.let { NotificacoesHelper.definirNotificacoesAtivas(context, it, ativo) }
                                if (!ativo) {
                                    uid?.let { NotificacoesHelper.definirSobreposicaoAtiva(context, it, false) }
                                    sobreposicaoAtiva = false
                                }
                            }
                        }
                    )
                }
                HorizontalDivider(color = UpcaBorder)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Alertar tomas pendentes", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        enabled = viewModel.temSessao && preferencias != null && notificacoesAtivas,
                        checked = notificacoesAtivas && (preferencias?.alertasPendentes ?: true),
                        colors = upcaSwitchColors(),
                        onCheckedChange = { alertar ->
                            executar { viewModel.atualizarPreferencias(notificacoesAtivas, alertar) }
                        }
                    )
                }
                HorizontalDivider(color = UpcaBorder)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Sobreposição do alarme", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Desative para mostrar apenas a notificação, sem abrir o ecrã de alarme por cima.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                    }
                    Switch(
                        enabled = viewModel.temSessao && preferencias != null && notificacoesAtivas,
                        checked = notificacoesAtivas && sobreposicaoAtiva,
                        colors = upcaSwitchColors(),
                        onCheckedChange = { ativa ->
                            uid?.let { NotificacoesHelper.definirSobreposicaoAtiva(context, it, ativa) }
                            sobreposicaoAtiva = ativa
                        }
                    )
                }
                HorizontalDivider(color = UpcaBorder)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Ler aviso em voz alta no alarme", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Anuncia o nome do medicamento em voz alta quando o alarme toca.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                    }
                    Switch(
                        enabled = viewModel.temSessao && preferencias != null && notificacoesAtivas,
                        checked = notificacoesAtivas && falarAlarmeAtivo,
                        colors = upcaSwitchColors(),
                        onCheckedChange = { ativo ->
                            uid?.let { NotificacoesHelper.definirFalarAlarmeAtivo(context, it, ativo) }
                            falarAlarmeAtivo = ativo
                        }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Alertas e lembretes", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (naoLidas > 0) {
                    TextButton(
                        onClick = { executar { viewModel.marcarTodasComoLidas() } }
                    ) { Text("Marcar lidas", color = UpcaBlue) }
                }
                if (alertas.isNotEmpty()) {
                    TextButton(
                        onClick = { executar { viewModel.apagarTodas() } }
                    ) { Text("Limpar tudo", color = UpcaError, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        registo?.erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
        erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }

        if (alertas.isEmpty()) {
            UpcaCard(Modifier.fillMaxWidth()) {
                Text(
                    "Ainda não existem alertas ou lembretes.",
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
                items(alertas, key = { it.id }) { alerta ->
                    val naoLida = !alerta.lida
                    val dismissState = rememberSwipeToDismissBoxState()
                    LaunchedEffect(dismissState.currentValue) {
                        if (dismissState.currentValue == SwipeToDismissBoxValue.StartToEnd ||
                            dismissState.currentValue == SwipeToDismissBoxValue.EndToStart
                        ) {
                            executar { viewModel.apagar(alerta.id) }
                        }
                    }
                    SwipeToDismissBox(
                        state = dismissState,
                        modifier = Modifier.animateItem(),
                        backgroundContent = {
                            val alinhamento = when (dismissState.dismissDirection) {
                                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                else -> Alignment.CenterEnd
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(UpcaErrorSoft)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = alinhamento
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Dispensar notificação",
                                    tint = UpcaError
                                )
                            }
                        }
                    ) {
                        UpcaCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = naoLida) { executar { viewModel.marcarComoLida(alerta.id) } },
                            containerColor = if (naoLida) UpcaBlueSoft.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                            borderColor = if (naoLida) UpcaBlue.copy(alpha = 0.35f) else UpcaBorder
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (naoLida) {
                                        Box(Modifier.size(8.dp).background(UpcaBlue, CircleShape))
                                    }
                                    Text(
                                        alerta.mensagem,
                                        fontWeight = if (naoLida) FontWeight.SemiBold else FontWeight.Normal,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = UpcaTitle,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { executar { viewModel.apagar(alerta.id) } },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dispensar notificação",
                                            tint = UpcaMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        listOfNotNull(
                                            when (alerta.tipo) {
                                                "toma" -> "Toma"
                                                "toma_pendente" -> "Toma pendente"
                                                "exame" -> "Exame"
                                                else -> null
                                            },
                                            alerta.data?.let { formato.format(Date(it)) }
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = UpcaMuted
                                    )
                                    UpcaStatusBadge(
                                        text = if (alerta.lida) "lida" else "por ler",
                                        textColor = if (naoLida) UpcaBlue else UpcaMuted,
                                        containerColor = if (naoLida) UpcaBlueSoft else UpcaTabsBackground
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
