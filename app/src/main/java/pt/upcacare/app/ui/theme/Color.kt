package pt.upcacare.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Cores fixas da marca (para ícones vetoriais e cabeçalhos que não dependem de composição)
val UpcaBrandBlue = Color(0xFF0057B8)
val UpcaBrandBlueDark = Color(0xFF00438F)
val UpcaBrandTeal = Color(0xFF00A88F)

@Immutable
data class UpcaPalette(
    val blue: Color,
    val blueDark: Color,
    val blueSoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val background: Color,
    val surface: Color,
    val tabsBackground: Color,
    val fieldBackground: Color,
    val border: Color,
    val title: Color,
    val label: Color,
    val muted: Color,
    val placeholder: Color,
    val error: Color,
    val errorSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color
)

val LightUpcaPalette = UpcaPalette(
    blue = UpcaBrandBlue,
    blueDark = UpcaBrandBlueDark,
    blueSoft = Color(0xFFE8F0FB),
    teal = UpcaBrandTeal,
    tealSoft = Color(0xFFE6F6F3),
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    tabsBackground = Color(0xFFF3F4F6),
    fieldBackground = Color(0xFFF9FAFB),
    border = Color(0xFFE5E7EB),
    title = Color(0xFF101828),
    label = Color(0xFF364153),
    muted = Color(0xFF6A7282),
    placeholder = Color(0xFF99A1AF),
    error = Color(0xFFD92D20),
    errorSoft = Color(0xFFFEF3F2),
    success = Color(0xFF059669),
    successSoft = Color(0xFFECFDF5),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3C7)
)

val DarkUpcaPalette = UpcaPalette(
    blue = Color(0xFF5FA3F5),
    blueDark = Color(0xFF1E3A5F),
    blueSoft = Color(0xFF172B45),
    teal = Color(0xFF4CD4BE),
    tealSoft = Color(0xFF123632),
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    tabsBackground = Color(0xFF273449),
    fieldBackground = Color(0xFF162032),
    border = Color(0xFF334155),
    title = Color(0xFFF1F5F9),
    label = Color(0xFFCBD5E1),
    muted = Color(0xFF94A3B8),
    placeholder = Color(0xFF64748B),
    error = Color(0xFFF97066),
    errorSoft = Color(0xFF3B1A1A),
    success = Color(0xFF34D399),
    successSoft = Color(0xFF103329),
    warning = Color(0xFFFBBF24),
    warningSoft = Color(0xFF3A2910)
)

val LocalUpcaPalette = staticCompositionLocalOf { LightUpcaPalette }

val UpcaBlue: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.blue
val UpcaBlueDark: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.blueDark
val UpcaBlueSoft: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.blueSoft
val UpcaTeal: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.teal
val UpcaTealSoft: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.tealSoft

val UpcaBackground: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.background
val UpcaSurface: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.surface
val UpcaTabsBackground: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.tabsBackground
val UpcaFieldBackground: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.fieldBackground
val UpcaBorder: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.border

val UpcaTitle: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.title
val UpcaLabel: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.label
val UpcaMuted: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.muted
val UpcaPlaceholder: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.placeholder

val UpcaError: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.error
val UpcaErrorSoft: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.errorSoft
val UpcaSuccess: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.success
val UpcaSuccessSoft: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.successSoft
val UpcaWarning: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.warning
val UpcaWarningSoft: Color @Composable @ReadOnlyComposable get() = LocalUpcaPalette.current.warningSoft
