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

    @Test
    fun passosHojeSemConfundirOutrosPedidos() {
        assertEquals(true, perguntaPassosHoje("Quantos passos dei hoje?"))
        assertEquals(false, perguntaPassosHoje("Quantos passos dei ontem?"))
        assertEquals(false, perguntaPassosHoje("Define a meta de 5000 passos"))
        assertEquals(false, perguntaPassosHoje("Quantos passos recomendados para idosos?"))
        assertEquals(true, resumoPassosHoje(99, 100).contains("Falta 1 passo."))
        assertEquals(true, resumoPassosHoje(100, 100).contains("atingiu"))
    }

    @Test
    fun agendaSemanalEMedicamentosAmbiguos() {
        val med = Medicamento("a", "Exemplo", "5 mg", true,
            horariosPorDia = mapOf(1 to listOf("08:00"), 5 to listOf("20:00")))
        assertEquals(2.0 / 7, consumoDiario(med), 0.00001)
        assertNull(encontrarMedicamentoPorNome("Exemplo", listOf(med, med.copy(id = "b", dosagem = "10 mg"))))
        assertEquals(0, extrairAcoesAssistente(listOf(mapOf("tipo" to "ADICIONAR_MEDICAMENTO", "nome" to "Exemplo"))).size)
        val duplicadosValidos = extrairAcoesAssistente(
            listOf(
                mapOf(
                    "tipo" to "ADICIONAR_MEDICAMENTO",
                    "nome" to "Exemplo",
                    "horarios" to listOf("08:00", "08:00"),
                    "diasSemana" to listOf(3, 1, 3)
                )
            )
        )
        assertEquals(1, duplicadosValidos.size)
        val acao = duplicadosValidos.single() as AcaoAssistente.AdicionarMedicamento
        assertEquals(listOf("08:00"), acao.horarios)
        assertEquals(listOf(1, 3), acao.diasSemana)
    }


    @Test
    fun privilegiaTomaVencidaAntesDaProxima() {
        val agora = 10000000L
        val dados = DadosAssistente(medicamentos = listOf(Medicamento("a", "A", "1", true)),
            tomas = listOf(Toma("1", "a", agora - 1080000, null, "pendente"),
                Toma("2", "a", agora + 120000, null, "pendente")))
        assertEquals("1", encontrarTomaPendenteAlvo(null, dados, agora)?.first?.id)
    }

    @Test
    fun extraiTensaoNovosSinaisEMomentoGlicemia() {
        val acoes = extrairAcoesAssistente(
            listOf(
                mapOf(
                    "tipo" to "REGISTAR_SINAL_VITAL",
                    "sinalTipo" to "tensao_arterial",
                    "valorPrincipal" to 125.0,
                    "valorSecundario" to 82.0,
                    "pulso" to 68
                ),
                mapOf(
                    "tipo" to "REGISTAR_SINAL_VITAL",
                    "sinalTipo" to "glicemia",
                    "valorPrincipal" to 96.0,
                    "momento" to "Em jejum"
                ),
                mapOf(
                    "tipo" to "REGISTAR_SINAL_VITAL",
                    "sinalTipo" to "saturacao",
                    "valorPrincipal" to 98.0
                ),
                mapOf(
                    "tipo" to "ABRIR_ECRA",
                    "ecra" to "DOENCAS_CRONICAS"
                ),
                mapOf(
                    "tipo" to "ATUALIZAR_DOENCAS_CRONICAS",
                    "doencasAdicionar" to listOf("diabetes", "hipertensao"),
                    "doencasRemover" to listOf("obesidade")
                )
            )
        )

        assertEquals(5, acoes.size)
        assertEquals(
            AcaoAssistente.RegistarSinalVital(TipoSinalVital.TENSAO_ARTERIAL, 125.0, 82.0, 68, "", null),
            acoes[0]
        )
        assertEquals(
            AcaoAssistente.RegistarSinalVital(TipoSinalVital.GLICEMIA, 96.0, null, null, "", "Em jejum"),
            acoes[1]
        )
        assertEquals(
            AcaoAssistente.RegistarSinalVital(TipoSinalVital.SATURACAO_OXIGENIO, 98.0, null, null, "", null),
            acoes[2]
        )
        assertEquals(AcaoAssistente.AbrirEcra(AtalhoAssistente.DOENCAS_CRONICAS), acoes[3])
        assertEquals(
            AcaoAssistente.AtualizarDoencasCronicas(listOf("diabetes", "hipertensao"), listOf("obesidade")),
            acoes[4]
        )
        assertTrue(
            extrairAcoesAssistente(
                listOf(mapOf("tipo" to "ATUALIZAR_DOENCAS_CRONICAS", "doencasAdicionar" to listOf("invalida")))
            ).isEmpty()
        )
    }

}
