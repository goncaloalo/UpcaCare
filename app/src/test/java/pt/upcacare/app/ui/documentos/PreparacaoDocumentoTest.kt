package pt.upcacare.app.ui.documentos

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.TimeZone

class PreparacaoDocumentoTest {

    @Test
    fun limiteBytesIaIgualASeisMegabytes() {
        assertEquals(6 * 1024 * 1024, LIMITE_BYTES_IA)
    }

    @Test
    fun classificaMimeDocumentoSuportadoERejeitaOutros() {
        assertEquals(TipoMediaDocumento.PDF, classificarMimeDocumento("application/pdf"))
        assertEquals(TipoMediaDocumento.PDF, classificarMimeDocumento("  APPLICATION/PDF; charset=utf-8 "))
        assertEquals(TipoMediaDocumento.IMAGEM, classificarMimeDocumento("image/jpeg"))
        assertEquals(TipoMediaDocumento.IMAGEM, classificarMimeDocumento("image/png"))
        assertEquals(TipoMediaDocumento.IMAGEM, classificarMimeDocumento("image/webp"))
        assertEquals(TipoMediaDocumento.IMAGEM, classificarMimeDocumento("image/heic"))

        assertTrue(validarMimeDocumento("image/jpeg"))
        assertTrue(validarMimeDocumento("application/pdf"))

        assertNull(classificarMimeDocumento(null))
        assertNull(classificarMimeDocumento(""))
        assertNull(classificarMimeDocumento("image/"))
        assertNull(classificarMimeDocumento("text/plain"))
        assertNull(classificarMimeDocumento("application/msword"))
        assertFalse(validarMimeDocumento("text/html"))
    }

    @Test
    fun lerBytesComLimiteAceitaAteOLimiteERejeitaExcesso() {
        val exatos = ByteArray(1024) { (it % 127).toByte() }
        val lidos = lerBytesComLimite(ByteArrayInputStream(exatos), limite = 1024)
        assertArrayEquals(exatos, lidos)

        val vazio = lerBytesComLimite(ByteArrayInputStream(ByteArray(0)), limite = 1024)
        assertEquals(0, vazio.size)

        var falhou = false
        try {
            lerBytesComLimite(ByteArrayInputStream(ByteArray(1025)), limite = 1024)
        } catch (_: DocumentoDemasiadoGrandeException) {
            falhou = true
        }
        assertTrue("Deve lançar DocumentoDemasiadoGrandeException acima do limite", falhou)
    }

    @Test
    fun calculaDimensoesEscalaMantendoProporcaoELimiteMaximo() {
        assertEquals(1200 to 900, calcularDimensoesEscala(1200, 900, maxLado = 1600))
        assertEquals(1600 to 1600, calcularDimensoesEscala(1600, 1600, maxLado = 1600))
        assertEquals(1600 to 800, calcularDimensoesEscala(3200, 1600, maxLado = 1600))
        assertEquals(800 to 1600, calcularDimensoesEscala(1200, 2400, maxLado = 1600))
        assertEquals(1600 to 1, calcularDimensoesEscala(4000, 1, maxLado = 1600))
    }

    @Test
    fun analisaEValidaHorariosTexto() {
        assertEquals(listOf("08:00", "14:30", "20:00"), analisarHorariosTexto("20:00, 8:00; 14:30 08:00"))
        assertEquals(emptyList<String>(), analisarHorariosTexto("   "))
        assertFalse(temHorariosInvalidosTexto("08:00, 20:00"))
        assertFalse(temHorariosInvalidosTexto(""))
        assertTrue(temHorariosInvalidosTexto("08:00, 25:00"))
        assertTrue(temHorariosInvalidosTexto("manhã"))
    }

    @Test
    fun validaDataDdMmYyyyEHoraCombinada() {
        assertNotNull(validarDataDdMmYyyy("29/02/2028"))
        assertNull(validarDataDdMmYyyy("29/02/2027"))
        assertNull(validarDataDdMmYyyy("31/04/2026"))
        assertNull(validarDataDdMmYyyy("1/04/2026"))

        val fuso = TimeZone.getTimeZone("Europe/Lisbon")
        val millisPadrao = checkNotNull(combinarDataDdMmYyyyEHoraLocalMillis("15/05/2026", "", fuso))
        val calPadrao = Calendar.getInstance(fuso).apply { timeInMillis = millisPadrao }
        assertEquals(2026, calPadrao.get(Calendar.YEAR))
        assertEquals(Calendar.MAY, calPadrao.get(Calendar.MONTH))
        assertEquals(15, calPadrao.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, calPadrao.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, calPadrao.get(Calendar.MINUTE))

        val millisExplicita = checkNotNull(combinarDataDdMmYyyyEHoraLocalMillis("15/05/2026", "16:45", fuso))
        val calExplicita = Calendar.getInstance(fuso).apply { timeInMillis = millisExplicita }
        assertEquals(16, calExplicita.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, calExplicita.get(Calendar.MINUTE))

        assertNull(combinarDataDdMmYyyyEHoraLocalMillis("15/05/2026", "99:00", fuso))
        assertNull(combinarDataDdMmYyyyEHoraLocalMillis("32/05/2026", "10:00", fuso))
    }

    @Test
    fun calculaDataFimInclusivaRespeitandoDuracao() {
        val fuso = TimeZone.getTimeZone("Europe/Lisbon")
        val inicio = Calendar.getInstance(fuso).apply {
            clear()
            set(2026, Calendar.MARCH, 28, 10, 30) // atravessa mudança de hora em 29/03/2026
        }.timeInMillis

        val fimUmDia = calcularDataFimInclusivaMillis(inicio, 1, fuso)
        val calUm = Calendar.getInstance(fuso).apply { timeInMillis = fimUmDia }
        assertEquals(28, calUm.get(Calendar.DAY_OF_MONTH))

        val fimSeteDias = calcularDataFimInclusivaMillis(inicio, 7, fuso)
        val calSete = Calendar.getInstance(fuso).apply { timeInMillis = fimSeteDias }
        assertEquals(Calendar.APRIL, calSete.get(Calendar.MONTH))
        assertEquals(3, calSete.get(Calendar.DAY_OF_MONTH))

        assertTrue(validarDuracaoDiasTexto(""))
        assertTrue(validarDuracaoDiasTexto("14"))
        assertFalse(validarDuracaoDiasTexto("0"))
        assertFalse(validarDuracaoDiasTexto("366"))
        assertEquals(7, analisarDuracaoDias(" 7 "))
        assertNull(analisarDuracaoDias("0"))
    }
}
