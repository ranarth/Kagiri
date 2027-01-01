package ranarth.kagiri.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors

/**
 * Manga reader overlay shell:
 * - Bottom dock has 2 buttons only: Translation (hidden in lite flavor) and Settings
 * - Floating Up/Down navigation (manga only): Down stops exactly at the active chapter bottom
 * - Settings sheet uses Double tap (Zoom / Nothing), no deprecated Display section
 */
@Composable
fun MangaReaderScreen(
    chapterTitle: String,
    onBack: () -> Unit,
    onSessionEnd: (Int) -> Unit = {},
) {
    ReadingSessionTimer(onSessionEnd)
    val colors = LocalKagiriColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val totalPages = 8

    var showOverlay by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTranslationSheet by remember { mutableStateOf(false) }
    var floatingNavEnabled by remember { mutableStateOf(true) }
    var readingMode by remember { mutableStateOf("Webtoon") }
    var doubleTapAction by remember { mutableStateOf("Zoom") }
    var margins by remember { mutableStateOf("None") }
    var pageCounterEnabled by remember { mutableStateOf(true) }
    var brightness by remember { mutableFloatStateOf(1f) }
    var colorFilter by remember { mutableStateOf("None") }
    var fullscreen by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060811)),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .clickable { showOverlay = !showOverlay },
            verticalArrangement = Arrangement.spacedBy(if (margins == "None") 0.dp else 12.dp),
            contentPadding = PaddingValues(
                horizontal = when (margins) {
                    "Small" -> 8.dp
                    "Medium" -> 16.dp
                    "Large" -> 28.dp
                    else -> 0.dp
                },
            ),
        ) {
            items(totalPages) { idx ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .background(
                            if (idx % 2 == 0) Color(0xFF141A2E) else Color(0xFF101526),
                        )
                        .border(0.5.dp, colors.glassBorder),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Page ${idx + 1} / $totalPages",
                        color = colors.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Floating Up/Down navigation (manga only). Down stops strictly at bottom of active chapter.
        if (floatingNavEnabled) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                        .border(0.75.dp, colors.glassBorder, CircleShape)
                        .clickable {
                            scope.launch { listState.animateScrollToItem(0, 0) }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(KagiriIcons.ArrowUp, contentDescription = "Scroll to top", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                        .border(0.75.dp, colors.glassBorder, CircleShape)
                        .clickable {
                            scope.launch {
                                val lastIndex = (totalPages - 1).coerceAtLeast(0)
                                listState.scrollToItem(lastIndex, Int.MAX_VALUE)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(KagiriIcons.ArrowDown, contentDescription = "Scroll to chapter bottom", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                }
            }
        }

        if (pageCounterEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, bottom = if (showOverlay) 100.dp else 18.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x990A0E1B))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${(listState.firstVisibleItemIndex + 1).coerceAtMost(totalPages)} / $totalPages",
                    color = Color(0xFFF5F7FF),
                    fontSize = 11.sp,
                )
            }
        }

        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        KagiriIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.onSurface,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(onClick = onBack),
                    )
                    Text(
                        text = chapterTitle,
                        color = colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(KagiriIcons.Download, contentDescription = "Download chapter", tint = colors.cyan, modifier = Modifier.size(20.dp))
                    Icon(KagiriIcons.Globe, contentDescription = "Open in browser", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Bottom dock: two buttons only — Translation (hidden in lite) and Settings
        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (BuildConfig.HAS_KAGIRI_VISION) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showTranslationSheet = true; showSettingsSheet = false }
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(KagiriIcons.Translate, contentDescription = "Translation", tint = colors.cyan, modifier = Modifier.size(20.dp))
                            Text("Translation", color = colors.onSurface, fontSize = 11.sp)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showSettingsSheet = true; showTranslationSheet = false }
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(KagiriIcons.Settings, contentDescription = "Settings", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                        Text("Settings", color = colors.onSurface, fontSize = 11.sp)
                    }
                }
            }
        }

        if (showSettingsSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable { showSettingsSheet = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                KagiriGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clickable(enabled = false) {},
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Reader Settings", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        SettingChoiceRow("Reading mode", listOf("Paged", "Webtoon"), readingMode) { readingMode = it }
                        SettingChoiceRow("Double tap", listOf("Zoom", "Nothing"), doubleTapAction) { doubleTapAction = it }
                        SettingChoiceRow("Margins", listOf("None", "Small", "Medium", "Large"), margins) { margins = it }
                        SettingToggleRow("Page counter", pageCounterEnabled) { pageCounterEnabled = it }
                        SettingToggleRow("Floating Navigation", floatingNavEnabled) { floatingNavEnabled = it }
                        SettingChoiceRow("Color filter", listOf("None", "Grayscale", "Sepia", "Invert"), colorFilter) { colorFilter = it }
                        Column {
                            Text("Brightness ${(brightness * 100).toInt()}%", color = colors.onSurfaceVariant, fontSize = 12.sp)
                            Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0.2f..1f)
                        }
                        SettingToggleRow("Fullscreen", fullscreen) { fullscreen = it }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KagiriSecondaryButton(
                                text = "Reset",
                                onClick = {
                                    readingMode = "Webtoon"
                                    doubleTapAction = "Zoom"
                                    margins = "None"
                                    pageCounterEnabled = true
                                    floatingNavEnabled = true
                                    brightness = 1f
                                    colorFilter = "None"
                                    fullscreen = true
                                },
                                modifier = Modifier.weight(1f),
                            )
                            KagiriPrimaryButton(
                                text = "Save",
                                onClick = { showSettingsSheet = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        if (showTranslationSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable { showTranslationSheet = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                KagiriGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clickable(enabled = false) {},
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Kagiri Vision Translation", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("Provider: Google Translate (gtx) · Pages ahead: 2", color = colors.onSurfaceVariant, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KagiriSecondaryButton(text = "Retranslate Page", onClick = { showTranslationSheet = false }, modifier = Modifier.weight(1f))
                            KagiriPrimaryButton(text = "Close", onClick = { showTranslationSheet = false }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Light Novel reader overlay shell:
 * - Five dock buttons: TOC, TTS, Translation, Aa Style, Settings
 * - Chapter progress bar default OFF
 * - No floating Up/Down navigation (manga only)
 */
@Composable
fun NovelReaderScreen(
    chapterTitle: String,
    onBack: () -> Unit,
    onSessionEnd: (Int) -> Unit = {},
) {
    ReadingSessionTimer(onSessionEnd)
    val colors = LocalKagiriColors.current
    var showOverlay by remember { mutableStateOf(true) }
    var progressBarEnabled by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundDeep)
            .clickable { showOverlay = !showOverlay },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp),
            contentPadding = PaddingValues(top = 76.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(chapterTitle, color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            items(6) {
                Text(
                    text = "Rain tapped steadily against the domed skylights of the observatory while the radio dial drifted quietly between frequencies. Every line recorded in the logbook hinted at another clear dawn waiting beyond the clouds.",
                    color = colors.onSurface.copy(alpha = 0.88f),
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                )
            }
        }

        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        KagiriIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.onSurface,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(onClick = onBack),
                    )
                    Text(chapterTitle, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
            }
        }

        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = KagiriDimens.PageMargin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (progressBarEnabled) {
                    KagiriGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Column {
                            Text("Chapter progress", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.glassBorder),
                            )
                        }
                    }
                }
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        listOf("TOC", "TTS", "Translate", "Aa Style").forEach { label ->
                            Text(label, color = colors.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            text = if (progressBarEnabled) "Bar: On" else "Settings",
                            color = colors.cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { progressBarEnabled = !progressBarEnabled },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingChoiceRow(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, color = colors.onSurfaceVariant, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                FilterPill(label = option, selected = option == selected, onClick = { onSelect(option) })
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = colors.onSurface, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReadingSessionTimer(onSessionEnd: (Int) -> Unit) {
    val currentOnSessionEnd by rememberUpdatedState(onSessionEnd)
    DisposableEffect(Unit) {
        val startedAt = SystemClock.elapsedRealtime()
        onDispose {
            val minutes = ((SystemClock.elapsedRealtime() - startedAt) / 60_000L).toInt()
            if (minutes > 0) currentOnSessionEnd(minutes)
        }
    }
}
