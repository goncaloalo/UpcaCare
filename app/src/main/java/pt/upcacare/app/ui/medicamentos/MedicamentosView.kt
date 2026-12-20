package pt.upcacare.app.ui.medicamentos

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.RegistoTomaPendente
import pt.upcacare.app.repositories.SincronizacaoTomas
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
        modifier = modifier.fillMaxSize().imePadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onAdicionar,
            enabled = viewModel.temSessao,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Adicionar medicamento") }

        (erro ?: registo?.erro)?.let { mensagem ->
            Text(mensagem, color = MaterialTheme.colorScheme.error)
        }

        if (sincronizacao.pendentes.isNotEmpty()) {
            Text("Há registos de toma a aguardar sincronização.")
        }
        if (sincronizacao.falhas.isNotEmpty()) {
            Text("Há registos de toma que não foram sincronizados.", color = MaterialTheme.colorScheme.error)
        }

        LazyColumn {
            items(lista, key = { it.id }) { medicamento ->
                val resumo = listOfNotNull(
                    medicamento.dosagem.takeIf { it.isNotBlank() },
                    medicamento.frequencia.takeIf { it.isNotBlank() },
                    medicamento.horarios.takeIf { it.isNotEmpty() }?.joinToString(", ")
                ).joinToString(" · ")
                ListItem(
                    headlineContent = { Text(medicamento.nome) },
                    supportingContent = resumo.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                    trailingContent = {
                        IconButton(
                            enabled = viewModel.temSessao && !aGuardar,
                            onClick = { excluirId = medicamento.id }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Excluir ${medicamento.nome}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    modifier = Modifier.clickable(role = Role.Button) {
                        selecionadoId = medicamento.id
                        tomaPendenteId = null
                        aRegistarIndependente = false
                    }
                )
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
                Button(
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
                    Text("Cancelar")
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
            onDismissRequest = { if (!aGuardar) selecionadoId = null },
            title = { Text(medicamentoSelecionado.nome) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (detalhes.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                detalhes.forEach { linha ->
                                    Text(linha, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    if (medicamentoSelecionado.ativo) {
                        item {
                            Button(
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
                                    Text("A sincronizar", style = MaterialTheme.typography.bodySmall)
                                } else Row {
                                    TextButton(
                                        enabled = !aGuardar,
                                        onClick = {
                                            tomaPendenteId = toma.id
                                            tomaPendenteRealizada = true
                                        }
                                    ) { Text("Tomei") }
                                    TextButton(
                                        enabled = !aGuardar,
                                        onClick = {
                                            tomaPendenteId = toma.id
                                            tomaPendenteRealizada = false
                                        }
                                    ) { Text("Não") }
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
                            Text(listOfNotNull(estado, data).joinToString(" · "), Modifier.padding(vertical = 4.dp))
                        }
                    }
                    if (tomas.isEmpty()) {
                        item { Text("Ainda não há tomas registadas.") }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !aGuardar, onClick = { selecionadoId = null }) {
                    Text("Fechar")
                }
            },
            dismissButton = {
                Row {
                    if (medicamentoSelecionado.ativo) {
                        TextButton(
                            enabled = !aGuardar && viewModel.temSessao,
                            onClick = { editarId = medicamentoSelecionado.id }
                        ) { Text("Editar") }
                    }
                    TextButton(
                        enabled = !aGuardar && viewModel.temSessao,
                        onClick = { excluirId = medicamentoSelecionado.id }
                    ) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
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
        onDismissRequest = { if (!aGuardar) onCancelar() },
        title = { Text("Excluir medicamento") },
        text = { Text("Tem a certeza que pretende excluir ${medicamento.nome}? O medicamento será removido da sua lista e as tomas pendentes serão canceladas.") },
        confirmButton = {
            Button(
                enabled = !aGuardar,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = onConfirmar
            ) { Text("Excluir") }
        },
        dismissButton = {
            TextButton(enabled = !aGuardar, onClick = onCancelar) { Text("Cancelar") }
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
        onDismissRequest = { if (!aGuardar) onCancelar() },
        title = { Text("Registar toma independente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Registar uma toma de ${medicamento.nome} sem depender do horário agendado:")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !aGuardar,
                        onClick = { aEscolherData = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(formatoData.format(Date(dataHoraMillis))) }
                    OutlinedButton(
                        enabled = !aGuardar,
                        onClick = { aEscolherHora = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(formatoHora.format(Date(dataHoraMillis))) }
                }
            }
        },
        confirmButton = {
            Button(enabled = !aGuardar, onClick = onConfirmar) { Text("Confirmar") }
        },
        dismissButton = {
            TextButton(enabled = !aGuardar, onClick = onCancelar) { Text("Cancelar") }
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
            onDismissRequest = { aEscolherHora = false },
            title = { Text("Hora da toma") },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                Button(onClick = {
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
                TextButton(onClick = { aEscolherHora = false }) { Text("Cancelar") }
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

    AlertDialog(
        onDismissRequest = { if (!aGuardar) onCancelar() },
        title = { Text("Editar medicamento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
                OutlinedTextField(value = principioAtivo, onValueChange = { principioAtivo = it }, label = { Text("Princípio ativo") }, singleLine = true)
                OutlinedTextField(value = dosagem, onValueChange = { dosagem = it }, label = { Text("Dosagem") }, singleLine = true)
                OutlinedTextField(value = frequencia, onValueChange = { frequencia = it }, label = { Text("Frequência") }, singleLine = true)
                OutlinedTextField(
                    value = horariosTexto,
                    onValueChange = { horariosTexto = it },
                    label = { Text("Horários (ex.: 08:00, 20:00)") },
                    isError = !horariosValidos,
                    singleLine = true
                )
                if (!horariosValidos) {
                    Text(
                        "Use o formato HH:mm, separado por vírgulas.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "As tomas futuras ainda pendentes serão geradas de novo com os novos horários.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !aGuardar && nome.isNotBlank() && horarios.isNotEmpty() && horariosValidos,
                onClick = { onConfirmar(nome, principioAtivo, dosagem, frequencia, horarios.distinct().sorted()) }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(enabled = !aGuardar, onClick = onCancelar) { Text("Cancelar") }
        }
    )
}
