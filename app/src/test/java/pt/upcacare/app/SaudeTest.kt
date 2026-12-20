package pt.upcacare.app

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class SaudeTest {
    @Test
    fun duranteHorarioDeVeraoComecaNaMeiaNoiteLocal() {
        val agora = Instant.parse("2026-07-12T19:00:00Z")
        val inicio = inicioDiaDosPassos(agora, ZoneId.of("Europe/Lisbon"))

        assertEquals(Instant.parse("2026-07-11T23:00:00Z"), inicio)
    }

    @Test
    fun usaOFusoValidoNaMeiaNoiteMesmoQuandoAjustaAHoraNesseDia() {
        val agora = Instant.parse("2026-03-29T11:00:00Z")
        val inicio = inicioDiaDosPassos(agora, ZoneId.of("Europe/Lisbon"))

        assertEquals(Instant.parse("2026-03-29T00:00:00Z"), inicio)
    }
}
