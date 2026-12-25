package pt.upcacare.app.ui.components

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

class VozHelper(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var libertado = false

    private var tts: TextToSpeech? = null

    var disponivel by mutableStateOf(false)
        private set

    var aFalarId by mutableStateOf<String?>(null)
        private set

    init {
        try {
            var instancia: TextToSpeech? = null
            instancia = TextToSpeech(appContext) { status ->
                mainHandler.post {
                    if (libertado) {
                        try {
                            instancia?.stop()
                            instancia?.shutdown()
                        } catch (_: Exception) {
                        }
                        return@post
                    }
                    val motor = tts ?: instancia
                    if (status == TextToSpeech.SUCCESS && motor != null) {
                        val ptPt = Locale.forLanguageTag("pt-PT")
                        val resPtPt = motor.isLanguageAvailable(ptPt)
                        val idioma = when {
                            resPtPt != TextToSpeech.LANG_MISSING_DATA &&
                                resPtPt != TextToSpeech.LANG_NOT_SUPPORTED -> ptPt
                            else -> {
                                val pt = Locale.forLanguageTag("pt")
                                val resPt = motor.isLanguageAvailable(pt)
                                if (resPt != TextToSpeech.LANG_MISSING_DATA &&
                                    resPt != TextToSpeech.LANG_NOT_SUPPORTED
                                ) pt else null
                            }
                        }
                        if (idioma != null) {
                            motor.language = idioma
                            motor.setSpeechRate(0.95f)
                            motor.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) {
                                    if (libertado) return
                                    mainHandler.post {
                                        if (!libertado && utteranceId != null) {
                                            aFalarId = utteranceId
                                        }
                                    }
                                }

                                override fun onDone(utteranceId: String?) {
                                    if (libertado) return
                                    mainHandler.post {
                                        if (!libertado && aFalarId == utteranceId) {
                                            aFalarId = null
                                        }
                                    }
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(utteranceId: String?) {
                                    if (libertado) return
                                    mainHandler.post {
                                        if (!libertado && aFalarId == utteranceId) {
                                            aFalarId = null
                                        }
                                    }
                                }

                                override fun onError(utteranceId: String?, errorCode: Int) {
                                    if (libertado) return
                                    mainHandler.post {
                                        if (!libertado && aFalarId == utteranceId) {
                                            aFalarId = null
                                        }
                                    }
                                }

                                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                                    if (libertado) return
                                    mainHandler.post {
                                        if (!libertado && aFalarId == utteranceId) {
                                            aFalarId = null
                                        }
                                    }
                                }
                            })
                            disponivel = true
                        } else {
                            disponivel = false
                            try {
                                motor.shutdown()
                            } catch (_: Exception) {
                            }
                            tts = null
                        }
                    } else {
                        disponivel = false
                    }
                }
            }
            if (libertado) {
                try {
                    instancia.stop()
                    instancia.shutdown()
                } catch (_: Exception) {
                }
            } else {
                tts = instancia
            }
        } catch (_: Exception) {
            disponivel = false
            tts = null
        }
    }

    fun alternar(id: String, texto: String) {
        if (libertado || !disponivel) return
        if (aFalarId == id) {
            parar()
            return
        }
        val textoLimpo = texto.trim()
        if (textoLimpo.isEmpty()) return
        val motor = tts ?: return
        aFalarId = id
        val resultado = try {
            motor.speak(textoLimpo, TextToSpeech.QUEUE_FLUSH, null, id)
        } catch (_: Exception) {
            TextToSpeech.ERROR
        }
        if (resultado != TextToSpeech.SUCCESS) {
            aFalarId = null
        }
    }

    fun parar() {
        aFalarId = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun libertar() {
        if (libertado) return
        libertado = true
        disponivel = false
        aFalarId = null
        mainHandler.removeCallbacksAndMessages(null)
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}

@Composable
fun rememberVozHelper(): VozHelper {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val helper = remember(context) { VozHelper(context) }

    DisposableEffect(helper, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                helper.parar()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            helper.libertar()
        }
    }
    return helper
}

internal val SpeakerIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M11 5L6 9H2v6h4l5 4V5Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M15.54 8.46a5 5 0 0 1 0 7.07"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M19.07 4.93a10 10 0 0 1 0 14.14"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()

internal val StopAudioIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M6 6h12v12H6z"),
        fill = SolidColor(Color.Black)
    )
}.build()

internal val MicIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M19 10v2a7 7 0 0 1-14 0v-2M12 19v3M8 22h8"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}.build()
