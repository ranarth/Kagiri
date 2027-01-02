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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.draw.shadow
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
                    if (colors.isDark) {
                        Brush.verticalGradient(listOf(Color.Black, Color.Black))
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.backgroundDeep,
                                colors.backgroundMid,
                                colors.backgroundEnd,
                            ),
                        )
                    },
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
                        .background(colors.backgroundDeep.copy(alpha = if (colors.isDark) 0.62f else 0.45f)),
                )
            } else if (!colors.isDark && backgroundMode == KagiriBackgroundMode.AURORA) {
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
                backgroundColor(if (colors.isDark) colors.backgroundDeep else Color.Transparent)
                colorEffects(
                    listOf(
                        HazeColorEffect.tint(
                            if (colors.isDark) {
                                colors.glassTint.copy(alpha = (tintAlpha * 0.55f).coerceIn(0f, 0.85f))
                            } else {
                                // Light Liquid Glass: clear glass, not milky white.
                                // Only a third of the caller's budget becomes white
                                // tint (sheet 0.66 -> ~0.22), so the blurred page
                                // behind stays clearly visible through the sheet.
                                colors.glassTint.copy(alpha = (tintAlpha * 0.34f).coerceIn(0f, 0.24f))
                            },
                        ),
                    ),
                )
                noiseFactor(0f)
            },
        )
    } else {
        Modifier.background(
            brush = Brush.verticalGradient(
                colors = if (colors.isDark) {
                    listOf(
                        colors.contentSurfaceElevated.copy(alpha = 0.97f),
                        colors.contentSurface.copy(alpha = 0.97f),
                    )
                } else {
                    // Blur-off fallback still lets some content tint through
                    // instead of reading as a solid milky slab.
                    listOf(
                        baseTint.copy(alpha = 0.62f),
                        baseTint.copy(alpha = 0.46f),
                    )
                },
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
                        if (colors.isDark) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.10f),
                                    Color.White.copy(alpha = 0.03f),
                                    Color.Transparent,
                                ),
                            )
                        } else {
                            // Light Liquid Glass sheen: bright specular wash at
                            // the top edge fading down the sheet, giving the
                            // clear tint a glass surface without milkiness.
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(
                                        alpha = (0.32f * frostingAlphaFactor).coerceIn(0f, 0.32f),
                                    ),
                                    Color.White.copy(alpha = 0.10f),
                                    Color.White.copy(alpha = 0.03f),
                                ),
                            )
                        },
                    )
                } else {
                    Modifier
                },
            )
            .border(
                width = borderWidth,
                brush = Brush.verticalGradient(
                    colors = if (colors.isDark) {
                        listOf(
                            colors.specularTop,
                            Color.White.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.16f),
                        )
                    } else {
                        // Specular rim: bright top edge, slate sides so the
                        // outline survives a light page, bright bottom edge
                        // like light refracting through the glass lip.
                        listOf(
                            colors.specularTop,
                            Color.White.copy(alpha = 0.55f),
                            colors.onSurface.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.60f),
                        )
                    },
                ),
                shape = shape,
            )
            .padding(contentPadding),
        content = content,
    )
}


@Composable
fun KagiriGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    selected: Boolean = false,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                when {
                    selected -> colors.primaryAction
                    colors.isDark -> Color.White.copy(alpha = 0.10f)
                    else -> Color.White.copy(alpha = 0.28f)
                },
            )
            .border(
                0.75.dp,
                when {
                    selected -> colors.primaryAction
                    colors.isDark -> Color.White.copy(alpha = 0.22f)
                    else -> colors.onSurface.copy(alpha = 0.18f)
                },
                CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (selected) colors.onPrimaryAction else colors.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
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
            .background(colors.primaryActionBrush(enabled = enabled))
            .then(
                if (colors.isDark && enabled) {
                    Modifier.background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        ),
                    )
                } else {
                    Modifier
                },
            )
            .border(
                1.dp,
                if (colors.isDark && enabled) {
                    Color.White.copy(alpha = 0.35f)
                } else if (enabled) {
                    colors.activeBorder
                } else {
                    colors.glassBorder
                },
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) colors.onPrimaryAction else colors.onPrimaryActionDisabled,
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
            .shadow(
                elevation = if (colors.isDark) 6.dp else 4.dp,
                shape = shape,
                ambientColor = if (colors.isDark) {
                    Color.Black.copy(alpha = 0.55f)
                } else {
                    colors.onSurface.copy(alpha = 0.28f)
                },
                spotColor = if (colors.isDark) {
                    Color.Black.copy(alpha = 0.55f)
                } else {
                    colors.onSurface.copy(alpha = 0.28f)
                },
            )
            .clip(shape)
            .background(
                if (colors.isDark) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.20f),
                            Color.White.copy(alpha = 0.11f),
                        ),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            colors.secondaryContainer.copy(alpha = 0.72f),
                            colors.primaryAction.copy(alpha = 0.16f),
                        ),
                    )
                },
            )
            .border(
                1.dp,
                if (colors.isDark) {
                    Color.White.copy(alpha = 0.40f)
                } else {
                    colors.primaryAction.copy(alpha = 0.48f)
                },
                shape,
            )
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
    var contents by androidx.compose.runtime.mutableStateOf<
        List<Pair<Any, @Composable () -> Unit>>,
    >(emptyList())
        private set

    internal fun upsert(key: Any, content: @Composable () -> Unit) {
        val index = contents.indexOfFirst { it.first === key }
        if (index >= 0 && contents[index].second === content) return
        contents = if (index >= 0) {
            contents.toMutableList().also { it[index] = key to content }
        } else {
            contents + (key to content)
        }
    }

    internal fun remove(key: Any) {
        contents = contents.filterNot { it.first === key }
    }
}

val LocalKagiriOverlayHost = compositionLocalOf<KagiriOverlayHostState?> { null }

@Composable
fun KagiriOverlayHost(state: KagiriOverlayHostState, modifier: Modifier = Modifier) {
    if (state.contents.isEmpty()) return
    Box(modifier = modifier.zIndex(10f).fillMaxSize()) {
        state.contents.forEach { (_, content) -> content() }
    }
}

@Composable
fun KagiriInWindowOverlay(content: @Composable () -> Unit) {
    val host = LocalKagiriOverlayHost.current
    if (host == null) {
        content()
        return
    }
    val key = androidx.compose.runtime.remember { Any() }
    androidx.compose.runtime.SideEffect { host.upsert(key, content) }
    androidx.compose.runtime.DisposableEffect(host, key) {
        onDispose { host.remove(key) }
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
    val colors = LocalKagiriColors.current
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
                    tintAlpha = if (colors.isDark) 0.88f else 0.58f,
                    frostingAlphaFactor = 0.85f,
                ) {
                    content()
                }
            }
        }
    }
}
