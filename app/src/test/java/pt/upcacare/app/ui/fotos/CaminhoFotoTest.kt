package pt.upcacare.app.ui.fotos

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CaminhoFotoTest {
    private val base = File("dados")

    @Test
    fun separaContasQueTemOMesmoIdDeMedicamento() {
        val primeira = ficheiroFoto(base, "utente-a", "medicamento")
        val segunda = ficheiroFoto(base, "utente-b", "medicamento")
        assertNotEquals(primeira.parentFile, segunda.parentFile)
    }

    @Test
    fun separaMedicamentosDaMesmaConta() {
        val primeira = ficheiroFoto(base, "utente", "medicamento-a")
        val segunda = ficheiroFoto(base, "utente", "medicamento-b")
        assertEquals(primeira.parentFile, segunda.parentFile)
        assertNotEquals(primeira, segunda)
    }

    @Test
    fun usaOCaminhoPrivadoMesmoComIdsQueContemSeparadores() {
        val ficheiro = ficheiroFoto(base, "../../utente", "../medicamento")
        assertEquals(base.resolve("fotos_medicamentos"), ficheiro.parentFile?.parentFile)
        assertFalse(ficheiro.path.contains(".."))
        assertEquals(ficheiro, ficheiroFoto(base, "../../utente", "../medicamento"))
    }
}
