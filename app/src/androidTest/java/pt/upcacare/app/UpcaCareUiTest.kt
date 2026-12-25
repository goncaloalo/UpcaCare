package pt.upcacare.app

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import pt.upcacare.app.ui.login.AuthContent
import pt.upcacare.app.ui.login.LoginViewState
import pt.upcacare.app.ui.medicamentos.MedicamentosListaConteudo
import pt.upcacare.app.ui.register.RegisterViewState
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
    fun bolhaMensagemAssistente_mostraCopiarPartilharEAtalho() {
        var atalhoClicado: AtalhoAssistente? = null

        composeRule.setContent {
            UpcaCareTheme {
                BolhaMensagem(
                    mensagem = MensagemAssistente(
                        id = "msg-1",
                        doUtilizador = false,
                        texto = "A sua próxima toma é às 20:00.",
                        atalho = AtalhoAssistente.MEDICAMENTOS,
                        geradaPorIa = true
                    ),
                    onAtalho = { atalhoClicado = it },
                    vozHelper = null
                )
            }
        }

        composeRule.onNodeWithText("Assistente IA").assertIsDisplayed()
        composeRule.onNodeWithText("A sua próxima toma é às 20:00.").assertIsDisplayed()
        composeRule.onNodeWithText("Copiar").assertIsDisplayed()
        composeRule.onNodeWithText("Partilhar").assertIsDisplayed()

        composeRule.onNodeWithText("Copiar").performClick()
        composeRule.onNodeWithText("Copiado").assertIsDisplayed()

        composeRule.onNodeWithText("Ver medicamentos").performClick()
        assertEquals(AtalhoAssistente.MEDICAMENTOS, atalhoClicado)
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
}
