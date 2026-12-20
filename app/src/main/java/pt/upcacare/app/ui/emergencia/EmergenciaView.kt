package pt.upcacare.app.ui.emergencia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun EmergenciaView() {
    val viewModel: EmergenciaViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    var rascunho by remember(estado.cartao) { mutableStateOf(estado.cartao) }
    val donoDoCiclo = LocalLifecycleOwner.current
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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Cartão de emergência", style = MaterialTheme.typography.headlineSmall)
        if (estado.visivel) {
            CartaoVisivel(estado, viewModel::ocultar)
        } else {
            Text("Os dados ficam neste dispositivo e o cartão só é mostrado quando o abres.")
            OutlinedTextField(
                value = rascunho.alergias,
                onValueChange = { rascunho = rascunho.copy(alergias = it) },
                label = { Text("Alergias") },
                enabled = !estado.ocupado,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rascunho.condicoes,
                onValueChange = { rascunho = rascunho.copy(condicoes = it) },
                label = { Text("Condições de saúde") },
                enabled = !estado.ocupado,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = rascunho.contacto,
                onValueChange = { rascunho = rascunho.copy(contacto = it) },
                label = { Text("Contacto de emergência") },
                enabled = !estado.ocupado,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth().toggleable(
                    value = rascunho.incluirMedicacao,
                    enabled = !estado.ocupado,
                    role = Role.Checkbox,
                    onValueChange = { rascunho = rascunho.copy(incluirMedicacao = it) }
                ).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = rascunho.incluirMedicacao, onCheckedChange = null, enabled = !estado.ocupado)
                Text("Autorizo a apresentação da minha medicação ativa no cartão.")
            }
            Button(
                onClick = { viewModel.guardar(rascunho) },
                enabled = !estado.ocupado && rascunho.normalizado() != estado.cartao,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Guardar alterações")
            }
            OutlinedButton(
                onClick = viewModel::mostrar,
                enabled = !estado.ocupado && rascunho.normalizado() == estado.cartao,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mostrar cartão")
            }
        }
        estado.aviso?.let { Text(it) }
    }
}

@Composable
private fun CartaoVisivel(estado: EstadoEmergencia, ocultar: () -> Unit) {
    CampoCartao("Alergias", estado.cartao.alergias)
    CampoCartao("Condições de saúde", estado.cartao.condicoes)
    CampoCartao("Contacto de emergência", estado.cartao.contacto)
    if (estado.cartao.incluirMedicacao && estado.medicacao.isNotEmpty()) {
        CampoCartao("Medicação ativa", estado.medicacao.joinToString("\n"))
    }
    Button(onClick = ocultar, modifier = Modifier.fillMaxWidth()) {
        Text("Ocultar cartão")
    }
}

@Composable
private fun CampoCartao(titulo: String, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        Text(valor.ifBlank { "Por indicar" })
    }
}
