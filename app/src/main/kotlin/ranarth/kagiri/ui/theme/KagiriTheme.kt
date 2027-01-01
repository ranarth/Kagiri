package ranarth.kagiri.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalKagiriColors = staticCompositionLocalOf { KagiriDarkColors }
val LocalGlassBlurMode = staticCompositionLocalOf { GlassBlurMode.AUTO }

private val KagiriTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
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
            primary = kagiriColors.primary,
            secondary = kagiriColors.cyan,
            secondaryContainer = kagiriColors.secondaryContainer,
            background = kagiriColors.backgroundDeep,
            surface = kagiriColors.backgroundMid,
            onSurface = kagiriColors.onSurface,
            onSurfaceVariant = kagiriColors.onSurfaceVariant,
            error = kagiriColors.danger,
        )
    } else {
        lightColorScheme(
            primary = kagiriColors.primary,
            secondary = kagiriColors.cyan,
            secondaryContainer = kagiriColors.secondaryContainer,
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
