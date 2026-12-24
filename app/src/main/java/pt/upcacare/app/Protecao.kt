package pt.upcacare.app

import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import pt.upcacare.app.repositories.SessaoHelper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.google.firebase.auth.FirebaseAuth
import pt.upcacare.app.ui.components.UpcaCard
import pt.upcacare.app.ui.components.UpcaIconBadge
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.upcaSwitchColors
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaTitle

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
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                prompt.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            }
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                prompt.setDeviceCredentialAllowed(true)
            }
            else -> {
                prompt.setNegativeButton("Cancelar", executor) { _, _ -> pedido = null }
            }
        }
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
        UpcaCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Build.VERSION.SDK_INT >= 28) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UpcaIconBadge(icon = Icons.Filled.Lock, tint = UpcaBlue, containerColor = UpcaBlueSoft)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Bloqueio da aplicação", style = MaterialTheme.typography.titleMedium, color = UpcaTitle)
                            Text(
                                "Ao regressar, use a biometria ou, se disponível, o código do dispositivo. Os alarmes continuam acessíveis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = UpcaMuted
                            )
                        }
                        Switch(
                            checked = ligada,
                            colors = upcaSwitchColors(),
                            onCheckedChange = { valor ->
                                val conta = uid ?: return@Switch
                                autenticar {
                                    prefs.edit().putBoolean(conta, valor).apply()
                                    ligada = valor
                                    verificar()
                                }
                            }
                        )
                    }
                    if (erro.isNotEmpty()) Text(erro, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(
                        "Bloqueio biométrico disponível a partir do Android 9.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                }
            }
        }
    }

    @Composable
    fun Desbloquear() {
        Dialog(
            onDismissRequest = { activity.moveTaskToBack(true) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false,
                securePolicy = SecureFlagPolicy.SecureOn,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(UpcaBackground)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                UpcaCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UpcaIconBadge(
                            icon = Icons.Filled.Lock,
                            tint = UpcaBlue,
                            containerColor = UpcaBlueSoft,
                            size = 64.dp,
                            iconSize = 28.dp,
                            cornerRadius = 18.dp
                        )
                        Text("UpcaCare bloqueada", style = MaterialTheme.typography.headlineSmall, color = UpcaTitle)
                        Text(
                            "Confirme a sua identidade para continuar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = UpcaMuted,
                            textAlign = TextAlign.Center
                        )
                        if (erro.isNotEmpty()) {
                            Text(erro, color = UpcaError, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                        UpcaPrimaryButton(
                            onClick = { autenticar { bloqueada = false } },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Desbloquear", fontWeight = FontWeight.Medium) }
                        TextButton(onClick = {
                            activity.lifecycleScope.launch {
                                SessaoHelper.terminarSessao(activity)
                                activity.finishAffinity()
                            }
                        }) { Text("Terminar sessão", color = UpcaMuted) }
                    }
                }
            }
        }
    }
}
