package pt.upcacare.app.ui.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTabsBackground
import pt.upcacare.app.ui.theme.UpcaTitle

@Composable
fun StockView() {
    val viewModel: StockViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState(initial = null)
    var selecionado by remember { mutableStateOf<StockMedicamento?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        val atual = estado
        when {
            atual == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = UpcaBlue)
            }
            atual.erro != null -> Text(atual.erro, color = UpcaError, style = MaterialTheme.typography.bodyMedium)
            atual.medicamentos.isEmpty() -> UpcaCard(Modifier.fillMaxWidth()) {
                Text(
                    "Adicione um medicamento para gerir o stock.",
                    color = UpcaMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(atual.medicamentos, key = { it.id }) { medicamento ->
                    UpcaCard(
                        Modifier.fillMaxWidth(),
                        borderColor = if (medicamento.repor) UpcaError.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val titulo = listOf(medicamento.nome, medicamento.dosagem)
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(titulo, style = MaterialTheme.typography.titleMedium, color = UpcaTitle, modifier = Modifier.weight(1f))
                                val disponivel = medicamento.disponivel
                                when {
                                    disponivel == null -> UpcaStatusBadge("Por registar", UpcaMuted, UpcaTabsBackground)
                                    medicamento.repor -> UpcaStatusBadge("Repor stock", UpcaError, UpcaErrorSoft)
                                    else -> UpcaStatusBadge("OK", UpcaSuccess, UpcaSuccessSoft)
                                }
                            }
                            val disponivel = medicamento.disponivel
                            Text(
                                when (disponivel) {
                                    null -> "Stock por registar"
                                    1L -> "1 dose disponível"
                                    else -> "$disponivel doses disponíveis"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                            TextButton(
                                onClick = { selecionado = medicamento },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    if (disponivel == null) "Registar stock" else "Atualizar stock",
                                    color = UpcaBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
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
    val fieldColors = upcaTextFieldColors()

    AlertDialog(
        containerColor = UpcaSurface,
        titleContentColor = UpcaTitle,
        textContentColor = UpcaTitle,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = { if (!aGuardar) onFechar() },
        title = { Text(medicamento.nome, style = MaterialTheme.typography.titleLarge, color = UpcaTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Indique quantas doses tem agora. Cada toma confirmada desconta uma dose.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
                OutlinedTextField(
                    value = quantidade,
                    onValueChange = { quantidade = it },
                    label = { Text("Doses disponíveis") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !aGuardar,
                    isError = quantidade.isNotBlank() && doses == null,
                    shape = UpcaControlShape,
                    colors = fieldColors,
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
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            UpcaPrimaryButton(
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
            TextButton(onClick = onFechar, enabled = !aGuardar) { Text("Cancelar", color = UpcaMuted) }
        }
    )
}
