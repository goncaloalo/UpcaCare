package pt.upcacare.app.ui.sinais

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class TipoSinalVital(val chave: String, val rotulo: String, val unidade: String) {
    TENSAO_ARTERIAL("tensao", "Tensão arterial", "mmHg"),
    GLICEMIA("glicemia", "Glicemia", "mg/dL"),
    PESO("peso", "Peso", "kg"),
    TEMPERATURA("temperatura", "Temperatura", "°C"),
    FREQUENCIA_CARDIACA("frequencia", "Frequência cardíaca", "bpm"),
    SATURACAO_OXIGENIO("saturacao", "Saturação de oxigénio", "%"),
    DEBITO_EXPIRATORIO("debito", "Débito expiratório máximo", "L/min");

    companion object {
        fun deChave(chave: String?): TipoSinalVital? {
            val normalizada = chave?.trim()?.lowercase(Locale.ROOT) ?: return null
            return entries.firstOrNull { it.chave == normalizada } ?: when (normalizada) {
                "tensao_arterial" -> TENSAO_ARTERIAL
                "frequencia_cardiaca" -> FREQUENCIA_CARDIACA
                "saturacao_oxigenio", "spo2" -> SATURACAO_OXIGENIO
                "debito_expiratorio", "pef" -> DEBITO_EXPIRATORIO
                else -> null
            }
        }
    }
}

val MOMENTOS_GLICEMIA = listOf("Em jejum", "Antes da refeição", "Depois da refeição", "Ao deitar")

data class RegistoSinalVital(
    val id: String = "",
    val tipo: TipoSinalVital = TipoSinalVital.TENSAO_ARTERIAL,
    val valorPrincipal: Double = 0.0,
    val valorSecundario: Double? = null,
    val pulso: Int? = null,
    val dataHora: Long = 0L,
    val nota: String = "",
    val momento: String? = null
)

enum class NivelSinal(val rotulo: String) {
    NORMAL("Normal"),
    ATENCAO("Atenção"),
    ELEVADO("Elevado"),
    BAIXO("Baixo")
}

enum class PeriodoSinais(val dias: Int, val rotulo: String) {
    SETE_DIAS(7, "7 dias"),
    TRINTA_DIAS(30, "30 dias"),
    NOVENTA_DIAS(90, "90 dias")
}

data class MediaSinais(
    val mediaPrincipal: Double,
    val mediaSecundaria: Double?,
    val mediaPulso: Double?,
    val contagem: Int
)

fun validarRegistoSinal(registo: RegistoSinalVital): String? {
    if (!registo.valorPrincipal.isFinite()) {
        return "Indique um valor numérico válido."
    }
    return when (registo.tipo) {
        TipoSinalVital.TENSAO_ARTERIAL -> {
            if (registo.valorPrincipal !in 50.0..260.0) {
                return "A pressão sistólica deve estar entre 50 e 260 mmHg."
            }
            val diastolica = registo.valorSecundario
                ?: return "Indique a pressão diastólica."
            if (!diastolica.isFinite() || diastolica !in 30.0..160.0) {
                return "A pressão diastólica deve estar entre 30 e 160 mmHg."
            }
            if (diastolica >= registo.valorPrincipal) {
                return "A pressão diastólica deve ser inferior à sistólica."
            }
            val pulso = registo.pulso
            if (pulso != null && pulso !in 30..220) {
                return "O pulso deve estar entre 30 e 220 bpm."
            }
            null
        }
        TipoSinalVital.GLICEMIA -> {
            if (registo.valorPrincipal !in 20.0..600.0) {
                "A glicemia deve estar entre 20 e 600 mg/dL."
            } else {
                null
            }
        }
        TipoSinalVital.PESO -> {
            if (registo.valorPrincipal !in 10.0..350.0) {
                "O peso deve estar entre 10 e 350 kg."
            } else {
                null
            }
        }
        TipoSinalVital.TEMPERATURA -> {
            if (registo.valorPrincipal !in 33.0..43.0) {
                "A temperatura deve estar entre 33,0 e 43,0 °C."
            } else {
                null
            }
        }
        TipoSinalVital.FREQUENCIA_CARDIACA -> {
            if (registo.valorPrincipal !in 20.0..300.0) {
                "A frequência cardíaca deve estar entre 20 e 300 bpm."
            } else {
                null
            }
        }
        TipoSinalVital.SATURACAO_OXIGENIO -> {
            if (registo.valorPrincipal !in 50.0..100.0) {
                "A saturação de oxigénio deve estar entre 50% e 100%."
            } else {
                null
            }
        }
        TipoSinalVital.DEBITO_EXPIRATORIO -> {
            if (registo.valorPrincipal !in 30.0..900.0) {
                "O débito expiratório deve estar entre 30 e 900 L/min."
            } else {
                null
            }
        }
    }
}

fun classificarSinal(registo: RegistoSinalVital): NivelSinal? {
    if (!registo.valorPrincipal.isFinite()) return null
    return when (registo.tipo) {
        TipoSinalVital.TENSAO_ARTERIAL -> {
            val diastolica = registo.valorSecundario?.takeIf { it.isFinite() } ?: return null
            val sistolica = registo.valorPrincipal
            when {
                sistolica < 90.0 || diastolica < 60.0 -> NivelSinal.BAIXO
                sistolica >= 140.0 || diastolica >= 90.0 -> NivelSinal.ELEVADO
                sistolica in 130.0..<140.0 || diastolica in 85.0..<90.0 -> NivelSinal.ATENCAO
                else -> NivelSinal.NORMAL
            }
        }
        TipoSinalVital.GLICEMIA -> when {
            registo.valorPrincipal < 70.0 -> NivelSinal.BAIXO
            registo.valorPrincipal >= 180.0 -> NivelSinal.ELEVADO
            registo.valorPrincipal in 140.0..<180.0 -> NivelSinal.ATENCAO
            else -> NivelSinal.NORMAL
        }
        TipoSinalVital.TEMPERATURA -> when {
            registo.valorPrincipal < 35.5 -> NivelSinal.BAIXO
            registo.valorPrincipal >= 38.0 -> NivelSinal.ELEVADO
            registo.valorPrincipal in 37.5..<38.0 -> NivelSinal.ATENCAO
            else -> NivelSinal.NORMAL
        }
        TipoSinalVital.FREQUENCIA_CARDIACA -> when {
            registo.valorPrincipal < 50.0 -> NivelSinal.BAIXO
            registo.valorPrincipal >= 110.0 -> NivelSinal.ELEVADO
            registo.valorPrincipal in 100.0..<110.0 -> NivelSinal.ATENCAO
            else -> NivelSinal.NORMAL
        }
        TipoSinalVital.SATURACAO_OXIGENIO -> when {
            registo.valorPrincipal < 92.0 -> NivelSinal.BAIXO
            registo.valorPrincipal < 95.0 -> NivelSinal.ATENCAO
            else -> NivelSinal.NORMAL
        }
        TipoSinalVital.PESO,
        TipoSinalVital.DEBITO_EXPIRATORIO -> null
    }
}

fun filtrarSinaisPorPeriodo(
    registos: List<RegistoSinalVital>,
    tipo: TipoSinalVital,
    periodo: PeriodoSinais,
    agoraMillis: Long = System.currentTimeMillis(),
    fuso: TimeZone = TimeZone.getDefault()
): List<RegistoSinalVital> {
    val inicio = Calendar.getInstance(fuso).apply {
        timeInMillis = agoraMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_MONTH, 1 - periodo.dias)
    }.timeInMillis
    return registos
        .filter { it.tipo == tipo && it.dataHora in inicio..agoraMillis }
        .sortedByDescending { it.dataHora }
}

fun calcularMediaSinais(registos: List<RegistoSinalVital>): MediaSinais? {
    if (registos.isEmpty()) return null
    val mediaPrincipal = registos.map { it.valorPrincipal }.average()
    val secundarios = registos.mapNotNull { it.valorSecundario }
    val pulsos = registos.mapNotNull { it.pulso }
    return MediaSinais(
        mediaPrincipal = mediaPrincipal,
        mediaSecundaria = if (secundarios.isNotEmpty()) secundarios.average() else null,
        mediaPulso = if (pulsos.isNotEmpty()) pulsos.average() else null,
        contagem = registos.size
    )
}

fun formatarNumeroSinal(valor: Double, tipo: TipoSinalVital): String {
    val localePt = Locale.forLanguageTag("pt-PT")
    val nf = NumberFormat.getNumberInstance(localePt).apply {
        isGroupingUsed = false
        when (tipo) {
            TipoSinalVital.TENSAO_ARTERIAL,
            TipoSinalVital.FREQUENCIA_CARDIACA,
            TipoSinalVital.SATURACAO_OXIGENIO,
            TipoSinalVital.DEBITO_EXPIRATORIO -> {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            }
            TipoSinalVital.GLICEMIA -> {
                minimumFractionDigits = 0
                maximumFractionDigits = 1
            }
            TipoSinalVital.PESO,
            TipoSinalVital.TEMPERATURA -> {
                minimumFractionDigits = 1
                maximumFractionDigits = 1
            }
        }
    }
    val ajustado = when (tipo) {
        TipoSinalVital.TENSAO_ARTERIAL,
        TipoSinalVital.FREQUENCIA_CARDIACA,
        TipoSinalVital.SATURACAO_OXIGENIO,
        TipoSinalVital.DEBITO_EXPIRATORIO -> valor.roundToInt().toDouble()
        else -> valor
    }
    return nf.format(ajustado)
}

fun formatarValorSinal(registo: RegistoSinalVital, incluirPulso: Boolean = true): String {
    val principal = formatarNumeroSinal(registo.valorPrincipal, registo.tipo)
    val base = if (registo.tipo == TipoSinalVital.TENSAO_ARTERIAL && registo.valorSecundario != null) {
        val secundaria = formatarNumeroSinal(registo.valorSecundario, registo.tipo)
        "$principal/$secundaria ${registo.tipo.unidade}"
    } else {
        "$principal ${registo.tipo.unidade}"
    }
    return if (incluirPulso && registo.tipo == TipoSinalVital.TENSAO_ARTERIAL && registo.pulso != null) {
        "$base · ${registo.pulso} bpm"
    } else {
        base
    }
}

fun formatarMediaSinal(tipo: TipoSinalVital, media: MediaSinais): String {
    val principal = formatarNumeroSinal(media.mediaPrincipal, tipo)
    val base = if (tipo == TipoSinalVital.TENSAO_ARTERIAL && media.mediaSecundaria != null) {
        val secundaria = formatarNumeroSinal(media.mediaSecundaria, tipo)
        "$principal/$secundaria ${tipo.unidade}"
    } else {
        "$principal ${tipo.unidade}"
    }
    return if (tipo == TipoSinalVital.TENSAO_ARTERIAL && media.mediaPulso != null) {
        "$base · ${media.mediaPulso.roundToInt()} bpm"
    } else {
        base
    }
}
