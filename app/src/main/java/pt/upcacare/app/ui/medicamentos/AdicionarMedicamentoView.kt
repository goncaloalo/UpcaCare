package pt.upcacare.app.ui.medicamentos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private const val MAX_SUGESTOES_VISIVEIS = 25

private data class PredefinicaoFrequencia(
    val rotulo: String,
    val horarios: List<String>
)

private val PREDEFINICOES_FREQUENCIA = listOf(
    PredefinicaoFrequencia("1x por dia", listOf("08:00")),
    PredefinicaoFrequencia("2x por dia", listOf("08:00", "20:00")),
    PredefinicaoFrequencia("3x por dia", listOf("08:00", "14:00", "20:00")),
    PredefinicaoFrequencia("SOS", emptyList())
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdicionarMedicamentoView(
    resultadoInfomed: List<String>?,
    onResultadoUsado: () -> Unit,
    onConsultarInfomed: (String?) -> Unit,
    onGuardado: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: MedicamentosViewModel = hiltViewModel()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val formatoData = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    var nome by rememberSaveable { mutableStateOf("") }
    var principioAtivo by rememberSaveable { mutableStateOf("") }
    var dosagem by rememberSaveable { mutableStateOf("") }
    var frequencia by rememberSaveable { mutableStateOf("1x por dia") }
    var horarios by rememberSaveable { mutableStateOf(listOf("08:00")) }
    var dataInicioMillis by rememberSaveable { mutableStateOf(inicioDoDiaLocal(System.currentTimeMillis())) }
    var dataFimMillis by rememberSaveable { mutableStateOf<Long?>(null) }

    var pesquisaAtiva by rememberSaveable { mutableStateOf(false) }
    var sugestoes by remember { mutableStateOf<List<String>>(emptyList()) }
    var aPesquisar by remember { mutableStateOf(false) }
    var erroSugestoes by remember { mutableStateOf(false) }
    var semResultados by remember { mutableStateOf(false) }

    var aMostrarSeletorHora by remember { mutableStateOf(false) }
    var indiceHorarioAEditar by remember { mutableStateOf<Int?>(null) }
    var seletorDataAlvo by remember { mutableStateOf<String?>(null) }

    var aLer by remember { mutableStateOf(false) }
    var aConsultarEan by remember { mutableStateOf(false) }
    var codigoSemRegisto by rememberSaveable { mutableStateOf<String?>(null) }
    var registoManual by rememberSaveable { mutableStateOf("") }
    var falhaConsultaEan by rememberSaveable { mutableStateOf(false) }
    var aGuardar by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var duplicadoDe by remember { mutableStateOf<String?>(null) }

    // RN07 – antes de guardar, avisa se já existe um medicamento igual ou com o mesmo princípio ativo.
    val guardar: (Boolean) -> Unit = { ignorarDuplicado ->
        aGuardar = true
        erro = null
        scope.launch {
            try {
                val duplicado = if (ignorarDuplicado) null else viewModel.procurarDuplicado(nome, principioAtivo)
                if (duplicado != null) {
                    duplicadoDe = duplicado.nome
                } else {
                    viewModel.adicionar(
                        nome = nome,
                        principioAtivo = principioAtivo,
                        dosagem = dosagem,
                        frequencia = frequencia,
                        horarios = horarios,
                        dataInicio = Date(dataInicioMillis),
                        dataFim = dataFimMillis?.let(::Date)
                    )
                    onGuardado()
                }
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                erro = "Não foi possível guardar o medicamento. Tente novamente."
            } finally {
                aGuardar = false
            }
        }
    }

    LaunchedEffect(resultadoInfomed) {
        if (resultadoInfomed != null) {
            nome = resultadoInfomed.getOrNull(0).orEmpty()
            dosagem = resultadoInfomed.getOrNull(1).orEmpty()
            val dci = resultadoInfomed.getOrNull(2).orEmpty()
            if (dci.isNotBlank()) principioAtivo = dci
            pesquisaAtiva = false
            sugestoes = emptyList()
            erroSugestoes = false
            semResultados = false
            onResultadoUsado()
        }
    }

    LaunchedEffect(nome, pesquisaAtiva) {
        val termo = nome.trim()
        if (!pesquisaAtiva || termo.length < 3) {
            sugestoes = emptyList()
            aPesquisar = false
            erroSugestoes = false
            semResultados = false
            return@LaunchedEffect
        }

        delay(350)
        aPesquisar = true
        erroSugestoes = false
        semResultados = false
        try {
            val encontradas = viewModel.sugerirMedicamentos(termo)
            sugestoes = encontradas
            semResultados = encontradas.isEmpty()
        } catch (cancelamento: CancellationException) {
            throw cancelamento
        } catch (_: Exception) {
            sugestoes = emptyList()
            erroSugestoes = true
        } finally {
            aPesquisar = false
        }
    }

    val periodoInvalido = dataFimMillis != null && dataFimMillis!! < dataInicioMillis

    Column(
        modifier = modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = nome,
            onValueChange = {
                nome = it.take(160)
                pesquisaAtiva = true
            },
            label = { Text("Nome do medicamento *") },
            supportingText = {
                when {
                    nome.isBlank() -> Text("Escreva o nome (ex.: \"ben\") para ver sugestões do INFOMED.")
                    pesquisaAtiva && nome.trim().length in 1..2 -> Text("Escreva pelo menos 3 letras para ver sugestões.")
                    erroSugestoes -> Text("Não foi possível obter sugestões do INFOMED. Pode escrever manualmente.")
                    semResultados -> Text("Sem sugestões no INFOMED para este texto. Pode guardar manualmente.")
                }
            },
            trailingIcon = {
                when {
                    aPesquisar -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    nome.isNotEmpty() -> IconButton(onClick = {
                        nome = ""
                        pesquisaAtiva = false
                        sugestoes = emptyList()
                        erroSugestoes = false
                        semResultados = false
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpar nome")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (sugestoes.isNotEmpty()) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    sugestoes.take(MAX_SUGESTOES_VISIVEIS).forEachIndexed { index, sugestao ->
                        if (index > 0) HorizontalDivider()
                        ListItem(
                            headlineContent = { Text(sugestao) },
                            modifier = Modifier.clickable(role = Role.Button) {
                                nome = sugestao.take(160)
                                pesquisaAtiva = false
                                sugestoes = emptyList()
                                erroSugestoes = false
                                semResultados = false
                            }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = principioAtivo,
            onValueChange = { principioAtivo = it.take(160) },
            label = { Text("Princípio ativo / DCI (opcional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = dosagem,
            onValueChange = { dosagem = it.take(120) },
            label = { Text("Dosagem (ex.: 500 mg, 1 comprimido)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Frequência", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PREDEFINICOES_FREQUENCIA.forEach { predef ->
                FilterChip(
                    selected = frequencia.equals(predef.rotulo, ignoreCase = true),
                    onClick = {
                        frequencia = predef.rotulo
                        horarios = predef.horarios
                    },
                    label = { Text(predef.rotulo) }
                )
            }
        }
        OutlinedTextField(
            value = frequencia,
            onValueChange = { frequencia = it.take(80) },
            label = { Text("Descrição da frequência (opcional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Horários das tomas", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            horarios.forEachIndexed { index, horario ->
                InputChip(
                    selected = true,
                    onClick = {
                        indiceHorarioAEditar = index
                        aMostrarSeletorHora = true
                    },
                    label = { Text(horario) },
                    trailingIcon = {
                        IconButton(
                            onClick = { horarios = horarios.filterIndexed { i, _ -> i != index } },
                            modifier = Modifier.size(18.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remover horário $horario")
                        }
                    }
                )
            }
            OutlinedButton(
                onClick = {
                    indiceHorarioAEditar = null
                    aMostrarSeletorHora = true
                }
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Adicionar horário", modifier = Modifier.padding(start = 4.dp))
            }
        }

        Text("Período do tratamento", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { seletorDataAlvo = "inicio" },
                modifier = Modifier.weight(1f)
            ) {
                Text("Início: ${formatoData.format(Date(dataInicioMillis))}")
            }
            OutlinedButton(
                onClick = { seletorDataAlvo = "fim" },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    dataFimMillis?.let { "Fim: ${formatoData.format(Date(it))}" }
                        ?: "Fim: Contínuo"
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = dataFimMillis == null,
                onClick = { dataFimMillis = null },
                label = { Text("Contínuo") }
            )
            listOf(7, 14, 30).forEach { dias ->
                val alvo = adicionarDias(dataInicioMillis, dias - 1)
                FilterChip(
                    selected = dataFimMillis == alvo,
                    onClick = { dataFimMillis = alvo },
                    label = { Text("$dias dias") }
                )
            }
        }
        if (periodoInvalido) {
            Text(
                "A data de fim não pode ser anterior à data de início.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Button(
            enabled = nome.isNotBlank() && !periodoInvalido && viewModel.temSessao && !aGuardar && !aLer,
            modifier = Modifier.fillMaxWidth(),
            onClick = { guardar(false) }
        ) { Text("Guardar medicamento") }

        OutlinedButton(
            enabled = !aLer && !aGuardar,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                aLer = true
                erro = null
                scope.launch {
                    try {
                        val opcoes = GmsBarcodeScannerOptions.Builder()
                            .setBarcodeFormats(
                                Barcode.FORMAT_DATA_MATRIX,
                                Barcode.FORMAT_CODE_39,
                                Barcode.FORMAT_EAN_13,
                                Barcode.FORMAT_EAN_8
                            )
                            .enableAutoZoom()
                            .build()
                        val leitura = GmsBarcodeScanning.getClient(context, opcoes).startScan().await()
                        val codigo = leitura.rawValue
                        val ean = codigo?.takeIf {
                            leitura.format == Barcode.FORMAT_EAN_13 || leitura.format == Barcode.FORMAT_EAN_8
                        }
                        falhaConsultaEan = false
                        val registo = when (leitura.format) {
                            Barcode.FORMAT_DATA_MATRIX -> codigo?.let(::numeroRegistoDataMatrix)
                            Barcode.FORMAT_CODE_39 -> codigo?.removeSurrounding("*")
                                ?.takeIf { it.matches(Regex("[0-9]{7}")) }
                            Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8 -> {
                                aConsultarEan = true
                                try {
                                    ean?.let { viewModel.pesquisarRegistoEan(it) }
                                } catch (cancelamento: CancellationException) {
                                    throw cancelamento
                                } catch (_: Exception) {
                                    falhaConsultaEan = true
                                    null
                                } finally {
                                    aConsultarEan = false
                                }
                            }
                            else -> null
                        }

                        if (registo != null) {
                            onConsultarInfomed(registo)
                        } else {
                            codigoSemRegisto = ean.orEmpty()
                            registoManual = ""
                        }
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (_: Exception) {
                        erro = "Não foi possível abrir o leitor. Pode pesquisar pelo nome ou preencher o registo."
                    } finally {
                        aLer = false
                    }
                }
            }
        ) { Text(if (aConsultarEan) "A identificar medicamento..." else "Ler código da embalagem") }

        Text(
            "Centre o código quadrado Data Matrix ou o código de barras na câmara.",
            style = MaterialTheme.typography.bodySmall
        )
        TextButton(onClick = { uriHandler.openUri("https://myhealthbox.eu") }) {
            Text("Pesquisa EAN — powered by myHealthbox", style = MaterialTheme.typography.bodySmall)
        }

        TextButton(
            enabled = !aLer && !aGuardar,
            onClick = { onConsultarInfomed(null) }
        ) { Text("Pesquisar no INFOMED") }

        erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    codigoSemRegisto?.let { gtin ->
        AlertDialog(
            onDismissRequest = { codigoSemRegisto = null },
            title = { Text("Identificar medicamento") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (gtin.isNotEmpty() && falhaConsultaEan)
                            "Não foi possível consultar o EAN $gtin. Tente novamente, leia o Data Matrix ou introduza o CNP da embalagem."
                        else if (gtin.isNotEmpty())
                            "Não foi encontrada uma associação portuguesa inequívoca para o EAN $gtin. Leia o Data Matrix ou introduza o CNP da embalagem."
                        else
                            "O código lido não contém um número de registo português válido. Introduza os 7 algarismos do CNP impressos na embalagem."
                    )
                    OutlinedTextField(
                        value = registoManual,
                        onValueChange = { valor ->
                            registoManual = valor.filter { it in '0'..'9' }.take(7)
                        },
                        label = { Text("Número de registo (CNP)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = registoManual.length == 7,
                    onClick = {
                        codigoSemRegisto = null
                        onConsultarInfomed(registoManual)
                    }
                ) { Text("Consultar INFOMED") }
            },
            dismissButton = {
                TextButton(onClick = { codigoSemRegisto = null }) { Text("Voltar") }
            }
        )
    }

    duplicadoDe?.let { existente ->
        AlertDialog(
            onDismissRequest = { duplicadoDe = null },
            title = { Text("Possível duplicação") },
            text = {
                Text("Já tem o medicamento \"$existente\" ativo, com o mesmo nome ou princípio ativo. Quer guardar mesmo assim?")
            },
            confirmButton = {
                Button(onClick = {
                    duplicadoDe = null
                    guardar(true)
                }) { Text("Guardar mesmo assim") }
            },
            dismissButton = {
                TextButton(onClick = { duplicadoDe = null }) { Text("Cancelar") }
            }
        )
    }

    if (aMostrarSeletorHora) {
        val horarioInicial = indiceHorarioAEditar?.let { horarios.getOrNull(it) } ?: "08:00"
        val partes = horarioInicial.split(":")
        val horaInicial = partes.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minutoInicial = partes.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val estadoHora = rememberTimePickerState(
            initialHour = horaInicial,
            initialMinute = minutoInicial,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { aMostrarSeletorHora = false },
            title = { Text(if (indiceHorarioAEditar == null) "Novo horário" else "Editar horário") },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                Button(onClick = {
                    val formatado = String.format(Locale.ROOT, "%02d:%02d", estadoHora.hour, estadoHora.minute)
                    val idx = indiceHorarioAEditar
                    val atualizada = if (idx == null) {
                        horarios + formatado
                    } else {
                        horarios.mapIndexed { i, valor -> if (i == idx) formatado else valor }
                    }
                    horarios = atualizada.distinct().sorted()
                    aMostrarSeletorHora = false
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { aMostrarSeletorHora = false }) { Text("Cancelar") }
            }
        )
    }

    seletorDataAlvo?.let { alvo ->
        val inicialLocal = if (alvo == "inicio") dataInicioMillis else (dataFimMillis ?: dataInicioMillis)
        val estadoData = rememberDatePickerState(initialSelectedDateMillis = localParaUtcMillis(inicialLocal))
        DatePickerDialog(
            onDismissRequest = { seletorDataAlvo = null },
            confirmButton = {
                TextButton(onClick = {
                    estadoData.selectedDateMillis?.let { selecionadaUtc ->
                        val local = utcParaLocalMillis(selecionadaUtc)
                        if (alvo == "inicio") dataInicioMillis = local else dataFimMillis = local
                    }
                    seletorDataAlvo = null
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { seletorDataAlvo = null }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = estadoData)
        }
    }
}
