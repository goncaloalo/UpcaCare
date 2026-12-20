package pt.upcacare.app.ui.alarme

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.NotificacoesHelper
import pt.upcacare.app.repositories.TomaAcoes
import pt.upcacare.app.repositories.RegistoTomaPendente
import pt.upcacare.app.ui.theme.UpcaCareTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmeTomaActivity : ComponentActivity() {
    private var uid: String? = null
    private var tomaId by mutableStateOf<String?>(null)
    private var nome by mutableStateOf("")
    private var hora by mutableStateOf(0L)
    private var abrirAdiar by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrarSobreOBloqueio()
        ler(intent)
        if (uid == null || uid != FirebaseAuth.getInstance().currentUser?.uid) {
            finishAndRemoveTask()
            return
        }
        setContent {
            UpcaCareTheme {
                val scope = rememberCoroutineScope()
                var aProcessar by remember { mutableStateOf(false) }
                var erro by remember { mutableStateOf<String?>(null) }

                fun executar(registo: Boolean, acao: suspend (String, String) -> Unit) {
                    if (aProcessar) return
                    val id = tomaId ?: return
                    val utente = uid ?: return
                    aProcessar = true
                    erro = null
                    scope.launch {
                        try {
                            acao(utente, id)
                            if (registo) Toast.makeText(applicationContext, RegistoTomaPendente.MENSAGEM_GUARDADA, Toast.LENGTH_LONG).show()
                            finishAndRemoveTask()
                        } catch (cancelamento: CancellationException) {
                            throw cancelamento
                        } catch (_: Exception) {
                            erro = if (registo) "Não foi possível guardar a toma. Tente novamente."
                                else "Não foi possível adiar a toma. Verifique a ligação à internet e tente novamente."
                            aProcessar = false
                        }
                    }
                }

                AlarmeTomaEcra(
                    nome = nome,
                    hora = hora,
                    abrirAdiar = abrirAdiar,
                    aProcessar = aProcessar,
                    erro = erro,
                    onTomada = { executar(true) { utente, id -> TomaAcoes.registar(applicationContext, utente, id, true) } },
                    onNaoTomada = { executar(true) { utente, id -> TomaAcoes.registar(applicationContext, utente, id, false) } },
                    onAdiar = { minutos -> executar(false) { utente, id -> TomaAcoes.adiar(applicationContext, utente, id, minutos) } }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ler(intent)
        if (uid == null || uid != FirebaseAuth.getInstance().currentUser?.uid) finishAndRemoveTask()
    }

    private fun ler(intent: Intent) {
        uid = intent.getStringExtra(NotificacoesHelper.EXTRA_UTENTE_ID)
        tomaId = intent.getStringExtra(NotificacoesHelper.EXTRA_TOMA_ID)
        nome = intent.getStringExtra(NotificacoesHelper.EXTRA_NOME).orEmpty()
        hora = intent.getLongExtra(NotificacoesHelper.EXTRA_HORA, System.currentTimeMillis())
        abrirAdiar = intent.getBooleanExtra(NotificacoesHelper.EXTRA_ABRIR_ADIAR, false)
    }

    private fun mostrarSobreOBloqueio() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun AlarmeTomaEcra(
    nome: String,
    hora: Long,
    abrirAdiar: Boolean,
    aProcessar: Boolean,
    erro: String?,
    onTomada: () -> Unit,
    onNaoTomada: () -> Unit,
    onAdiar: (Int) -> Unit
) {
    var aEscolherAdiar by remember(abrirAdiar) { mutableStateOf(abrirAdiar) }
    val formatoHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    // O botão voltar fecha a escolha do tempo de adiamento.
    BackHandler(enabled = true) {
        if (aEscolherAdiar) aEscolherAdiar = false
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                formatoHora.format(Date(hora)),
                fontSize = 72.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                "Hora de tomar o medicamento",
                fontSize = 28.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                nome,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(40.dp))

            if (!aEscolherAdiar) {
                Button(
                    onClick = onTomada,
                    enabled = !aProcessar,
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White)
                ) {
                    Text("Tomei", fontSize = 38.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(20.dp))
                OutlinedButton(
                    onClick = { aEscolherAdiar = true },
                    enabled = !aProcessar,
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                ) {
                    Text("Adiar", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onNaoTomada, enabled = !aProcessar) {
                    Text("Não tomei", fontSize = 24.sp)
                }

            } else {
                Text(
                    "Adiar por quanto tempo?",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                TomaAcoes.OPCOES_ADIAR.forEach { (minutos, rotulo) ->
                    Button(
                        onClick = { onAdiar(minutos) },
                        enabled = !aProcessar,
                        modifier = Modifier.fillMaxWidth().height(80.dp)
                    ) {
                        Text(rotulo, fontSize = 28.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                TextButton(onClick = { aEscolherAdiar = false }, enabled = !aProcessar) {
                    Text("Voltar", fontSize = 24.sp)
                }
            }

            erro?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 20.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
