package pt.upcacare.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = UpcaBlue,
    onPrimary = Color.White,
    primaryContainer = UpcaBlueSoft,
    onPrimaryContainer = UpcaBlue,
    secondary = UpcaLabel,
    onSecondary = Color.White,
    secondaryContainer = UpcaTabsBackground,
    onSecondaryContainer = UpcaTitle,
    tertiary = UpcaTeal,
    onTertiary = Color.White,
    tertiaryContainer = UpcaTealSoft,
    onTertiaryContainer = UpcaTeal,
    background = UpcaBackground,
    onBackground = UpcaTitle,
    surface = UpcaSurface,
    onSurface = UpcaTitle,
    surfaceVariant = UpcaFieldBackground,
    onSurfaceVariant = UpcaMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = UpcaBackground,
    surfaceContainer = UpcaFieldBackground,
    surfaceContainerHigh = UpcaTabsBackground,
    surfaceContainerHighest = UpcaBorder,
    outline = UpcaPlaceholder,
    outlineVariant = UpcaBorder,
    error = UpcaError,
    onError = Color.White,
    errorContainer = UpcaErrorSoft,
    onErrorContainer = UpcaError
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5FA3F5),
    onPrimary = Color(0xFF002D63),
    primaryContainer = Color(0xFF0E3A6D),
    onPrimaryContainer = UpcaBlueSoft,
    secondary = Color(0xFFB8C4D4),
    onSecondary = Color(0xFF1E293B),
    tertiary = Color(0xFF4CD4BE),
    onTertiary = Color(0xFF00382F),
    background = Color(0xFF0F172A),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF1E293B),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF273449),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF334155),
    error = Color(0xFFF97066),
    onError = Color(0xFF55160C)
)

private val UpcaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun UpcaCareTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = UpcaShapes,
        content = content
    )
}
