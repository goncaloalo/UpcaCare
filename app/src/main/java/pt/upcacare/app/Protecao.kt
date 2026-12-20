package pt.upcacare.app

import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.google.firebase.auth.FirebaseAuth

internal class Protecao(private val activity: ComponentActivity) {
    private val prefs = activity.getSharedPreferences("bloqueio_local", 0)
    private val uid get() = FirebaseAuth.getInstance().currentUser?.uid
    private fun ativa() = uid?.let { prefs.getBoolean(it, false) } == true
    var bloqueada by mutableStateOf(ativa())
        private set
    private var erro by mutableStateOf("")
    private var pedido: CancellationSignal? = null

    fun verificar() {
        if (ativa()) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            bloqueada = false
        }
    }

    fun bloquear() {
        pedido?.cancel()
        pedido = null
        bloqueada = ativa()
    }

    @Suppress("DEPRECATION")
    private fun autenticar(aoConfirmar: () -> Unit) {
        if (Build.VERSION.SDK_INT < 28 || pedido != null) return
        val conta = uid ?: return
        val sinal = CancellationSignal()
        pedido = sinal
        erro = ""
        val executor = activity.mainExecutor
        val prompt = BiometricPrompt.Builder(activity).setTitle("UpcaCare")
            .setSubtitle("Confirme a sua identidade neste dispositivo")
        if (Build.VERSION.SDK_INT >= 29) prompt.setDeviceCredentialAllowed(true)
        else prompt.setNegativeButton("Cancelar", executor) { _, _ -> pedido = null }
        try {
            prompt.build().authenticate(sinal, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (pedido !== sinal || conta != uid) return
                    pedido = null
                    aoConfirmar()
                }
                override fun onAuthenticationError(code: Int, message: CharSequence) {
                    if (pedido !== sinal) return
                    pedido = null
                    erro = message.toString()
                }
            })
        } catch (_: RuntimeException) {
            pedido = null
            erro = "Não foi possível iniciar a autenticação neste dispositivo."
        }
    }

    @Composable
    fun Definicoes() {
        var ligada by remember(uid) { mutableStateOf(ativa()) }
        Column(Modifier.padding(vertical = 16.dp)) {
            if (Build.VERSION.SDK_INT >= 28) {
                ListItem(headlineContent = { Text("Bloqueio da aplicação") },
                    supportingContent = { Text("Ao regressar, use a biometria ou, se disponível, o código do dispositivo. Os alarmes continuam acessíveis.") },
                    trailingContent = {
                        Switch(checked = ligada, onCheckedChange = { valor ->
                            val conta = uid ?: return@Switch
                            autenticar {
                                prefs.edit().putBoolean(conta, valor).apply()
                                ligada = valor
                                verificar()
                            }
                        })
                    })
                if (erro.isNotEmpty()) Text(erro, color = MaterialTheme.colorScheme.error)
            } else Text("Bloqueio biométrico disponível a partir do Android 9.")
        }
    }

    @Composable
    fun Desbloquear() {
        Dialog(onDismissRequest = { activity.moveTaskToBack(true) },
            properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false,
                securePolicy = SecureFlagPolicy.SecureOn, decorFitsSystemWindows = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("UpcaCare bloqueada", style = MaterialTheme.typography.titleLarge)
                    if (erro.isNotEmpty()) Text(erro, Modifier.padding(12.dp))
                    Button(onClick = { autenticar { bloqueada = false } }) { Text("Desbloquear") }
                    TextButton(onClick = {
                        FirebaseAuth.getInstance().signOut()
                        activity.finishAffinity()
                    }) { Text("Terminar sessão") }
                }
            }
        }
    }
}
