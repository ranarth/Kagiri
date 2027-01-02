package ranarth.kagiri.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp

enum class KagiriThemeMode(val label: String) {
    FROSTED_DARK("iOS Liquid Glass Dark"),
    FROSTED_LIGHT("iOS Liquid Glass Light"),
    SYSTEM("System"),
}

enum class KagiriBackgroundMode(val label: String) {
    AURORA("Aurora Glow"),
    MIDNIGHT("Solid Base"),
}

enum class GlassBlurMode(val label: String) {
    AUTO("Auto"),
    ON("On"),
    OFF("Off"),
}

object KagiriDimens {
    val CardRadius = 16.dp
    val PillRadius = 999.dp
    val PageMargin = 16.dp
    val NavBarHeight = 60.dp
    val NavBarBottomPadding = 12.dp
}

@Immutable
data class KagiriColors(
    val isDark: Boolean,
    val backgroundDeep: Color,
    val backgroundMid: Color,
    val backgroundEnd: Color,
    val glassSurface: Color,
    val glassFallback: Color,
    val contentSurface: Color,
    val contentSurfaceElevated: Color,
    val glassTint: Color,
    val glassBorder: Color,
    val specularTop: Color,
    val primary: Color,
    val indigo: Color,
    val cyan: Color,
    val secondaryContainer: Color,
    val activeBorder: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val ambientGlowIndigo: Color,
    val ambientGlowCyan: Color,
    val primaryAction: Color,
    val primaryActionStart: Color,
    val onPrimaryAction: Color,
    val primaryActionDisabled: Color,
    val onPrimaryActionDisabled: Color,
    val selectedNavBackground: Color,
    val selectedNavContent: Color,
    val switchCheckedTrack: Color,
    val switchUncheckedTrack: Color,
    val switchUncheckedBorder: Color,
    val switchUncheckedThumb: Color,
) {
    fun solidInLight(darkBrush: Brush, lightColor: Color = primaryAction): Brush =
        if (isDark) darkBrush else SolidColor(lightColor)

    fun primaryActionBrush(
        darkColors: List<Color> = listOf(primaryActionStart, primary),
        enabled: Boolean = true,
        darkDisabledColors: List<Color> = listOf(glassFallback, glassFallback),
    ): Brush = if (enabled) {
        solidInLight(Brush.horizontalGradient(darkColors))
    } else {
        solidInLight(Brush.horizontalGradient(darkDisabledColors), primaryActionDisabled)
    }
}

val KagiriDarkColors = KagiriColors(
    isDark = true,
    backgroundDeep = Color(0xFF000000),
    backgroundMid = Color(0xFF0A0A0C),
    backgroundEnd = Color(0xFF000000),
    glassSurface = Color(0xFF1C1C1E).copy(alpha = 0.78f),
    glassFallback = Color(0xFF1C1C1E).copy(alpha = 0.96f),
    contentSurface = Color(0xFF1C1C1E),
    contentSurfaceElevated = Color(0xFF2C2C2E),
    glassTint = Color(0xFF1C1C1E),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.16f),
    specularTop = Color(0xFFFFFFFF).copy(alpha = 0.55f),
    primary = Color(0xFF5E5CE6),
    indigo = Color(0xFF7D7AFF),
    cyan = Color(0xFF64D2FF),
    secondaryContainer = Color(0xFF1B2A3D),
    activeBorder = Color(0xFF64D2FF).copy(alpha = 0.45f),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF98989F),
    success = Color(0xFF30D158),
    warning = Color(0xFFFF9F0A),
    danger = Color(0xFFFF453A),
    ambientGlowIndigo = Color.Transparent,
    ambientGlowCyan = Color.Transparent,
    primaryAction = Color(0xFF0A84FF),
    primaryActionStart = Color(0xFF0A84FF),
    onPrimaryAction = Color(0xFFFFFFFF),
    primaryActionDisabled = Color(0xFF2C2C2E),
    onPrimaryActionDisabled = Color(0xFF636366),
    selectedNavBackground = Color(0xFF2C2C2E),
    selectedNavContent = Color(0xFF64D2FF),
    switchCheckedTrack = Color(0xFF0A84FF),
    switchUncheckedTrack = Color(0xFF39393D),
    switchUncheckedBorder = Color(0xFFFFFFFF).copy(alpha = 0.14f),
    switchUncheckedThumb = Color(0xFFFFFFFF),
)

val KagiriLightColors = KagiriColors(
    isDark = false,
    backgroundDeep = Color(0xFFDCE6F2),
    backgroundMid = Color(0xFFE8E2F4),
    backgroundEnd = Color(0xFFF2E6EA),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.24f),
    glassFallback = Color(0xFFF4F7FC).copy(alpha = 0.68f),
    contentSurface = Color(0xFFFFFFFF).copy(alpha = 0.24f),
    contentSurfaceElevated = Color(0xFFFFFFFF).copy(alpha = 0.38f),
    glassTint = Color(0xFFFFFFFF),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.65f),
    specularTop = Color(0xFFFFFFFF).copy(alpha = 0.90f),
    primary = Color(0xFF3B6FD8),
    indigo = Color(0xFF6B5CE7),
    cyan = Color(0xFF00A8D6),
    secondaryContainer = Color(0xFFCDE9F4),
    activeBorder = Color(0xFF00A8D6).copy(alpha = 0.35f),
    onSurface = Color(0xFF18202C),
    onSurfaceVariant = Color(0xFF4F5B6B),
    success = Color(0xFF10A37F),
    warning = Color(0xFFD98200),
    danger = Color(0xFFD63858),
    ambientGlowIndigo = Color(0xFF7C5CFF).copy(alpha = 0.20f),
    ambientGlowCyan = Color(0xFF00D2FF).copy(alpha = 0.20f),
    primaryAction = Color(0xFF2F66C5),
    primaryActionStart = Color(0xFF2F66C5),
    onPrimaryAction = Color(0xFFFFFFFF),
    primaryActionDisabled = Color(0xFFD8E0EC),
    onPrimaryActionDisabled = Color(0xFF4E5E73),
    selectedNavBackground = Color(0xFFDCE9FB),
    selectedNavContent = Color(0xFF245FC4),
    switchCheckedTrack = Color(0xFF2F66C5),
    switchUncheckedTrack = Color(0xFFD3DCE8),
    switchUncheckedBorder = Color(0xFF8FA3BC),
    switchUncheckedThumb = Color(0xFF4E5E73),
)
