package ranarth.kagiri.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Exactly two themes planned (no Material You dynamic color).
 */
enum class KagiriThemeMode(val label: String) {
    FROSTED_DARK("iOS Frosted Glass Dark"),
    FROSTED_LIGHT("iOS Frosted Glass Light"),
}

/**
 * Independent background style state.
 */
enum class KagiriBackgroundMode(val label: String) {
    AURORA("Aurora Glow"),
    MIDNIGHT("Solid Base"),
}

/**
 * Glass blur mode controlling backdrop blur vs near-opaque fallback surface.
 */
enum class GlassBlurMode(val label: String) {
    AUTO("Auto"),
    ON("On"),
    OFF("Off"),
}

object KagiriDimens {
    val CardRadius = 24.dp
    val PillRadius = 16.dp
    val PageMargin = 16.dp
    val NavBarHeight = 68.dp
    val NavBarBottomPadding = 16.dp
}

@Immutable
data class KagiriColors(
    val isDark: Boolean,
    val backgroundDeep: Color,
    val backgroundMid: Color,
    val backgroundEnd: Color,
    val glassSurface: Color,
    val glassFallback: Color,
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
)

/**
 * Authoritative dark palette from the Kagiri Stitch design, with tuned 55% glass alpha
 * and stronger ambient indigo/cyan glows.
 */
val KagiriDarkColors = KagiriColors(
    isDark = true,
    backgroundDeep = Color(0xFF0A0E1B),
    backgroundMid = Color(0xFF111629),
    backgroundEnd = Color(0xFF0E1324),
    glassSurface = Color(0xFF1A2038).copy(alpha = 0.55f),
    glassFallback = Color(0xFF111629).copy(alpha = 0.92f),
    glassBorder = Color(0xFFFFFFFF).copy(alpha = 0.10f),
    specularTop = Color(0xFFFFFFFF).copy(alpha = 0.28f),
    primary = Color(0xFF5845E8),
    indigo = Color(0xFF7C5CFF),
    cyan = Color(0xFF00D2FF),
    secondaryContainer = Color(0xFF004E60),
    activeBorder = Color(0xFF00D2FF).copy(alpha = 0.30f),
    onSurface = Color(0xFFF5F7FF),
    onSurfaceVariant = Color(0xFF9AA5C4),
    success = Color(0xFF2EE6A6),
    warning = Color(0xFFFFB547),
    danger = Color(0xFFFF5C7A),
    ambientGlowIndigo = Color(0xFF7C5CFF).copy(alpha = 0.28f),
    ambientGlowCyan = Color(0xFF00D2FF).copy(alpha = 0.22f),
)

/**
 * Light palette derived from Yomika iOS Frosted Glass accents blended with Kagiri indigo/cyan.
 */
val KagiriLightColors = KagiriColors(
    isDark = false,
    backgroundDeep = Color(0xFFDCE6F2),
    backgroundMid = Color(0xFFE8E2F4),
    backgroundEnd = Color(0xFFF2E6EA),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.58f),
    glassFallback = Color(0xFFF4F7FC).copy(alpha = 0.92f),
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
    ambientGlowIndigo = Color(0xFF7C5CFF).copy(alpha = 0.16f),
    ambientGlowCyan = Color(0xFF00D2FF).copy(alpha = 0.16f),
)
