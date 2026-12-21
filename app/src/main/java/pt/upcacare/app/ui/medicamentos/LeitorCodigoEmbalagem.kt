package pt.upcacare.app.ui.medicamentos

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaSecondaryButton
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTitle
import java.util.concurrent.Executors

@Composable
internal fun LeitorCodigoEmbalagem(
    aProcessar: Boolean,
    pausado: Boolean,
    erro: String?,
    onCodigoLido: (rawValue: String, format: Int) -> Unit,
    onInserirManualmente: () -> Unit,
    onTentarNovamente: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var temPermissao by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var pediuPermissao by remember { mutableStateOf(false) }
    var erroCamara by remember { mutableStateOf<String?>(null) }

    val launcherPermissao = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedida ->
        temPermissao = concedida
    }

    LaunchedEffect(Unit) {
        if (!temPermissao && !pediuPermissao) {
            pediuPermissao = true
            launcherPermissao.launch(Manifest.permission.CAMERA)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UpcaBackground)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0F172A)),
            contentAlignment = Alignment.Center
        ) {
            when {
                !temPermissao -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Permita o acesso à câmara para ler o código da embalagem automaticamente.",
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        UpcaPrimaryButton(
                            onClick = { launcherPermissao.launch(Manifest.permission.CAMERA) }
                        ) {
                            Text("Permitir câmara", fontWeight = FontWeight.Medium)
                        }
                    }
                }
                erroCamara != null -> {
                    Text(
                        erroCamara.orEmpty(),
                        color = Color.White,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
                else -> {
                    CameraPreviewComLeitura(
                        ativo = !aProcessar && !pausado,
                        onCodigoLido = onCodigoLido,
                        onErro = { erroCamara = it }
                    )

                    // Moldura de enquadramento
                    MiraDeLeitura(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(190.dp)
                    )

                    // Etiqueta superior de instrução
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp, start = 16.dp, end = 16.dp)
                            .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "Aponte para o código da embalagem",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (aProcessar) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "A identificar medicamento…",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        erro?.let {
            Text(
                text = it,
                color = UpcaError,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            UpcaSecondaryButton(onClick = onTentarNovamente, modifier = Modifier.fillMaxWidth()) {
                Text("Tentar novamente")
            }
        }

        UpcaCard(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Não tem a embalagem ou prefere escrever?",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted,
                    textAlign = TextAlign.Center
                )
                UpcaSecondaryButton(
                    enabled = !aProcessar,
                    contentColor = UpcaBlue,
                    borderColor = UpcaBlue.copy(alpha = 0.4f),
                    onClick = onInserirManualmente,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Inserir manualmente", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreviewComLeitura(
    ativo: Boolean,
    onCodigoLido: (rawValue: String, format: Int) -> Unit,
    onErro: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ativoAtual by rememberUpdatedState(ativo)
    val callbackAtual by rememberUpdatedState(onCodigoLido)
    val erroAtual by rememberUpdatedState(onErro)

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val opcoes = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8
            )
            .build()
        BarcodeScanning.getClient(opcoes)
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var descartada = false

        cameraProviderFuture.addListener(
            {
                try {
                    if (descartada) return@addListener
                    val cameraProvider = cameraProviderFuture.get()
                    provider = cameraProvider

                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(executor) { imageProxy ->
                        val mediaImage = imageProxy.image
                        if (mediaImage == null || !ativoAtual) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        val imagem = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                        scanner.process(imagem)
                            .addOnSuccessListener { codigos ->
                                if (!ativoAtual) return@addOnSuccessListener
                                val codigo = codigos.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return@addOnSuccessListener
                                val valor = codigo.rawValue?.trim() ?: return@addOnSuccessListener
                                callbackAtual(valor, codigo.format)
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (_: Exception) {
                    erroAtual("Não foi possível iniciar a câmara. Pode inserir o medicamento manualmente.")
                }
            },
            ContextCompat.getMainExecutor(context)
        )

        onDispose {
            descartada = true
            runCatching { provider?.unbindAll() }
            scanner.close()
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun MiraDeLeitura(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cor = Color.White.copy(alpha = 0.92f)
        val traco = 4.dp.toPx()
        val comprimento = 28.dp.toPx()
        val w = size.width
        val h = size.height

        // Canto superior esquerdo
        drawLine(cor, Offset(0f, 0f), Offset(comprimento, 0f), strokeWidth = traco, cap = StrokeCap.Round)
        drawLine(cor, Offset(0f, 0f), Offset(0f, comprimento), strokeWidth = traco, cap = StrokeCap.Round)
        // Canto superior direito
        drawLine(cor, Offset(w, 0f), Offset(w - comprimento, 0f), strokeWidth = traco, cap = StrokeCap.Round)
        drawLine(cor, Offset(w, 0f), Offset(w, comprimento), strokeWidth = traco, cap = StrokeCap.Round)
        // Canto inferior esquerdo
        drawLine(cor, Offset(0f, h), Offset(comprimento, h), strokeWidth = traco, cap = StrokeCap.Round)
        drawLine(cor, Offset(0f, h), Offset(0f, h - comprimento), strokeWidth = traco, cap = StrokeCap.Round)
        // Canto inferior direito
        drawLine(cor, Offset(w, h), Offset(w - comprimento, h), strokeWidth = traco, cap = StrokeCap.Round)
        drawLine(cor, Offset(w, h), Offset(w, h - comprimento), strokeWidth = traco, cap = StrokeCap.Round)
    }
}
