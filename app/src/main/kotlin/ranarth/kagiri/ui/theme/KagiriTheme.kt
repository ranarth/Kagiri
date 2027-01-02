package ranarth.kagiri.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ranarth.kagiri.R

val LocalKagiriColors = staticCompositionLocalOf { KagiriDarkColors }
val LocalGlassBlurMode = staticCompositionLocalOf { GlassBlurMode.AUTO }

val KagiriDisplayFontFamily = FontFamily(
    Font(R.font.red_hat_text_regular, FontWeight.Normal),
    Font(R.font.red_hat_text_medium, FontWeight.Medium),
    Font(R.font.red_hat_text_semibold, FontWeight.SemiBold),
    Font(R.font.red_hat_text_bold, FontWeight.Bold),
)

val KagiriBodyFontFamily = FontFamily(
    Font(R.font.instrument_sans_regular, FontWeight.Normal),
    Font(R.font.instrument_sans_medium, FontWeight.Medium),
    Font(R.font.instrument_sans_semibold, FontWeight.SemiBold),
    Font(R.font.instrument_sans_bold, FontWeight.Bold),
)

val KagiriMonoFontFamily = FontFamily(
    Font(R.font.spline_sans_mono_regular, FontWeight.Normal),
    Font(R.font.spline_sans_mono_medium, FontWeight.Medium),
    Font(R.font.spline_sans_mono_bold, FontWeight.Bold),
)

private fun displayStyle(weight: FontWeight, size: Int, lineHeight: Int) = TextStyle(
    fontFamily = KagiriDisplayFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

private fun bodyStyle(weight: FontWeight, size: Int, lineHeight: Int) = TextStyle(
    fontFamily = KagiriBodyFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

private val KagiriTypography = Typography(
    displayLarge = displayStyle(FontWeight.Bold, 57, 64),
    displayMedium = displayStyle(FontWeight.Bold, 45, 52),
    displaySmall = displayStyle(FontWeight.Bold, 36, 44),
    headlineLarge = displayStyle(FontWeight.Bold, 28, 34),
    headlineMedium = displayStyle(FontWeight.SemiBold, 24, 30),
    headlineSmall = displayStyle(FontWeight.SemiBold, 20, 26),
    titleLarge = displayStyle(FontWeight.SemiBold, 22, 28),
    titleMedium = displayStyle(FontWeight.SemiBold, 16, 22),
    titleSmall = displayStyle(FontWeight.Medium, 14, 20),
    bodyLarge = bodyStyle(FontWeight.Normal, 16, 24),
    bodyMedium = bodyStyle(FontWeight.Normal, 14, 20),
    bodySmall = bodyStyle(FontWeight.Normal, 12, 16),
    labelLarge = bodyStyle(FontWeight.Medium, 14, 20),
    labelMedium = bodyStyle(FontWeight.Medium, 12, 16),
    labelSmall = bodyStyle(FontWeight.Medium, 11, 16),
)

@Composable
fun KagiriTheme(
    themeMode: KagiriThemeMode = KagiriThemeMode.FROSTED_DARK,
    glassBlurMode: GlassBlurMode = GlassBlurMode.AUTO,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val kagiriColors = if (themeMode == KagiriThemeMode.FROSTED_DARK || (themeMode == KagiriThemeMode.SYSTEM && systemDark)) {
        KagiriDarkColors
    } else {
        KagiriLightColors
    }

    val colorScheme = if (kagiriColors.isDark) {
        darkColorScheme(
            primary = kagiriColors.primaryAction,
            onPrimary = kagiriColors.onPrimaryAction,
            primaryContainer = kagiriColors.secondaryContainer,
            onPrimaryContainer = kagiriColors.cyan,
            secondary = kagiriColors.cyan,
            secondaryContainer = kagiriColors.secondaryContainer,
            background = kagiriColors.backgroundDeep,
            surface = kagiriColors.backgroundMid,
            surfaceVariant = kagiriColors.contentSurfaceElevated,
            surfaceContainer = kagiriColors.contentSurface,
            surfaceContainerHigh = kagiriColors.contentSurfaceElevated,
            surfaceContainerHighest = kagiriColors.contentSurfaceElevated,
            onSurface = kagiriColors.onSurface,
            onSurfaceVariant = kagiriColors.onSurfaceVariant,
            outline = kagiriColors.glassBorder,
            error = kagiriColors.danger,
        )
    } else {
        lightColorScheme(
            primary = kagiriColors.primaryAction,
            onPrimary = kagiriColors.onPrimaryAction,
            primaryContainer = kagiriColors.selectedNavBackground,
            onPrimaryContainer = kagiriColors.selectedNavContent,
            secondary = kagiriColors.primaryAction,
            onSecondary = kagiriColors.onPrimaryAction,
            secondaryContainer = kagiriColors.selectedNavBackground,
            onSecondaryContainer = kagiriColors.selectedNavContent,
            background = kagiriColors.backgroundDeep,
            surface = kagiriColors.backgroundMid,
            onSurface = kagiriColors.onSurface,
            onSurfaceVariant = kagiriColors.onSurfaceVariant,
            error = kagiriColors.danger,
        )
    }

    CompositionLocalProvider(
        LocalKagiriColors provides kagiriColors,
        LocalGlassBlurMode provides glassBlurMode,
        LocalTextStyle provides TextStyle(fontFamily = KagiriBodyFontFamily),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KagiriTypography,
            content = content,
        )
    }
}

object KagiriThemeDefaults {
    val colors: KagiriColors
        @Composable get() = LocalKagiriColors.current
}
