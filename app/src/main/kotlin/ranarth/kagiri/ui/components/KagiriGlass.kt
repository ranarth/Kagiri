package ranarth.kagiri.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalGlassBlurMode
import ranarth.kagiri.ui.theme.LocalKagiriColors

/**
 * Full-screen ambient background with closer, tuned indigo and cyan glows behind glass cards.
 */
@Composable
fun KagiriAmbientBackdrop(
    backgroundMode: KagiriBackgroundMode = KagiriBackgroundMode.AURORA,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.backgroundDeep,
                        colors.backgroundMid,
                        colors.backgroundEnd,
                    ),
                ),
            ),
    ) {
        if (backgroundMode == KagiriBackgroundMode.AURORA) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.ambientGlowIndigo, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.16f),
                        radius = size.width * 0.85f,
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.18f, size.height * 0.16f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.ambientGlowCyan, Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.34f),
                        radius = size.width * 0.72f,
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.86f, size.height * 0.34f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.ambientGlowIndigo.copy(alpha = colors.ambientGlowIndigo.alpha * 0.7f), Color.Transparent),
                        center = Offset(size.width * 0.48f, size.height * 0.82f),
                        radius = size.width * 0.80f,
                    ),
                    radius = size.width * 0.80f,
                    center = Offset(size.width * 0.48f, size.height * 0.82f),
                )
            }
        }
        content()
    }
}

/**
 * Kagiri's single frosted-glass surface wrapper so backdrop-blur engines (e.g. Haze) can be
 * swapped in one place without touching feature screens.
 *
 * Uses specular top hairline, vertical tint gradient, and animated fallback when blur is Off
 * or battery saver is active under Auto mode.
 */
@Composable
fun KagiriGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(KagiriDimens.CardRadius),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    borderWidth: Dp = 0.75.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalKagiriColors.current
    val blurMode = LocalGlassBlurMode.current
    val context = LocalContext.current
    val isBatterySaver = remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }

    val useGlass = when (blurMode) {
        GlassBlurMode.ON -> true
        GlassBlurMode.OFF -> false
        GlassBlurMode.AUTO -> !isBatterySaver
    }

    val baseTint by animateColorAsState(
        targetValue = if (useGlass) colors.glassSurface else colors.glassFallback,
        animationSpec = tween(durationMillis = 220),
        label = "glassTint",
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        baseTint.copy(alpha = (baseTint.alpha + 0.08f).coerceAtMost(0.95f)),
                        baseTint,
                    ),
                ),
            )
            .border(
                width = borderWidth,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        colors.specularTop,
                        colors.glassBorder,
                        colors.glassBorder.copy(alpha = colors.glassBorder.alpha * 0.5f),
                    ),
                ),
                shape = shape,
            )
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Active gradient button (secondary-container to primary with cyan 30% border).
 */
@Composable
fun KagiriPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(KagiriDimens.PillRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = if (enabled) {
                        listOf(colors.secondaryContainer, colors.primary)
                    } else {
                        listOf(colors.glassFallback, colors.glassFallback)
                    },
                ),
            )
            .border(1.dp, if (enabled) colors.activeBorder else colors.glassBorder, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun KagiriSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(KagiriDimens.PillRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.glassSurface)
            .border(1.dp, colors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
