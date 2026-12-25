package pt.upcacare.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = LightUpcaPalette.blue,
    onPrimary = Color.White,
    primaryContainer = LightUpcaPalette.blueSoft,
    onPrimaryContainer = LightUpcaPalette.blue,
    secondary = LightUpcaPalette.label,
    onSecondary = Color.White,
    secondaryContainer = LightUpcaPalette.tabsBackground,
    onSecondaryContainer = LightUpcaPalette.title,
    tertiary = LightUpcaPalette.teal,
    onTertiary = Color.White,
    tertiaryContainer = LightUpcaPalette.tealSoft,
    onTertiaryContainer = LightUpcaPalette.teal,
    background = LightUpcaPalette.background,
    onBackground = LightUpcaPalette.title,
    surface = LightUpcaPalette.surface,
    onSurface = LightUpcaPalette.title,
    surfaceVariant = LightUpcaPalette.fieldBackground,
    onSurfaceVariant = LightUpcaPalette.muted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightUpcaPalette.background,
    surfaceContainer = LightUpcaPalette.fieldBackground,
    surfaceContainerHigh = LightUpcaPalette.tabsBackground,
    surfaceContainerHighest = LightUpcaPalette.border,
    outline = LightUpcaPalette.placeholder,
    outlineVariant = LightUpcaPalette.border,
    error = LightUpcaPalette.error,
    onError = Color.White,
    errorContainer = LightUpcaPalette.errorSoft,
    onErrorContainer = LightUpcaPalette.error
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkUpcaPalette.blue,
    onPrimary = Color(0xFF002D63),
    primaryContainer = DarkUpcaPalette.blueSoft,
    onPrimaryContainer = Color(0xFFD6E7FF),
    secondary = DarkUpcaPalette.label,
    onSecondary = Color(0xFF1E293B),
    secondaryContainer = DarkUpcaPalette.tabsBackground,
    onSecondaryContainer = DarkUpcaPalette.title,
    tertiary = DarkUpcaPalette.teal,
    onTertiary = Color(0xFF00382F),
    tertiaryContainer = DarkUpcaPalette.tealSoft,
    onTertiaryContainer = DarkUpcaPalette.teal,
    background = DarkUpcaPalette.background,
    onBackground = DarkUpcaPalette.title,
    surface = DarkUpcaPalette.surface,
    onSurface = DarkUpcaPalette.title,
    surfaceVariant = DarkUpcaPalette.fieldBackground,
    onSurfaceVariant = DarkUpcaPalette.muted,
    surfaceContainerLowest = DarkUpcaPalette.background,
    surfaceContainerLow = DarkUpcaPalette.fieldBackground,
    surfaceContainer = DarkUpcaPalette.surface,
    surfaceContainerHigh = DarkUpcaPalette.tabsBackground,
    surfaceContainerHighest = DarkUpcaPalette.border,
    outline = DarkUpcaPalette.placeholder,
    outlineVariant = DarkUpcaPalette.border,
    error = DarkUpcaPalette.error,
    onError = Color(0xFF55160C),
    errorContainer = DarkUpcaPalette.errorSoft,
    onErrorContainer = DarkUpcaPalette.error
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
    darkTheme: Boolean? = null,
    aplicarEscalaTexto: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    PreferenciasAparencia.iniciar(context)
    val config by PreferenciasAparencia.configuracao.collectAsState()
    val sistemaEscuro = isSystemInDarkTheme()
    val usarEscuro = darkTheme ?: when (config.modoTema) {
        ModoTema.SISTEMA -> sistemaEscuro
        ModoTema.CLARO -> false
        ModoTema.ESCURO -> true
    }

    val palette = if (usarEscuro) DarkUpcaPalette else LightUpcaPalette
    val colorScheme = if (usarEscuro) DarkColorScheme else LightColorScheme
    val density = LocalDensity.current
    val multiplicador = if (aplicarEscalaTexto) config.escalaTexto.multiplicador else 1.0f
    val densidadeAjustada = Density(
        density = density.density,
        fontScale = (density.fontScale * multiplicador).coerceAtMost(2.0f)
    )

    CompositionLocalProvider(
        LocalUpcaPalette provides palette,
        LocalDensity provides densidadeAjustada
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = UpcaShapes,
            content = content
        )
    }
}
