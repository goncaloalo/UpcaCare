package pt.upcacare.app.ui.sinais

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SinaisVitaisTest {
    private val fuso = TimeZone.getTimeZone("Europe/Lisbon")

    private fun instante(ano: Int, mes: Int, dia: Int, hora: Int, minuto: Int = 0): Long =
        Calendar.getInstance(fuso).apply {
            clear()
            set(ano, mes, dia, hora, minuto, 0)
        }.timeInMillis

    @Test
    fun resolveTipoPorChave() {
        assertEquals(TipoSinalVital.TENSAO_ARTERIAL, TipoSinalVital.deChave("tensao"))
        assertEquals(TipoSinalVital.TENSAO_ARTERIAL, TipoSinalVital.deChave("tensao_arterial"))
        assertEquals(TipoSinalVital.GLICEMIA, TipoSinalVital.deChave("glicemia"))
        assertEquals(TipoSinalVital.PESO, TipoSinalVital.deChave("peso"))
        assertEquals(TipoSinalVital.TEMPERATURA, TipoSinalVital.deChave("temperatura"))
        assertEquals(TipoSinalVital.FREQUENCIA_CARDIACA, TipoSinalVital.deChave("frequencia"))
        assertEquals(TipoSinalVital.FREQUENCIA_CARDIACA, TipoSinalVital.deChave("frequencia_cardiaca"))
        assertEquals(TipoSinalVital.SATURACAO_OXIGENIO, TipoSinalVital.deChave("saturacao"))
        assertEquals(TipoSinalVital.SATURACAO_OXIGENIO, TipoSinalVital.deChave("spo2"))
        assertEquals(TipoSinalVital.DEBITO_EXPIRATORIO, TipoSinalVital.deChave("debito"))
        assertEquals(TipoSinalVital.DEBITO_EXPIRATORIO, TipoSinalVital.deChave("debito_expiratorio"))
        assertNull(TipoSinalVital.deChave("desconhecido"))
        assertNull(TipoSinalVital.deChave(null))
    }

    @Test
    fun validaLimitesTensaoArterialEPulso() {
        assertNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 120.0,
                    valorSecundario = 80.0,
                    pulso = 72
                )
            )
        )
        assertNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 120.0,
                    valorSecundario = 80.0,
                    pulso = null
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 120.0,
                    valorSecundario = 120.0
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 110.0,
                    valorSecundario = 120.0
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 49.0,
                    valorSecundario = 35.0
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 261.0,
                    valorSecundario = 90.0
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 120.0,
                    valorSecundario = 29.0
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 180.0,
                    valorSecundario = 161.0
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 120.0,
                    valorSecundario = 80.0,
                    pulso = 29
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 120.0,
                    valorSecundario = 80.0,
                    pulso = 221
                )
            )
        )
        assertNotNull(
            validarRegistoSinal(
                RegistoSinalVital(
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = Double.NaN,
                    valorSecundario = 80.0
                )
            )
        )
    }

    @Test
    fun validaLimitesGlicemiaPesoETemperatura() {
        assertNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 20.0)))
        assertNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 600.0)))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 19.9)))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 600.1)))

        assertNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.PESO, valorPrincipal = 10.0)))
        assertNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.PESO, valorPrincipal = 350.0)))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.PESO, valorPrincipal = 9.9)))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.PESO, valorPrincipal = 350.1)))

        assertNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 33.0)))
        assertNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 43.0)))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 32.9)))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 43.1)))
    }

    @Test
    fun classificaSinaisVitaisCorretamente() {
        assertEquals(
            NivelSinal.BAIXO,
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 88.0, valorSecundario = 65.0))
        )
        assertEquals(
            NivelSinal.BAIXO,
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 105.0, valorSecundario = 58.0))
        )
        assertEquals(
            NivelSinal.NORMAL,
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 120.0, valorSecundario = 80.0))
        )
        assertEquals(
            NivelSinal.ATENCAO,
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 134.0, valorSecundario = 80.0))
        )
        assertEquals(
            NivelSinal.ATENCAO,
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 125.0, valorSecundario = 86.0))
        )
        assertEquals(
            NivelSinal.ELEVADO,
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 140.0, valorSecundario = 82.0))
        )
        assertEquals(
            NivelSinal.ELEVADO,
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 128.0, valorSecundario = 90.0))
        )
        assertNull(
            classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TENSAO_ARTERIAL, valorPrincipal = 120.0, valorSecundario = null))
        )

        assertEquals(NivelSinal.BAIXO, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 69.0)))
        assertEquals(NivelSinal.NORMAL, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 95.0)))
        assertEquals(NivelSinal.ATENCAO, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 155.0)))
        assertEquals(NivelSinal.ELEVADO, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.GLICEMIA, valorPrincipal = 180.0)))

        assertEquals(NivelSinal.BAIXO, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 35.4)))
        assertEquals(NivelSinal.NORMAL, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 36.6)))
        assertEquals(NivelSinal.ATENCAO, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 37.6)))
        assertEquals(NivelSinal.ELEVADO, classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.TEMPERATURA, valorPrincipal = 38.2)))

        assertNull(classificarSinal(RegistoSinalVital(tipo = TipoSinalVital.PESO, valorPrincipal = 72.5)))
    }

    @Test
    fun filtraPorPeriodoECalculaMedias() {
        val agora = instante(2026, Calendar.MARCH, 31, 18, 0)
        val registos = listOf(
            RegistoSinalVital(
                id = "1",
                tipo = TipoSinalVital.TENSAO_ARTERIAL,
                valorPrincipal = 120.0,
                valorSecundario = 80.0,
                pulso = 70,
                dataHora = instante(2026, Calendar.MARCH, 25, 0, 0) // exatamente 7 dias atrás (incluído)
            ),
            RegistoSinalVital(
                id = "2",
                tipo = TipoSinalVital.TENSAO_ARTERIAL,
                valorPrincipal = 130.0,
                valorSecundario = 84.0,
                pulso = 74,
                dataHora = instante(2026, Calendar.MARCH, 31, 9, 0) // incluído
            ),
            RegistoSinalVital(
                id = "3",
                tipo = TipoSinalVital.TENSAO_ARTERIAL,
                valorPrincipal = 140.0,
                valorSecundario = 90.0,
                dataHora = instante(2026, Calendar.MARCH, 24, 23, 59) // fora dos 7 dias, dentro de 30 dias
            ),
            RegistoSinalVital(
                id = "4",
                tipo = TipoSinalVital.GLICEMIA,
                valorPrincipal = 105.0,
                dataHora = instante(2026, Calendar.MARCH, 31, 8, 0)
            )
        )

        val seteDias = filtrarSinaisPorPeriodo(registos, TipoSinalVital.TENSAO_ARTERIAL, PeriodoSinais.SETE_DIAS, agora, fuso)
        assertEquals(listOf("2", "1"), seteDias.map { it.id })

        val trintaDias = filtrarSinaisPorPeriodo(registos, TipoSinalVital.TENSAO_ARTERIAL, PeriodoSinais.TRINTA_DIAS, agora, fuso)
        assertEquals(listOf("2", "1", "3"), trintaDias.map { it.id })

        val media7d = calcularMediaSinais(seteDias)
        assertNotNull(media7d)
        assertEquals(125.0, media7d!!.mediaPrincipal, 0.01)
        assertEquals(82.0, media7d.mediaSecundaria!!, 0.01)
        assertEquals(72.0, media7d.mediaPulso!!, 0.01)
        assertEquals(2, media7d.contagem)

        assertNull(calcularMediaSinais(emptyList()))

        val glicemia = filtrarSinaisPorPeriodo(registos, TipoSinalVital.GLICEMIA, PeriodoSinais.SETE_DIAS, agora, fuso)
        val mediaGlicemia = calcularMediaSinais(glicemia)!!
        assertEquals(105.0, mediaGlicemia.mediaPrincipal, 0.01)
        assertNull(mediaGlicemia.mediaSecundaria)
        assertNull(mediaGlicemia.mediaPulso)

        assertTrue(formatarValorSinal(registos[0]).contains("120/80 mmHg"))
        assertTrue(formatarValorSinal(registos[0]).contains("70 bpm"))
        assertTrue(formatarMediaSinal(TipoSinalVital.TENSAO_ARTERIAL, media7d).contains("125/82 mmHg"))
    }

    @Test
    fun validaClassificaEFormataNovosSinaisCronicos() {
        val fcBaixa = RegistoSinalVital(tipo = TipoSinalVital.FREQUENCIA_CARDIACA, valorPrincipal = 46.0)
        val fcNormal = RegistoSinalVital(tipo = TipoSinalVital.FREQUENCIA_CARDIACA, valorPrincipal = 72.0)
        val fcAlta = RegistoSinalVital(tipo = TipoSinalVital.FREQUENCIA_CARDIACA, valorPrincipal = 115.0)
        assertNull(validarRegistoSinal(fcNormal))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.FREQUENCIA_CARDIACA, valorPrincipal = 15.0)))
        assertEquals(NivelSinal.BAIXO, classificarSinal(fcBaixa))
        assertEquals(NivelSinal.NORMAL, classificarSinal(fcNormal))
        assertEquals(NivelSinal.ELEVADO, classificarSinal(fcAlta))
        assertEquals("72 bpm", formatarValorSinal(fcNormal))

        val spo2Baixa = RegistoSinalVital(tipo = TipoSinalVital.SATURACAO_OXIGENIO, valorPrincipal = 90.0)
        val spo2Atencao = RegistoSinalVital(tipo = TipoSinalVital.SATURACAO_OXIGENIO, valorPrincipal = 93.0)
        val spo2Normal = RegistoSinalVital(tipo = TipoSinalVital.SATURACAO_OXIGENIO, valorPrincipal = 98.0)
        assertNull(validarRegistoSinal(spo2Normal))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.SATURACAO_OXIGENIO, valorPrincipal = 101.0)))
        assertEquals(NivelSinal.BAIXO, classificarSinal(spo2Baixa))
        assertEquals(NivelSinal.ATENCAO, classificarSinal(spo2Atencao))
        assertEquals(NivelSinal.NORMAL, classificarSinal(spo2Normal))
        assertEquals("98 %", formatarValorSinal(spo2Normal))

        val pef = RegistoSinalVital(tipo = TipoSinalVital.DEBITO_EXPIRATORIO, valorPrincipal = 410.0)
        assertNull(validarRegistoSinal(pef))
        assertNotNull(validarRegistoSinal(RegistoSinalVital(tipo = TipoSinalVital.DEBITO_EXPIRATORIO, valorPrincipal = 20.0)))
        assertNull(classificarSinal(pef))
        assertEquals("410 L/min", formatarValorSinal(pef))
    }
}
