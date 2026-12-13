package pt.upcacare.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import pt.upcacare.app.Screen
import pt.upcacare.app.ui.theme.UpcaCareTheme

// Cores retiradas da captura do Figma
private val Blue = Color(0xFF0057B8)
private val Background = Color(0xFFF8FAFC)
private val AvatarBackground = Color(0xFFE8F0FB)
private val TabsBackground = Color(0xFFF3F4F6)
private val FieldBackground = Color(0xFFF9FAFB)
private val FieldBorder = Color(0xFFE5E7EB)
private val TitleColor = Color(0xFF101828)
private val LabelColor = Color(0xFF364153)
private val MutedColor = Color(0xFF6A7282)
private val PlaceholderColor = Color(0xFF99A1AF)

// Para ficar igual ao Figma, trocar pela fonte Inter (res/font)
private val AppFont = FontFamily.Default

private fun style(size: Int, color: Color, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = AppFont, fontSize = size.sp, color = color, fontWeight = weight)

@Composable
fun LoginView(
    modifier: Modifier = Modifier,
    navController: NavController = rememberNavController()
) {
    val viewModel: LoginViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    LoginContent(
        email = uiState.email,
        password = uiState.password,
        isLoading = uiState.isLoading,
        errorMessage = uiState.error,
        onEmailChange = { viewModel.updateEmail(it) },
        onPasswordChange = { viewModel.updatePassword(it) },
        onLogin = {
            viewModel.login {
                navController.navigate(Screen.Home.route) {
                    popUpTo(Screen.Login.route) { inclusive = true }
                }
            }
        },
        onCreateAccount = { navController.navigate(Screen.Register.route) },
        modifier = modifier
    )
}

// Só o desenho do ecrã (sem ViewModel), para a pré-visualização funcionar
@Composable
private fun LoginContent(
    email: String,
    password: String,
    isLoading: Boolean,
    errorMessage: String?,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val submit = { if (!isLoading) onLogin() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
    ) {
        Header()

        Column(modifier = Modifier.weight(1f).imePadding()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(28.dp))

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(AvatarBackground, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(UserIcon, contentDescription = null, tint = Blue, modifier = Modifier.size(24.dp))
                }

                Spacer(Modifier.height(16.dp))
                Text("Bem-vindo à UPCARE", style = style(21, TitleColor, FontWeight.Bold))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Introduza os seus dados para aceder à sua área de saúde.",
                    style = style(13, MutedColor).copy(lineHeight = 20.sp)
                )

                Spacer(Modifier.height(20.dp))
                Tabs(enabled = !isLoading, onCreateAccount = onCreateAccount)

                Spacer(Modifier.height(16.dp))
                LoginField(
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
                LoginField(
                    label = "Palavra-passe",
                    placeholder = "Introduza a sua palavra-passe",
                    value = password,
                    onValueChange = onPasswordChange,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    visualTransformation = if (passwordVisible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailing = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) EyeOffIcon else EyeIcon,
                                contentDescription = if (passwordVisible) "Ocultar palavra-passe"
                                else "Mostrar palavra-passe",
                                tint = PlaceholderColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )

                if (errorMessage != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(errorMessage, style = style(12, Color(0xFFD92D20)))
                }
                Spacer(Modifier.height(16.dp))
            }

            Button(
                onClick = { submit() },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Blue,
                    contentColor = Color.White,
                    disabledContainerColor = Blue.copy(alpha = 0.6f),
                    disabledContentColor = Color.White
                ),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                    .fillMaxWidth()
                    .height(49.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text("Entrar", style = style(14, Color.White, FontWeight.Medium))
                    Spacer(Modifier.width(8.dp))
                    Icon(ChevronRightIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Header() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Blue)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(Color.White, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(ShieldPlusIcon, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("UpcaCare", style = style(15, Color.White, FontWeight.Bold))
            Text("Saúde simplificada e organizada", style = style(11, Color.White.copy(alpha = 0.8f)))
        }
    }
}

@Composable
private fun Tabs(enabled: Boolean, onCreateAccount: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(TabsBackground, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.White, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("Entrar", style = style(13, Blue, FontWeight.Medium))
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = enabled, role = Role.Tab, onClick = onCreateAccount),
            contentAlignment = Alignment.Center
        ) {
            Text("Criar conta", style = style(13, MutedColor, FontWeight.Medium))
        }
    }
}

@Composable
private fun LoginField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    Text(label, style = style(12, LabelColor, FontWeight.SemiBold))
    Spacer(Modifier.height(6.dp))
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = style(13, TitleColor),
        cursorBrush = SolidColor(Blue),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(FieldBackground, RoundedCornerShape(14.dp))
                    .border(1.5.dp, FieldBorder, RoundedCornerShape(14.dp))
                    .padding(start = 16.dp, end = if (trailing == null) 16.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = style(13, PlaceholderColor))
                    innerTextField()
                }
                trailing?.invoke()
            }
        }
    )
}

// Ícones desenhados no próprio ficheiro (não é preciso a biblioteca material-icons-extended)
private fun lineIcon(vararg paths: String, color: Color = Color.Black): ImageVector {
    val builder = ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    )
    paths.forEach {
        builder.addPath(
            pathData = addPathNodes(it),
            stroke = SolidColor(color),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
    }
    return builder.build()
}

private val UserIcon = lineIcon(
    "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
    "M8 7a4 4 0 1 0 8 0a4 4 0 1 0-8 0"
)

private val EyeIcon = lineIcon(
    "M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z",
    "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0"
)

private val EyeOffIcon = lineIcon(
    "M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z",
    "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M3 3l18 18"
)

private val ChevronRightIcon = lineIcon("M9 18l6-6-6-6")

// Aproximação do logótipo: substituir pelo ficheiro original quando existir
private val ShieldPlusIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"),
        stroke = SolidColor(Blue),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M12 8v7M8.5 11.5h7"),
        stroke = SolidColor(Color(0xFF00A88F)),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round
    )
}.build()

@Preview(showBackground = true, widthDp = 375, heightDp = 812)
@Composable
private fun LoginViewPreview() {
    UpcaCareTheme {
        LoginContent(
            email = "",
            password = "",
            isLoading = false,
            errorMessage = null,
            onEmailChange = {},
            onPasswordChange = {},
            onLogin = {},
            onCreateAccount = {}
        )
    }
}