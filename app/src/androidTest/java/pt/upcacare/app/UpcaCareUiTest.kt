package pt.upcacare.app

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pt.upcacare.app.repositories.Medicamento
import pt.upcacare.app.ui.alarme.AlarmeTomaEcra
import pt.upcacare.app.ui.assistente.AtalhoAssistente
import pt.upcacare.app.ui.assistente.BolhaMensagem
import pt.upcacare.app.ui.assistente.MensagemAssistente
import pt.upcacare.app.ui.assistente.ResultadoAcaoAssistente
import pt.upcacare.app.ui.login.AuthContent
import pt.upcacare.app.ui.login.LoginViewState
import pt.upcacare.app.ui.medicamentos.EstadoAgendaMedicamento
import pt.upcacare.app.ui.medicamentos.MedicamentosListaConteudo
import pt.upcacare.app.ui.medicamentos.SeletorAgendaMedicamento
import pt.upcacare.app.ui.register.RegisterViewState
import pt.upcacare.app.ui.saude.DiaPassos
import pt.upcacare.app.ui.saude.PeriodoDiaPassos
import pt.upcacare.app.ui.sinais.EstadoSinaisVitais
import pt.upcacare.app.ui.sinais.PeriodoSinais
import pt.upcacare.app.ui.sinais.RegistoSinalVital
import pt.upcacare.app.ui.sinais.SinaisVitaisConteudo
import pt.upcacare.app.ui.sinais.TipoSinalVital
import pt.upcacare.app.ui.theme.UpcaCareTheme

@RunWith(AndroidJUnit4::class)
class UpcaCareUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginERecuperacaoPassword_abreDialogoEEnviaEmail() {
        var emailRecuperacaoEnviado: String? = null
        composeRule.setContent {
            var loginState by remember {
                mutableStateOf(LoginViewState(email = "utente@exemplo.pt"))
            }
            UpcaCareTheme {
                AuthContent(
                    loginState = loginState,
                    registerState = RegisterViewState(),
                    onLoginEmailChange = { loginState = loginState.copy(email = it) },
                    onLoginPasswordChange = { loginState = loginState.copy(password = it) },
                    onLogin = {},
                    onSendPasswordReset = { emailRecuperacaoEnviado = it },
                    onRegisterNomeChange = {},
                    onRegisterEmailChange = {},
                    onRegisterTelefoneChange = {},
                    onRegisterDataNascimentoChange = {},
                    onRegisterNumeroUtenteChange = {},
                    onRegisterPasswordChange = {},
                    onRegisterConfirmPasswordChange = {},
                    onRegister = {}
                )
            }
        }

        composeRule.onNodeWithText("Bem-vindo à UpcaCare").assertIsDisplayed()
        composeRule.onNodeWithText("Esqueci-me da palavra-passe").performScrollTo().performClick()

        composeRule.onNodeWithText("Recuperar palavra-passe").assertIsDisplayed()
        composeRule.onNodeWithText("Enviar link").performClick()
        assertEquals("utente@exemplo.pt", emailRecuperacaoEnviado)

        composeRule.onNodeWithText("Fechar").performClick()
        composeRule.onNodeWithText("Recuperar palavra-passe").assertDoesNotExist()

        composeRule.onNodeWithText("Criar conta").performClick()
        composeRule.onNodeWithText("Criar conta na UpcaCare").assertIsDisplayed()
    }

    @Test
    fun pesquisaMedicamentos_filtraPorNomeEPrincipioAtivoEMostraVazio() {
        val medicamentos = listOf(
            Medicamento(
                id = "1",
                nome = "Ben-u-ron 1000",
                dosagem = "1 comprimido",
                ativo = true,
                principioAtivo = "Paracetamol",
                horarios = listOf("08:00")
            ),
            Medicamento(
                id = "2",
                nome = "Glucophage",
                dosagem = "850 mg",
                ativo = true,
                principioAtivo = "Metformina",
                horarios = listOf("20:00"),
                diasSemana = listOf(1, 3, 5)
            )
        )

        composeRule.setContent {
            var pesquisa by remember { mutableStateOf("") }
            UpcaCareTheme {
                MedicamentosListaConteudo(
                    lista = medicamentos,
                    pesquisa = pesquisa,
                    onPesquisaChange = { pesquisa = it },
                    temSessao = true,
                    aGuardar = false
                )
            }
        }

        composeRule.onNodeWithText("Ben-u-ron 1000").assertIsDisplayed()
        composeRule.onNodeWithText("Glucophage").assertIsDisplayed()

        composeRule.onNodeWithText("Pesquisar medicamento ou princípio ativo")
            .performTextInput("metformina")

        composeRule.onNodeWithText("Glucophage").assertIsDisplayed()
        composeRule.onNodeWithText("Ben-u-ron 1000").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Limpar pesquisa").performClick()
        composeRule.onNodeWithText("Ben-u-ron 1000").assertIsDisplayed()

        composeRule.onNodeWithText("Pesquisar medicamento ou princípio ativo")
            .performTextInput("inexistente")
        composeRule.onNodeWithText("Nenhum medicamento encontrado para \"inexistente\".").assertIsDisplayed()
    }

    @Test
    fun alarmeTomaEcra_semFotoEComAcoesDeTomaEAdiamento() {
        var tomada = false
        var minutosAdiados: Int? = null

        composeRule.setContent {
            UpcaCareTheme {
                AlarmeTomaEcra(
                    nome = "Paracetamol 1000",
                    hora = 1_700_000_000_000L,
                    abrirAdiar = false,
                    aProcessar = false,
                    erro = null,
                    onTomada = { tomada = true },
                    onNaoTomada = {},
                    onAdiar = { minutosAdiados = it },
                    onAdiarHora = { _, _ -> },
                    fotoEmbalagem = null
                )
            }
        }

        composeRule.onNodeWithText("Hora de tomar o medicamento").assertIsDisplayed()
        composeRule.onNodeWithText("Paracetamol 1000").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Fotografia da embalagem de Paracetamol 1000").assertDoesNotExist()

        composeRule.onNodeWithText("Tomei").performClick()
        assertTrue(tomada)

        composeRule.onNodeWithText("Adiar").performClick()
        composeRule.onNodeWithText("Adiar por quanto tempo?").assertIsDisplayed()
        composeRule.onNodeWithText("15 minutos").performClick()
        assertEquals(15, minutosAdiados)
    }

    @Test
    fun alarmeTomaEcra_comBitmapMostraFotografiaDaEmbalagem() {
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)

        composeRule.setContent {
            UpcaCareTheme {
                AlarmeTomaEcra(
                    nome = "Metformina",
                    hora = 1_700_000_000_000L,
                    abrirAdiar = false,
                    aProcessar = false,
                    erro = null,
                    onTomada = {},
                    onNaoTomada = {},
                    onAdiar = {},
                    onAdiarHora = { _, _ -> },
                    fotoEmbalagem = bitmap
                )
            }
        }

        composeRule.onNodeWithContentDescription("Fotografia da embalagem de Metformina")
            .assertIsDisplayed()
    }

    @Test
    fun bolhaMensagemAssistente_mostraCopiarSelecionarPartilharAcoesEAtalho() {
        var atalhoClicado: AtalhoAssistente? = null
        var textoSelecionado: String? = null

        composeRule.setContent {
            UpcaCareTheme {
                Column {
                    BolhaMensagem(
                        mensagem = MensagemAssistente(
                            id = "msg-user",
                            doUtilizador = true,
                            texto = "adiciona 70kg nos sinais vitais"
                        ),
                        onAtalho = {},
                        onSelecionarTexto = { textoSelecionado = it }
                    )
                    BolhaMensagem(
                        mensagem = MensagemAssistente(
                            id = "msg-1",
                            doUtilizador = false,
                            texto = "Registei 70 kg nos seus sinais vitais.",
                            atalho = AtalhoAssistente.SINAIS_VITAIS,
                            geradaPorIa = true,
                            acoesExecutadas = listOf(
                                ResultadoAcaoAssistente(true, "Peso registado: 70 kg")
                            )
                        ),
                        onAtalho = { atalhoClicado = it },
                        vozHelper = null,
                        onSelecionarTexto = { textoSelecionado = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("adiciona 70kg nos sinais vitais").assertIsDisplayed()
        composeRule.onNodeWithText("Assistente IA").assertIsDisplayed()
        composeRule.onNodeWithText("Registei 70 kg nos seus sinais vitais.").assertIsDisplayed()
        composeRule.onNodeWithText("Peso registado: 70 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Partilhar").assertIsDisplayed()

        composeRule.onAllNodesWithText("Selecionar").onFirst().performClick()
        assertEquals("adiciona 70kg nos sinais vitais", textoSelecionado)

        composeRule.onAllNodesWithText("Copiar").onFirst().performClick()
        composeRule.onNodeWithText("Copiado").assertIsDisplayed()

        composeRule.onNodeWithText("Ver sinais vitais").performClick()
        assertEquals(AtalhoAssistente.SINAIS_VITAIS, atalhoClicado)
    }

    @Test
    fun sinaisVitaisConteudo_filtraPorTipoEPeriodo() {
        val agora = 1_700_000_000_000L
        val estado = EstadoSinaisVitais(
            aCarregar = false,
            registos = listOf(
                RegistoSinalVital(
                    id = "sv-1",
                    tipo = TipoSinalVital.TENSAO_ARTERIAL,
                    valorPrincipal = 120.0,
                    valorSecundario = 80.0,
                    pulso = 72,
                    dataHora = agora - 3_600_000L,
                    nota = "Em repouso"
                ),
                RegistoSinalVital(
                    id = "sv-2",
                    tipo = TipoSinalVital.GLICEMIA,
                    valorPrincipal = 105.0,
                    dataHora = agora - 7_200_000L
                )
            )
        )

        composeRule.setContent {
            var tipo by remember { mutableStateOf(TipoSinalVital.TENSAO_ARTERIAL) }
            var periodo by remember { mutableStateOf(PeriodoSinais.SETE_DIAS) }
            UpcaCareTheme {
                SinaisVitaisConteudo(
                    estado = estado,
                    tipoSelecionado = tipo,
                    onSelecionarTipo = { tipo = it },
                    periodoSelecionado = periodo,
                    onSelecionarPeriodo = { periodo = it },
                    temSessao = true,
                    onAbrirRegisto = {},
                    onPedirRemocao = {},
                    agoraMillis = agora
                )
            }
        }

        val listaVertical = hasScrollAction() and hasAnyDescendant(hasText("Registar sinal vital"))
        val listaTipos = hasScrollAction() and !hasAnyDescendant(hasText("Registar sinal vital"))

        composeRule.onNodeWithText("Registar sinal vital").assertIsDisplayed()
        composeRule.onNodeWithText("Média (7 dias)").assertIsDisplayed()
        composeRule.onAllNodesWithText("Normal").onFirst().assertIsDisplayed()
        composeRule.onNode(listaVertical).performScrollToNode(hasText("Em repouso"))
        composeRule.onNodeWithText("Em repouso").assertIsDisplayed()

        composeRule.onNode(listaVertical).performScrollToNode(hasText("30 dias"))
        composeRule.onNodeWithText("30 dias").performClick()
        composeRule.onNodeWithText("Média (30 dias)").assertIsDisplayed()

        composeRule.onNode(listaTipos).performScrollToNode(hasText("Peso"))
        composeRule.onNodeWithText("Peso").performClick()
        composeRule.onNode(listaVertical)
            .performScrollToNode(hasText("Sem registos de peso nos últimos 30 dias."))
        composeRule.onNodeWithText("Sem registos de peso nos últimos 30 dias.").assertIsDisplayed()
    }

    @Test
    fun atalhoPassosESaudeConteudo_exibemCapsulaEAlternamJanelaHistorico() {
        var clicouAtalho = false
        var clicouMeta = false

        composeRule.setContent {
            var janela by remember { mutableStateOf(JanelaPassos.SETE_DIAS) }
            val estado = EstadoAtividadePassos(
                aCarregar = false,
                temPassos = true,
                temDistancia = true,
                temSegundoPlano = true,
                passosHoje = 1_408L,
                metrosHoje = 1_050.0,
                blocosHoje = listOf(
                    PeriodoDiaPassos("Madrugada", "00–06h", 0L),
                    PeriodoDiaPassos("Manhã", "06–12h", 920L),
                    PeriodoDiaPassos("Tarde", "12–18h", 488L),
                    PeriodoDiaPassos("Noite", "18–24h", 0L)
                ),
                diasPeriodo = listOf(
                    DiaPassos("2026-12-24", "Qui", "Qui, 24/12", 8_600L),
                    DiaPassos("2026-12-25", "Sex", "Hoje, 25/12", 1_408L)
                ),
                metrosPeriodo = 7_450.0,
                horaAtualizacao = "15:30"
            )
            UpcaCareTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AtalhoPassosConteudo(
                        passos = 1_408L,
                        objetivo = 10_000,
                        temPermissao = true,
                        onClick = { clicouAtalho = true }
                    )
                    SaudeConteudo(
                        estado = estado,
                        objetivo = 10_000,
                        janela = janela,
                        mostrarDetalhes = true,
                        suportaFixarWidget = true,
                        onSelecionarJanela = { janela = it },
                        onEditarObjetivo = { clicouMeta = true }
                    )
                }
            }
        }

        composeRule.onNodeWithText("1408/10000").assertIsDisplayed()
        composeRule.onNodeWithText("Passos").assertIsDisplayed()
        composeRule.onNodeWithText("1408/10000").performClick()
        assertTrue(clicouAtalho)

        composeRule.onNodeWithText("Atividade de hoje").assertIsDisplayed()
        composeRule.onNodeWithText("Ritmo ao longo do dia").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pico: Manhã").assertIsDisplayed()
        composeRule.onNodeWithText("Histórico e tendências").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("30 dias").performScrollTo().performClick()
        composeRule.onNodeWithText("Adicionar widget ao ecrã principal").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Alterar objetivo diário").performScrollTo().performClick()
        assertTrue(clicouMeta)
    }

    @Test
    fun seletorAgendaMedicamento_alternaIntervaloESemanaComHorasPorDia() {
        composeRule.setContent {
            var agenda by remember { mutableStateOf(EstadoAgendaMedicamento()) }
            UpcaCareTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SeletorAgendaMedicamento(
                        estado = agenda,
                        onEstadoChange = { agenda = it },
                        dataInicioMillis = 1_766_620_800_000L,
                        dataFimMillis = null
                    )
                }
            }
        }

        composeRule.onNodeWithText("Quando tomar").assertIsDisplayed()
        composeRule.onNodeWithText("2x").performClick()
        composeRule.onNodeWithText("Resumo: 2x por dia").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Intervalo").performScrollTo().performClick()
        composeRule.onNodeWithText("Repetir a cada").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Aumentar intervalo").performClick()
        composeRule.onNodeWithContentDescription("Aumentar intervalo").performClick()
        composeRule.onNodeWithText("4 dias").assertIsDisplayed()
        composeRule.onNodeWithText("Resumo: A cada 4 dias (2x)").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Semana").performScrollTo().performClick()
        composeRule.onNodeWithText("Horas diferentes por dia").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Adicionar horário em Seg").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Adicionar horário em Qua").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Adicionar horário em Sex").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("SOS").performScrollTo().performClick()
        composeRule.onNodeWithText("Toma apenas quando necessário (SOS). Não cria alarmes fixos — pode registar cada toma manualmente quando precisar.")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
