package pt.upcacare.app.ui.documentos

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

internal const val LIMITE_BYTES_IA = 6 * 1024 * 1024 // 6 MiB
internal const val LADO_MAXIMO_IMAGEM_IA = 1600
internal const val MIME_PDF_IA = "application/pdf"
internal const val MIME_JPEG_IA = "image/jpeg"

private const val DURACAO_DIA_MS = 86_400_000L
private val REGEX_MIME_IMAGEM = Regex("^image/[a-z0-9.+-]+$")
private val REGEX_DATA_DD_MM_YYYY = Regex("^[0-9]{2}/[0-9]{2}/[0-9]{4}$")
private val REGEX_HORA_HH_MM = Regex("^([0-9]{1,2}):([0-9]{2})$")
private val REGEX_SEPARADOR_HORARIOS = Regex("[,;\\s]+")

internal enum class TipoMediaDocumento {
    IMAGEM,
    PDF
}

internal class DocumentoDemasiadoGrandeException(
    message: String = "O ficheiro excede o limite de 6 MB."
) : IOException(message)

internal fun classificarMimeDocumento(mime: String?): TipoMediaDocumento? {
    val normalizado = mime?.trim()?.lowercase(Locale.ROOT)?.substringBefore(';')?.trim()
        ?: return null
    return when {
        normalizado == MIME_PDF_IA -> TipoMediaDocumento.PDF
        REGEX_MIME_IMAGEM.matches(normalizado) -> TipoMediaDocumento.IMAGEM
        else -> null
    }
}

internal fun validarMimeDocumento(mime: String?): Boolean = classificarMimeDocumento(mime) != null

internal fun lerBytesComLimite(entrada: InputStream, limite: Int = LIMITE_BYTES_IA): ByteArray {
    require(limite > 0) { "O limite deve ser positivo." }
    val saida = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val lidos = entrada.read(buffer)
        if (lidos == -1) return saida.toByteArray()
        if (lidos > limite - saida.size()) {
            throw DocumentoDemasiadoGrandeException()
        }
        saida.write(buffer, 0, lidos)
    }
}

internal fun calcularDimensoesEscala(
    largura: Int,
    altura: Int,
    maxLado: Int = LADO_MAXIMO_IMAGEM_IA
): Pair<Int, Int> {
    require(largura > 0 && altura > 0 && maxLado > 0) {
        "Dimensões e limite máximo devem ser positivos."
    }
    val maior = maxOf(largura, altura)
    if (maior <= maxLado) return largura to altura
    val escala = maxLado.toDouble() / maior.toDouble()
    val novaLargura = (largura * escala).roundToInt().coerceIn(1, maxLado)
    val novaAltura = (altura * escala).roundToInt().coerceIn(1, maxLado)
    return novaLargura to novaAltura
}

internal fun validarHoraHhMm(valor: String): Pair<Int, Int>? {
    val limpo = valor.trim()
    val match = REGEX_HORA_HH_MM.matchEntire(limpo) ?: return null
    val hora = match.groupValues[1].toIntOrNull() ?: return null
    val minuto = match.groupValues[2].toIntOrNull() ?: return null
    if (hora !in 0..23 || minuto !in 0..59) return null
    return hora to minuto
}

internal fun analisarHorariosTexto(texto: String): List<String> =
    texto.split(REGEX_SEPARADOR_HORARIOS)
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull(::validarHoraHhMm)
        .map { (hora, minuto) -> String.format(Locale.ROOT, "%02d:%02d", hora, minuto) }
        .distinct()
        .sorted()
        .toList()

internal fun temHorariosInvalidosTexto(texto: String): Boolean =
    texto.split(REGEX_SEPARADOR_HORARIOS)
        .asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .any { validarHoraHhMm(it) == null }

internal fun validarDataDdMmYyyy(valor: String): Long? {
    val limpo = valor.trim()
    if (!REGEX_DATA_DD_MM_YYYY.matches(limpo)) return null
    val formatador = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
        isLenient = false
    }
    return runCatching { formatador.parse(limpo)?.time?.div(DURACAO_DIA_MS) }.getOrNull()
}

internal fun combinarDataDdMmYyyyEHoraLocalMillis(
    dataTexto: String,
    horaTexto: String,
    fuso: TimeZone = TimeZone.getDefault()
): Long? {
    val diaUtc = validarDataDdMmYyyy(dataTexto) ?: return null
    val (hora, minuto) = if (horaTexto.isBlank()) {
        9 to 0
    } else {
        validarHoraHhMm(horaTexto) ?: return null
    }
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = diaUtc * DURACAO_DIA_MS
    }
    return Calendar.getInstance(fuso).apply {
        clear()
        set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            hora,
            minuto,
            0
        )
    }.timeInMillis
}

internal fun analisarDuracaoDias(texto: String): Int? {
    val limpo = texto.trim()
    if (limpo.isEmpty()) return null
    return limpo.toIntOrNull()?.takeIf { it in 1..365 }
}

internal fun validarDuracaoDiasTexto(texto: String): Boolean {
    val limpo = texto.trim()
    if (limpo.isEmpty()) return true
    val dias = limpo.toIntOrNull() ?: return false
    return dias in 1..365
}

internal fun inicioDoDiaEmFuso(
    millis: Long,
    fuso: TimeZone = TimeZone.getDefault()
): Long = Calendar.getInstance(fuso).apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

internal fun calcularDataFimInclusivaMillis(
    inicioDiaLocalMillis: Long,
    duracaoDias: Int,
    fuso: TimeZone = TimeZone.getDefault()
): Long {
    require(duracaoDias >= 1) { "A duração em dias deve ser pelo menos 1." }
    return Calendar.getInstance(fuso).apply {
        timeInMillis = inicioDoDiaEmFuso(inicioDiaLocalMillis, fuso)
        add(Calendar.DAY_OF_MONTH, duracaoDias - 1)
    }.timeInMillis
}
