package pt.upcacare.app.ui.assistente

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upcacare.app.models.Exame
import pt.upcacare.app.repositories.Alerta
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.repositories.Toma
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.stock.ReceitaMedicamento
import pt.upcacare.app.ui.stock.StockMedicamento
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class MotorAssistenteTest {
    private val fuso = TimeZone.getTimeZone("Europe/Lisbon")

    private fun instante(ano: Int, mes: Int, dia: Int, hora: Int, minuto: Int): Long =
        Calendar.getInstance(fuso).apply {
            clear()
            set(ano, mes, dia, hora, minuto, 0)
        }.timeInMillis

    private val agora = instante(2026, Calendar.DECEMBER, 21, 14, 0)
    private val hojeLocal = diaLocalDe(agora, fuso)

    private val med1 = Medicamento(
        id = "m1",
        nome = "Ben-u-ron",
        dosagem = "1000 mg",
        ativo = true,
        principioAtivo = "Paracetamol",
        frequencia = "2x por dia",
        horarios = listOf("08:00", "20:00")
    )
    private val med2 = Medicamento(
        id = "m2",
        nome = "Brufen",
        dosagem = "400 mg",
        ativo = true,
        principioAtivo = "Ibuprofeno",
        frequencia = "1x por dia",
        horarios = listOf("12:00")
    )

    private val dadosBase = DadosAssistente(
        nome = "Gonçalo",
        medicamentos = listOf(med1, med2),
        tomas = listOf(
            Toma("t1", "m1", instante(2026, Calendar.DECEMBER, 21, 8, 0), instante(2026, Calendar.DECEMBER, 21, 8, 5), "realizada"),
            Toma("t2", "m2", instante(2026, Calendar.DECEMBER, 21, 12, 0), null, "pendente"), // passada -> não tomada
            Toma("t3", "m1", instante(2026, Calendar.DECEMBER, 21, 20, 0), null, "pendente", adiada = true),
            Toma("t4", "m1", instante(2026, Calendar.DECEMBER, 22, 8, 0), null, "pendente")
        ),
        exames = listOf(
            Exame(
                id = "e1",
                nome = "Análises clínicas",
                dataHora = Timestamp(Date(instante(2026, Calendar.DECEMBER, 22, 9, 30))),
                local = "Hospital de Braga",
                preparacao = "Jejum de 8 horas",
                estado = "agendado"
            )
        ),
        alertas = listOf(
            Alerta("a1", "Ainda não confirmou a toma de Brufen.", "toma_pendente", agora, lida = false),
            Alerta("a2", "Toma antiga lida.", "toma", agora - 3600_000L, lida = true)
        ),
        stock = listOf(
            StockMedicamento("m1", "Ben-u-ron", "1000 mg", disponivel = 3, limite = 5),
            StockMedicamento("m2", "Brufen", "400 mg", disponivel = 20, limite = 5)
        ),
        receitas = listOf(
            ReceitaMedicamento("m1", "Ben-u-ron", "1000 mg", validade = hojeLocal + 3),
            ReceitaMedicamento("m2", "Brufen", "400 mg", validade = hojeLocal - 2)
        ),
        sinaisVitais = listOf(
            RegistoSinalVital(
                id = "sv1",
                tipo = TipoSinalVital.TENSAO_ARTERIAL,
                valorPrincipal = 135.0,
                valorSecundario = 85.0,
                pulso = 74,
                dataHora = instante(2026, Calendar.DECEMBER, 21, 9, 0)
            ),
            RegistoSinalVital(
                id = "sv2",
                tipo = TipoSinalVital.TENSAO_ARTERIAL,
                valorPrincipal = 125.0,
                valorSecundario = 81.0,
                pulso = 70,
                dataHora = instante(2026, Calendar.DECEMBER, 19, 9, 0)
            ),
            RegistoSinalVital(
                id = "sv3",
                tipo = TipoSinalVital.GLICEMIA,
                valorPrincipal = 112.0,
                dataHora = instante(2026, Calendar.DECEMBER, 21, 8, 30)
            ),
            RegistoSinalVital(
                id = "sv4",
                tipo = TipoSinalVital.PESO,
                valorPrincipal = 74.5,
                dataHora = instante(2026, Calendar.DECEMBER, 20, 8, 0)
            )
        ),
        aCarregar = false
    )

    @Test
    fun respondeTomasDeHojeComEstadosCorretos() {
        val resp = responderPergunta("O que tenho para tomar hoje?", dadosBase, agora, fuso)
        assertTrue(resp.texto.contains("1 de 3 tomadas"))
        assertTrue(resp.texto.contains("tomada"))
        assertTrue(resp.texto.contains("não tomada"))
        assertTrue(resp.texto.contains("adiada"))
        assertEquals(AtalhoAssistente.MEDICAMENTOS, resp.atalho)
    }

    @Test
    fun respondeProximaTomaEAdiada() {
        val proxima = responderPergunta("Qual é a próxima toma?", dadosBase, agora, fuso)
        assertTrue(proxima.texto.contains("Ben-u-ron"))
        assertTrue(proxima.texto.contains("20:00"))
        assertTrue(proxima.texto.contains("adiada"))

        val adiadas = responderPergunta("Tenho tomas adiadas?", dadosBase, agora, fuso)
        assertTrue(adiadas.texto.contains("Ben-u-ron"))
    }

    @Test
    fun respondePerguntaSobreMedicamentoEspecificoSemAcentos() {
        val resp = responderPergunta("informacao sobre paracetamol", dadosBase, agora, fuso)
        assertTrue(resp.texto.contains("Ben-u-ron"))
        assertTrue(resp.texto.contains("1000 mg"))
        assertTrue(resp.texto.contains("3 doses"))
        assertTrue(resp.texto.contains("repor stock"))
        assertTrue(resp.texto.contains("a expirar"))
    }

    @Test
    fun respondeTomasEmFaltaEAmanha() {
        val emFalta = responderPergunta("Que medicamentos não tomei hoje?", dadosBase, agora, fuso)
        assertTrue(emFalta.texto.contains("Brufen"))
        assertTrue(emFalta.texto.contains("12:00"))

        val amanha = responderPergunta("o que tenho amanha", dadosBase, agora, fuso)
        assertTrue(amanha.texto.contains("Ben-u-ron"))
        assertTrue(amanha.texto.contains("Análises clínicas"))
        assertEquals(AtalhoAssistente.CALENDARIO, amanha.atalho)
    }

    @Test
    fun respondeExamesStockReceitasEAlertas() {
        val exames = responderPergunta("Próximos exames", dadosBase, agora, fuso)
        assertTrue(exames.texto.contains("Análises clínicas"))
        assertTrue(exames.texto.contains("Hospital de Braga"))
        assertTrue(exames.texto.contains("Jejum de 8 horas"))

        val stock = responderPergunta("Tenho stock baixo?", dadosBase, agora, fuso)
        assertTrue(stock.texto.contains("Ben-u-ron"))
        assertTrue(stock.texto.contains("3 doses"))
        assertEquals(AtalhoAssistente.STOCK, stock.atalho)

        val receitas = responderPergunta("Como estão as receitas?", dadosBase, agora, fuso)
        assertTrue(receitas.texto.contains("a expirar"))
        assertTrue(receitas.texto.contains("expirada"))
        assertEquals(AtalhoAssistente.RECEITAS, receitas.atalho)

        val alertas = responderPergunta("alertas por ler", dadosBase, agora, fuso)
        assertTrue(alertas.texto.contains("1 alerta"))
        assertTrue(alertas.texto.contains("Brufen"))
        assertEquals(AtalhoAssistente.ALERTAS, alertas.atalho)
    }

    @Test
    fun respondeAdesaoEResumoGeral() {
        val adesao = responderPergunta("Qual a minha adesão esta semana?", dadosBase, agora, fuso)
        assertTrue(adesao.texto.contains("7 dias"))
        assertTrue(adesao.texto.contains("50%"))
        assertEquals(AtalhoAssistente.ESTATISTICAS, adesao.atalho)

        val resumo = responderPergunta("resumo geral", dadosBase, agora, fuso)
        assertTrue(resumo.texto.contains("1 de 3 tomadas"))
        assertTrue(resumo.texto.contains("Análises clínicas"))
        assertTrue(resumo.texto.contains("Stock baixo: 1"))
    }

    @Test
    fun aplicaProtecaoClinicaParaSintomasEDoses() {
        val resp = responderPergunta("Posso dobrar dose de ibuprofeno?", dadosBase, agora, fuso)
        assertTrue(resp.texto.contains("112"))
        assertTrue(resp.texto.contains("SNS 24"))
    }

    @Test
    fun devolveFallbackParaPerguntaDesconhecida() {
        val resp = responderPergunta("qual vai ser o tempo em Lisboa?", dadosBase, agora, fuso)
        assertTrue(resp.texto.contains("Não percebi"))
        assertFalse(resp.reconhecida)
    }

    @Test
    fun identificaPerguntaClinicaRestritaEMapeiaAtalhos() {
        assertTrue(ehPerguntaClinicaRestrita("Posso dobrar dose de ibuprofeno?"))
        assertFalse(ehPerguntaClinicaRestrita("Organiza-me o dia de amanhã"))
        assertEquals(AtalhoAssistente.EXAMES, atalhoDeNome("exames"))
        assertEquals(AtalhoAssistente.STOCK, atalhoDeNome("STOCK"))
        assertNull(atalhoDeNome("INEXISTENTE"))
        assertNull(atalhoDeNome(null))
    }

    @Test
    fun constroiContextoCompletoParaAssistenteIa() {
        val contexto = construirContextoAssistente(dadosBase, agora, fuso)
        assertTrue(contexto.contains("Utente: Gonçalo"))
        assertTrue(contexto.contains("Ben-u-ron"))
        assertTrue(contexto.contains("Análises clínicas"))
        assertTrue(contexto.contains("STOCK BAIXO"))
        assertTrue(contexto.contains("expirada"))
        assertTrue(contexto.contains("Alertas por ler (1)"))
        assertTrue(contexto.contains("Adesão (últimos 7 dias): 50%"))
    }

    @Test
    fun respondeExamesComJejumEDuracaoDoStock() {
        val jejum = responderPergunta("Que exames têm jejum?", dadosBase, agora, fuso)
        assertTrue(jejum.texto.contains("Análises clínicas"))
        assertTrue(jejum.texto.contains("Jejum de 8 horas"))
        assertEquals(AtalhoAssistente.EXAMES, jejum.atalho)

        val duracao = responderPergunta("Quando acaba o meu stock?", dadosBase, agora, fuso)
        assertTrue(duracao.texto.contains("Ben-u-ron"))
        assertTrue(duracao.texto.contains("~1 dia"))
        assertTrue(duracao.texto.contains("Brufen"))
        assertTrue(duracao.texto.contains("~20 dias"))
        assertEquals(AtalhoAssistente.STOCK, duracao.atalho)
    }

    @Test
    fun integraSinaisVitaisNoContextoENoMotorLocal() {
        val contexto = construirContextoAssistente(dadosBase, agora, fuso)
        assertTrue(contexto.length <= 5800)
        assertTrue(contexto.contains("Sinais vitais:"))
        assertTrue(contexto.contains("135/85 mmHg"))
        assertTrue(contexto.contains("média 7d: 130/83 mmHg"))
        assertTrue(contexto.contains("112 mg/dL"))
        assertTrue(contexto.contains("74,5 kg"))

        val tensao = responderPergunta("Qual foi a minha última tensão arterial?", dadosBase, agora, fuso)
        assertTrue(tensao.texto.contains("135/85 mmHg"))
        assertTrue(tensao.texto.contains("Atenção"))
        assertTrue(tensao.texto.contains("130/83 mmHg"))

        val glicemia = responderPergunta("Como está a minha glicemia?", dadosBase, agora, fuso)
        assertTrue(glicemia.texto.contains("112 mg/dL"))
        assertTrue(glicemia.texto.contains("Normal"))

        val resumoSinais = responderPergunta("Sinais vitais", dadosBase, agora, fuso)
        assertTrue(resumoSinais.texto.contains("Tensão arterial"))
        assertTrue(resumoSinais.texto.contains("Glicemia"))
        assertTrue(resumoSinais.texto.contains("Peso"))

        val febre = responderPergunta("Tenho febre, posso aumentar dose?", dadosBase, agora, fuso)
        assertTrue(febre.texto.contains("112"))
        assertTrue(febre.texto.contains("SNS 24"))
    }

    @Test
    fun integraDoencasCronicasENovosSinaisNoContextoEMotorLocal() {
        val dadosComDoencas = dadosBase.copy(
            doencasCronicas = listOf("Diabetes", "Asma"),
            sinaisVitais = dadosBase.sinaisVitais + listOf(
                RegistoSinalVital(
                    id = "spo2-1",
                    tipo = TipoSinalVital.SATURACAO_OXIGENIO,
                    valorPrincipal = 97.0,
                    dataHora = agora - 30 * 60_000L
                )
            )
        )
        val contexto = construirContextoAssistente(dadosComDoencas, agora, fuso)
        assertTrue(contexto.contains("Doenças crónicas: Diabetes, Asma"))
        assertTrue(contexto.contains("97 %"))

        val respDoencas = responderPergunta("Quais são as minhas doenças crónicas?", dadosComDoencas, agora, fuso)
        assertTrue(respDoencas.texto.contains("Diabetes"))
        assertTrue(respDoencas.texto.contains("Asma"))
        assertEquals(AtalhoAssistente.DOENCAS_CRONICAS, respDoencas.atalho)

        val respSpo2 = responderPergunta("Qual foi a minha saturação de oxigénio?", dadosComDoencas, agora, fuso)
        assertTrue(respSpo2.texto.contains("97 %"))
        assertTrue(respSpo2.texto.contains("Normal"))
    }
}
