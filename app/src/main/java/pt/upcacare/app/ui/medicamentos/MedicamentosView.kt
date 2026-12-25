package pt.upcacare.app.ui.medicamentos

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upcacare.app.repositories.EstadoRegistoToma
import pt.upcacare.app.repositories.FalhaSincronizacaoToma
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.RegistoTomaPendente
import pt.upcacare.app.repositories.SincronizacaoTomas
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSmallShape
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSurface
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
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val formato = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val formatoData = remember { DateFormat.getDateInstance(DateFormat.SHORT) }
    val formatoHora = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }

    var versaoFotos by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) versaoFotos++
        }
        lifecycle.addObserver(observador)
        onDispose { lifecycle.removeObserver(observador) }
    }

    var selecionadoId by rememberSaveable { mutableStateOf<String?>(null) }
    var excluirId by rememberSaveable { mutableStateOf<String?>(null) }
    var editarId by rememberSaveable { mutableStateOf<String?>(null) }
    var aRegistarIndependente by rememberSaveable { mutableStateOf(false) }
    var dataHoraIndependenteMillis by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var tomaPendenteId by rememberSaveable { mutableStateOf<String?>(null) }
    var tomaPendenteRealizada by rememberSaveable { mutableStateOf(true) }
    var verNaoSincronizados by rememberSaveable { mutableStateOf(false) }
    var aGuardar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var pesquisa by rememberSaveable { mutableStateOf("") }

    MedicamentosListaConteudo(
        lista = lista,
        pesquisa = pesquisa,
        onPesquisaChange = { pesquisa = it.take(80) },
        temSessao = viewModel.temSessao,
        aGuardar = aGuardar,
        sincronizacao = sincronizacao,
        erro = erro ?: registo?.erro,
        versaoFotos = versaoFotos,
        lerFoto = { medId -> viewModel.lerFoto(medId) },
        onAdicionar = onAdicionar,
        onAbrirNaoSincronizados = { verNaoSincronizados = true },
        onSelecionarMedicamento = { medicamento ->
            selecionadoId = medicamento.id
            tomaPendenteId = null
            aRegistarIndependente = false
        },
        onExcluirMedicamento = { medicamento ->
            excluirId = medicamento.id
        },
        modifier = modifier
    )

    val medicamentoParaEditar = lista.firstOrNull { it.id == editarId }
    if (medicamentoParaEditar != null) {
        DialogEditarMedicamento(
            medicamento = medicamentoParaEditar,
            aGuardar = aGuardar,
            onCancelar = { editarId = null },
            onConfirmar = { nome, principioAtivo, dosagem, frequencia, horarios, diasSemana, intervaloDias ->
                aGuardar = true
                erro = null
                scope.launch {
                    try {
                        viewModel.editar(
                            medicamento = medicamentoParaEditar,
                            nome = nome,
                            principioAtivo = principioAtivo,
                            dosagem = dosagem,
                            frequencia = frequencia,
                            horarios = horarios,
                            diasSemana = diasSemana,
                            intervaloDias = intervaloDias
                        )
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

    if (verNaoSincronizados) {
        DialogRegistosNaoSincronizados(
            sincronizacao = sincronizacao,
            medicamentos = lista,
            tomas = registo?.tomas.orEmpty(),
            formato = formato,
            aGuardar = aGuardar,
            onAbrirMedicamento = { medId ->
                verNaoSincronizados = false
                selecionadoId = medId
                tomaPendenteId = null
                aRegistarIndependente = false
            },
            onRetentar = { falha ->
                aGuardar = true
                erro = null
                scope.launch {
                    try {
                        viewModel.retentarSincronizacao(falha)
                        Toast.makeText(context, "A tentar sincronizar novamente.", Toast.LENGTH_SHORT).show()
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (e: Exception) {
                        erro = "Não foi possível repetir a sincronização: ${e.localizedMessage ?: "tente novamente."}"
                    } finally {
                        aGuardar = false
                    }
                }
            },
            onDescartar = { falha ->
                viewModel.descartarFalhaSincronizacao(falha.workId)
            },
            onDescartarTodas = {
                viewModel.descartarTodasFalhasSincronizacao(sincronizacao.falhas.map { it.workId })
            },
            onFechar = { verNaoSincronizados = false }
        )
    }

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
            containerColor = UpcaSurface,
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
            formatarRegraDias(medicamentoSelecionado.diasSemana, medicamentoSelecionado.intervaloDias)
                ?.let { "Dias: $it" },
            medicamentoSelecionado.dataInicio?.let { inicio ->
                val fimTexto = medicamentoSelecionado.dataFim?.let { " até ${formatoData.format(Date(it))}" } ?: " (contínuo)"
                "Início: ${formatoData.format(Date(inicio))}$fimTexto"
            }
        )

        AlertDialog(
            containerColor = UpcaSurface,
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
internal fun MedicamentosListaConteudo(
    lista: List<Medicamento>,
    pesquisa: String,
    onPesquisaChange: (String) -> Unit,
    temSessao: Boolean,
    aGuardar: Boolean,
    sincronizacao: SincronizacaoTomas = SincronizacaoTomas(),
    erro: String? = null,
    versaoFotos: Int = 0,
    lerFoto: suspend (String) -> Bitmap? = { null },
    onAdicionar: () -> Unit = {},
    onAbrirNaoSincronizados: () -> Unit = {},
    onSelecionarMedicamento: (Medicamento) -> Unit = {},
    onExcluirMedicamento: (Medicamento) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listaFiltrada = remember(lista, pesquisa) {
        val termo = pesquisa.trim()
        if (termo.isEmpty()) lista
        else lista.filter {
            it.nome.contains(termo, ignoreCase = true) ||
                it.principioAtivo.contains(termo, ignoreCase = true)
        }
    }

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
            enabled = temSessao,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Adicionar medicamento", fontWeight = FontWeight.Medium)
        }

        erro?.let { mensagem ->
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
            val quantidade = sincronizacao.pendentes.size
            val textoPendentes = if (quantidade == 1) {
                "1 registo de toma a aguardar sincronização."
            } else {
                "$quantidade registos de toma a aguardar sincronização."
            }
            UpcaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = onAbrirNaoSincronizados),
                containerColor = UpcaBlueSoft,
                borderColor = UpcaBlue.copy(alpha = 0.25f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(textoPendentes, color = UpcaBlue, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("Toque para ver detalhes", color = UpcaBlue.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = UpcaBlue)
                }
            }
        }
        if (sincronizacao.falhas.isNotEmpty()) {
            val quantidade = sincronizacao.falhas.size
            val textoFalhas = if (quantidade == 1) {
                "1 registo de toma não foi sincronizado."
            } else {
                "$quantidade registos de toma não foram sincronizados."
            }
            UpcaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClick = onAbrirNaoSincronizados),
                containerColor = UpcaErrorSoft,
                borderColor = UpcaError.copy(alpha = 0.25f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(textoFalhas, color = UpcaError, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("Toque para ver detalhes", color = UpcaError.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = UpcaError)
                }
            }
        }

        if (lista.isNotEmpty()) {
            OutlinedTextField(
                value = pesquisa,
                onValueChange = { onPesquisaChange(it.take(80)) },
                placeholder = { Text("Pesquisar medicamento ou princípio ativo") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = UpcaMuted) },
                trailingIcon = {
                    if (pesquisa.isNotEmpty()) {
                        IconButton(onClick = { onPesquisaChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Limpar pesquisa")
                        }
                    }
                },
                singleLine = true,
                shape = UpcaControlShape,
                colors = upcaTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (lista.isNotEmpty() && listaFiltrada.isEmpty()) {
                item {
                    UpcaCard(Modifier.fillMaxWidth()) {
                        Text(
                            "Nenhum medicamento encontrado para \"${pesquisa.trim()}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            items(listaFiltrada, key = { it.id }) { medicamento ->
                val miniatura by produceState<Bitmap?>(null, medicamento.id, versaoFotos) {
                    value = withContext(Dispatchers.IO) {
                        try {
                            lerFoto(medicamento.id)
                        } catch (cancelamento: CancellationException) {
                            throw cancelamento
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
                val resumoDias = formatarRegraDias(medicamento.diasSemana, medicamento.intervaloDias)
                val resumo = listOfNotNull(
                    medicamento.dosagem.takeIf { it.isNotBlank() },
                    medicamento.frequencia.takeIf { it.isNotBlank() },
                    medicamento.horarios.takeIf { it.isNotEmpty() }?.joinToString(", "),
                    resumoDias
                ).joinToString(" · ")
                UpcaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) { onSelecionarMedicamento(medicamento) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val imagem = miniatura
                        if (imagem != null) {
                            Image(
                                bitmap = imagem.asImageBitmap(),
                                contentDescription = "Fotografia de ${medicamento.nome}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            UpcaIconBadge(
                                icon = Icons.Filled.Favorite,
                                tint = UpcaBlue,
                                containerColor = UpcaBlueSoft
                            )
                        }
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
                            enabled = temSessao && !aGuardar,
                            onClick = { onExcluirMedicamento(medicamento) }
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
}

@Composable
private fun DialogRegistosNaoSincronizados(
    sincronizacao: SincronizacaoTomas,
    medicamentos: List<Medicamento>,
    tomas: List<Toma>,
    formato: DateFormat,
    aGuardar: Boolean,
    onAbrirMedicamento: (String) -> Unit,
    onRetentar: (FalhaSincronizacaoToma) -> Unit,
    onDescartar: (FalhaSincronizacaoToma) -> Unit,
    onDescartarTodas: () -> Unit,
    onFechar: () -> Unit
) {
    val medsPorId = remember(medicamentos) { medicamentos.associateBy { it.id } }
    val tomasPorId = remember(tomas) { tomas.associateBy { it.id } }
    val semRegistos = sincronizacao.falhas.isEmpty() && sincronizacao.pendentes.isEmpty()

    AlertDialog(
        containerColor = UpcaSurface,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = onFechar,
        title = { Text("Registos por sincronizar") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (semRegistos) {
                    item {
                        Text(
                            "Todos os avisos de sincronização foram resolvidos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaMuted
                        )
                    }
                }
                if (sincronizacao.falhas.isNotEmpty()) {
                    item {
                        Text(
                            "Falharam ao sincronizar",
                            style = MaterialTheme.typography.labelLarge,
                            color = UpcaError
                        )
                    }
                    items(sincronizacao.falhas, key = { it.workId }) { falha ->
                        val toma = tomasPorId[falha.tomaId]
                        val medId = toma?.medicamentoId ?: falha.medicamentoId
                        val medicamento = medId?.let { medsPorId[it] }
                        val nomeMed = medicamento?.nome
                            ?: toma?.medicamentoNome?.takeIf { it.isNotBlank() }
                            ?: "Medicamento não identificado"
                        val dataMillis = toma?.prevista ?: falha.instanteMillis ?: toma?.realizada
                        val acao = when (falha.estado) {
                            EstadoRegistoToma.REALIZADA -> "Tomei"
                            EstadoRegistoToma.NAO_REALIZADA -> "Não tomei"
                            null -> null
                        }
                        val estadoAtual = when (toma?.estado) {
                            "pendente" -> "Ainda pendente"
                            "realizada" -> "Já registada como tomada"
                            "nao_realizada" -> "Já registada como não tomada"
                            "cancelada" -> "Cancelada"
                            null -> if (falha.independente) "Toma independente não guardada" else "Toma não encontrada no registo"
                            else -> toma.estado
                        }
                        val podeRetentar = falha.podeRetentar &&
                            (if (falha.independente) toma == null else toma?.estado == "pendente")
                        val motivoTexto = falha.motivo ?: when {
                            toma == null -> "O registo foi iniciado localmente, mas a toma já não existe ou não chegou ao servidor."
                            toma.estado != "pendente" -> "Esta toma já foi atualizada anteriormente, por isso este aviso pode ser limpo."
                            else -> "Não foi possível enviar o registo para o servidor."
                        }

                        UpcaCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = UpcaErrorSoft,
                            borderColor = UpcaError.copy(alpha = 0.25f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(nomeMed, style = MaterialTheme.typography.titleSmall, color = UpcaTitle)
                                dataMillis?.let {
                                    Text(
                                        formato.format(Date(it)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = UpcaMuted
                                    )
                                }
                                Text(
                                    listOfNotNull(acao?.let { "Ação: $it" }, estadoAtual).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UpcaTitle
                                )
                                Text(
                                    motivoTexto,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UpcaError
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                                ) {
                                    if (medicamento != null) {
                                        TextButton(enabled = !aGuardar, onClick = { onAbrirMedicamento(medicamento.id) }) {
                                            Text("Ver med.", color = UpcaBlue)
                                        }
                                    }
                                    if (podeRetentar) {
                                        TextButton(enabled = !aGuardar, onClick = { onRetentar(falha) }) {
                                            Text("Tentar", color = UpcaBlue, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    TextButton(enabled = !aGuardar, onClick = { onDescartar(falha) }) {
                                        Text("Limpar", color = UpcaError)
                                    }
                                }
                            }
                        }
                    }
                }
                if (sincronizacao.pendentes.isNotEmpty()) {
                    item {
                        Text(
                            "A aguardar ligação",
                            style = MaterialTheme.typography.labelLarge,
                            color = UpcaBlue
                        )
                    }
                    items(sincronizacao.pendentes.toList(), key = { "pendente-$it" }) { tomaId ->
                        val toma = tomasPorId[tomaId]
                        val medicamento = toma?.medicamentoId?.let { medsPorId[it] }
                        val nomeMed = medicamento?.nome
                            ?: toma?.medicamentoNome?.takeIf { it.isNotBlank() }
                            ?: "Registo de toma"
                        val dataMillis = toma?.prevista ?: toma?.realizada
                        UpcaCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = UpcaBlueSoft,
                            borderColor = UpcaBlue.copy(alpha = 0.25f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(nomeMed, style = MaterialTheme.typography.titleSmall, color = UpcaTitle)
                                    Text(
                                        listOfNotNull(
                                            dataMillis?.let { formato.format(Date(it)) },
                                            "Sincroniza quando houver internet"
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = UpcaBlue
                                    )
                                }
                                if (medicamento != null) {
                                    TextButton(onClick = { onAbrirMedicamento(medicamento.id) }) {
                                        Text("Ver", color = UpcaBlue)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (sincronizacao.falhas.size > 1) {
                TextButton(enabled = !aGuardar, onClick = onDescartarTodas) {
                    Text("Limpar todos", color = UpcaError)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) {
                Text("Fechar", color = UpcaBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun DialogConfirmarExclusao(
    medicamento: Medicamento,
    aGuardar: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    AlertDialog(
        containerColor = UpcaSurface,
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
        containerColor = UpcaSurface,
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
            containerColor = UpcaSurface,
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

private val NOMES_DIAS_SEMANA = listOf(
    1 to "Seg",
    2 to "Ter",
    3 to "Qua",
    4 to "Qui",
    5 to "Sex",
    6 to "Sáb",
    7 to "Dom"
)

private fun formatarRegraDias(diasSemana: List<Int>, intervaloDias: Int): String? {
    val partes = mutableListOf<String>()
    if (diasSemana.isNotEmpty()) {
        val nomes = NOMES_DIAS_SEMANA.filter { it.first in diasSemana }.joinToString(", ") { it.second }
        if (nomes.isNotEmpty()) partes.add(nomes)
    }
    if (intervaloDias > 1) {
        partes.add("A cada $intervaloDias dias")
    }
    return partes.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private enum class ModoEdicaoDias(val rotulo: String) {
    TODOS("Todos os dias"),
    SEMANA("Dias da semana"),
    INTERVALO("A cada X dias")
}

// RF13 – editar medicamento (nome, princípio ativo, dosagem, frequência, horários e dias).
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogEditarMedicamento(
    medicamento: Medicamento,
    aGuardar: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: (String, String, String, String, List<String>, List<Int>, Int) -> Unit
) {
    var nome by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.nome) }
    var principioAtivo by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.principioAtivo) }
    var dosagem by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.dosagem) }
    var frequencia by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.frequencia) }
    var horariosTexto by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.horarios.joinToString(", ")) }
    var modoDias by rememberSaveable(medicamento.id) {
        mutableStateOf(
            when {
                medicamento.diasSemana.isNotEmpty() -> ModoEdicaoDias.SEMANA
                medicamento.intervaloDias > 1 -> ModoEdicaoDias.INTERVALO
                else -> ModoEdicaoDias.TODOS
            }
        )
    }
    var diasSemana by rememberSaveable(medicamento.id) { mutableStateOf(medicamento.diasSemana) }
    var intervaloTexto by rememberSaveable(medicamento.id) {
        mutableStateOf(medicamento.intervaloDias.coerceAtLeast(2).toString())
    }

    val horarios = horariosTexto.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val horariosValidos = horarios.all { FORMATO_HORARIO.matches(it) }
    val erroDias = modoDias == ModoEdicaoDias.SEMANA && diasSemana.isEmpty()
    val intervaloNum = intervaloTexto.trim().toIntOrNull()
    val erroIntervalo = modoDias == ModoEdicaoDias.INTERVALO && (intervaloNum == null || intervaloNum < 2)
    val fieldColors = upcaTextFieldColors()
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = UpcaBlueSoft,
        selectedLabelColor = UpcaBlue,
        containerColor = UpcaFieldBackground
    )

    AlertDialog(
        containerColor = UpcaSurface,
        shape = RoundedCornerShape(20.dp),
        onDismissRequest = { if (!aGuardar) onCancelar() },
        title = { Text("Editar medicamento", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                Text("Dias da toma", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModoEdicaoDias.entries.forEach { opcao ->
                        FilterChip(
                            selected = modoDias == opcao,
                            onClick = { modoDias = opcao },
                            label = { Text(opcao.rotulo) },
                            shape = UpcaSmallShape,
                            colors = chipColors
                        )
                    }
                }
                if (modoDias == ModoEdicaoDias.SEMANA) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NOMES_DIAS_SEMANA.forEach { (num, rotulo) ->
                            val sel = num in diasSemana
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    diasSemana = if (sel) diasSemana - num else (diasSemana + num).sorted()
                                },
                                label = { Text(rotulo) },
                                shape = UpcaSmallShape,
                                colors = chipColors
                            )
                        }
                    }
                    if (erroDias) {
                        Text(
                            "Escolha pelo menos um dia da semana.",
                            color = UpcaError,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else if (modoDias == ModoEdicaoDias.INTERVALO) {
                    OutlinedTextField(
                        value = intervaloTexto,
                        onValueChange = { v -> intervaloTexto = v.filter { it.isDigit() }.take(3) },
                        label = { Text("A cada quantos dias (mínimo 2)") },
                        isError = erroIntervalo,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (erroIntervalo) {
                        Text(
                            "Indique um intervalo de pelo menos 2 dias.",
                            color = UpcaError,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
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
                enabled = !aGuardar &&
                    nome.isNotBlank() &&
                    horarios.isNotEmpty() &&
                    horariosValidos &&
                    !erroDias &&
                    !erroIntervalo,
                onClick = {
                    val diasFinal = if (modoDias == ModoEdicaoDias.SEMANA) diasSemana.sorted() else emptyList()
                    val intervaloFinal = if (modoDias == ModoEdicaoDias.INTERVALO) (intervaloNum ?: 1).coerceAtLeast(2) else 1
                    onConfirmar(
                        nome,
                        principioAtivo,
                        dosagem,
                        frequencia,
                        horarios.distinct().sorted(),
                        diasFinal,
                        intervaloFinal
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(enabled = !aGuardar, onClick = onCancelar) { Text("Cancelar", color = UpcaMuted) }
        }
    )
}
