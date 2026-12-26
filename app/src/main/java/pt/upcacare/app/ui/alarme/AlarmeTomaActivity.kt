package pt.upcacare.app.ui.alarme

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.upcacare.app.repositories.NotificacoesHelper
import pt.upcacare.app.repositories.RegistoTomaPendente
import pt.upcacare.app.repositories.TomaAcoes
import pt.upcacare.app.ui.fotos.FotosLocais
import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaCareTheme
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaErrorSoft
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AlarmeTomaActivity : ComponentActivity() {
    private var uid by mutableStateOf<String?>(null)
    private var tomaId by mutableStateOf<String?>(null)
    private var medicamentoId by mutableStateOf<String?>(null)
    private var nome by mutableStateOf("")
    private var hora by mutableStateOf(0L)
    private var abrirAdiar by mutableStateOf(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var ttsAlarme: TextToSpeech? = null

    @Volatile
    private var libertado = false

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

                LaunchedEffect(tomaId, nome) {
                    pararLibertarTts()
                    val utente = uid
                    val nomeMed = nome.trim()
                    val idAtual = tomaId
                    if (!libertado &&
                        !utente.isNullOrBlank() &&
                        nomeMed.isNotEmpty() &&
                        NotificacoesHelper.falarAlarmeAtivo(applicationContext, utente)
                    ) {
                        try {
                            var motor: TextToSpeech? = null
                            motor = TextToSpeech(applicationContext) { status ->
                                mainHandler.post {
                                    if (libertado || isDestroyed || isFinishing || tomaId != idAtual) {
                                        try {
                                            motor?.stop()
                                            motor?.shutdown()
                                        } catch (_: Exception) {
                                        }
                                        if (ttsAlarme === motor) ttsAlarme = null
                                        return@post
                                    }
                                    val instancia = motor
                                    if (status == TextToSpeech.SUCCESS && instancia != null) {
                                        val ptPt = Locale.forLanguageTag("pt-PT")
                                        val resPtPt = instancia.isLanguageAvailable(ptPt)
                                        val idioma = when {
                                            resPtPt != TextToSpeech.LANG_MISSING_DATA &&
                                                resPtPt != TextToSpeech.LANG_NOT_SUPPORTED -> ptPt
                                            else -> {
                                                val pt = Locale.forLanguageTag("pt")
                                                val resPt = instancia.isLanguageAvailable(pt)
                                                if (resPt != TextToSpeech.LANG_MISSING_DATA &&
                                                    resPt != TextToSpeech.LANG_NOT_SUPPORTED
                                                ) pt else null
                                            }
                                        }
                                        if (idioma != null) {
                                            instancia.language = idioma
                                            instancia.setSpeechRate(0.95f)
                                            instancia.speak(
                                                "Está na hora de tomar $nomeMed",
                                                TextToSpeech.QUEUE_FLUSH,
                                                null,
                                                idAtual ?: "alarme_toma"
                                            )
                                        } else {
                                            try {
                                                instancia.shutdown()
                                            } catch (_: Exception) {
                                            }
                                            if (ttsAlarme === instancia) ttsAlarme = null
                                        }
                                    } else {
                                        try {
                                            instancia?.shutdown()
                                        } catch (_: Exception) {
                                        }
                                        if (ttsAlarme === instancia) ttsAlarme = null
                                    }
                                }
                            }
                            if (libertado || isDestroyed || isFinishing) {
                                try {
                                    motor.stop()
                                    motor.shutdown()
                                } catch (_: Exception) {
                                }
                            } else {
                                ttsAlarme = motor
                            }
                        } catch (_: Exception) {
                            ttsAlarme = null
                        }
                    }
                }

                val fotoEmbalagem by produceState<Bitmap?>(null, uid, medicamentoId) {
                    val utente = uid
                    val medId = medicamentoId
                    value = if (!utente.isNullOrBlank() && !medId.isNullOrBlank()) {
                        withContext(Dispatchers.IO) {
                            try {
                                FotosLocais(applicationContext).ler(utente, medId)
                            } catch (cancelamento: CancellationException) {
                                throw cancelamento
                            } catch (_: Exception) {
                                null
                            }
                        }
                    } else {
                        null
                    }
                }

                fun executar(registo: Boolean, acao: suspend (String, String) -> Unit) {
                    if (aProcessar) return
                    val id = tomaId ?: return
                    val utente = uid ?: return
                    pararLibertarTts()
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
                    onAdiar = { minutos -> executar(false) { utente, id -> TomaAcoes.adiar(applicationContext, utente, id, minutos) } },
                    onAdiarHora = { hora, minuto -> executar(false) { utente, id -> TomaAcoes.adiarParaHora(applicationContext, utente, id, hora, minuto) } },
                    fotoEmbalagem = fotoEmbalagem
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

    override fun onDestroy() {
        libertado = true
        pararLibertarTts()
        super.onDestroy()
    }

    private fun pararLibertarTts() {
        mainHandler.removeCallbacksAndMessages(null)
        try {
            ttsAlarme?.stop()
            ttsAlarme?.shutdown()
        } catch (_: Exception) {
        }
        ttsAlarme = null
    }

    private fun ler(intent: Intent) {
        uid = intent.getStringExtra(NotificacoesHelper.EXTRA_UTENTE_ID)
        tomaId = intent.getStringExtra(NotificacoesHelper.EXTRA_TOMA_ID)
        medicamentoId = intent.getStringExtra(NotificacoesHelper.EXTRA_MEDICAMENTO_ID)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlarmeTomaEcra(
    nome: String,
    hora: Long,
    abrirAdiar: Boolean,
    aProcessar: Boolean,
    erro: String?,
    onTomada: () -> Unit,
    onNaoTomada: () -> Unit,
    onAdiar: (Int) -> Unit,
    onAdiarHora: (Int, Int) -> Unit,
    fotoEmbalagem: Bitmap? = null
) {
    var aEscolherAdiar by remember(abrirAdiar) { mutableStateOf(abrirAdiar) }
    var aEscolherHora by remember { mutableStateOf(false) }
    val formatoHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    // O botão voltar fecha primeiro a escolha de hora personalizada ou do tempo de adiamento.
    BackHandler(enabled = true) {
        if (aEscolherHora) aEscolherHora = false
        else if (aEscolherAdiar) aEscolherAdiar = false
    }

    Surface(modifier = Modifier.fillMaxSize(), color = UpcaBackground) {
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
                color = UpcaTitle,
                textAlign = TextAlign.Center
            )
            Text(
                "Hora de tomar o medicamento",
                fontSize = 28.sp,
                color = UpcaMuted,
                textAlign = TextAlign.Center
            )
            if (fotoEmbalagem != null) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = UpcaSurface,
                    border = BorderStroke(1.dp, UpcaBorder),
                    modifier = Modifier.size(140.dp)
                ) {
                    Image(
                        bitmap = fotoEmbalagem.asImageBitmap(),
                        contentDescription = "Fotografia da embalagem de $nome",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                nome,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = UpcaBlue
            )
            Spacer(Modifier.height(40.dp))

            if (!aEscolherAdiar) {
                Button(
                    onClick = onTomada,
                    enabled = !aProcessar,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = UpcaSuccess, contentColor = Color.White)
                ) {
                    Text("Tomei", fontSize = 38.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(20.dp))
                OutlinedButton(
                    onClick = { aEscolherAdiar = true },
                    enabled = !aProcessar,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, UpcaBorder),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = UpcaSurface, contentColor = UpcaBlue),
                    modifier = Modifier.fillMaxWidth().height(96.dp)
                ) {
                    Text("Adiar", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onNaoTomada,
                    enabled = !aProcessar,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, UpcaError.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = UpcaErrorSoft,
                        contentColor = UpcaError
                    ),
                    modifier = Modifier.fillMaxWidth().height(80.dp)
                ) {
                    Text("Não tomei", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    "Adiar por quanto tempo?",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = UpcaTitle,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                TomaAcoes.OPCOES_ADIAR.forEach { (minutos, rotulo) ->
                    Button(
                        onClick = { onAdiar(minutos) },
                        enabled = !aProcessar,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = UpcaBlue, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(80.dp)
                    ) {
                        Text(rotulo, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedButton(
                    onClick = { aEscolherHora = true },
                    enabled = !aProcessar,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, UpcaBorder),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = UpcaSurface, contentColor = UpcaBlue),
                    modifier = Modifier.fillMaxWidth().height(80.dp)
                ) {
                    Text("Hora personalizada", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { aEscolherAdiar = false }, enabled = !aProcessar) {
                    Text("Voltar", fontSize = 24.sp, color = UpcaMuted)
                }
            }

            erro?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = UpcaError, fontSize = 20.sp, textAlign = TextAlign.Center)
            }
        }
    }

    if (aEscolherHora) {
        val inicial = remember {
            Calendar.getInstance().apply { add(Calendar.MINUTE, 15) }
        }
        val estadoHora = rememberTimePickerState(
            initialHour = inicial.get(Calendar.HOUR_OF_DAY),
            initialMinute = inicial.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { if (!aProcessar) aEscolherHora = false },
            title = { Text("Escolher hora", fontWeight = FontWeight.Bold, color = UpcaTitle) },
            text = { TimePicker(state = estadoHora) },
            confirmButton = {
                Button(
                    enabled = !aProcessar,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = UpcaBlue, contentColor = Color.White),
                    onClick = {
                        aEscolherHora = false
                        onAdiarHora(estadoHora.hour, estadoHora.minute)
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(enabled = !aProcessar, onClick = { aEscolherHora = false }) {
                    Text("Cancelar", color = UpcaMuted)
                }
            }
        )
    }
}
