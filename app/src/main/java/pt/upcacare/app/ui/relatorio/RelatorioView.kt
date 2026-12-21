package pt.upcacare.app.ui.relatorio

import android.app.DatePickerDialog
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTitle
import java.util.Calendar

@Composable
fun RelatorioView() {
    val context = LocalContext.current
    val viewModel: RelatorioViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    var inicio by rememberSaveable {
        mutableLongStateOf(Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -29) }.timeInMillis)
    }
    var fim by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) viewModel.cancelar() else viewModel.guardar(uri, context.contentResolver)
    }
    LaunchedEffect(estado.nomeFicheiro) {
        estado.nomeFicheiro?.let { nome ->
            viewModel.abrirSeletor()
            try {
                guardar.launch(nome)
            } catch (_: android.content.ActivityNotFoundException) {
                viewModel.cancelar("O seletor de ficheiros está indisponível.")
            }
        }
    }
    val periodo = runCatching { criarPeriodo(inicio, fim) }.getOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Relatório de saúde", style = MaterialTheme.typography.headlineSmall, color = UpcaTitle)
        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Exporta as tomas e os exames do período escolhido.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UpcaMuted
                )
                UpcaSecondaryButton(
                    onClick = { escolherData(context, inicio) { inicio = it } },
                    enabled = !estado.ocupado,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("De ${formatarData(inicio)}", fontWeight = FontWeight.Medium)
                }
                UpcaSecondaryButton(
                    onClick = { escolherData(context, fim) { fim = it } },
                    enabled = !estado.ocupado,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Até ${formatarData(fim)}", fontWeight = FontWeight.Medium)
                }
                if (periodo == null) {
                    Text(
                        "A data final tem de ser igual ou posterior à inicial.",
                        color = UpcaError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        UpcaPrimaryButton(
            onClick = { periodo?.let(viewModel::preparar) },
            enabled = periodo != null && !estado.ocupado,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (estado.ocupado) "A exportar…" else "Exportar PDF", fontWeight = FontWeight.Medium)
        }
        estado.mensagem?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
        }
    }
}

private fun escolherData(context: Context, data: Long, onData: (Long) -> Unit) {
    val atual = Calendar.getInstance().apply { timeInMillis = data }
    DatePickerDialog(
        context,
        { _, ano, mes, dia ->
            onData(Calendar.getInstance().apply {
                clear()
                set(ano, mes, dia)
            }.timeInMillis)
        },
        atual.get(Calendar.YEAR),
        atual.get(Calendar.MONTH),
        atual.get(Calendar.DAY_OF_MONTH)
    ).show()
}
