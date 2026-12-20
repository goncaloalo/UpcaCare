package pt.upcacare.app.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun StockView() {
    val viewModel: StockViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState(initial = null)
    var selecionado by remember { mutableStateOf<StockMedicamento?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        val atual = estado
        when {
            atual == null -> CircularProgressIndicator()
            atual.erro != null -> Text(atual.erro, color = MaterialTheme.colorScheme.error)
            atual.medicamentos.isEmpty() -> Text("Adicione um medicamento para gerir o stock.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(atual.medicamentos, key = { it.id }) { medicamento ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val titulo = listOf(medicamento.nome, medicamento.dosagem)
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            Text(titulo, style = MaterialTheme.typography.titleMedium)
                            val disponivel = medicamento.disponivel
                            if (disponivel == null) {
                                Text("Stock por registar")
                            } else {
                                Text(if (disponivel == 1L) "1 dose disponível" else "$disponivel doses disponíveis")
                                if (medicamento.repor) {
                                    Text("Repor stock", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            TextButton(onClick = { selecionado = medicamento }) {
                                Text(if (disponivel == null) "Registar stock" else "Atualizar stock")
                            }
                        }
                    }
                }
            }
        }
    }

    selecionado?.let { medicamento ->
        EditarStock(medicamento, onFechar = { selecionado = null }) { quantidade, limite ->
            viewModel.guardar(medicamento.id, quantidade, limite)
        }
    }
}

@Composable
private fun EditarStock(
    medicamento: StockMedicamento,
    onFechar: () -> Unit,
    guardar: suspend (Long, Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var quantidade by remember(medicamento.id) { mutableStateOf(medicamento.disponivel?.toString().orEmpty()) }
    var limite by remember(medicamento.id) { mutableStateOf(medicamento.limite.toString()) }
    var aGuardar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    val doses = quantidade.toLongOrNull()?.takeIf { it >= 0 }
    val limiteDoses = limite.toLongOrNull()?.takeIf { it >= 0 }

    AlertDialog(
        onDismissRequest = { if (!aGuardar) onFechar() },
        title = { Text(medicamento.nome) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Indique quantas doses tem agora. Cada toma confirmada desconta uma dose.")
                OutlinedTextField(
                    value = quantidade,
                    onValueChange = { quantidade = it },
                    label = { Text("Doses disponíveis") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !aGuardar,
                    isError = quantidade.isNotBlank() && doses == null,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = limite,
                    onValueChange = { limite = it },
                    label = { Text("Limite de alerta (doses)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !aGuardar,
                    isError = limite.isNotBlank() && limiteDoses == null,
                    modifier = Modifier.fillMaxWidth()
                )
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !aGuardar && doses != null && limiteDoses != null,
                onClick = {
                    if (doses != null && limiteDoses != null) {
                        erro = null
                        aGuardar = true
                        scope.launch {
                            try {
                                guardar(doses, limiteDoses)
                                onFechar()
                            } catch (cancelamento: CancellationException) {
                                throw cancelamento
                            } catch (_: Exception) {
                                erro = "Não foi possível guardar o stock. Tente novamente."
                            } finally {
                                aGuardar = false
                            }
                        }
                    }
                }
            ) { Text(if (aGuardar) "A guardar…" else "Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onFechar, enabled = !aGuardar) { Text("Cancelar") }
        }
    )
}
