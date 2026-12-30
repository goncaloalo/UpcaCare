package pt.upcacare.app.ui.cronic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSectionLabel
import pt.upcacare.app.ui.components.UpcaSegmentedTabs
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.sinais.MOMENTOS_GLICEMIA
import pt.upcacare.app.ui.sinais.NivelSinal
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.sinais.classificarSinal
import pt.upcacare.app.ui.sinais.formatarValorSinal
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaCareTheme
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaLabel
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle
import pt.upcacare.app.ui.theme.UpcaWarning
import pt.upcacare.app.ui.theme.UpcaWarningSoft

@Composable
fun CronicasView(
    onAbrirDoencas: () -> Unit = {},
    onAbrirMedicao: (TipoSinalVital) -> Unit = {},
    onVerSinaisVitais: () -> Unit = {}
) {
    val viewModel: CronicasViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    ListaRegistos(
        estado = estado,
        onAbrirDoencas = {
            viewModel.limparAvisos()
            onAbrirDoencas()
        },
        onAbrirMedicao = { tipo ->
            viewModel.limparAvisos()
            onAbrirMedicao(tipo)
        },
        onVerSinaisVitais = onVerSinaisVitais
    )
}

@Composable
fun MinhasDoencasScreen(
    onGuardado: () -> Unit = {}
) {
    val viewModel: CronicasViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    MinhasDoencasView(
        estado = estado,
        onGuardar = { selecionadas ->
            viewModel.guardarDoencas(selecionadas, onGuardado)
        }
    )
}

@Composable
fun RegistoMedicaoScreen(
    tipo: TipoSinalVital,
    onGuardado: () -> Unit = {}
) {
    val viewModel: CronicasViewModel = hiltViewModel()
    val estado by viewModel.estado.collectAsState()
    RegistoMedicaoView(
        tipo = tipo,
        estado = estado,
        onLimparAvisos = viewModel::limparAvisos,
        onAdicionar = { registo, limparCampos ->
            viewModel.adicionar(registo) {
                limparCampos()
                onGuardado()
            }
        },
        onRemover = viewModel::remover
    )
}

// Página principal: só mostra os registos das doenças indicadas no perfil
@Composable
private fun ListaRegistos(
    estado: CronicasEstado,
    onAbrirDoencas: () -> Unit,
    onAbrirMedicao: (TipoSinalVital) -> Unit,
    onVerSinaisVitais: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (estado.aCarregar) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = UpcaBlue)
            return@Column
        }
        estado.erro?.let {
            Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        estado.mensagem?.let {
            Text(
                it,
                color = UpcaSuccess,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
        }
        val tipos = medicoesParaDoencas(estado.doencas)
        if (tipos.isEmpty()) {
            UpcaCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Sem doenças crónicas no perfil",
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                    Text(
                        "Indique as suas doenças crónicas para acompanhar diariamente os registos relevantes, sincronizados com Sinais vitais, Relatório PDF e Assistente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = UpcaMuted
                    )
                    UpcaPrimaryButton(onClick = onAbrirDoencas, modifier = Modifier.fillMaxWidth()) {
                        Text("Indicar as minhas doenças", fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else {
            Text(
                nomesDoencasCronicas(estado.doencas).joinToString(", "),
                style = MaterialTheme.typography.bodyMedium,
                color = UpcaMuted
            )
            tipos.forEach { tipo ->
                val ultima = remember(estado.registos, tipo) {
                    estado.registos.filter { it.tipo == tipo }.maxByOrNull { it.dataHora }
                }
                CartaoRegistoMedicaoCronica(
                    tipo = tipo,
                    ultimaHoje = ultima?.takeIf { feitaHoje(it) },
                    onClick = { onAbrirMedicao(tipo) }
                )
            }
            UpcaSecondaryButton(
                onClick = onAbrirDoencas,
                modifier = Modifier.fillMaxWidth(),
                contentColor = UpcaBlue
            ) { Text("Alterar as minhas doenças", fontWeight = FontWeight.Medium) }
            TextButton(
                onClick = onVerSinaisVitais,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Ver gráficos e médias em Sinais vitais", color = UpcaBlue, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// Cartão de um registo diário: fica em destaque âmbar enquanto não houver medição hoje
@Composable
internal fun CartaoRegistoMedicaoCronica(
    tipo: TipoSinalVital,
    ultimaHoje: RegistoSinalVital?,
    onClick: () -> Unit
) {
    val emFalta = ultimaHoje == null
    val nivel = ultimaHoje?.let(::classificarSinal)

    UpcaCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (emFalta) UpcaWarningSoft.copy(alpha = 0.45f) else UpcaSurface,
        borderColor = if (emFalta) UpcaWarning.copy(alpha = 0.35f) else UpcaBorder
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UpcaIconBadge(
                icon = if (tipo == TipoSinalVital.TENSAO_ARTERIAL || tipo == TipoSinalVital.FREQUENCIA_CARDIACA) {
                    Icons.Filled.Favorite
                } else {
                    Icons.Filled.Info
                },
                tint = if (emFalta) UpcaWarning else UpcaBlue,
                containerColor = if (emFalta) UpcaWarningSoft else UpcaBlueSoft
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tipo.rotulo, style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        if (ultimaHoje == null) "Ainda sem registo de hoje."
                        else "Hoje: ${formatarValorSinal(ultimaHoje)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                    nivel?.let { BadgeNivelCronica(it) }
                }
            }
            Text("REGISTAR", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = UpcaBlue)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = UpcaMuted)
        }
    }
}

@Composable
private fun BadgeNivelCronica(nivel: NivelSinal) {
    val (corTexto, corFundo) = when (nivel) {
        NivelSinal.NORMAL -> UpcaSuccess to UpcaSuccessSoft
        NivelSinal.ATENCAO -> UpcaWarning to UpcaWarningSoft
        NivelSinal.ELEVADO -> UpcaError to UpcaErrorSoft
        NivelSinal.BAIXO -> UpcaBlue to UpcaBlueSoft
    }
    UpcaStatusBadge(text = nivel.rotulo, textColor = corTexto, containerColor = corFundo)
}

@Composable
private fun MinhasDoencasView(
    estado: CronicasEstado,
    onGuardar: (List<String>) -> Unit
) {
    // null enquanto o utilizador não mexer: mostra o que está no perfil (preserva ao rodar o ecrã)
    var alteradas by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val selecionadas = remember(alteradas, estado.doencas) {
        (alteradas ?: estado.doencas).toSet()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (estado.aCarregar) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = UpcaBlue)
            return@Column
        }
        Text(
            "Escolha as doenças que o seu médico já diagnosticou.",
            style = MaterialTheme.typography.bodyMedium,
            color = UpcaMuted
        )
        UpcaCard(Modifier.fillMaxWidth()) {
            DoencaCronica.entries.forEachIndexed { index, doenca ->
                if (index > 0) HorizontalDivider(color = UpcaBorder)
                val marcada = doenca.id in selecionadas
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = marcada, role = Role.Checkbox) { ativo ->
                            val novoConjunto = if (ativo) selecionadas + doenca.id else selecionadas - doenca.id
                            alteradas = normalizarIdsDoencas(novoConjunto)
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(doenca.nome, style = MaterialTheme.typography.bodyLarge, color = UpcaTitle)
                        Text(
                            "Registos: " + doenca.medicoes.joinToString(", ") { it.rotulo.lowercase() },
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                    }
                    Checkbox(
                        checked = marcada,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = UpcaBlue)
                    )
                }
            }
        }
        estado.erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
        UpcaPrimaryButton(
            onClick = { onGuardar(normalizarIdsDoencas(selecionadas)) },
            // Se a leitura falhou, não deixa apagar o que está no perfil com uma lista vazia
            enabled = !estado.aGuardar && (estado.erro == null || alteradas != null),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (estado.aGuardar) "A guardar…" else "Guardar doenças", fontWeight = FontWeight.Medium) }
    }
}

@Composable
private fun RegistoMedicaoView(
    tipo: TipoSinalVital,
    estado: CronicasEstado,
    onLimparAvisos: () -> Unit,
    onAdicionar: (RegistoSinalVital, () -> Unit) -> Unit,
    onRemover: (String) -> Unit,
    separadorInicial: Int = 0
) {
    val formatoDataHora = remember { SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.forLanguageTag("pt-PT")) }
    var separador by rememberSaveable { mutableIntStateOf(separadorInicial) }

    // Os campos vivem aqui para não se perderem ao mudar de separador
    var valor by rememberSaveable { mutableStateOf("") }
    var valor2 by rememberSaveable { mutableStateOf("") }
    var pulsacao by rememberSaveable { mutableStateOf("") }
    var momento by rememberSaveable { mutableStateOf(MOMENTOS_GLICEMIA.first()) }
    var notas by rememberSaveable { mutableStateOf("") }
    var erroCampos by remember { mutableStateOf<String?>(null) }
    var aEliminar by remember { mutableStateOf<RegistoSinalVital?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (estado.aCarregar) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = UpcaBlue)
            return@Column
        }
        if (tipo !in medicoesParaDoencas(estado.doencas)) {
            Text(
                estado.erro ?: "Este registo não está associado às doenças do seu perfil.",
                color = UpcaMuted
            )
            return@Column
        }

        Text(tipo.rotulo, style = MaterialTheme.typography.headlineSmall, color = UpcaTitle)
        Text(
            "A data e hora são guardadas automaticamente e sincronizadas com Sinais vitais.",
            style = MaterialTheme.typography.bodySmall,
            color = UpcaMuted
        )
        UpcaSegmentedTabs(
            options = listOf("Novo registo", "Histórico"),
            selectedIndex = separador,
            onSelect = { separador = it; onLimparAvisos() }
        )

        estado.mensagem?.let {
            Text(it, color = UpcaSuccess, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        }

        if (separador == 0) {
            val alterar = { erroCampos = null; onLimparAvisos() }
            CampoNumero(
                rotulo = campoPrincipalDe(tipo),
                valor = valor,
                exemplo = exemploDe(tipo),
                unidade = tipo.unidade,
                decimal = aceitaDecimal(tipo)
            ) { valor = it; alterar() }

            if (tipo == TipoSinalVital.TENSAO_ARTERIAL) {
                CampoNumero("Diastólica (mínima)", valor2, "80", tipo.unidade) { valor2 = it; alterar() }
                CampoNumero("Pulsação (opcional)", pulsacao, "72", "bpm") { pulsacao = it; alterar() }
            }
            if (tipo == TipoSinalVital.GLICEMIA) {
                EscolhaMomento(momento) { momento = it }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UpcaSectionLabel("Notas (opcional)")
                OutlinedTextField(
                    value = notas,
                    onValueChange = { notas = it.take(200) },
                    minLines = 2,
                    shape = UpcaControlShape,
                    colors = upcaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            UpcaCard(Modifier.fillMaxWidth(), containerColor = UpcaBlueSoft, borderColor = UpcaBlueSoft) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = UpcaBlue)
                    Text(
                        "Este registo ajuda a acompanhar a sua saúde, mas não substitui uma avaliação médica.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaBlue
                    )
                }
            }
            (erroCampos ?: estado.erro)?.let {
                Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
            }
            UpcaPrimaryButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !estado.aGuardar,
                onClick = {
                    erroCampos = erroDeValoresMedicao(tipo, valor, valor2, pulsacao)
                    if (erroCampos == null) {
                        val tensao = tipo == TipoSinalVital.TENSAO_ARTERIAL
                        onAdicionar(
                            RegistoSinalVital(
                                tipo = tipo,
                                valorPrincipal = lerNumero(valor)!!,
                                valorSecundario = if (tensao) lerNumero(valor2) else null,
                                pulso = if (tensao) pulsacao.trim().toIntOrNull() else null,
                                dataHora = System.currentTimeMillis(),
                                nota = notas.trim().take(200),
                                momento = momento.takeIf { tipo == TipoSinalVital.GLICEMIA }
                            )
                        ) {
                            valor = ""; valor2 = ""; pulsacao = ""; notas = ""
                        }
                    }
                }
            ) { Text(if (estado.aGuardar) "A guardar…" else "Guardar medição", fontWeight = FontWeight.Medium) }
        } else {
            estado.erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
            val registos = remember(estado.registos, tipo) {
                estado.registos.filter { it.tipo == tipo }.sortedByDescending { it.dataHora }
            }
            if (registos.isEmpty()) {
                Text("Ainda não há registos. Faça o primeiro em \"Novo registo\".", color = UpcaMuted)
            }
            registos.forEach { reg ->
                val nivel = remember(reg) { classificarSinal(reg) }
                UpcaCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    formatarValorSinal(reg),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = UpcaTitle
                                )
                                nivel?.let { BadgeNivelCronica(it) }
                            }
                            Text(
                                listOfNotNull(
                                    formatoDataHora.format(Date(reg.dataHora)),
                                    reg.momento?.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                            if (reg.nota.isNotBlank()) {
                                Text(reg.nota, style = MaterialTheme.typography.bodySmall, color = UpcaLabel)
                            }
                        }
                        IconButton(onClick = { aEliminar = reg }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar registo", tint = UpcaMuted)
                        }
                    }
                }
            }
        }
    }

    aEliminar?.let { reg ->
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { aEliminar = null },
            title = { Text("Eliminar registo?", color = UpcaTitle) },
            text = {
                Text(
                    "${formatarValorSinal(reg)} de ${formatoDataHora.format(Date(reg.dataHora))}",
                    color = UpcaMuted
                )
            },
            confirmButton = {
                UpcaPrimaryButton(
                    containerColor = UpcaError,
                    onClick = {
                        if (reg.id.isNotBlank()) onRemover(reg.id)
                        aEliminar = null
                    }
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { aEliminar = null }) {
                    Text("Cancelar", color = UpcaMuted)
                }
            }
        )
    }
}

@Composable
private fun CampoNumero(
    rotulo: String,
    valor: String,
    exemplo: String,
    unidade: String,
    decimal: Boolean = false,
    onChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        UpcaSectionLabel(rotulo)
        OutlinedTextField(
            value = valor,
            onValueChange = { novo -> onChange(filtrarEntradaNumerica(novo, decimal)) },
            placeholder = { Text(exemplo) },
            suffix = { Text(unidade, color = UpcaMuted) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number
            ),
            shape = UpcaControlShape,
            colors = upcaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun EscolhaMomento(momento: String, onEscolher: (String) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        UpcaSectionLabel("Momento da medição")
        Box {
            UpcaSecondaryButton(onClick = { aberto = true }, modifier = Modifier.fillMaxWidth()) {
                Text(momento, Modifier.weight(1f))
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
            DropdownMenu(
                expanded = aberto,
                onDismissRequest = { aberto = false },
                containerColor = UpcaSurface
            ) {
                MOMENTOS_GLICEMIA.forEach { opcao ->
                    DropdownMenuItem(
                        text = { Text(opcao, color = UpcaTitle) },
                        onClick = { onEscolher(opcao); aberto = false }
                    )
                }
            }
        }
    }
}

@Preview(name = "Lista de registos", showBackground = true, heightDp = 700)
@Composable
private fun ListaRegistosPreview() {
    UpcaCareTheme { ListaRegistos(estadoDeExemplo(), {}, {}, {}) }
}

@Preview(name = "As minhas doenças", showBackground = true, heightDp = 800)
@Composable
private fun MinhasDoencasPreview() {
    UpcaCareTheme { MinhasDoencasView(estadoDeExemplo()) {} }
}

@Preview(name = "Novo registo", showBackground = true, heightDp = 750)
@Composable
private fun NovoRegistoPreview() {
    UpcaCareTheme {
        RegistoMedicaoView(TipoSinalVital.GLICEMIA, estadoDeExemplo(), {}, { _, _ -> }, {})
    }
}

@Preview(name = "Histórico", showBackground = true, heightDp = 500)
@Composable
private fun HistoricoPreview() {
    UpcaCareTheme {
        RegistoMedicaoView(TipoSinalVital.GLICEMIA, estadoDeExemplo(), {}, { _, _ -> }, {}, separadorInicial = 1)
    }
}
