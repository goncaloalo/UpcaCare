package pt.upcacare.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class PreferenciasAparenciaTest {
    @Test
    fun `le modo de tema com fallback para sistema`() {
        assertEquals(ModoTema.CLARO, lerModoTema("CLARO"))
        assertEquals(ModoTema.ESCURO, lerModoTema("ESCURO"))
        assertEquals(ModoTema.SISTEMA, lerModoTema("SISTEMA"))
        assertEquals(ModoTema.SISTEMA, lerModoTema(null))
        assertEquals(ModoTema.SISTEMA, lerModoTema("DESCONHECIDO"))
    }

    @Test
    fun `le escala de texto com multiplicadores crescentes e fallback normal`() {
        assertEquals(EscalaTexto.NORMAL, lerEscalaTexto("NORMAL"))
        assertEquals(EscalaTexto.GRANDE, lerEscalaTexto("GRANDE"))
        assertEquals(EscalaTexto.MUITO_GRANDE, lerEscalaTexto("MUITO_GRANDE"))
        assertEquals(EscalaTexto.NORMAL, lerEscalaTexto(null))
        assertEquals(1.0f, EscalaTexto.NORMAL.multiplicador, 0.001f)
        assertEquals(1.15f, EscalaTexto.GRANDE.multiplicador, 0.001f)
        assertEquals(1.30f, EscalaTexto.MUITO_GRANDE.multiplicador, 0.001f)
    }
}
