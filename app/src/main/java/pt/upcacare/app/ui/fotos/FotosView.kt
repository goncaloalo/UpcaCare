package pt.upcacare.app.ui.fotos

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.Medicamento

@Composable
fun FotosView(modifier: Modifier = Modifier) {
    val viewModel: FotosViewModel = hiltViewModel()
    val uid = viewModel.uid
    val registo by viewModel.registo.collectAsState(initial = null)
    val lista = registo?.medicamentos.orEmpty()
    val scope = rememberCoroutineScope()
    var selecionadoId by rememberSaveable { mutableStateOf<String?>(null) }
    var destinoId by rememberSaveable { mutableStateOf<String?>(null) }
    var destinoUid by rememberSaveable { mutableStateOf<String?>(null) }
    var menuAberto by remember { mutableStateOf(false) }
    var ampliada by remember { mutableStateOf(false) }
    var confirmarRemocao by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var versao by remember { mutableIntStateOf(0) }
    var erro by remember { mutableStateOf<String?>(null) }

    fun alterar(mensagem: String, acao: suspend () -> Unit) {
        ocupado = true
        erro = null
        scope.launch {
            try {
                acao()
                versao++
            } catch (cancelamento: CancellationException) {
                throw cancelamento
            } catch (_: Exception) {
                erro = mensagem
            } finally {
                ocupado = false
            }
        }
    }

    val seletor = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = destinoId
        val utenteId = destinoUid
        destinoId = null
        destinoUid = null
        if (uri != null && id != null && utenteId != null && utenteId == uid) {
            alterar("Não foi possível guardar a fotografia.") { viewModel.guardar(utenteId, id, uri) }
        }
    }

    val medicamento = lista.firstOrNull { it.id == selecionadoId } ?: lista.firstOrNull()
    val foto by key(medicamento?.id) {
        produceState<Bitmap?>(null, versao) {
            if (medicamento != null) {
                try {
                    value = viewModel.ler(medicamento.id)
                } catch (cancelamento: CancellationException) {
                    throw cancelamento
                } catch (_: Exception) {
                    erro = "Não foi possível abrir a fotografia."
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val aviso = when {
            uid == null -> "Inicie sessão para ver as fotografias."
            registo == null -> "A carregar os medicamentos…"
            registo?.erro != null -> registo?.erro
            medicamento == null -> "Sem medicamentos registados."
            else -> null
        }
        if (aviso != null) {
            Text(aviso)
        } else if (medicamento != null && uid != null) {
            Box {
                OutlinedButton(onClick = { menuAberto = true }, enabled = !ocupado) {
                    Text(rotuloMedicamento(medicamento))
                }
                DropdownMenu(expanded = menuAberto, onDismissRequest = { menuAberto = false }) {
                    lista.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(rotuloMedicamento(item)) },
                            onClick = {
                                selecionadoId = item.id
                                erro = null
                                menuAberto = false
                            }
                        )
                    }
                }
            }

            val imagem = foto
            if (imagem == null) {
                Text("Sem fotografia.")
            } else {
                Image(
                    bitmap = imagem.asImageBitmap(),
                    contentDescription = "Fotografia de ${medicamento.nome}",
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                        .clickable(onClickLabel = "Ampliar fotografia", role = Role.Button) { ampliada = true },
                    contentScale = ContentScale.Fit
                )
                TextButton(onClick = { ampliada = true }) { Text("Ampliar fotografia") }
            }
            Button(
                enabled = !ocupado && destinoId == null,
                onClick = {
                    destinoId = medicamento.id
                    destinoUid = uid
                    seletor.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) { Text(if (imagem == null) "Adicionar fotografia" else "Substituir fotografia") }

            if (imagem != null) {
                TextButton(onClick = { confirmarRemocao = true }, enabled = !ocupado) {
                    Text("Remover fotografia")
                }
            }
        }
        erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    val imagem = foto
    if (ampliada && imagem != null && medicamento != null) {
        FotoAmpliada(imagem, rotuloMedicamento(medicamento), onFechar = { ampliada = false })
    }
    if (confirmarRemocao && medicamento != null) {
        AlertDialog(
            onDismissRequest = { confirmarRemocao = false },
            title = { Text("Remover fotografia?") },
            text = { Text(rotuloMedicamento(medicamento)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmarRemocao = false
                    alterar("Não foi possível remover a fotografia.") { viewModel.remover(medicamento.id) }
                }) { Text("Remover") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarRemocao = false }) { Text("Cancelar") }
            }
        )
    }
}

private fun rotuloMedicamento(medicamento: Medicamento): String =
    listOf(medicamento.nome, medicamento.dosagem).filter { it.isNotBlank() }.joinToString(" · ")

@Composable
private fun FotoAmpliada(imagem: Bitmap, nome: String, onFechar: () -> Unit) {
    var escala by remember { mutableFloatStateOf(1f) }
    var posicao by remember { mutableStateOf(Offset.Zero) }
    val estado = rememberTransformableState { zoom, deslocamento, _ ->
        escala = (escala * zoom).coerceIn(1f, 4f)
        posicao = if (escala == 1f) Offset.Zero else posicao + deslocamento
    }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(nome) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(320.dp).clipToBounds().transformable(estado)) {
                    Image(
                        bitmap = imagem.asImageBitmap(),
                        contentDescription = "Fotografia ampliada de $nome",
                        modifier = Modifier.matchParentSize().graphicsLayer {
                            scaleX = escala
                            scaleY = escala
                            translationX = posicao.x.coerceIn(-size.width * (escala - 1f) / 2f, size.width * (escala - 1f) / 2f)
                            translationY = posicao.y.coerceIn(-size.height * (escala - 1f) / 2f, size.height * (escala - 1f) / 2f)
                        },
                        contentScale = ContentScale.Fit
                    )
                }
                Row {
                    TextButton(onClick = { escala = (escala + 0.5f).coerceAtMost(4f) }, enabled = escala < 4f) {
                        Text("Ampliar")
                    }
                    TextButton(onClick = {
                        escala = (escala - 0.5f).coerceAtLeast(1f)
                        if (escala == 1f) posicao = Offset.Zero
                    }, enabled = escala > 1f) { Text("Reduzir") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onFechar) { Text("Fechar") } }
    )
}
