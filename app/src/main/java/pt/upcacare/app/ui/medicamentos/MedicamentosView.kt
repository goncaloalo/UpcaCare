package pt.upcacare.app.ui.medicamentos

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.RegistoTomaPendente
import pt.upcacare.app.repositories.SincronizacaoTomas
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTitle
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun MedicamentosView(onAdicionar: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: MedicamentosViewModel = hiltViewModel()
    val registo by viewModel.registo.collectAsState(initial = null)
    val lista = registo?.medicamentos.orEmpty()
    val sincronizacao by viewModel.sincronizacao.collectAsState(initial = SincronizacaoTomas())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val formato = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val formatoData = remember { DateFormat.getDateInstance(DateFormat.SHORT) }
    val formatoHora = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }

    var selecionadoId by rememberSaveable { mutableStateOf<String?>(null) }
    var excluirId by rememberSaveable { mutableStateOf<String?>(null) }
    var editarId by rememberSaveable { mutableStateOf<String?>(null) }
    var aRegistarIndependente by rememberSaveable { mutableStateOf(false) }
    var dataHoraIndependenteMillis by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var tomaPendenteId by rememberSaveable { mutableStateOf<String?>(null) }
    var tomaPendenteRealizada by rememberSaveable { mutableStateOf(true) }
    var aGuardar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UpcaPrimaryButton(
            onClick = onAdicionar,
            enabled = viewModel.temSessao,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Adicionar medicamento", fontWeight = FontWeight.Medium)
        }

        (erro ?: registo?.erro)?.let { mensagem ->
            UpcaCard(containerColor = UpcaErrorSoft, borderColor = UpcaError.copy(alpha = 0.25f)) {
                Text(
                    mensagem,
                    color = UpcaError,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (sincronizacao.pendentes.isNotEmpty()) {
            UpcaCard(containerColor = UpcaBlueSoft, borderColor = UpcaBlue.copy(alpha = 0.25f)) {
                Text(
                    "Há registos de toma a aguardar sincronização.",
                    color = UpcaBlue,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        if (sincronizacao.falhas.isNotEmpty()) {
            UpcaCard(containerColor = UpcaErrorSoft, borderColor = UpcaError.copy(alpha = 0.25f)) {
                Text(
                    "Há registos de toma que não foram sincronizados.",
                    color = UpcaError,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(lista, key = { it.id }) { medicamento ->
                val resumo = listOfNotNull(
                    medicamento.dosagem.takeIf { it.isNotBlank() },
                    medicamento.frequencia.takeIf { it.isNotBlank() },
                    medicamento.horarios.takeIf { it.isNotEmpty() }?.joinToString(", ")
                ).joinToString(" · ")
                UpcaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) {
                            selecionadoId = medicamento.id
                            tomaPendenteId = null
                            aRegistarIndependente = false
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UpcaIconBadge(
                            icon = Icons.Filled.Favorite,
                            tint = UpcaBlue,
                            containerColor = UpcaBlueSoft
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                medicamento.nome,
                                style = MaterialTheme.typography.titleMedium,
                                color = UpcaTitle
                            )
                            if (resumo.isNotBlank()) {
                                Text(
                                    resumo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UpcaMuted
                                )
                            }
                        }
                        IconButton(
                            enabled = viewModel.temSessao && !aGuardar,
                            onClick = { excluirId = medicamento.id }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Excluir ${medicamento.nome}",
                                tint = UpcaError
                            )
                        }
                    }
                }
            }
        }
    }

    val medicamentoParaEditar = lista.firstOrNull { it.id == editarId }
    if (medicamentoParaEditar != null) {
        DialogEditarMedicamento(
            medicamento = medicamentoParaEditar,
            aGuardar = aGuardar,
            onCancelar = { editarId = null },
            onConfirmar = { nome, principioAtivo, dosagem, frequencia, horarios ->
                aGuardar = true
                erro = null
                scope.launch {
                    try {
                        viewModel.editar(medicamentoParaEditar, nome, principioAtivo, dosagem, frequencia, horarios)
                        editarId = null
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (e: Exception) {
                        erro = "Não foi possível editar o medicamento: ${e.localizedMessage ?: "tente novamente."}"
                        editarId = null
                    } finally {
                        aGuardar = false
                    }
                }
            }
        )
    }

    val medicamentoSelecionado = lista.firstOrNull { it.id == selecionadoId }
    val medicamentoParaExcluir = lista.firstOrNull { it.id == excluirId }

    if (medicamentoParaExcluir != null) {
        DialogConfirmarExclusao(
            medicamento = medicamentoParaExcluir,
            aGuardar = aGuardar,
            onCancelar = { excluirId = null },
            onConfirmar = {
                aGuardar = true
                erro = null
                scope.launch {
                    try {
                        viewModel.excluir(medicamentoParaExcluir)
                        if (selecionadoId == medicamentoParaExcluir.id) selecionadoId = null
                        excluirId = null
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (e: Exception) {
                        erro = "Não foi possível excluir o medicamento: ${e.localizedMessage ?: "tente novamente."}"
                        excluirId = null
                    } finally {
                        aGuardar = false
                    }
                }
            }
        )
    } else if (medicamentoSelecionado != null && aRegistarIndependente) {
        DialogTomaIndependente(
            medicamento = medicamentoSelecionado,
            dataHoraMillis = dataHoraIndependenteMillis,
            formatoData = formatoData,
            formatoHora = formatoHora,
            aGuardar = aGuardar,
            onAlterarDataHora = { dataHoraIndependenteMillis = it },
            onCancelar = { aRegistarIndependente = false },
            onConfirmar = {
                if (aGuardar) return@DialogTomaIndependente
                aGuardar = true
                erro = null
                scope.launch {
                    try {
                        viewModel.registarToma(
                            medicamento = medicamentoSelecionado,
                            tomaPendenteId = null,
                            dataHoraRealizada = Date(dataHoraIndependenteMillis),
                            realizada = true
                        )
                        Toast.makeText(context, RegistoTomaPendente.MENSAGEM_GUARDADA, Toast.LENGTH_LONG).show()
                        aRegistarIndependente = false
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (_: Exception) {
                        erro = "Não foi possível registar a toma. Tente novamente."
                        aRegistarIndependente = false
                    } finally {
                        aGuardar = false
                    }
                }
            }
        )
    } else if (medicamentoSelecionado != null && tomaPendenteId != null) {
        val tomas = registo?.tomas.orEmpty().filter { it.medicamentoId == medicamentoSelecionado.id }
        val prevista = tomas.firstOrNull { it.id == tomaPendenteId }?.prevista
        AlertDialog(
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { if (!aGuardar) tomaPendenteId = null },
            title = { Text(if (tomaPendenteRealizada) "Confirmar toma" else "Registar toma não realizada") },
            text = {
                val dataTexto = prevista?.let { formato.format(Date(it)) } ?: "a data prevista"
                Text(
                    if (tomaPendenteRealizada) {
                        "Confirmar a toma de ${medicamentoSelecionado.nome} prevista para $dataTexto?"
                    } else {
                        "Marcar a toma de ${medicamentoSelecionado.nome} prevista para $dataTexto como não realizada?"
                    }
                )
            },
            confirmButton = {
                UpcaPrimaryButton(
                    enabled = !aGuardar,
                    onClick = {
                        aGuardar = true
                        erro = null
                        scope.launch {
                            try {
                                viewModel.registarToma(
                                    medicamento = medicamentoSelecionado,
                                    tomaPendenteId = tomaPendenteId,
                                    realizada = tomaPendenteRealizada
                                )
                                Toast.makeText(context, RegistoTomaPendente.MENSAGEM_GUARDADA, Toast.LENGTH_LONG).show()
                                tomaPendenteId = null
                            } catch (cancelamento: CancellationException) {
                                throw cancelamento
                            } catch (_: Exception) {
                                erro = "Não foi possível registar a toma. Tente novamente."
                                tomaPendenteId = null
                            } finally {
                                aGuardar = false
                            }
                        }
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(enabled = !aGuardar, onClick = { tomaPendenteId = null }) {
                    Text("Cancelar", color = UpcaMuted)
                }
            }
        )
    } else if (medicamentoSelecionado != null) {
        val tomas = registo?.tomas.orEmpty().filter { it.medicamentoId == medicamentoSelecionado.id }
        val pendentes = tomas.filter { it.estado == "pendente" }.sortedBy { it.prevista ?: Long.MAX_VALUE }
        val historico = tomas.filter { it.estado != "pendente" }
        val detalhes = listOfNotNull(
            medicamentoSelecionado.principioAtivo.takeIf { it.isNotBlank() }?.let { "Princípio ativo: $it" },
            medicamentoSelecionado.dosagem.takeIf { it.isNotBlank() }?.let { "Dosagem: $it" },
            medicamentoSelecionado.frequencia.takeIf { it.isNotBlank() }?.let { "Frequência: $it" },
            medicamentoSelecionado.horarios.takeIf { it.isNotEmpty() }?.let { "Horários: ${it.joinToString(", ")}" },
            medicamentoSelecionado.dataInicio?.let { inicio ->
                val fimTexto = medicamentoSelecionado.dataFim?.let { " até ${formatoData.format(Date(it))}" } ?: " (contínuo)"
                "Início: ${formatoData.format(Date(inicio))}$fimTexto"
            }
        )

        AlertDialog(
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { if (!aGuardar) selecionadoId = null },
            title = { Text(medicamentoSelecionado.nome, style = MaterialTheme.typography.titleLarge) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (detalhes.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                detalhes.forEach { linha ->
                                    Text(linha, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = UpcaBorder)
                        }
                    }
                    if (medicamentoSelecionado.ativo) {
                        item {
                            UpcaPrimaryButton(
                                enabled = !aGuardar,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    dataHoraIndependenteMillis = System.currentTimeMillis()
                                    aRegistarIndependente = true
                                }
                            ) { Text("Registar toma independente") }
                        }
                    }
                    if (pendentes.isNotEmpty()) {
                        item {
                            Text("Tomas pendentes", style = MaterialTheme.typography.labelLarge)
                        }
                        items(pendentes, key = { it.id }) { toma ->
                            val data = toma.prevista?.let { formato.format(Date(it)) } ?: "Sem data"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(data, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                if (toma.id in sincronizacao.pendentes) {
                                    Text("A sincronizar", style = MaterialTheme.typography.bodySmall, color = UpcaBlue)
                                } else Row {
                                    TextButton(
                                        enabled = !aGuardar,
                                        onClick = {
                                            tomaPendenteId = toma.id
                                            tomaPendenteRealizada = true
                                        }
                                    ) { Text("Tomei", color = UpcaBlue, fontWeight = FontWeight.SemiBold) }
                                    TextButton(
                                        enabled = !aGuardar,
                                        onClick = {
                                            tomaPendenteId = toma.id
                                            tomaPendenteRealizada = false
                                        }
                                    ) { Text("Não", color = UpcaMuted) }
                                }
                            }
                        }
                    }
                    if (historico.isNotEmpty()) {
                        item {
                            Text("Histórico", style = MaterialTheme.typography.labelLarge)
                        }
                        items(historico, key = { it.id }) { toma ->
                            val estado = when {
                                toma.estado == "realizada" && toma.prevista == null -> "Realizada (independente)"
                                toma.estado == "realizada" -> "Realizada"
                                toma.estado == "cancelada" -> "Cancelada"
                                toma.estado == "nao_realizada" -> "Não realizada"
                                else -> toma.estado
                            }
                            val data = (toma.realizada ?: toma.prevista)?.let { formato.format(Date(it)) }
                            Text(
                                listOfNotNull(estado, data).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                    if (tomas.isEmpty()) {
                        item { Text("Ainda não há tomas registadas.", style = MaterialTheme.typography.bodySmall, color = UpcaMuted) }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !aGuardar, onClick = { selecionadoId = null }) {
                    Text("Fechar", color = UpcaBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    if (medicamentoSelecionado.ativo) {
                        TextButton(
                            enabled = !aGuardar && viewModel.temSessao,
                            onClick = { editarId = medicamentoSelecionado.id }
                        ) { Text("Editar", color = UpcaBlue) }
                    }
                    TextButton(
                        enabled = !aGuardar && viewModel.temSessao,
                        onClick = { excluirId = medicamentoSelecionado.id }
                    ) {
                        Text("Excluir", color = UpcaError)
                    }
                }
            }
        )
    }
}

@Composable
private fun DialogConfirmarExclusao(
    medicamento: Medicamento,
    aGuardar: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    AlertDialog(
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = { if (!aGuardar) onCancelar() },
        title = { Text("Excluir medicamento") },
        text = { Text("Tem a certeza que pretende excluir ${medicamento.nome}? O medicamento será removido da sua lista e as tomas pendentes serão canceladas.") },
        confirmButton = {
            UpcaPrimaryButton(
                enabled = !aGuardar,
                containerColor = UpcaError,
                onClick = onConfirmar
            ) { Text("Excluir") }
        },
        dismissButton = {
            TextButton(enabled = !aGuardar, onClick = onCancelar) { Text("Cancelar", color = UpcaMuted) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogTomaIndependente(
    medicamento: Medicamento,
    dataHoraMillis: Long,
    formatoData: DateFormat,
    formatoHora: DateFormat,
    aGuardar: Boolean,
    onAlterarDataHora: (Long) -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    var aEscolherData by remember { mutableStateOf(false) }
    var aEscolherHora by remember { mutableStateOf(false) }

    AlertDialog(
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = { if (!aGuardar) onCancelar() },
        title = { Text("Registar toma independente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Registar uma toma de ${medicamento.nome} sem depender do horário agendado:")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UpcaSecondaryButton(
                        enabled = !aGuardar,
                        onClick = { aEscolherData = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(formatoData.format(Date(dataHoraMillis))) }
                    UpcaSecondaryButton(
                        enabled = !aGuardar,
                        onClick = { aEscolherHora = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(formatoHora.format(Date(dataHoraMillis))) }
                }
            }
        },
        confirmButton = {
            UpcaPrimaryButton(enabled = !aGuardar, onClick = onConfirmar) { Text("Confirmar") }
        },
        dismissButton = {
            TextButton(enabled = !aGuardar, onClick = onCancelar) { Text("Cancelar", color = UpcaMuted) }
        }
    )

    if (aEscolherData) {
        val estadoData = rememberDatePickerState(initialSelectedDateMillis = localParaUtcMillis(dataHoraMillis))
        DatePickerDialog(
            onDismissRequest = { aEscolherData = false },
            confirmButton = {
                TextButton(onClick = {
                    estadoData.selectedDateMillis?.let { utcMillis ->
                        val atual = Calendar.getInstance().apply { timeInMillis = dataHoraMillis }
                        onAlterarDataHora(
                            combinarDataUtcComHora(
                                utcMillis,
                                atual.get(Calendar.HOUR_OF_DAY),
                                atual.get(Calendar.MINUTE)
                            )
                        )
                    }
                    aEscolherData = false
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { aEscolherData = false }) { Text("Cancelar") }
            }
        ) { DatePicker(state = estadoData) }
    }

    if (aEscolherHora) {
        val atual = Calendar.getInstance().apply { timeInMillis = dataHoraMillis }
        val estadoHora = rememberTimePickerState(
            initialHour = atual.get(Calendar.HOUR_OF_DAY),
            initialMinute = atual.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { aEscolherHora = false },
            title = { Text("Hora da toma") },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                UpcaPrimaryButton(onClick = {
                    val atualizado = Calendar.getInstance().apply {
                        timeInMillis = dataHoraMillis
                        set(Calendar.HOUR_OF_DAY, estadoHora.hour)
                        set(Calendar.MINUTE, estadoHora.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    onAlterarDataHora(atualizado)
                    aEscolherHora = false
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { aEscolherHora = false }) { Text("Cancelar", color = UpcaMuted) }
            }
        )
    }
}


private val FORMATO_HORARIO = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

// RF13 – editar medicamento (nome, princípio ativo, dosagem, frequência e horários).
@Composable
private fun DialogEditarMedicamento(
    medicamento: Medicamento,
    aGuardar: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: (String, String, String, String, List<String>) -> Unit
) {
    var nome by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.nome) }
    var principioAtivo by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.principioAtivo) }
    var dosagem by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.dosagem) }
    var frequencia by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.frequencia) }
    var horariosTexto by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.horarios.joinToString(", ")) }

    val horarios = horariosTexto.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val horariosValidos = horarios.all { FORMATO_HORARIO.matches(it) }
    val fieldColors = upcaTextFieldColors()

    AlertDialog(
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = { if (!aGuardar) onCancelar() },
        title = { Text("Editar medicamento", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = principioAtivo,
                    onValueChange = { principioAtivo = it },
                    label = { Text("Princípio ativo") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dosagem,
                    onValueChange = { dosagem = it },
                    label = { Text("Dosagem") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = frequencia,
                    onValueChange = { frequencia = it },
                    label = { Text("Frequência") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = horariosTexto,
                    onValueChange = { horariosTexto = it },
                    label = { Text("Horários (ex.: 08:00, 20:00)") },
                    isError = !horariosValidos,
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!horariosValidos) {
                    Text(
                        "Use o formato HH:mm, separado por vírgulas.",
                        color = UpcaError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "As tomas futuras ainda pendentes serão geradas de novo com os novos horários.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
            }
        },
        confirmButton = {
            UpcaPrimaryButton(
                enabled = !aGuardar && nome.isNotBlank() && horarios.isNotEmpty() && horariosValidos,
                onClick = { onConfirmar(nome, principioAtivo, dosagem, frequencia, horarios.distinct().sorted()) }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(enabled = !aGuardar, onClick = onCancelar) { Text("Cancelar", color = UpcaMuted) }
        }
    )
}
