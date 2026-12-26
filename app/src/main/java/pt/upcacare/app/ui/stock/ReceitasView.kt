package pt.upcacare.app.ui.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTabsBackground
import pt.upcacare.app.ui.theme.UpcaTitle
import pt.upcacare.app.ui.theme.UpcaWarning
import pt.upcacare.app.ui.theme.UpcaWarningSoft

private val ImportarReceitaIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M14 2v6h6M9 13h6M9 17h4"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()

@Composable
fun ReceitasView(
    onDigitalizar: () -> Unit = {}
) {
    val viewModel: ReceitasViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState(initial = null)
    var selecionada by remember { mutableStateOf<ReceitaMedicamento?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UpcaSecondaryButton(
            onClick = onDigitalizar,
            contentColor = UpcaBlue,
            borderColor = UpcaBlue.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(ImportarReceitaIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Importar receita (foto/PDF)", fontWeight = FontWeight.SemiBold)
        }
        val atual = estado
        when {
            atual == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = UpcaBlue)
            }
            atual.erro != null -> Text(atual.erro, color = UpcaError, style = MaterialTheme.typography.bodyMedium)
            atual.receitas.isEmpty() -> UpcaCard(Modifier.fillMaxWidth()) {
                Text(
                    "Adicione um medicamento para registar a receita.",
                    color = UpcaMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
    val estado = if (validade != null) estadoReceita(validade, hoje) else null
    UpcaCard(
        Modifier.fillMaxWidth(),
        borderColor = when (estado) {
            ValidadeReceita.EXPIRADA -> UpcaError.copy(alpha = 0.35f)
            ValidadeReceita.A_EXPIRAR -> UpcaWarning.copy(alpha = 0.35f)
            else -> UpcaBorder
        }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val titulo = listOf(receita.nome, receita.dosagem).filter { it.isNotBlank() }.joinToString(" · ")
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, color = UpcaTitle, modifier = Modifier.weight(1f))
                when (estado) {
                    null -> UpcaStatusBadge("Por registar", UpcaMuted, UpcaTabsBackground)
                    ValidadeReceita.EXPIRADA -> UpcaStatusBadge("Expirada", UpcaError, UpcaErrorSoft)
                    ValidadeReceita.A_EXPIRAR -> UpcaStatusBadge("A expirar", UpcaWarning, UpcaWarningSoft)
                    else -> UpcaStatusBadge("Válida", UpcaSuccess, UpcaSuccessSoft)
                }
            }
            if (validade == null) {
                Text("Validade por registar", style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
            } else {
                Text("Válida até ${formatarDataReceita(validade)}", style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
                val aviso = when (estado) {
                    ValidadeReceita.EXPIRADA -> "Receita expirada. Peça a renovação."
                    ValidadeReceita.A_EXPIRAR -> if (validade == hoje) {
                        "A receita expira hoje."
                    } else {
                        "A receita expira nos próximos 7 dias."
                    }
                    else -> null
                }
                aviso?.let {
                    Text(
                        it,
                        color = if (estado == ValidadeReceita.EXPIRADA) UpcaError else UpcaWarning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            TextButton(onClick = onEditar, contentPadding = PaddingValues(0.dp)) {
                Text(
                    if (validade == null) "Registar validade" else "Atualizar validade",
                    color = UpcaBlue,
                    fontWeight = FontWeight.SemiBold
                )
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
        containerColor = UpcaSurface,
        titleContentColor = UpcaTitle,
        textContentColor = UpcaTitle,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = { if (!aGuardar) onFechar() },
        title = { Text(receita.nome, style = MaterialTheme.typography.titleLarge, color = UpcaTitle) },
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
                    shape = UpcaControlShape,
                    colors = upcaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            UpcaPrimaryButton(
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
            TextButton(onClick = onFechar, enabled = !aGuardar) { Text("Cancelar", color = UpcaMuted) }
        }
    )
}
