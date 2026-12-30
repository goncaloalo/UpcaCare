package pt.upcacare.app.ui.cronic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import pt.upcacare.app.ui.components.*
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.theme.*
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaCareTheme
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle
import pt.upcacare.app.ui.theme.UpcaWarning
import pt.upcacare.app.ui.theme.UpcaWarningSoft

private const val LISTA = ""
private const val DOENCAS = "doencas"

// Única entrada: alterna entre a lista, a escolha das doenças e o registo
@Composable
fun CronicasView(onVoltar: (() -> Unit)? = null) {
    val viewModel: CronicasViewModel = hiltViewModel()
    var ecra by rememberSaveable { mutableStateOf(LISTA) }
    val navegar = { destino: String -> viewModel.limparAvisos(); ecra = destino }

    val estado by viewModel.estado.collectAsState()
    if (ecra == LISTA) {
        if (onVoltar != null) {
            BackHandler { onVoltar() }
            Column(Modifier.fillMaxSize().background(UpcaBackground)) {
                TextButton(onClick = onVoltar, modifier = Modifier.padding(start = 8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = UpcaMuted)
                    Spacer(Modifier.width(6.dp))
                    Text("Voltar ao perfil", color = UpcaMuted)
                }
                Box(Modifier.weight(1f)) {
                    ListaRegistos(estado, navegar)
                }
            }
        } else {
            ListaRegistos(estado, navegar)
        }
        return
    }
    BackHandler { navegar(LISTA) }
    Column(Modifier.fillMaxSize().background(UpcaBackground)) {
        TextButton(onClick = { navegar(LISTA) }, modifier = Modifier.padding(start = 8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = UpcaMuted)
            Spacer(Modifier.width(6.dp))
            Text("Voltar", color = UpcaMuted)
        }
        Box(Modifier.weight(1f)) {
            val tipo = TipoMedicao.deId(ecra)
            if (tipo != null) {
                RegistoMedicaoView(
                    tipo, estado,
                    onLimparAvisos = viewModel::limparAvisos,
                    onAdicionar = viewModel::adicionar,
                    onRemover = viewModel::remover
                )
            } else {
                MinhasDoencasView(estado) { viewModel.guardarDoencas(it) { ecra = LISTA } }
            }
        }
    }
}

// Página principal: só mostra os registos das doenças indicadas no perfil
@Composable
private fun ListaRegistos(estado: CronicasEstado, navegar: (String) -> Unit) {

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
        val tipos = medicoesPara(estado.doencas)
        if (tipos.isEmpty()) {
            UpcaCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Sem doenças no perfil", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                    Text(
                        "Indique as suas doenças crónicas para ver os registos que pode fazer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = UpcaMuted
                    )
                    UpcaPrimaryButton(onClick = { navegar(DOENCAS) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Indicar as minhas doenças", fontWeight = FontWeight.Medium)
                    }
                }
            }
        } else {
            Text(
                DoencaCronica.entries.filter { it.id in estado.doencas }.joinToString(", ") { it.nome },
                style = MaterialTheme.typography.bodyMedium,
                color = UpcaMuted
            )
            tipos.forEach { tipo ->
                CartaoRegisto(tipo, estado.medicoes) { navegar(tipo.id) }
            }
            UpcaSecondaryButton(
                onClick = { navegar(DOENCAS) },
                modifier = Modifier.fillMaxWidth(),
                contentColor = UpcaBlue
            ) { Text("Alterar as minhas doenças", fontWeight = FontWeight.Medium) }
        }
    }
}

private val PT = Locale.forLanguageTag("pt-PT")

private fun dataHoraTexto(medicao: Medicao): String =
    medicao.dataHora?.toDate()?.let { SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", PT).format(it) } ?: ""

private fun valorTexto(tipo: TipoMedicao, m: Medicao): String {
    val formato = NumberFormat.getNumberInstance(PT).apply { maximumFractionDigits = 1 }
    val numero = formato.format(m.valor) + (m.valor2?.let { "/" + formato.format(it) } ?: "")
    return "$numero ${tipo.unidade}"
}

private fun feitaHoje(m: Medicao?): Boolean {
    val dia = SimpleDateFormat("yyyyMMdd", PT)
    return m?.dataHora?.toDate()?.let { dia.format(it) == dia.format(Date()) } == true
}

// Cartão de um registo: fica amarelo enquanto não houver medição hoje
@Composable
private fun CartaoRegisto(tipo: TipoMedicao, medicoes: List<Medicao>, onClick: () -> Unit) {
    val ultima = medicoes.firstOrNull { it.tipo == tipo.id }
    val emFalta = !feitaHoje(ultima)
    UpcaCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (emFalta) UpcaWarningSoft.copy(alpha = 0.4f) else UpcaSurface,
        borderColor = if (emFalta) UpcaWarning.copy(alpha = 0.3f) else UpcaBorder
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UpcaIconBadge(
                icon = if (tipo == TipoMedicao.TENSAO || tipo == TipoMedicao.FREQUENCIA) Icons.Filled.Favorite
                else Icons.Filled.Info,
                tint = if (emFalta) UpcaWarning else UpcaBlue,
                containerColor = if (emFalta) UpcaWarningSoft else UpcaBlueSoft
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(tipo.titulo, style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                Text(
                    if (emFalta) "Ainda sem registo de hoje."
                    else "Hoje: ${valorTexto(tipo, ultima!!)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
            }
            Text("REGISTAR", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = UpcaBlue)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = UpcaMuted)
        }
    }
}

@Composable
private fun MinhasDoencasView(estado: CronicasEstado, onGuardar: (List<String>) -> Unit) {
    // null enquanto o utilizador não mexer: mostra o que está no perfil
    var alteradas by remember { mutableStateOf<Set<String>?>(null) }
    val selecionadas = alteradas ?: estado.doencas.toSet()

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
                        .toggleable(value = marcada, role = Role.Checkbox) {
                            alteradas = if (it) selecionadas + doenca.id else selecionadas - doenca.id
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(doenca.nome, style = MaterialTheme.typography.bodyLarge, color = UpcaTitle)
                        Text(
                            "Registos: " + doenca.medicoes.joinToString(", ") { it.titulo.lowercase() },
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
            onClick = { onGuardar(selecionadas.toList()) },
            // Se a leitura falhou, não deixa apagar o que está no perfil com uma lista vazia
            enabled = !estado.aGuardar && (estado.erro == null || alteradas != null),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (estado.aGuardar) "A guardar…" else "Guardar doenças", fontWeight = FontWeight.Medium) }
    }
}

@Composable
private fun RegistoMedicaoView(
    tipo: TipoMedicao,
    estado: CronicasEstado,
    onLimparAvisos: () -> Unit,
    onAdicionar: (Medicao, () -> Unit) -> Unit,
    onRemover: (String) -> Unit,
    separadorInicial: Int = 0
) {
    var separador by rememberSaveable { mutableIntStateOf(separadorInicial) }

    // Os campos vivem aqui para não se perderem ao mudar de separador
    var valor by rememberSaveable { mutableStateOf("") }
    var valor2 by rememberSaveable { mutableStateOf("") }
    var pulsacao by rememberSaveable { mutableStateOf("") }
    var momento by rememberSaveable { mutableStateOf(MOMENTOS_GLICEMIA.first()) }
    var notas by rememberSaveable { mutableStateOf("") }
    var erroCampos by remember { mutableStateOf<String?>(null) }
    var aEliminar by remember { mutableStateOf<Medicao?>(null) }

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
        if (tipo !in medicoesPara(estado.doencas)) {
            Text(
                estado.erro ?: "Este registo não está associado às doenças do seu perfil.",
                color = UpcaMuted
            )
            return@Column
        }

        Text(tipo.titulo, style = MaterialTheme.typography.headlineSmall, color = UpcaTitle)
        Text(
            "A data e hora são guardadas automaticamente.",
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
            CampoNumero(tipo.campo, valor, tipo.exemplo, tipo.unidade, tipo.decimal) { valor = it; alterar() }
            if (tipo == TipoMedicao.TENSAO) {
                CampoNumero("Diastólica (mínima)", valor2, "80", tipo.unidade) { valor2 = it; alterar() }
                CampoNumero("Pulsação (opcional)", pulsacao, "72", "bpm") { pulsacao = it; alterar() }
            }
            if (tipo == TipoMedicao.GLICEMIA) {
                EscolhaMomento(momento) { momento = it }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UpcaSectionLabel("Notas (opcional)")
                OutlinedTextField(
                    value = notas,
                    onValueChange = { notas = it.take(300) },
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
                    erroCampos = erroDeValores(tipo, valor, valor2, pulsacao)
                    if (erroCampos == null) {
                        val tensao = tipo == TipoMedicao.TENSAO
                        onAdicionar(
                            Medicao(
                                tipo = tipo.id,
                                valor = lerNumero(valor)!!,
                                valor2 = if (tensao) lerNumero(valor2) else null,
                                pulsacao = if (tensao) pulsacao.toIntOrNull() else null,
                                momento = momento.takeIf { tipo == TipoMedicao.GLICEMIA },
                                notas = notas.trim(),
                                dataHora = Timestamp.now()
                            )
                        ) {
                            valor = ""; valor2 = ""; pulsacao = ""; notas = ""
                        }
                    }
                }
            ) { Text(if (estado.aGuardar) "A guardar…" else "Guardar medição", fontWeight = FontWeight.Medium) }
        } else {
            estado.erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
            val registos = estado.medicoes.filter { it.tipo == tipo.id }
            if (registos.isEmpty()) {
                Text("Ainda não há registos. Faça o primeiro em \"Novo registo\".", color = UpcaMuted)
            }
            registos.forEach { m ->
                UpcaCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(valorTexto(tipo, m), style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                            Text(
                                listOfNotNull(
                                    dataHoraTexto(m),
                                    m.momento,
                                    m.pulsacao?.let { "$it bpm" }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                            if (m.notas.isNotBlank()) {
                                Text(m.notas, style = MaterialTheme.typography.bodySmall, color = UpcaLabel)
                            }
                        }
                        IconButton(onClick = { aEliminar = m }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar registo", tint = UpcaMuted)
                        }
                    }
                }
            }
        }
    }

    aEliminar?.let { m ->
        AlertDialog(
            onDismissRequest = { aEliminar = null },
            title = { Text("Eliminar registo?") },
            text = { Text("${valorTexto(tipo, m)} de ${dataHoraTexto(m)}") },
            confirmButton = {
                TextButton(onClick = { m.id?.let(onRemover); aEliminar = null }) {
                    Text("Eliminar", color = UpcaError)
                }
            },
            dismissButton = { TextButton(onClick = { aEliminar = null }) { Text("Cancelar") } }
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
            onValueChange = { novo ->
                onChange(novo.filter { it.isDigit() || decimal && (it == ',' || it == '.') }.take(6))
            },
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
            DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
                MOMENTOS_GLICEMIA.forEach { opcao ->
                    DropdownMenuItem(text = { Text(opcao) }, onClick = { onEscolher(opcao); aberto = false })
                }
            }
        }
    }
}

@Preview(name = "Lista de registos", showBackground = true, heightDp = 700)
@Composable
private fun ListaRegistosPreview() {
    UpcaCareTheme { ListaRegistos(estadoDeExemplo()) {} }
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
        RegistoMedicaoView(TipoMedicao.GLICEMIA, estadoDeExemplo(), {}, { _, _ -> }, {})
    }
}

@Preview(name = "Histórico", showBackground = true, heightDp = 500)
@Composable
private fun HistoricoPreview() {
    UpcaCareTheme {
        RegistoMedicaoView(TipoMedicao.GLICEMIA, estadoDeExemplo(), {}, { _, _ -> }, {}, separadorInicial = 1)
    }
}
