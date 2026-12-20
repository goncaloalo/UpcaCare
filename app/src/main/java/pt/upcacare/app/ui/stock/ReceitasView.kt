package pt.upcacare.app.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ReceitasView() {
    val viewModel: ReceitasViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState(initial = null)
    var selecionada by remember { mutableStateOf<ReceitaMedicamento?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        val atual = estado
        when {
            atual == null -> CircularProgressIndicator()
            atual.erro != null -> Text(atual.erro, color = MaterialTheme.colorScheme.error)
            atual.receitas.isEmpty() -> Text("Adicione um medicamento para registar a receita.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(atual.receitas, key = { it.id }) { receita ->
                    CartaoReceita(receita) { selecionada = receita }
                }
            }
        }
    }

    selecionada?.let { receita ->
        EditarValidade(receita, onFechar = { selecionada = null }) { validade ->
            viewModel.guardar(receita.id, validade)
        }
    }
}

@Composable
private fun CartaoReceita(receita: ReceitaMedicamento, onEditar: () -> Unit) {
    val validade = receita.validade
    val hoje = diaLocal()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val titulo = listOf(receita.nome, receita.dosagem).filter { it.isNotBlank() }.joinToString(" · ")
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            if (validade == null) {
                Text("Validade por registar")
            } else {
                Text("Válida até ${formatarDataReceita(validade)}")
                val aviso = when (estadoReceita(validade, hoje)) {
                    ValidadeReceita.EXPIRADA -> "Receita expirada. Peça a renovação."
                    ValidadeReceita.A_EXPIRAR -> if (validade == hoje) {
                        "A receita expira hoje."
                    } else {
                        "A receita expira nos próximos 7 dias."
                    }
                    else -> null
                }
                aviso?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            TextButton(onClick = onEditar) {
                Text(if (validade == null) "Registar validade" else "Atualizar validade")
            }
        }
    }
}

@Composable
private fun EditarValidade(
    receita: ReceitaMedicamento,
    onFechar: () -> Unit,
    guardar: suspend (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var data by remember(receita.id) { mutableStateOf(receita.validade?.let(::formatarDataReceita).orEmpty()) }
    var aGuardar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    val validade = lerDataReceita(data.trim())

    AlertDialog(
        onDismissRequest = { if (!aGuardar) onFechar() },
        title = { Text(receita.nome) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = data,
                    onValueChange = { data = it },
                    label = { Text("Válida até") },
                    supportingText = { Text("DD/MM/AAAA") },
                    singleLine = true,
                    enabled = !aGuardar,
                    isError = data.isNotBlank() && validade == null,
                    modifier = Modifier.fillMaxWidth()
                )
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !aGuardar && validade != null,
                onClick = {
                    if (validade != null) {
                        erro = null
                        aGuardar = true
                        scope.launch {
                            try {
                                guardar(validade)
                                onFechar()
                            } catch (cancelamento: CancellationException) {
                                throw cancelamento
                            } catch (_: Exception) {
                                erro = "Não foi possível guardar a validade. Tente novamente."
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
