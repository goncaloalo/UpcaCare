package pt.upcacare.app.ui.documentos

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.components.UpcaSectionLabel
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.stock.lerDataReceita
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSuccessSoft
import pt.upcacare.app.ui.theme.UpcaTitle
import pt.upcacare.app.ui.theme.UpcaWarning
import pt.upcacare.app.ui.theme.UpcaWarningSoft
import java.io.File

private fun buildLineIcon(vararg paths: String): ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    paths.forEach { path ->
        addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }
}.build()

private val ScanDocumentIcon = buildLineIcon(
    "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z",
    "M14 2v6h6",
    "M9 13h6",
    "M9 17h4"
)

private val CameraScanIcon = buildLineIcon(
    "M4 8h3l2-2h6l2 2h3a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2Z",
    "M12 10.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7Z"
)

private val GalleryScanIcon = buildLineIcon(
    "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
    "M4 17l5-5l4 4l3-3l4 4",
    "M8.5 8.5a1.5 1.5 0 1 0 0 3a1.5 1.5 0 1 0 0-3Z"
)

private val PdfFileIcon = buildLineIcon(
    "M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z",
    "M14 2v6h6",
    "M8 15h8"
)

@Composable
fun DigitalizarDocumentoView(
    onConcluido: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: DigitalizarDocumentoViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var caminhoCamaraPendente by rememberSaveable { mutableStateOf<String?>(null) }
    var uriCamaraPendente by rememberSaveable { mutableStateOf<String?>(null) }

    val launcherCamara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { sucesso ->
        val caminho = caminhoCamaraPendente
        val uriTexto = uriCamaraPendente
        caminhoCamaraPendente = null
        uriCamaraPendente = null
        if (sucesso && uriTexto != null) {
            viewModel.analisarDocumento(Uri.parse(uriTexto), ficheiroCamaraPath = caminho)
        } else {
            caminho?.let { runCatching { File(it).delete() } }
            viewModel.descartarFicheiroCamaraPendente()
        }
    }

    fun abrirCamara() {
        try {
            val pasta = File(context.cacheDir, "camara").apply { mkdirs() }
            val ficheiro = File.createTempFile("doc_", ".jpg", pasta)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", ficheiro)
            caminhoCamaraPendente = ficheiro.absolutePath
            uriCamaraPendente = uri.toString()
            viewModel.definirFicheiroCamaraPendente(ficheiro.absolutePath)
            launcherCamara.launch(uri)
        } catch (_: Exception) {
            caminhoCamaraPendente?.let { runCatching { File(it).delete() } }
            caminhoCamaraPendente = null
            uriCamaraPendente = null
            viewModel.descartarFicheiroCamaraPendente()
            Toast.makeText(context, "Não foi possível abrir a câmara.", Toast.LENGTH_SHORT).show()
        }
    }

    val launcherPermissaoCamara = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        if (concedida) {
            abrirCamara()
        } else {
            Toast.makeText(
                context,
                "Permita o acesso à câmara para fotografar o documento.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val launcherGaleria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.analisarDocumento(uri)
        }
    }

    val launcherPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.analisarDocumento(uri)
        }
    }

    val iniciarCamara: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            abrirCamara()
        } else {
            launcherPermissaoCamara.launch(Manifest.permission.CAMERA)
        }
    }

    val iniciarGaleria: () -> Unit = {
        try {
            launcherGaleria.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "A galeria não está disponível.", Toast.LENGTH_SHORT).show()
        }
    }

    val iniciarPdf: () -> Unit = {
        try {
            launcherPdf.launch(arrayOf("application/pdf", "image/*"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "O seletor de ficheiros está indisponível.", Toast.LENGTH_SHORT).show()
        }
    }

    if (!viewModel.temSessao) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(UpcaBackground)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Inicie sessão para digitalizar receitas ou convocatórias de exames.",
                style = MaterialTheme.typography.bodyMedium,
                color = UpcaMuted,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        when (uiState.estado) {
            EstadoDigitalizacao.IDLE -> {
                UpcaCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UpcaIconBadge(
                                icon = ScanDocumentIcon,
                                tint = UpcaBlue,
                                containerColor = UpcaBlueSoft
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Digitalizar receita ou exame",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = UpcaTitle
                                )
                                Text(
                                    "Extraia medicamentos, validade da receita e exames a partir de uma fotografia ou PDF.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UpcaMuted
                                )
                            }
                        }

                        HorizontalDivider(color = UpcaBorder)

                        UpcaPrimaryButton(
                            onClick = iniciarCamara,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(CameraScanIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Tirar foto", fontWeight = FontWeight.Medium)
                        }

                        UpcaSecondaryButton(
                            onClick = iniciarGaleria,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(GalleryScanIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Escolher imagem da galeria", fontWeight = FontWeight.Medium)
                        }

                        UpcaSecondaryButton(
                            onClick = iniciarPdf,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(PdfFileIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Escolher ficheiro PDF", fontWeight = FontWeight.Medium)
                        }

                        Text(
                            "O ficheiro (máx. 6 MB) é analisado apenas para preencher os campos de revisão e não é armazenado no servidor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )
                    }
                }
            }

            EstadoDigitalizacao.A_ANALISAR -> {
                UpcaCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = UpcaBlue)
                        Text(
                            "A analisar documento com IA…",
                            style = MaterialTheme.typography.titleMedium,
                            color = UpcaTitle,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Isto pode demorar alguns segundos. Irá poder rever e editar tudo antes de guardar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            EstadoDigitalizacao.ERRO -> {
                UpcaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = UpcaErrorSoft,
                    borderColor = UpcaError.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Não foi possível concluir a análise",
                            style = MaterialTheme.typography.titleMedium,
                            color = UpcaError
                        )
                        Text(
                            uiState.erro ?: "Ocorreu um erro inesperado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaTitle
                        )
                        UpcaPrimaryButton(
                            onClick = { viewModel.reiniciar() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Tentar novamente", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            EstadoDigitalizacao.REVISAO,
            EstadoDigitalizacao.A_GUARDAR -> {
                val aGuardar = uiState.estado == EstadoDigitalizacao.A_GUARDAR
                val fieldColors = upcaTextFieldColors()

                UpcaCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Rever dados extraídos",
                                style = MaterialTheme.typography.titleMedium,
                                color = UpcaTitle,
                                modifier = Modifier.weight(1f)
                            )
                            UpcaStatusBadge(
                                text = rotuloTipoDocumento(uiState.tipoDocumento),
                                textColor = UpcaBlue,
                                containerColor = UpcaBlueSoft
                            )
                        }
                        Text(
                            "Verifique e edite os campos antes de guardar. Apenas os itens selecionados serão adicionados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaMuted
                        )

                        if (uiState.medicamentos.isNotEmpty() || uiState.validadeReceita.isNotBlank()) {
                            val validadeTexto = uiState.validadeReceita.trim()
                            val validadeInvalida = validadeTexto.isNotEmpty() && lerDataReceita(validadeTexto) == null
                            OutlinedTextField(
                                value = uiState.validadeReceita,
                                onValueChange = { viewModel.atualizarValidadeReceita(it) },
                                enabled = !aGuardar,
                                label = { Text("Validade da receita (opcional)") },
                                placeholder = { Text("DD/MM/AAAA") },
                                supportingText = {
                                    Text(
                                        if (validadeInvalida) "Formato inválido. Use DD/MM/AAAA."
                                        else "Associada aos medicamentos selecionados (DD/MM/AAAA)."
                                    )
                                },
                                isError = validadeInvalida,
                                singleLine = true,
                                shape = UpcaControlShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (uiState.medicamentos.isEmpty() && uiState.exames.isEmpty()) {
                    UpcaCard(Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Não foram detetados medicamentos nem exames legíveis neste documento.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UpcaTitle
                            )
                            Text(
                                "Experimente fotografar com melhor iluminação ou escolha outro ficheiro.",
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                        }
                    }
                }

                if (uiState.medicamentos.isNotEmpty()) {
                    UpcaSectionLabel("MEDICAMENTOS DETETADOS (${uiState.medicamentos.size})")
                    uiState.medicamentos.forEach { med ->
                        MedicamentoExtraidoCard(
                            med = med,
                            aGuardar = aGuardar,
                            onUpdate = { transform -> viewModel.atualizarMedicamento(med.idLocal, transform) }
                        )
                    }
                }

                if (uiState.exames.isNotEmpty()) {
                    UpcaSectionLabel("EXAMES DETETADOS (${uiState.exames.size})")
                    uiState.exames.forEach { exame ->
                        ExameExtraidoCard(
                            exame = exame,
                            aGuardar = aGuardar,
                            onUpdate = { transform -> viewModel.atualizarExame(exame.idLocal, transform) }
                        )
                    }
                }

                UpcaCard(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !aGuardar, role = Role.Checkbox) {
                                viewModel.alternarGuardarNoCofre(!uiState.guardarNoCofre)
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = uiState.guardarNoCofre,
                            enabled = !aGuardar,
                            onCheckedChange = { viewModel.alternarGuardarNoCofre(it) }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Guardar cópia no Cofre local",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = UpcaTitle
                            )
                            Text(
                                "O ficheiro fica encriptado apenas neste dispositivo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                        }
                    }
                }

                uiState.avisoSecundario?.let { aviso ->
                    UpcaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UpcaWarningSoft,
                        borderColor = UpcaWarning.copy(alpha = 0.35f)
                    ) {
                        Text(
                            aviso,
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaWarning,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                uiState.erro?.let { erro ->
                    UpcaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UpcaErrorSoft,
                        borderColor = UpcaError.copy(alpha = 0.35f)
                    ) {
                        Text(
                            erro,
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                UpcaPrimaryButton(
                    enabled = !aGuardar,
                    onClick = { viewModel.confirmarGuardar() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (aGuardar) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("A guardar…", fontWeight = FontWeight.Medium)
                    } else {
                        Text("Confirmar e guardar", fontWeight = FontWeight.Medium)
                    }
                }

                UpcaSecondaryButton(
                    enabled = !aGuardar,
                    onClick = { viewModel.reiniciar() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Analisar outro documento", fontWeight = FontWeight.Medium)
                }

                Spacer(Modifier.height(12.dp))
            }

            EstadoDigitalizacao.CONCLUIDO -> {
                UpcaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = UpcaSuccessSoft,
                    borderColor = UpcaSuccess.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UpcaIconBadge(
                                icon = Icons.Filled.Check,
                                tint = UpcaSuccess,
                                containerColor = UpcaSuccess.copy(alpha = 0.16f)
                            )
                            Text(
                                "Registo concluído",
                                style = MaterialTheme.typography.titleMedium,
                                color = UpcaTitle
                            )
                        }
                        Text(
                            uiState.resumoGuardado ?: "Os dados selecionados foram guardados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaTitle
                        )
                    }
                }

                uiState.avisoSecundario?.let { aviso ->
                    UpcaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = UpcaWarningSoft,
                        borderColor = UpcaWarning.copy(alpha = 0.35f)
                    ) {
                        Text(
                            aviso,
                            style = MaterialTheme.typography.bodySmall,
                            color = UpcaWarning,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                UpcaPrimaryButton(
                    onClick = onConcluido,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Concluir", fontWeight = FontWeight.Medium)
                }

                UpcaSecondaryButton(
                    onClick = { viewModel.reiniciar() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Digitalizar outro documento", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun MedicamentoExtraidoCard(
    med: MedicamentoExtraidoEditavel,
    aGuardar: Boolean,
    onUpdate: ((MedicamentoExtraidoEditavel) -> MedicamentoExtraidoEditavel) -> Unit
) {
    val fieldColors = upcaTextFieldColors()
    val editavel = !aGuardar && !med.guardado
    val duracaoInvalida = med.selecionado && !validarDuracaoDiasTexto(med.duracaoDiasTexto)

    UpcaCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = when {
            med.guardado -> UpcaSuccess.copy(alpha = 0.45f)
            med.duplicadoDe != null -> UpcaWarning.copy(alpha = 0.5f)
            else -> UpcaBorder
        }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = med.selecionado,
                    enabled = editavel,
                    onCheckedChange = { marcado -> onUpdate { it.copy(selecionado = marcado) } }
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        med.nome.ifBlank { "Medicamento" },
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                    if (med.duplicadoDe != null && !med.guardado) {
                        UpcaStatusBadge(
                            text = "Possível duplicado de ${med.duplicadoDe}",
                            textColor = UpcaWarning,
                            containerColor = UpcaWarningSoft
                        )
                    }
                    if (med.guardado) {
                        UpcaStatusBadge(
                            text = "Guardado",
                            textColor = UpcaSuccess,
                            containerColor = UpcaSuccessSoft
                        )
                    }
                }
            }

            if (!med.guardado) {
                OutlinedTextField(
                    value = med.nome,
                    onValueChange = { novo -> onUpdate { it.copy(nome = novo.take(160)) } },
                    enabled = editavel,
                    label = { Text("Nome do medicamento *") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = med.principioAtivo,
                    onValueChange = { novo -> onUpdate { it.copy(principioAtivo = novo.take(160)) } },
                    enabled = editavel,
                    label = { Text("Princípio ativo (opcional)") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = med.dosagem,
                        onValueChange = { novo -> onUpdate { it.copy(dosagem = novo.take(120)) } },
                        enabled = editavel,
                        label = { Text("Dosagem") },
                        singleLine = true,
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = med.duracaoDiasTexto,
                        onValueChange = { novo ->
                            onUpdate { it.copy(duracaoDiasTexto = novo.filter { ch -> ch.isDigit() }.take(3)) }
                        },
                        enabled = editavel,
                        label = { Text("Duração (dias)") },
                        placeholder = { Text("Contínuo") },
                        isError = duracaoInvalida,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Frequência no documento: ${med.frequencia.ifBlank { "não indicada" }}")
                if (editavel) {
                    val inicio = inicioDoDiaEmFuso(System.currentTimeMillis())
                    pt.upcacare.app.ui.medicamentos.SeletorAgendaMedicamento(
                        estado = med.agenda,
                        onEstadoChange = { nova -> onUpdate { it.copy(agenda = nova, agendaConfirmada = false) } },
                        dataInicioMillis = inicio,
                        dataFimMillis = analisarDuracaoDias(med.duracaoDiasTexto)?.let { calcularDataFimInclusivaMillis(inicio, it) }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = med.agendaConfirmada, enabled = med.agenda.ehValida,
                            onCheckedChange = { valor -> onUpdate { it.copy(agendaConfirmada = valor) } })
                        Text("Confirmei a frequência e os horários com a receita.")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExameExtraidoCard(
    exame: ExameExtraidoEditavel,
    aGuardar: Boolean,
    onUpdate: ((ExameExtraidoEditavel) -> ExameExtraidoEditavel) -> Unit
) {
    val fieldColors = upcaTextFieldColors()
    val editavel = !aGuardar && !exame.guardado
    val dataInvalida = exame.selecionado && validarDataDdMmYyyy(exame.dataTexto) == null
    val horaInvalida = exame.selecionado && validarHoraHhMm(exame.horaTexto) == null

    UpcaCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (exame.guardado) UpcaSuccess.copy(alpha = 0.45f) else UpcaBorder
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = exame.selecionado,
                    enabled = editavel,
                    onCheckedChange = { marcado -> onUpdate { it.copy(selecionado = marcado) } }
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        exame.nome.ifBlank { "Exame" },
                        style = MaterialTheme.typography.titleMedium,
                        color = UpcaTitle
                    )
                    if (exame.guardado) {
                        UpcaStatusBadge(
                            text = "Guardado",
                            textColor = UpcaSuccess,
                            containerColor = UpcaSuccessSoft
                        )
                    }
                }
            }

            if (!exame.guardado) {
                OutlinedTextField(
                    value = exame.nome,
                    onValueChange = { novo -> onUpdate { it.copy(nome = novo.take(160)) } },
                    enabled = editavel,
                    label = { Text("Nome do exame *") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = exame.dataTexto,
                        onValueChange = { novo -> onUpdate { it.copy(dataTexto = novo.take(10)) } },
                        enabled = editavel,
                        label = { Text("Data *") },
                        placeholder = { Text("DD/MM/AAAA") },
                        isError = dataInvalida,
                        singleLine = true,
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = exame.horaTexto,
                        onValueChange = { novo -> onUpdate { it.copy(horaTexto = novo.take(5)) } },
                        enabled = editavel,
                        label = { Text("Hora") },
                        placeholder = { Text("09:00") },
                        isError = horaInvalida,
                        singleLine = true,
                        shape = UpcaControlShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = exame.local,
                    onValueChange = { novo -> onUpdate { it.copy(local = novo.take(160)) } },
                    enabled = editavel,
                    label = { Text("Local (opcional)") },
                    singleLine = true,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                val rotuloPrep = when (exame.origemPreparacao) {
                    pt.upcacare.app.models.ORIGEM_PREPARACAO_DOCUMENTO -> "Preparação (da convocatória · editável)"
                    pt.upcacare.app.models.ORIGEM_PREPARACAO_CATALOGO -> "Preparação habitual (editável)"
                    else -> "Preparação (opcional)"
                }
                OutlinedTextField(
                    value = exame.preparacao,
                    onValueChange = { novo ->
                        val lim = novo.take(2000)
                        onUpdate {
                            it.copy(
                                preparacao = lim,
                                origemPreparacao = if (lim.isBlank()) null else pt.upcacare.app.models.ORIGEM_PREPARACAO_MANUAL
                            )
                        }
                    },
                    enabled = editavel,
                    label = { Text(rotuloPrep) },
                    minLines = 2,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = exame.preparacaoSimplificada,
                    onValueChange = { novo -> onUpdate { it.copy(preparacaoSimplificada = novo.take(1500)) } },
                    enabled = editavel,
                    label = { Text("Preparação simplificada (opcional)") },
                    minLines = 2,
                    shape = UpcaControlShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun rotuloTipoDocumento(tipo: String): String = when (tipo) {
    "RECEITA_MEDICA" -> "Receita médica"
    "CONVOCATORIA_EXAME" -> "Convocatória de exame"
    "MISTO" -> "Receita e exames"
    else -> "Documento médico"
}
