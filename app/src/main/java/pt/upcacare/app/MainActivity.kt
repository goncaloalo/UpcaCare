package pt.upcacare.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { AppRoot() } }
    }
}

@Composable
private fun AppRoot() {
    val repo = remember { UpcaRepository() }
    var logado by remember { mutableStateOf(repo.sessaoAtiva()) }
    if (logado) {
        TomasScreen(repo, onLogout = { repo.logout(); logado = false })
    } else {
        LoginScreen(repo, onLoginOk = { logado = true })
    }
}

@Composable
private fun LoginScreen(repo: UpcaRepository, onLoginOk: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mensagem by remember { mutableStateOf("") }
    Scaffold { padding ->
        Column(
            Modifier.padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("UpcaCare", style = MaterialTheme.typography.headlineLarge)
            OutlinedTextField(
                value = email, onValueChange = { email = it },
                label = { Text("Email") }, singleLine = true
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it },
                label = { Text("Password (mínimo 6 caracteres)") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
            Button(onClick = {
                repo.login(email, password) { ok, erro ->
                    if (ok) onLoginOk() else mensagem = "Erro: $erro"
                }
            }) { Text("Entrar") }
            OutlinedButton(onClick = {
                repo.registar("Teste", email, password, "910000000", Date(), "123456789") { ok, erro ->
                    if (ok) onLoginOk() else mensagem = "Erro: $erro"
                }
            }) { Text("Registar") }
            if (mensagem.isNotEmpty()) Text(mensagem, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun TomasScreen(repo: UpcaRepository, onLogout: () -> Unit) {
    var tomas by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var carregando by remember { mutableStateOf(true) }
    var erro by remember { mutableStateOf<String?>(null) }
    val formato = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    fun carregar() {
        carregando = true
        repo.tomasPendentes(
            onResult = { tomas = it; erro = null; carregando = false },
            onError = { erro = it; carregando = false }
        )
    }

    LaunchedEffect(Unit) { carregar() }

    Scaffold { padding ->
        Column(
            Modifier.padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Tomas pendentes", style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val agora = System.currentTimeMillis()
                    val hora = 3_600_000L
                    repo.criarMedicamento(
                        nome = "Metformina", principioAtivo = "Metformina",
                        dosagem = "850 mg", frequencia = "3 tomas de teste",
                        horarios = listOf("08:00", "20:00"),
                        inicio = Date(agora), fim = Date(agora + 30L * 24 * hora),
                        datasDasTomas = listOf(Date(agora + hora), Date(agora + 2 * hora), Date(agora + 3 * hora))
                    ) { carregar() }
                }) { Text("Adicionar medicamento de teste") }
            }
            OutlinedButton(onClick = onLogout) { Text("Terminar sessão") }

            erro?.let { Text("Erro: $it", color = MaterialTheme.colorScheme.error) }
            when {
                carregando -> Text("A carregar…")
                tomas.isEmpty() && erro == null -> Text("Sem tomas pendentes.")
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tomas, key = { it["id"] as String }) { toma ->
                    val id = toma["id"] as String
                    val nome = toma["medicamentoNome"] as? String ?: "Medicamento"
                    val quando = (toma["dataHoraPrevista"] as? Timestamp)?.toDate()
                        ?.let { formato.format(it) } ?: "-"
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(nome, style = MaterialTheme.typography.titleMedium)
                            Text("Hora prevista: $quando")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { repo.assinalarToma(id, true) { carregar() } }) {
                                    Text("Tomei")
                                }
                                OutlinedButton(onClick = { repo.assinalarToma(id, false) { carregar() } }) {
                                    Text("Não tomei")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private object DemoStore {
    @Volatile private var instance: DemoDatabase? = null
    fun database(context: android.content.Context): DemoDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(context, DemoDatabase::class.java, "demo.db").build()
            .also { instance = it }
    }
}

@Composable
private fun DemoScreen(doses: DemoDatabase.DoseDao) {
    var confirmed by remember { mutableStateOf<Boolean?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(doses) { confirmed = withContext(Dispatchers.IO) { doses.isConfirmed() } }
    Scaffold { padding ->
        Column(
            Modifier.padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("UpcaCare", style = MaterialTheme.typography.headlineLarge)
            Text("Demonstração com dados fictícios")
            Text("Toma de exemplo", style = MaterialTheme.typography.titleLarge)
            Text(when (confirmed) {
                true -> "Toma confirmada"
                false -> "Por confirmar"
                null -> "A carregar…"
            })
            Button(enabled = confirmed != null && !saving, onClick = {
                val next = confirmed == false
                saving = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            if (next) doses.confirm(DemoDatabase.DemoDose()) else doses.reset()
                        }
                        confirmed = next
                    } finally { saving = false }
                }
            }) { Text(if (confirmed == true) "Reiniciar demonstração" else "Confirmar toma") }
        }
    }
}