package pt.upcacare.app.ui.medicamentos

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.mlkit.vision.barcode.common.Barcode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle
import java.io.File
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

private enum class ModoDias(val rotulo: String) {
    TODOS_OS_DIAS("Todos os dias"),
    DIAS_SEMANA("Dias da semana"),
    INTERVALO_DIAS("A cada X dias")
}

private val DIAS_SEMANA_OPCOES = listOf(
    1 to "Seg",
    2 to "Ter",
    3 to "Qua",
    4 to "Qui",
    5 to "Sex",
    6 to "Sáb",
    7 to "Dom"
)

private val CameraIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M4 8h3l2-2h6l2 2h3a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M12 10.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()

private val GalleryIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M4 17l5-5l4 4l3-3l4 4"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M8.5 8.5a1.5 1.5 0 1 0 0 3a1.5 1.5 0 1 0 0-3Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()

private val ChevronDownIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M6 9l6 6l6-6"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()

private val ChevronUpIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M6 15l6-6l6 6"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()

private val ScanReceitaIcon: ImageVector = ImageVector.Builder(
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdicionarMedicamentoView(

    onGuardado: () -> Unit,
    onDigitalizar: () -> Unit = {},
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

    var modoManual by rememberSaveable { mutableStateOf(false) }

    var nome by rememberSaveable { mutableStateOf("") }
    var principioAtivo by rememberSaveable { mutableStateOf("") }
    var dosagem by rememberSaveable { mutableStateOf("") }
    var frequencia by rememberSaveable { mutableStateOf("1x por dia") }
    var horarios by rememberSaveable { mutableStateOf(listOf("08:00")) }
    var dataInicioMillis by rememberSaveable { mutableStateOf(inicioDoDiaLocal(System.currentTimeMillis())) }
    var dataFimMillis by rememberSaveable { mutableStateOf<Long?>(null) }

    var personalizarDiasAberto by rememberSaveable { mutableStateOf(false) }
    var modoDias by rememberSaveable { mutableStateOf(ModoDias.TODOS_OS_DIAS) }
    var diasSemanaSelecionados by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }
    var intervaloDiasTexto by rememberSaveable { mutableStateOf("2") }

    var fotoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var ficheiroCamaraPendentePath by rememberSaveable { mutableStateOf<String?>(null) }
    var ficheiroCamaraConfirmadoPath by rememberSaveable { mutableStateOf<String?>(null) }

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

    fun limparFicheirosTemporariosCamara() {
        ficheiroCamaraPendentePath?.let { runCatching { File(it).delete() } }
        ficheiroCamaraPendentePath = null
        ficheiroCamaraConfirmadoPath?.let { runCatching { File(it).delete() } }
        ficheiroCamaraConfirmadoPath = null
    }

    val launcherCamara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { sucesso ->
        val caminhoPendente = ficheiroCamaraPendentePath
        ficheiroCamaraPendentePath = null
        if (sucesso && caminhoPendente != null) {
            ficheiroCamaraConfirmadoPath?.takeIf { it != caminhoPendente }?.let { runCatching { File(it).delete() } }
            ficheiroCamaraConfirmadoPath = caminhoPendente
            val ficheiro = File(caminhoPendente)
            fotoUriString = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                ficheiro
            ).toString()
        } else {
            caminhoPendente?.let { runCatching { File(it).delete() } }
        }
    }

    fun abrirCamaraFoto() {
        try {
            ficheiroCamaraPendentePath?.let { runCatching { File(it).delete() } }
            val pasta = File(context.cacheDir, "camara").apply { mkdirs() }
            val ficheiro = File.createTempFile("embalagem_", ".jpg", pasta)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", ficheiro)
            ficheiroCamaraPendentePath = ficheiro.absolutePath
            launcherCamara.launch(uri)
        } catch (_: Exception) {
            ficheiroCamaraPendentePath = null
            Toast.makeText(context, "Não foi possível abrir a câmara.", Toast.LENGTH_SHORT).show()
        }
    }

    val launcherPermissaoCamara = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        if (concedida) {
            abrirCamaraFoto()
        } else {
            Toast.makeText(
                context,
                "Permita o acesso à câmara para tirar fotografia da embalagem.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val launcherGaleria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ficheiroCamaraConfirmadoPath?.let { runCatching { File(it).delete() } }
            ficheiroCamaraConfirmadoPath = null
            fotoUriString = uri.toString()
        }
    }

    val fotoPreview by produceState<Bitmap?>(null, fotoUriString) {
        val uriTexto = fotoUriString ?: run {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriTexto)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                        val maxLado = maxOf(info.size.width, info.size.height)
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        if (maxLado > 512) {
                            val escala = 512f / maxLado
                            decoder.setTargetSize(
                                (info.size.width * escala).toInt().coerceAtLeast(1),
                                (info.size.height * escala).toInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                null
            }
        }
    }

    val erroDiasSemana = modoDias == ModoDias.DIAS_SEMANA && diasSemanaSelecionados.isEmpty()
    val intervaloNumerico = intervaloDiasTexto.trim().toIntOrNull()
    val erroIntervaloDias = modoDias == ModoDias.INTERVALO_DIAS && (intervaloNumerico == null || intervaloNumerico < 2)
    val diasSemanaParaGuardar = if (modoDias == ModoDias.DIAS_SEMANA) diasSemanaSelecionados.sorted() else emptyList()
    val intervaloParaGuardar = if (modoDias == ModoDias.INTERVALO_DIAS) (intervaloNumerico ?: 1).coerceAtLeast(2) else 1

    // RN07 – antes de guardar, avisa se já existe um medicamento igual ou com o mesmo princípio ativo.
    val guardar: (Boolean) -> Unit = { ignorarDuplicado ->
        when {
            erroDiasSemana -> erro = "Escolha pelo menos um dia da semana."
            erroIntervaloDias -> erro = "Indique um intervalo de pelo menos 2 dias."
            else -> {
                aGuardar = true
                erro = null
                scope.launch {
                    try {
                        val duplicado = if (ignorarDuplicado) null else viewModel.procurarDuplicado(nome, principioAtivo)
                        if (duplicado != null) {
                            duplicadoDe = duplicado.nome
                        } else {
                            val medId = viewModel.adicionar(
                                nome = nome,
                                principioAtivo = principioAtivo,
                                dosagem = dosagem,
                                frequencia = frequencia,
                                horarios = horarios,
                                dataInicio = Date(dataInicioMillis),
                                dataFim = dataFimMillis?.let(::Date),
                                diasSemana = diasSemanaParaGuardar,
                                intervaloDias = intervaloParaGuardar
                            )
                            val fotoUri = fotoUriString?.let(Uri::parse)
                            if (fotoUri != null) {
                                try {
                                    viewModel.guardarFoto(medId, fotoUri)
                                } catch (cancelamento: CancellationException) {
                                    throw cancelamento
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        "Medicamento guardado, mas não foi possível guardar a fotografia.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            limparFicheirosTemporariosCamara()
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
        modoManual = true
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

    fun processarCodigoLido(codigoRaw: String, format: Int) {
        if (aLer || aPreencher || aConsultarEan || apresentacoes.isNotEmpty() || codigoSemRegisto != null) return
        aLer = true
        erro = null
        scope.launch {
            try {
                val codigo = codigoRaw.trim()
                val ean = format == Barcode.FORMAT_EAN_13 || format == Barcode.FORMAT_EAN_8
                val codigoNacional = codigo.removeSurrounding("*").trim()
                    .takeIf { !ean && it.matches(Regex("[0-9]{6,7}")) }
                val registoDataMatrix = if (format == Barcode.FORMAT_DATA_MATRIX ||
                    format == Barcode.FORMAT_CODE_128
                ) numeroRegistoDataMatrix(codigo) else null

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
                    codigoSemRegisto = codigo.takeIf { it.matches(Regex("[0-9]{6,13}")) }.orEmpty()
                }
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                erro = "Não foi possível identificar o código. Pode inserir manualmente."
            } finally {
                aLer = false
            }
        }
    }

    fun pesquisarPeloNome() {
        modoManual = true
        pesquisaAtiva = true
    }

    LaunchedEffect(modoManual, pesquisaAtiva) {
        if (modoManual && pesquisaAtiva && nome.isBlank()) {
            focoNome.requestFocus()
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

    if (!modoManual) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(UpcaBackground)
        ) {
            UpcaSecondaryButton(
                enabled = !aLer && !aPreencher && !aConsultarEan,
                contentColor = UpcaBlue,
                borderColor = UpcaBlue.copy(alpha = 0.35f),
                onClick = onDigitalizar,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Icon(ScanReceitaIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ler receita médica (foto/PDF)", fontWeight = FontWeight.SemiBold)
            }
            LeitorCodigoEmbalagem(
                aProcessar = aLer || aConsultarEan || aPreencher,
                pausado = apresentacoes.isNotEmpty() || codigoSemRegisto != null || erro != null,
                erro = erro,
                onCodigoLido = ::processarCodigoLido,
                onTentarNovamente = { erro = null },
                onInserirManualmente = {
                    erro = null
                    modoManual = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    } else Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        UpcaSecondaryButton(
            enabled = !aLer && !aGuardar && !aPreencher,
            contentColor = UpcaBlue,
            borderColor = UpcaBlue.copy(alpha = 0.35f),
            onClick = onDigitalizar,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(ScanReceitaIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ler receita médica (foto/PDF)", fontWeight = FontWeight.SemiBold)
        }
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

                HorizontalDivider(color = UpcaBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(UpcaSmallShape)
                        .clickable(role = Role.Button) { personalizarDiasAberto = !personalizarDiasAberto }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Personalizar dias (opcional)",
                            style = MaterialTheme.typography.labelLarge,
                            color = UpcaTitle
                        )
                        val resumoDias = when (modoDias) {
                            ModoDias.TODOS_OS_DIAS -> "Todos os dias"
                            ModoDias.DIAS_SEMANA -> if (diasSemanaSelecionados.isEmpty()) {
                                "Nenhum dia selecionado"
                            } else {
                                DIAS_SEMANA_OPCOES
                                    .filter { it.first in diasSemanaSelecionados }
                                    .joinToString(", ") { it.second }
                            }
                            ModoDias.INTERVALO_DIAS -> "A cada ${intervaloNumerico ?: "?"} dias"
                        }
                        Text(resumoDias, style = MaterialTheme.typography.bodySmall, color = UpcaMuted)
                    }
                    Icon(
                        imageVector = if (personalizarDiasAberto) ChevronUpIcon else ChevronDownIcon,
                        contentDescription = if (personalizarDiasAberto) "Recolher" else "Expandir",
                        tint = UpcaMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(visible = personalizarDiasAberto) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ModoDias.entries.forEach { opcao ->
                                FilterChip(
                                    selected = modoDias == opcao,
                                    onClick = { modoDias = opcao },
                                    label = { Text(opcao.rotulo) },
                                    shape = UpcaSmallShape,
                                    colors = chipColors
                                )
                            }
                        }

                        if (modoDias == ModoDias.DIAS_SEMANA) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                DIAS_SEMANA_OPCOES.forEach { (diaNumero, diaNome) ->
                                    val selecionado = diaNumero in diasSemanaSelecionados
                                    FilterChip(
                                        selected = selecionado,
                                        onClick = {
                                            diasSemanaSelecionados = if (selecionado) {
                                                diasSemanaSelecionados - diaNumero
                                            } else {
                                                (diasSemanaSelecionados + diaNumero).sorted()
                                            }
                                        },
                                        label = { Text(diaNome) },
                                        shape = UpcaSmallShape,
                                        colors = chipColors
                                    )
                                }
                            }
                            if (erroDiasSemana) {
                                Text(
                                    "Escolha pelo menos um dia da semana.",
                                    color = UpcaError,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        } else if (modoDias == ModoDias.INTERVALO_DIAS) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(2, 3, 7).forEach { dias ->
                                    FilterChip(
                                        selected = intervaloNumerico == dias,
                                        onClick = { intervaloDiasTexto = dias.toString() },
                                        label = { Text("$dias dias") },
                                        shape = UpcaSmallShape,
                                        colors = chipColors
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = intervaloDiasTexto,
                                onValueChange = { valor ->
                                    intervaloDiasTexto = valor.filter { it.isDigit() }.take(3)
                                },
                                label = { Text("Intervalo em dias (mínimo 2)") },
                                singleLine = true,
                                isError = erroIntervaloDias,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = UpcaControlShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (erroIntervaloDias) {
                                Text(
                                    "Indique um intervalo de pelo menos 2 dias.",
                                    color = UpcaError,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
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

        UpcaCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Foto da embalagem (opcional)", style = MaterialTheme.typography.labelLarge)
                Text(
                    "Ajuda a identificar rapidamente a caixa no ecrã de alarme.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )

                val imagemPreview = fotoPreview
                if (fotoUriString != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (imagemPreview != null) {
                            Image(
                                bitmap = imagemPreview.asImageBitmap(),
                                contentDescription = "Pré-visualização da embalagem",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Fotografia pronta a guardar",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = UpcaTitle
                            )
                        }
                        TextButton(
                            enabled = !aGuardar,
                            onClick = {
                                ficheiroCamaraConfirmadoPath?.let { runCatching { File(it).delete() } }
                                ficheiroCamaraConfirmadoPath = null
                                fotoUriString = null
                            }
                        ) {
                            Text("Remover", color = UpcaError)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UpcaSecondaryButton(
                        enabled = !aGuardar && !aLer && !aPreencher,
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                abrirCamaraFoto()
                            } else {
                                launcherPermissaoCamara.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(CameraIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tirar foto")
                    }
                    UpcaSecondaryButton(
                        enabled = !aGuardar && !aLer && !aPreencher,
                        onClick = {
                            launcherGaleria.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(GalleryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Escolher da galeria")
                    }
                }
            }
        }

        UpcaPrimaryButton(
            enabled = nome.isNotBlank() &&
                !periodoInvalido &&
                !erroDiasSemana &&
                !erroIntervaloDias &&
                viewModel.temSessao &&
                !aGuardar &&
                !aLer &&
                !aPreencher,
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
                erro = null
                modoManual = false
            }
        ) { Text("Ler código da embalagem", fontWeight = FontWeight.Medium) }

        TextButton(
            enabled = !aLer && !aGuardar && !aPreencher,
            onClick = { pesquisarPeloNome() }
        ) { Text("Pesquisar no INFOMED", color = UpcaBlue, fontWeight = FontWeight.Medium) }

        erro?.let { Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall) }
    }

    if (apresentacoes.isNotEmpty()) {
        AlertDialog(
            containerColor = UpcaSurface,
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
            containerColor = UpcaSurface,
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
            containerColor = UpcaSurface,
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
            containerColor = UpcaSurface,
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
