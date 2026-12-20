package pt.upcacare.app.repositories

import org.junit.Assert.assertEquals
import org.junit.Test

class RegistoTomaPendenteTest {
    @Test
    fun `toma pendente aceita ambos os resultados`() {
        for (estado in EstadoRegistoToma.entries) {
            assertEquals(DecisaoRegistoToma.GRAVAR, decidirRegistoToma("pendente", estado, false))
        }
    }

    @Test
    fun `repetir o mesmo registo preserva o resultado inicial`() {
        for (estado in EstadoRegistoToma.entries) {
            assertEquals(DecisaoRegistoToma.JA_REGISTADA, decidirRegistoToma(estado.valor, estado, false))
        }
    }

    @Test
    fun `um registo concorrente ou cancelamento nao e substituido`() {
        assertEquals(DecisaoRegistoToma.RECUSAR, decidirRegistoToma("realizada", EstadoRegistoToma.NAO_REALIZADA, false))
        assertEquals(DecisaoRegistoToma.RECUSAR, decidirRegistoToma("nao_realizada", EstadoRegistoToma.REALIZADA, false))
        assertEquals(DecisaoRegistoToma.RECUSAR, decidirRegistoToma("cancelada", EstadoRegistoToma.REALIZADA, false))
    }

    @Test
    fun `so uma toma independente pode ser criada se o documento nao existir`() {
        assertEquals(DecisaoRegistoToma.RECUSAR, decidirRegistoToma(null, EstadoRegistoToma.REALIZADA, false))
        assertEquals(DecisaoRegistoToma.GRAVAR, decidirRegistoToma(null, EstadoRegistoToma.REALIZADA, true))
        assertEquals(DecisaoRegistoToma.JA_REGISTADA, decidirRegistoToma("realizada", EstadoRegistoToma.REALIZADA, true))
        assertEquals(DecisaoRegistoToma.RECUSAR, decidirRegistoToma("pendente", EstadoRegistoToma.REALIZADA, true))
    }
}
