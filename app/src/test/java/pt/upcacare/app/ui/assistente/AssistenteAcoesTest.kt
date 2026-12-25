package pt.upcacare.app.ui.assistente

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.theme.EscalaTexto
import pt.upcacare.app.ui.theme.ModoTema

class AssistenteAcoesTest {

    @After
    fun limparStore() {
        HistoricoAssistenteStore.limpar()
    }

    @Test
    fun extrairAcoesAssistenteInterpretaAcoesValidasEIgnoraInvalidas() {
        val raw = listOf(
            mapOf(
                "tipo" to "REGISTAR_SINAL_VITAL",
                "sinalTipo" to "peso",
                "valorPrincipal" to 70.0,
                "nota" to "Manhã"
            ),
            mapOf(
                "tipo" to "REGISTAR_SINAL_VITAL",
                "sinalTipo" to "tensao_arterial",
                "valorPrincipal" to 120.0
                // falta valorSecundario -> ignorado
            ),
            mapOf(
                "tipo" to "ADICIONAR_MEDICAMENTO",
                "nome" to "Vitamina D",
                "horarios" to listOf("09:00"),
                "diasSemana" to listOf(1, 4)
            ),
            mapOf(
                "tipo" to "DEFINIR_TEMA",
                "tema" to "ESCURO"
            ),
            mapOf(
                "tipo" to "DEFINIR_ESCALA_TEXTO",
                "escalaTexto" to "GRANDE"
            ),
            mapOf(
                "tipo" to "DEFINIR_OBJETIVO_PASSOS",
                "objetivoPassos" to 10_000
            )
        )

        val acoes = extrairAcoesAssistente(raw)
        // Limite de 5 itens raw -> 1º, 3º, 4º, 5º (o 2º é rejeitado, o 6º está além do limite de 5)
        assertEquals(4, acoes.size)
        assertEquals(
            AcaoAssistente.RegistarSinalVital(TipoSinalVital.PESO, 70.0, null, null, "Manhã"),
            acoes[0]
        )
        assertEquals(
            AcaoAssistente.AdicionarMedicamento(
                nome = "Vitamina D",
                principioAtivo = "",
                dosagem = "",
                horarios = listOf("09:00"),
                diasSemana = listOf(1, 4),
                intervaloDias = 1,
                duracaoDias = null,
                sos = false
            ),
            acoes[1]
        )
        assertEquals(AcaoAssistente.DefinirTema(ModoTema.ESCURO), acoes[2])
        assertEquals(AcaoAssistente.DefinirEscalaTexto(EscalaTexto.GRANDE), acoes[3])
    }

    @Test
    fun encontrarMedicamentoETomaPendenteAlvo() {
        val meds = listOf(
            Medicamento("m1", "Ben-u-ron 1000", "1 comprimido", true, principioAtivo = "Paracetamol"),
            Medicamento("m2", "Brufen", "400 mg", true, principioAtivo = "Ibuprofeno")
        )
        assertEquals("m1", encontrarMedicamentoPorNome("paracetamol", meds)?.id)
        assertEquals("m2", encontrarMedicamentoPorNome("brufen", meds)?.id)
        assertNull(encontrarMedicamentoPorNome("inexistente", meds))

        val agora = 1_766_660_000_000L
        val dados = DadosAssistente(
            medicamentos = meds,
            tomas = listOf(
                Toma("t1", "m1", agora - 3_600_000L, agora - 3_500_000L, "realizada"),
                Toma("t2", "m1", agora + 1_800_000L, null, "pendente"),
                Toma("t3", "m2", agora + 7_200_000L, null, "pendente")
            ),
            aCarregar = false
        )

        assertEquals("t2", encontrarTomaPendenteAlvo(null, dados, agora)?.first?.id)
        assertEquals("t3", encontrarTomaPendenteAlvo("Brufen", dados, agora)?.first?.id)
    }

    @Test
    fun combinarDataHoraExameValidaDatasReais() {
        assertNotNull(combinarDataHoraExame("26/12/2026", "09:30"))
        assertNull(combinarDataHoraExame("31/02/2026", "09:30"))
        assertNull(combinarDataHoraExame("invalida", "09:30"))
    }

    @Test
    fun historicoAssistenteStoreMantemSessaoEResetaAoMudarConta() {
        HistoricoAssistenteStore.garantirSessao("uid-1", null)
        HistoricoAssistenteStore.atualizarBoasVindasSeInicial("uid-1", "Gonçalo")
        assertTrue(HistoricoAssistenteStore.mensagens.value.first().texto.contains("Gonçalo"))

        HistoricoAssistenteStore.acrescentar(
            "uid-1",
            MensagemAssistente(doUtilizador = true, texto = "Adiciona 70kg nos sinais vitais")
        )
        // Reabrir o ecrã com o mesmo uid mantém o histórico
        HistoricoAssistenteStore.garantirSessao("uid-1", "Gonçalo")
        assertEquals(2, HistoricoAssistenteStore.mensagens.value.size)

        // Trocar de utilizador reinicia a conversa
        HistoricoAssistenteStore.garantirSessao("uid-2", "Maria")
        assertEquals(1, HistoricoAssistenteStore.mensagens.value.size)
        assertTrue(HistoricoAssistenteStore.mensagens.value.first().texto.contains("Maria"))

        // Logout limpa tudo
        HistoricoAssistenteStore.limpar()
        assertTrue(HistoricoAssistenteStore.mensagens.value.isEmpty())
    }
}
