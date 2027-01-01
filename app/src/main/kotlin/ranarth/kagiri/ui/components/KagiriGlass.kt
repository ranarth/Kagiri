package ranarth.kagiri.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import android.os.PowerManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalGlassBlurMode
import ranarth.kagiri.ui.theme.LocalKagiriColors
import java.io.File
import android.graphics.BitmapFactory

enum class KagiriBlurSource { AMBIENT, CONTENT }

val LocalKagiriAmbientHazeState = compositionLocalOf<HazeState?> { null }
val LocalKagiriContentHazeState = compositionLocalOf<HazeState?> { null }

@Composable
fun KagiriAmbientBackdrop(
    backgroundMode: KagiriBackgroundMode = KagiriBackgroundMode.AURORA,
    customBackgroundPath: String = "",
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val customBitmap = remember(customBackgroundPath) {
        customBackgroundPath.takeIf { it.isNotBlank() }
            ?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    }
    val colors = LocalKagiriColors.current
    val ambientHazeState = rememberHazeState()
    val contentHazeState = rememberHazeState()
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(ambientHazeState)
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
            if (customBitmap != null) {
                Image(
                    bitmap = customBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.backgroundDeep.copy(alpha = 0.45f)),
                )
            } else if (backgroundMode == KagiriBackgroundMode.AURORA) {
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
        }
        CompositionLocalProvider(
            LocalKagiriAmbientHazeState provides ambientHazeState,
            LocalKagiriContentHazeState provides contentHazeState,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                content = content,
            )
        }
    }
}

@Composable
fun KagiriContentHazeSource(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val contentHazeState = LocalKagiriContentHazeState.current
    Box(
        modifier = modifier.then(
            if (contentHazeState != null) Modifier.hazeSource(contentHazeState) else Modifier,
        ),
        content = content,
    )
}

@Composable
fun KagiriGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(KagiriDimens.CardRadius),
    contentPadding: PaddingValues = PaddingValues(14.dp),
    borderWidth: Dp = 0.75.dp,
    blurSource: KagiriBlurSource = KagiriBlurSource.AMBIENT,
    hazeState: HazeState? = null,
    blurRadius: Dp = 20.dp,
    tintAlpha: Float = 0.42f,
    frostingAlphaFactor: Float = 0.55f,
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

    val resolvedHazeState = hazeState ?: when (blurSource) {
        KagiriBlurSource.AMBIENT -> LocalKagiriAmbientHazeState.current
        KagiriBlurSource.CONTENT -> LocalKagiriContentHazeState.current
    }
    val glassModifier = if (useGlass && resolvedHazeState != null) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(resolvedHazeState),
            style = HazeBlurStyle {
                blurRadius(blurRadius)
                backgroundColor(colors.backgroundDeep)
                colorEffects(
                    listOf(HazeColorEffect.tint(colors.glassSurface.copy(alpha = tintAlpha))),
                )
                noiseFactor(0f)
            },
        )
    } else {
        Modifier.background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    baseTint.copy(alpha = (baseTint.alpha + 0.08f).coerceAtMost(0.95f)),
                    baseTint,
                ),
            ),
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .then(glassModifier)
            .then(
                if (useGlass) {
                    Modifier.background(
                        colors.glassSurface.copy(
                            alpha = (tintAlpha * frostingAlphaFactor).coerceIn(0f, 0.92f),
                        ),
                    )
                } else {
                    Modifier
                },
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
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

class KagiriOverlayHostState {
    var content by androidx.compose.runtime.mutableStateOf<(@Composable () -> Unit)?>(null)
        internal set
}

val LocalKagiriOverlayHost = compositionLocalOf<KagiriOverlayHostState?> { null }

@Composable
fun KagiriOverlayHost(state: KagiriOverlayHostState, modifier: Modifier = Modifier) {
    val content = state.content ?: return
    Box(modifier = modifier.zIndex(10f).fillMaxSize()) { content() }
}

@Composable
fun KagiriInWindowOverlay(content: @Composable () -> Unit) {
    val host = LocalKagiriOverlayHost.current
    if (host == null) {
        content()
        return
    }
    androidx.compose.runtime.DisposableEffect(host, content) {
        host.content = content
        onDispose {
            if (host.content === content) host.content = null
        }
    }
}

@Composable
fun KagiriGlassDialogOverlay(
    onDismiss: () -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    maxWidth: androidx.compose.ui.unit.Dp? = null,
    content: @Composable () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    KagiriInWindowOverlay {
        Box(
            modifier = Modifier
                .zIndex(10f)
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember {
                        androidx.compose.foundation.interaction.MutableInteractionSource()
                    },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = horizontalPadding),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .then(if (maxWidth != null) Modifier.widthIn(max = maxWidth) else Modifier)
                    .clickable(
                    interactionSource = remember {
                        androidx.compose.foundation.interaction.MutableInteractionSource()
                    },
                    indication = null,
                    onClick = {},
                ),
            ) {
                content()
            }
        }
    }
}

@Composable
fun KagiriGlassBottomSheetOverlay(
    onDismiss: () -> Unit,
    hazeState: HazeState? = null,
    bottomPadding: androidx.compose.ui.unit.Dp = 16.dp,
    cornerRadius: androidx.compose.ui.unit.Dp = 24.dp,
    content: @Composable () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    KagiriInWindowOverlay {
        Box(
            modifier = Modifier
                .zIndex(10f)
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember {
                        androidx.compose.foundation.interaction.MutableInteractionSource()
                    },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = bottomPadding),
                contentAlignment = Alignment.BottomCenter,
            ) {
                KagiriGlassSurface(
                    modifier = Modifier
                        .widthIn(max = 362.dp)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember {
                                androidx.compose.foundation.interaction.MutableInteractionSource()
                            },
                            indication = null,
                            onClick = {},
                        ),
                    shape = RoundedCornerShape(cornerRadius),
                    contentPadding = PaddingValues(0.dp),
                    borderWidth = 1.dp,
                    blurSource = KagiriBlurSource.CONTENT,
                    hazeState = hazeState,
                    blurRadius = 32.dp,
                    tintAlpha = 0.62f,
                    frostingAlphaFactor = 0.85f,
                ) {
                    content()
                }
            }
        }
    }
}
