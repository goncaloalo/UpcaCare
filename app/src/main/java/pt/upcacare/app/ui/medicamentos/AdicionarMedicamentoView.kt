package pt.upcacare.app.ui.medicamentos

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import pt.upcacare.app.repositories.ApresentacaoInfomed
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSmallShape
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaMuted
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

    onGuardado: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: MedicamentosViewModel = hiltViewModel()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val formatoData = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    val focoNome = remember { FocusRequester() }
    val fieldColors = upcaTextFieldColors()
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = UpcaBlueSoft,
        selectedLabelColor = UpcaBlue,
        containerColor = UpcaFieldBackground
    )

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
    var aPreencher by remember { mutableStateOf(false) }
    var apresentacoes by remember { mutableStateOf<List<ApresentacaoInfomed>>(emptyList()) }
    var aConsultarEan by remember { mutableStateOf(false) }
    var codigoSemRegisto by rememberSaveable { mutableStateOf<String?>(null) }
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

    fun preencher(apresentacao: ApresentacaoInfomed) {
        nome = apresentacao.nome
        dosagem = apresentacao.dosagem
        principioAtivo = apresentacao.principioAtivo
        pesquisaAtiva = false
        sugestoes = emptyList()
        erroSugestoes = false
        semResultados = false
        apresentacoes = emptyList()
    }

    suspend fun consultarMedicamento(termo: String, porRegisto: Boolean) {
        aPreencher = true
        erro = null
        try {
            val resultados = viewModel.consultarApresentacoesInfomed(termo, porRegisto)
            when {
                resultados.isEmpty() -> erro = "Não foi encontrado o medicamento. Pode pesquisar pelo nome."
                resultados.size == 1 -> preencher(resultados.single())
                else -> apresentacoes = resultados
            }
        } catch (cancelamento: CancellationException) {
            throw cancelamento
        } catch (_: Exception) {
            erro = "Não foi possível consultar os dados do medicamento. Tente novamente."
        } finally {
            aPreencher = false
        }
    }

    fun pesquisarPeloNome() {
        pesquisaAtiva = true
        focoNome.requestFocus()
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
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nome,
                    enabled = !aPreencher && !aLer && !aGuardar,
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
                            aPesquisar || aPreencher -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = UpcaBlue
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
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().focusRequester(focoNome)
                )

                if (sugestoes.isNotEmpty() && !aPreencher && !aLer && !aGuardar) {
                    UpcaCard(modifier = Modifier.fillMaxWidth(), containerColor = UpcaFieldBackground) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            sugestoes.take(MAX_SUGESTOES_VISIVEIS).forEachIndexed { index, sugestao ->
                                if (index > 0) HorizontalDivider(color = UpcaBorder)
                                ListItem(
                                    headlineContent = { Text(sugestao, style = MaterialTheme.typography.bodyMedium) },
                                    modifier = Modifier.clickable(role = Role.Button) {
                                        nome = sugestao.take(160)
                                        principioAtivo = ""
                                        dosagem = ""
                                        pesquisaAtiva = false
                                        sugestoes = emptyList()
                                        erroSugestoes = false
                                        semResultados = false
                                        aPreencher = true
                                        val selecionado = nome
                                        scope.launch { consultarMedicamento(selecionado, porRegisto = false) }
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = principioAtivo,
                    enabled = !aPreencher && !aLer && !aGuardar,
                    onValueChange = { principioAtivo = it.take(160) },
                    label = { Text("Princípio ativo / DCI (opcional)") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dosagem,
                    enabled = !aPreencher && !aLer && !aGuardar,
                    onValueChange = { dosagem = it.take(120) },
                    label = { Text("Dosagem (ex.: 500 mg, 1 comprimido)") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            label = { Text(predef.rotulo) },
                            shape = UpcaSmallShape,
                            colors = chipColors
                        )
                    }
                }
                OutlinedTextField(
                    value = frequencia,
                    onValueChange = { frequencia = it.take(80) },
                    label = { Text("Descrição da frequência (opcional)") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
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
                            label = { Text(horario, fontWeight = FontWeight.Medium) },
                            shape = UpcaSmallShape,
                            colors = InputChipDefaults.inputChipColors(
                                selectedContainerColor = UpcaBlueSoft,
                                selectedLabelColor = UpcaBlue,
                                selectedTrailingIconColor = UpcaBlue
                            ),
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
                    UpcaSecondaryButton(
                        onClick = {
                            indiceHorarioAEditar = null
                            aMostrarSeletorHora = true
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Adicionar horário", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }

        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Período do tratamento", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UpcaSecondaryButton(
                        onClick = { seletorDataAlvo = "inicio" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Início: ${formatoData.format(Date(dataInicioMillis))}")
                    }
                    UpcaSecondaryButton(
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
                        label = { Text("Contínuo") },
                        shape = UpcaSmallShape,
                        colors = chipColors
                    )
                    listOf(7, 14, 30).forEach { dias ->
                        val alvo = adicionarDias(dataInicioMillis, dias - 1)
                        FilterChip(
                            selected = dataFimMillis == alvo,
                            onClick = { dataFimMillis = alvo },
                            label = { Text("$dias dias") },
                            shape = UpcaSmallShape,
                            colors = chipColors
                        )
                    }
                }
                if (periodoInvalido) {
                    Text(
                        "A data de fim não pode ser anterior à data de início.",
                        color = UpcaError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        UpcaPrimaryButton(
            enabled = nome.isNotBlank() && !periodoInvalido && viewModel.temSessao && !aGuardar && !aLer && !aPreencher,
            modifier = Modifier.fillMaxWidth(),
            onClick = { guardar(false) }
        ) { Text("Guardar medicamento", fontWeight = FontWeight.Medium) }

        if (aConsultarEan) {
            TextButton(onClick = { uriHandler.openUri("https://myhealthbox.eu") }) {
                Text("Pesquisa EAN — powered by myHealthbox", style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
            }
        }

        UpcaSecondaryButton(
            enabled = !aLer && !aGuardar && !aPreencher,
            contentColor = UpcaBlue,
            borderColor = UpcaBlue.copy(alpha = 0.35f),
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
                                Barcode.FORMAT_CODE_128,
                                Barcode.FORMAT_EAN_13,
                                Barcode.FORMAT_EAN_8
                            )
                            .enableAutoZoom()
                            .build()
                        val leitura = GmsBarcodeScanning.getClient(context, opcoes).startScan().await()
                        val codigo = leitura.rawValue?.trim()
                        val ean = leitura.format == Barcode.FORMAT_EAN_13 ||
                            leitura.format == Barcode.FORMAT_EAN_8
                        val codigoNacional = codigo?.removeSurrounding("*")?.trim()
                            ?.takeIf { !ean && it.matches(Regex("[0-9]{6,7}")) }
                        val registoDataMatrix = if (leitura.format == Barcode.FORMAT_DATA_MATRIX ||
                            leitura.format == Barcode.FORMAT_CODE_128
                        ) codigo?.let(::numeroRegistoDataMatrix) else null

                        val codigoConsulta = if (ean) codigo else codigoNacional?.takeIf { it.length == 6 }
                        falhaConsultaEan = false
                        val registo = when {
                            registoDataMatrix != null -> registoDataMatrix
                            codigoNacional?.length == 7 -> codigoNacional
                            codigoConsulta != null -> {
                                aConsultarEan = true
                                try {
                                    viewModel.pesquisarRegistoCodigo(
                                        codigo = codigoConsulta,
                                        ean = ean
                                    )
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
                            consultarMedicamento(registo, porRegisto = true)
                        } else {
                            codigoSemRegisto = codigo?.takeIf { it.matches(Regex("[0-9]{6,13}")) }.orEmpty()
                        }
                    } catch (cancelamento: CancellationException) {
                        throw cancelamento
                    } catch (_: Exception) {
                        erro = "Não foi possível abrir o leitor. Pode pesquisar pelo nome do medicamento."
                    } finally {
                        aLer = false
                    }
                }
            }
        ) { Text(if (aLer && (aConsultarEan || aPreencher)) "A identificar medicamento..." else "Ler código da embalagem", fontWeight = FontWeight.Medium) }

        TextButton(
            enabled = !aLer && !aGuardar && !aPreencher,
            onClick = { pesquisarPeloNome() }
        ) { Text("Pesquisar no INFOMED", color = UpcaBlue, fontWeight = FontWeight.Medium) }

        erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
    }

    if (apresentacoes.isNotEmpty()) {
        AlertDialog(
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { apresentacoes = emptyList() },
            title = { Text("Escolha a apresentação") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())
                ) {
                    apresentacoes.forEachIndexed { index, apresentacao ->
                        if (index > 0) HorizontalDivider(color = UpcaBorder)
                        ListItem(
                            headlineContent = { Text("${apresentacao.dosagem} · ${apresentacao.forma}") },
                            supportingContent = { Text(apresentacao.principioAtivo) },
                            modifier = Modifier.clickable(role = Role.Button) { preencher(apresentacao) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { apresentacoes = emptyList() }) { Text("Cancelar", color = UpcaMuted) }
            }
        )
    }

    codigoSemRegisto?.let { codigo ->
        AlertDialog(
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { codigoSemRegisto = null },
            title = { Text("Identificar medicamento") },
            text = {
                val mensagem = if (falhaConsultaEan)
                    "Não foi possível consultar o serviço."
                else
                    "Não foi encontrada uma correspondência inequívoca para este código."
                val detalhe = if (codigo.isNotEmpty()) " Código lido: $codigo." else ""
                Text("$mensagem$detalhe Leia outro código da embalagem ou pesquise pelo nome.")
            },
            confirmButton = {
                TextButton(onClick = {
                    codigoSemRegisto = null
                    pesquisarPeloNome()
                }) { Text("Pesquisar pelo nome", color = UpcaBlue, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { codigoSemRegisto = null }) { Text("Voltar", color = UpcaMuted) }
            }
        )
    }

    duplicadoDe?.let { existente ->
        AlertDialog(
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { duplicadoDe = null },
            title = { Text("Possível duplicação") },
            text = {
                Text("Já tem o medicamento \"$existente\" ativo, com o mesmo nome ou princípio ativo. Quer guardar mesmo assim?")
            },
            confirmButton = {
                UpcaPrimaryButton(onClick = {
                    duplicadoDe = null
                    guardar(true)
                }) { Text("Guardar mesmo assim") }
            },
            dismissButton = {
                TextButton(onClick = { duplicadoDe = null }) { Text("Cancelar", color = UpcaMuted) }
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
            containerColor = Color.White,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { aMostrarSeletorHora = false },
            title = { Text(if (indiceHorarioAEditar == null) "Novo horário" else "Editar horário") },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                UpcaPrimaryButton(onClick = {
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
                TextButton(onClick = { aMostrarSeletorHora = false }) { Text("Cancelar", color = UpcaMuted) }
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
