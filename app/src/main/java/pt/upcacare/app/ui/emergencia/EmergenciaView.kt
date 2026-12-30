package pt.upcacare.app.ui.emergencia

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTitle

@Composable
fun EmergenciaView() {
    val viewModel: EmergenciaViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    var rascunho by remember(estado.cartao) { mutableStateOf(estado.cartao) }
    val donoDoCiclo = LocalLifecycleOwner.current
    val fieldColors = upcaTextFieldColors()

    DisposableEffect(donoDoCiclo, viewModel) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP) viewModel.ocultar()
        }
        donoDoCiclo.lifecycle.addObserver(observador)
        onDispose {
            donoDoCiclo.lifecycle.removeObserver(observador)
            viewModel.ocultar()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Cartão de emergência", style = MaterialTheme.typography.headlineSmall, color = UpcaTitle)
        if (estado.visivel) {
            CartaoVisivel(estado, viewModel::ocultar)
        } else {
            Text(
                "Os dados ficam neste dispositivo e o cartão só é mostrado quando o abres.",
                style = MaterialTheme.typography.bodySmall,
                color = UpcaMuted
            )
            UpcaCard(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = rascunho.alergias,
                        onValueChange = { rascunho = rascunho.copy(alergias = it) },
                        label = { Text("Alergias") },
                        enabled = !estado.ocupado,
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rascunho.condicoes,
                        onValueChange = { rascunho = rascunho.copy(condicoes = it) },
                        label = { Text("Condições de saúde") },
                        enabled = !estado.ocupado,
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val doencasFaltantes = remember(estado.doencasPerfil, rascunho.condicoes) {
                        val atualLower = rascunho.condicoes.lowercase()
                        estado.doencasPerfil.filter { it.lowercase() !in atualLower }
                    }
                    if (doencasFaltantes.isNotEmpty()) {
                        TextButton(
                            enabled = !estado.ocupado,
                            onClick = {
                                val atual = rascunho.condicoes.trim()
                                val acrescento = doencasFaltantes.joinToString(", ")
                                val atualizado = if (atual.isBlank()) acrescento else "$atual, $acrescento"
                                rascunho = rascunho.copy(condicoes = atualizado)
                            }
                        ) {
                            Text(
                                "Importar doenças do perfil (${doencasFaltantes.size})",
                                color = UpcaBlue,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    OutlinedTextField(
                        value = rascunho.contacto,
                        onValueChange = { rascunho = rascunho.copy(contacto = it) },
                        label = { Text("Contacto de emergência") },
                        enabled = !estado.ocupado,
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = rascunho.incluirMedicacao,
                                enabled = !estado.ocupado,
                                role = Role.Checkbox,
                                onValueChange = { rascunho = rascunho.copy(incluirMedicacao = it) }
                            )
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = rascunho.incluirMedicacao, onCheckedChange = null, enabled = !estado.ocupado)
                        Text(
                            "Autorizo a apresentação da minha medicação ativa no cartão.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaTitle
                        )
                    }
                }
            }
            UpcaPrimaryButton(
                onClick = { viewModel.guardar(rascunho) },
                enabled = !estado.ocupado && rascunho.normalizado() != estado.cartao,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Guardar alterações", fontWeight = FontWeight.Medium)
            }
            UpcaSecondaryButton(
                onClick = viewModel::mostrar,
                contentColor = UpcaBlue,
                enabled = !estado.ocupado && rascunho.normalizado() == estado.cartao,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mostrar cartão", fontWeight = FontWeight.Medium)
            }
        }
        estado.aviso?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
        }
    }
}

@Composable
private fun CartaoVisivel(estado: EstadoEmergencia, ocultar: () -> Unit) {
    UpcaCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = UpcaError.copy(alpha = 0.35f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampoCartao("Alergias", estado.cartao.alergias)
            HorizontalDivider(color = UpcaBorder)
            CampoCartao("Condições de saúde", estado.cartao.condicoes)
            HorizontalDivider(color = UpcaBorder)
            CampoCartao("Contacto de emergência", estado.cartao.contacto)
            if (estado.cartao.incluirMedicacao && estado.medicacao.isNotEmpty()) {
                HorizontalDivider(color = UpcaBorder)
                CampoCartao("Medicação ativa", estado.medicacao.joinToString("\n"))
            }
        }
    }
    UpcaPrimaryButton(onClick = ocultar, modifier = Modifier.fillMaxWidth()) {
        Text("Ocultar cartão", fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CampoCartao(titulo: String, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(titulo, style = MaterialTheme.typography.labelLarge, color = UpcaMuted)
        Text(valor.ifBlank { "Por indicar" }, style = MaterialTheme.typography.bodyLarge, color = UpcaTitle)
    }
}
