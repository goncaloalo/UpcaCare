package pt.upcacare.app.ui.login

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import pt.upcacare.app.Screen
import pt.upcacare.app.ui.components.UpcaControlShape
import pt.upcacare.app.ui.components.UpcaPrimaryButton
import pt.upcacare.app.ui.components.upcaTextFieldColors
import pt.upcacare.app.ui.register.RegisterForm
import pt.upcacare.app.ui.register.RegisterViewModel
import pt.upcacare.app.ui.register.RegisterViewState
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaCareTheme
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaSuccess
import pt.upcacare.app.ui.theme.UpcaSurface
import pt.upcacare.app.ui.theme.UpcaTitle

@Composable
fun LoginView(
    modifier: Modifier = Modifier,
    navController: NavController = rememberNavController(),
    initialPage: Int = 0
) {
    val loginViewModel: LoginViewModel = hiltViewModel()
    val loginState by loginViewModel.uiState.collectAsState()

    val registerViewModel: RegisterViewModel = hiltViewModel()
    val registerState by registerViewModel.uiState.collectAsState()

    val navigateHome = {
        navController.navigate(Screen.Home.route) {
            popUpTo(Screen.Login.route) { inclusive = true }
            launchSingleTop = true
        }
    }

    AuthContent(
        loginState = loginState,
        registerState = registerState,
        onLoginEmailChange = { loginViewModel.updateEmail(it) },
        onLoginPasswordChange = { loginViewModel.updatePassword(it) },
        onLogin = { loginViewModel.login(navigateHome) },
        onSendPasswordReset = { loginViewModel.enviarRecuperacaoPassword(it) },
        onClearPasswordReset = { loginViewModel.limparEstadoRecuperacao() },
        onRegisterNomeChange = { registerViewModel.updateNome(it) },
        onRegisterEmailChange = { registerViewModel.updateEmail(it) },
        onRegisterTelefoneChange = { registerViewModel.updateTelefone(it) },
        onRegisterDataNascimentoChange = { registerViewModel.updateDataNascimento(it) },
        onRegisterNumeroUtenteChange = { registerViewModel.updateNumeroUtente(it) },
        onRegisterPasswordChange = { registerViewModel.updatePassword(it) },
        onRegisterConfirmPasswordChange = { registerViewModel.updateConfirmPassword(it) },
        onRegister = { registerViewModel.register(navigateHome) },
        initialPage = initialPage,
        modifier = modifier
    )
}

// Só o desenho do ecrã (sem ViewModel), para a pré-visualização e os testes de UI funcionarem
@Composable
internal fun AuthContent(
    loginState: LoginViewState,
    registerState: RegisterViewState,
    onLoginEmailChange: (String) -> Unit,
    onLoginPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onSendPasswordReset: (String) -> Unit = {},
    onClearPasswordReset: () -> Unit = {},
    onRegisterNomeChange: (String) -> Unit,
    onRegisterEmailChange: (String) -> Unit,
    onRegisterTelefoneChange: (String) -> Unit,
    onRegisterDataNascimentoChange: (Long?) -> Unit,
    onRegisterNumeroUtenteChange: (String) -> Unit,
    onRegisterPasswordChange: (String) -> Unit,
    onRegisterConfirmPasswordChange: (String) -> Unit,
    onRegister: () -> Unit,
    initialPage: Int = 0,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, 1)) { 2 }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val isAnyLoading = loginState.isLoading || registerState.isLoading
    val tabProgress = pagerState.currentPage + pagerState.currentPageOffsetFraction

    var introHeightPx by remember { mutableIntStateOf(0) }
    var introOffsetPx by remember { mutableFloatStateOf(0f) }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                val maxCollapse = introHeightPx.toFloat()
                if (maxCollapse <= 0f) return Offset.Zero

                // Ao deslizar para baixo no formulário, recolhe primeiro o cabeçalho
                if (delta < 0f && introOffsetPx > -maxCollapse) {
                    val newOffset = (introOffsetPx + delta).coerceIn(-maxCollapse, 0f)
                    val consumed = newOffset - introOffsetPx
                    introOffsetPx = newOffset
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val delta = available.y
                val maxCollapse = introHeightPx.toFloat()
                if (maxCollapse <= 0f) return Offset.Zero

                // Ao voltar ao topo do formulário, expande novamente o cabeçalho
                if (delta > 0f && introOffsetPx < 0f) {
                    val newOffset = (introOffsetPx + delta).coerceIn(-maxCollapse, 0f)
                    val consumedDelta = newOffset - introOffsetPx
                    introOffsetPx = newOffset
                    return Offset(0f, consumedDelta)
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        focusManager.clearFocus()
        if (pagerState.currentPage == 0 && !isImeVisible && introOffsetPx < 0f) {
            animate(introOffsetPx, 0f) { value, _ -> introOffsetPx = value }
        }
    }

    LaunchedEffect(isImeVisible, introHeightPx) {
        if (isImeVisible && introHeightPx > 0 && introOffsetPx > -introHeightPx.toFloat()) {
            animate(introOffsetPx, -introHeightPx.toFloat()) { value, _ -> introOffsetPx = value }
        } else if (!isImeVisible && pagerState.currentPage == 0 && introOffsetPx < 0f) {
            animate(introOffsetPx, 0f) { value, _ -> introOffsetPx = value }
        }
    }

    BackHandler(enabled = pagerState.currentPage == 1 && !isAnyLoading) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AuthBackground)
    ) {
        AuthHeader()

        Column(
            modifier = Modifier
                .weight(1f)
                .imePadding()
                .nestedScroll(nestedScrollConnection)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                val maxCollapse = introHeightPx.toFloat()
                                if (maxCollapse > 0f) {
                                    introOffsetPx = (introOffsetPx + delta).coerceIn(-maxCollapse, 0f)
                                }
                            }
                        )
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minHeight = 0))
                            if (introHeightPx != placeable.height) {
                                introHeightPx = placeable.height
                            }
                            val clampedOffset = introOffsetPx.coerceIn(-placeable.height.toFloat(), 0f)
                            val visibleHeight = (placeable.height + clampedOffset.roundToInt()).coerceAtLeast(0)
                            layout(placeable.width, visibleHeight) {
                                placeable.placeRelative(0, clampedOffset.roundToInt())
                            }
                        }
                        .graphicsLayer {
                            val maxCollapse = introHeightPx.toFloat()
                            alpha = if (maxCollapse > 0f) {
                                (1f + (introOffsetPx / maxCollapse)).coerceIn(0f, 1f)
                            } else 1f
                        }
                ) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        AuthAvatar()
                        Spacer(Modifier.height(16.dp))
                        AnimatedContent(
                            targetState = pagerState.currentPage == 1,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "authIntro"
                        ) { isRegister ->
                            Column {
                                Text(
                                    if (isRegister) "Criar conta na UpcaCare" else "Bem-vindo à UpcaCare",
                                    style = authTextStyle(21, AuthTitleColor, FontWeight.Bold)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    if (isRegister) "Preencha os seus dados para criar a sua área de saúde."
                                    else "Introduza os seus dados para aceder à sua área de saúde.",
                                    style = authTextStyle(13, AuthMutedColor).copy(lineHeight = 20.sp)
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                }

                AuthTabs(
                    progress = tabProgress,
                    enabled = !isAnyLoading,
                    onSelectPage = { page ->
                        if (page != pagerState.currentPage) {
                            focusManager.clearFocus()
                            scope.launch { pagerState.animateScrollToPage(page) }
                        }
                    }
                )
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isAnyLoading,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (page) {
                    0 -> LoginForm(
                        email = loginState.email,
                        password = loginState.password,
                        isLoading = loginState.isLoading,
                        errorMessage = loginState.error,
                        resetLoading = loginState.resetLoading,
                        resetMessage = loginState.resetMessage,
                        resetError = loginState.resetError,
                        onEmailChange = onLoginEmailChange,
                        onPasswordChange = onLoginPasswordChange,
                        onLogin = onLogin,
                        onSendPasswordReset = onSendPasswordReset,
                        onClearPasswordReset = onClearPasswordReset
                    )
                    1 -> RegisterForm(
                        uiState = registerState,
                        onNomeChange = onRegisterNomeChange,
                        onEmailChange = onRegisterEmailChange,
                        onTelefoneChange = onRegisterTelefoneChange,
                        onDataNascimentoChange = onRegisterDataNascimentoChange,
                        onNumeroUtenteChange = onRegisterNumeroUtenteChange,
                        onPasswordChange = onRegisterPasswordChange,
                        onConfirmPasswordChange = onRegisterConfirmPasswordChange,
                        onRegister = onRegister
                    )
                }
            }
        }
    }
}

@Composable
private fun LoginForm(
    email: String,
    password: String,
    isLoading: Boolean,
    errorMessage: String?,
    resetLoading: Boolean = false,
    resetMessage: String? = null,
    resetError: String? = null,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onSendPasswordReset: (String) -> Unit = {},
    onClearPasswordReset: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var mostrarRecuperacao by rememberSaveable { mutableStateOf(false) }
    var emailRecuperacao by rememberSaveable { mutableStateOf("") }
    val submit = { if (!isLoading) onLogin() }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            AuthField(
                label = "Email",
                placeholder = "O seu email",
                value = email,
                onValueChange = onEmailChange,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(Modifier.height(12.dp))
            AuthPasswordField(
                label = "Palavra-passe",
                placeholder = "Introduza a sua palavra-passe",
                value = password,
                onValueChange = onPasswordChange,
                visible = passwordVisible,
                onToggleVisible = { passwordVisible = !passwordVisible },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        emailRecuperacao = email
                        onClearPasswordReset()
                        mostrarRecuperacao = true
                    }
                ) {
                    Text(
                        "Esqueci-me da palavra-passe",
                        color = UpcaBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (errorMessage != null) {
                Spacer(Modifier.height(4.dp))
                Text(errorMessage, style = authTextStyle(12, AuthErrorColor))
            }
            Spacer(Modifier.height(16.dp))
        }

        AuthSubmitButton(
            text = "Entrar",
            isLoading = isLoading,
            onClick = submit,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
        )
    }

    if (mostrarRecuperacao) {
        AlertDialog(
            containerColor = UpcaSurface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = {
                if (!resetLoading) {
                    mostrarRecuperacao = false
                    onClearPasswordReset()
                }
            },
            title = {
                Text("Recuperar palavra-passe", style = MaterialTheme.typography.titleLarge, color = UpcaTitle)
            },
            text = {
                Column {
                    Text(
                        "Introduza o email associado à sua conta para receber um link de redefinição.",
                        style = MaterialTheme.typography.bodySmall,
                        color = UpcaMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = emailRecuperacao,
                        onValueChange = { emailRecuperacao = it },
                        label = { Text("Email") },
                        singleLine = true,
                        enabled = !resetLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = UpcaControlShape,
                        colors = upcaTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    resetError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = UpcaError, style = MaterialTheme.typography.bodySmall)
                    }
                    resetMessage?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = UpcaSuccess, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = {
                UpcaPrimaryButton(
                    enabled = !resetLoading,
                    onClick = { onSendPasswordReset(emailRecuperacao) }
                ) {
                    Text(if (resetLoading) "A enviar…" else "Enviar link")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !resetLoading,
                    onClick = {
                        mostrarRecuperacao = false
                        onClearPasswordReset()
                    }
                ) {
                    Text("Fechar", color = UpcaMuted)
                }
            }
        )
    }
}

@Preview(showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun LoginViewPreview() {
    UpcaCareTheme {
        AuthContent(
            loginState = LoginViewState(),
            registerState = RegisterViewState(),
            onLoginEmailChange = {},
            onLoginPasswordChange = {},
            onLogin = {},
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

@Preview(showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun RegisterTabPreview() {
    UpcaCareTheme {
        AuthContent(
            loginState = LoginViewState(),
            registerState = RegisterViewState(),
            onLoginEmailChange = {},
            onLoginPasswordChange = {},
            onLogin = {},
            onRegisterNomeChange = {},
            onRegisterEmailChange = {},
            onRegisterTelefoneChange = {},
            onRegisterDataNascimentoChange = {},
            onRegisterNumeroUtenteChange = {},
            onRegisterPasswordChange = {},
            onRegisterConfirmPasswordChange = {},
            onRegister = {},
            initialPage = 1
        )
    }
}
