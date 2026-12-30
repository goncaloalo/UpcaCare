package pt.upcacare.app.ui.exames

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.models.OPCOES_LEMBRETE_EXAME
import pt.upcacare.app.models.rotuloAntecedencia

class CatalogoExamesTest {

    @Test
    fun consultaVaziaDevolveExamesMaisComuns() {
        val sugestoes = sugerirExamesCatalogo("")
        assertEquals(5, sugestoes.size)
        assertEquals("analises_sangue", sugestoes.first().id)
    }

    @Test
    fun pesquisaPorTresLetrasSemAcentosDevolveVariasSugestoes() {
        val eco = sugerirExamesCatalogo("eco")
        assertTrue(eco.size >= 4)
        assertTrue(eco.any { it.id == "ecografia_abdominal" })
        assertTrue(eco.any { it.id == "ecografia_pelvica_vesical" })
        assertTrue(eco.any { it.id == "ecocardiograma" })

        val ana = sugerirExamesCatalogo("ana")
        assertTrue(ana.any { it.id == "analises_sangue" })
        assertTrue(ana.any { it.id == "analise_urina" })
        assertTrue(ana.any { it.id == "analise_fezes" })

        val res = sugerirExamesCatalogo("ressonancia")
        assertEquals("ressonancia_magnetica", res.first().id)
    }

    @Test
    fun encontrarExameReconheceSinonimosEDesambiguaTacContraste() {
        assertEquals("analises_sangue", encontrarExameCatalogo("Análises ao sangue de rotina")?.id)
        assertEquals("analises_sangue", encontrarExameCatalogo("hemograma")?.id)
        assertEquals("endoscopia_digestiva_alta", encontrarExameCatalogo("Gastroscopia")?.id)
        assertEquals("eletrocardiograma", encontrarExameCatalogo("ECG de rotina")?.id)
        assertEquals("holter_24h", encontrarExameCatalogo("Holter 24h")?.id)
        assertEquals("densitometria_ossea", encontrarExameCatalogo("DEXA")?.id)
        assertEquals("espirometria", encontrarExameCatalogo("PFR")?.id)
        assertEquals("tac_com_contraste", encontrarExameCatalogo("TAC ao tórax com contraste")?.id)
        assertEquals("tac_sem_contraste", encontrarExameCatalogo("TAC ao tórax")?.id)
        assertEquals("tac_sem_contraste", encontrarExameCatalogo("TAC abdominal sem contraste")?.id)
    }

    @Test
    fun encontrarExameEvitaFalsosPositivosEPrefixosAmbiguos() {
        assertNull(encontrarExameCatalogo("eco"))
        assertNull(encontrarExameCatalogo("farmacia"))
        assertNull(encontrarExameCatalogo("etc"))
        assertNull(encontrarExameCatalogo("ab"))
        assertNull(encontrarExameCatalogo("Broncoscopia flexível"))
    }

    @Test
    fun lembretesSugeridosDoCatalogoExistemNasOpcoesValidas() {
        assertTrue(480L in OPCOES_LEMBRETE_EXAME)
        assertTrue(720L in OPCOES_LEMBRETE_EXAME)
        assertEquals("8 horas", rotuloAntecedencia(480L))
        assertEquals("12 horas", rotuloAntecedencia(720L))

        CATALOGO_EXAMES_PT.forEach { exame ->
            assertTrue("Exame ${exame.id} sem preparação", exame.preparacao.isNotBlank())
            assertTrue("Exame ${exame.id} sem lembretes", exame.lembretesSugeridosMinutos.isNotEmpty())
            exame.lembretesSugeridosMinutos.forEach { minutos ->
                assertTrue(
                    "Lembrete $minutos de ${exame.id} fora de OPCOES_LEMBRETE_EXAME",
                    minutos in OPCOES_LEMBRETE_EXAME
                )
            }
            val passos = extrairPassosPreparacao(exame.preparacao)
            assertTrue("Exame ${exame.id} deve ter pelo menos 2 passos", passos.size >= 2)
        }
    }

    @Test
    fun extrairPassosPreparacaoLimpaMarcadoresELinhasVazias() {
        val texto = """
            • Jejum de 8 horas
            - Beber apenas água
            
            3. Levar requisição médica
            * Confirmar com o médico
        """.trimIndent()
        val passos = extrairPassosPreparacao(texto)
        assertEquals(
            listOf(
                "Jejum de 8 horas",
                "Beber apenas água",
                "Levar requisição médica",
                "Confirmar com o médico"
            ),
            passos
        )
        assertTrue(extrairPassosPreparacao("   ").isEmpty())
        assertTrue(extrairPassosPreparacao(null).isEmpty())
        assertNotNull(encontrarExameCatalogo("Análises de sangue"))
    }
}
