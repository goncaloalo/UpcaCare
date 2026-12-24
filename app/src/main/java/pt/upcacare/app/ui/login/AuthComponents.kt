package pt.upcacare.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import pt.upcacare.app.ui.theme.UpcaBackground
import pt.upcacare.app.ui.theme.UpcaBlue
import pt.upcacare.app.ui.theme.UpcaBlueSoft
import pt.upcacare.app.ui.theme.UpcaBorder
import pt.upcacare.app.ui.theme.UpcaBrandBlue
import pt.upcacare.app.ui.theme.UpcaBrandTeal
import pt.upcacare.app.ui.theme.UpcaError
import pt.upcacare.app.ui.theme.UpcaFieldBackground
import pt.upcacare.app.ui.theme.UpcaLabel
import pt.upcacare.app.ui.theme.UpcaMuted
import pt.upcacare.app.ui.theme.UpcaPlaceholder
import pt.upcacare.app.ui.theme.UpcaTabsBackground
import pt.upcacare.app.ui.theme.UpcaTitle

// Cores retiradas da captura do Figma (partilhadas com o tema dinâmico da app)
internal val AuthBlue: Color @Composable @ReadOnlyComposable get() = UpcaBlue
internal val AuthBackground: Color @Composable @ReadOnlyComposable get() = UpcaBackground
internal val AuthAvatarBackground: Color @Composable @ReadOnlyComposable get() = UpcaBlueSoft
internal val AuthTabsBackground: Color @Composable @ReadOnlyComposable get() = UpcaTabsBackground
internal val AuthFieldBackground: Color @Composable @ReadOnlyComposable get() = UpcaFieldBackground
internal val AuthFieldBorder: Color @Composable @ReadOnlyComposable get() = UpcaBorder
internal val AuthTitleColor: Color @Composable @ReadOnlyComposable get() = UpcaTitle
internal val AuthLabelColor: Color @Composable @ReadOnlyComposable get() = UpcaLabel
internal val AuthMutedColor: Color @Composable @ReadOnlyComposable get() = UpcaMuted
internal val AuthPlaceholderColor: Color @Composable @ReadOnlyComposable get() = UpcaPlaceholder
internal val AuthErrorColor: Color @Composable @ReadOnlyComposable get() = UpcaError

// Para ficar igual ao Figma, trocar pela fonte Inter (res/font)
private val AppFont = FontFamily.Default

internal fun authTextStyle(size: Int, color: Color, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = AppFont, fontSize = size.sp, color = color, fontWeight = weight)

@Composable
internal fun AuthHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AuthBlue)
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
            Icon(
                ShieldPlusIcon,
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("UpcaCare", style = authTextStyle(15, Color.White, FontWeight.Bold))
            Text(
                "Saúde simplificada e organizada",
                style = authTextStyle(11, Color.White.copy(alpha = 0.8f))
            )
        }
    }
}

@Composable
internal fun AuthAvatar() {
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(AuthAvatarBackground, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(UserIcon, contentDescription = null, tint = AuthBlue, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun AuthTabs(
    progress: Float,
    enabled: Boolean,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val loginSelected = clampedProgress < 0.5f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(AuthTabsBackground, RoundedCornerShape(14.dp))
            .padding(4.dp)
    ) {
        val tabWidth = maxWidth / 2
        Box(
            modifier = Modifier
                .offset(x = tabWidth * clampedProgress)
                .width(tabWidth)
                .fillMaxHeight()
                .background(Color.White, RoundedCornerShape(10.dp))
        )
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .semantics { selected = loginSelected }
                    .clickable(enabled = enabled, role = Role.Tab) { onSelectPage(0) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Entrar",
                    style = authTextStyle(
                        13,
                        lerp(AuthBlue, AuthMutedColor, clampedProgress),
                        FontWeight.Medium
                    )
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .semantics { selected = !loginSelected }
                    .clickable(enabled = enabled, role = Role.Tab) { onSelectPage(1) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Criar conta",
                    style = authTextStyle(
                        13,
                        lerp(AuthMutedColor, AuthBlue, clampedProgress),
                        FontWeight.Medium
                    )
                )
            }
        }
    }
}

@Composable
internal fun AuthField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    Text(label, style = authTextStyle(12, AuthLabelColor, FontWeight.SemiBold))
    Spacer(Modifier.height(6.dp))
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = authTextStyle(13, AuthTitleColor),
        cursorBrush = SolidColor(AuthBlue),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(AuthFieldBackground, RoundedCornerShape(14.dp))
                    .border(1.5.dp, AuthFieldBorder, RoundedCornerShape(14.dp))
                    .padding(start = 16.dp, end = if (trailing == null) 16.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = authTextStyle(13, AuthPlaceholderColor))
                    }
                    innerTextField()
                }
                trailing?.invoke()
            }
        }
    )
}

@Composable
internal fun AuthPasswordField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    AuthField(
        label = label,
        placeholder = placeholder,
        value = value,
        onValueChange = onValueChange,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = if (visible) VisualTransformation.None
        else PasswordVisualTransformation(),
        trailing = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    if (visible) EyeOffIcon else EyeIcon,
                    contentDescription = if (visible) "Ocultar palavra-passe"
                    else "Mostrar palavra-passe",
                    tint = AuthPlaceholderColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    )
}

@Composable
internal fun AuthDateField(
    label: String,
    placeholder: String,
    value: String?,
    onClick: () -> Unit
) {
    Text(label, style = authTextStyle(12, AuthLabelColor, FontWeight.SemiBold))
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(AuthFieldBackground, RoundedCornerShape(14.dp))
            .border(1.5.dp, AuthFieldBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = value ?: placeholder,
            style = authTextStyle(13, if (value == null) AuthPlaceholderColor else AuthTitleColor),
            modifier = Modifier.weight(1f)
        )
        Icon(
            CalendarIcon,
            contentDescription = null,
            tint = AuthPlaceholderColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun AuthSubmitButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AuthBlue,
            contentColor = Color.White,
            disabledContainerColor = AuthBlue.copy(alpha = 0.6f),
            disabledContentColor = Color.White
        ),
        modifier = modifier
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
            Text(text, style = authTextStyle(14, Color.White, FontWeight.Medium))
            Spacer(Modifier.width(8.dp))
            Icon(ChevronRightIcon, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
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

internal val UserIcon = lineIcon(
    "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
    "M8 7a4 4 0 1 0 8 0a4 4 0 1 0-8 0"
)

internal val EyeIcon = lineIcon(
    "M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z",
    "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0"
)

internal val EyeOffIcon = lineIcon(
    "M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z",
    "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M3 3l18 18"
)

internal val CalendarIcon = lineIcon(
    "M8 2v4",
    "M16 2v4",
    "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z",
    "M3 10h18"
)

internal val ChevronRightIcon = lineIcon("M9 18l6-6-6-6")

internal val AssistantIcon = lineIcon(
    "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z",
    "M8 9h8",
    "M8 13h5"
)

// Aproximação do logótipo: substituir pelo ficheiro original quando existir
internal val ShieldPlusIcon: ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    addPath(
        pathData = addPathNodes("M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"),
        stroke = SolidColor(UpcaBrandBlue),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
    addPath(
        pathData = addPathNodes("M12 8v7M8.5 11.5h7"),
        stroke = SolidColor(UpcaBrandTeal),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round
    )
}.build()
