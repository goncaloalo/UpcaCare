package pt.upcacare.app.ui.cofre

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.UpcaStatusBadge
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTeal
import pt.upcacare.app.ui.theme.UpcaTealSoft
import pt.upcacare.app.ui.theme.UpcaTitle

@Composable
fun CofreView() {
    val auth = remember { FirebaseAuth.getInstance() }
    var uid by remember(auth) { mutableStateOf(auth.currentUser?.uid) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { uid = it.currentUser?.uid }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val conta = uid
    if (conta == null) {
        Text("Inicie sessão para aceder ao cofre.", Modifier.padding(20.dp), color = UpcaMuted)
    } else {
        key(conta) {
            CofreConta(conta, auth)
        }
    }
}

@Composable
private fun CofreConta(uid: String, auth: FirebaseAuth) {
    val context = LocalContext.current.applicationContext
    val cofre = remember(context, uid) { CofreLocal(context, uid) }
    val scope = rememberCoroutineScope()
    var lista by remember { mutableStateOf<ListaCofre?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var mensagem by remember { mutableStateOf<String?>(null) }
    var importacaoPendente by rememberSaveable { mutableStateOf(false) }
    var exportacaoPendente by rememberSaveable { mutableStateOf<String?>(null) }
    var paraApagar by remember { mutableStateOf<DocumentoCofre?>(null) }

    fun executar(
        erro: String,
        sucesso: String? = null,
        atualizar: Boolean = true,
        operacao: () -> Unit = {}
    ) {
        if (ocupado || auth.currentUser?.uid != uid) return
        ocupado = true
        mensagem = null
        scope.launch {
            try {
                val atualizada = withContext(Dispatchers.IO) {
                    if (auth.currentUser?.uid != uid) throw CancellationException()
                    operacao()
                    if (atualizar) cofre.listar() else null
                }
                if (atualizada != null) lista = atualizada
                mensagem = sucesso
            } catch (e: CancellationException) {
                throw e
            } catch (e: LimiteCofreException) {
                mensagem = "O ficheiro excede o limite de 20 MB."
            } catch (_: Exception) {
                mensagem = erro
            } finally {
                ocupado = false
            }
        }
    }

    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val pendente = importacaoPendente
        importacaoPendente = false
        if (pendente && uri != null) {
            executar("Não foi possível importar o documento.", "Documento importado.") { cofre.importar(uri) }
        }
    }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        val id = exportacaoPendente
        exportacaoPendente = null
        val uri = resultado.data?.data
        if (id != null && resultado.resultCode == Activity.RESULT_OK && uri != null) {
            executar("Não foi possível exportar o documento.", "Documento exportado.", atualizar = lista == null) {
                cofre.exportar(id, uri) { auth.currentUser?.uid == uid }
            }
        }
    }

    LaunchedEffect(cofre, importacaoPendente, exportacaoPendente) {
        if (lista == null && mensagem == null && !importacaoPendente && exportacaoPendente == null) {
            executar("Não foi possível carregar o cofre.")
        }
    }

    val podeAlterar = !ocupado && !importacaoPendente && exportacaoPendente == null
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(UpcaBackground),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UpcaPrimaryButton(
                    enabled = podeAlterar,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        importacaoPendente = true
                        try {
                            importar.launch(arrayOf("application/pdf", "image/*"))
                        } catch (_: android.content.ActivityNotFoundException) {
                            importacaoPendente = false
                            mensagem = "O seletor de ficheiros está indisponível."
                        }
                    }
                ) { Text("Importar documento", fontWeight = FontWeight.Medium) }
                Text(
                    "PDF ou imagem até 20 MB. Os documentos ficam neste dispositivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = UpcaMuted
                )
                if (ocupado) CircularProgressIndicator(color = UpcaBlue)
                mensagem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = UpcaTitle) }
                if (lista?.temErros == true) {
                    Text("Alguns documentos não puderam ser lidos.", style = MaterialTheme.typography.bodySmall, color = UpcaError)
                }
                if (lista?.documentos?.isEmpty() == true && lista?.temErros == false) {
                    UpcaCard(Modifier.fillMaxWidth()) {
                        Text(
                            "O cofre está vazio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                if (lista == null && !ocupado && mensagem != null) {
                    TextButton(onClick = { executar("Não foi possível carregar o cofre.") }) {
                        Text("Tentar novamente", color = UpcaBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        items(lista?.documentos.orEmpty(), key = { it.id }) { documento ->
            val isPdf = documento.tipo == "application/pdf"
            UpcaCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(documento.nome, style = MaterialTheme.typography.titleMedium, color = UpcaTitle, modifier = Modifier.weight(1f))
                        UpcaStatusBadge(
                            text = if (isPdf) "PDF" else "Imagem",
                            textColor = if (isPdf) UpcaBlue else UpcaTeal,
                            containerColor = if (isPdf) UpcaBlueSoft else UpcaTealSoft
                        )
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            enabled = podeAlterar,
                            onClick = {
                                exportacaoPendente = documento.id
                                try {
                                    exportar.launch(
                                        Intent(Intent.ACTION_CREATE_DOCUMENT)
                                            .addCategory(Intent.CATEGORY_OPENABLE)
                                            .setType(documento.tipo)
                                            .putExtra(Intent.EXTRA_TITLE, documento.nome)
                                    )
                                } catch (_: android.content.ActivityNotFoundException) {
                                    exportacaoPendente = null
                                    mensagem = "O seletor de ficheiros está indisponível."
                                }
                            }
                        ) { Text("Exportar", color = UpcaBlue, fontWeight = FontWeight.SemiBold) }
                        TextButton(enabled = podeAlterar, onClick = { paraApagar = documento }) {
                            Text("Apagar", color = UpcaError, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    paraApagar?.let { documento ->
        AlertDialog(
            containerColor = UpcaSurface,
            titleContentColor = UpcaTitle,
            textContentColor = UpcaTitle,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { paraApagar = null },
            title = { Text("Apagar documento?", color = UpcaTitle) },
            text = { Text(documento.nome, color = UpcaTitle) },
            confirmButton = {
                UpcaPrimaryButton(
                    containerColor = UpcaError,
                    onClick = {
                        paraApagar = null
                        executar("Não foi possível apagar o documento.", "Documento apagado.") {
                            cofre.apagar(documento.id)
                        }
                    }
                ) { Text("Apagar") }
            },
            dismissButton = {
                TextButton(onClick = { paraApagar = null }) { Text("Cancelar", color = UpcaMuted) }
            }
        )
    }
}
