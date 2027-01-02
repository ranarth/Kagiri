package ranarth.kagiri.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset as ComposeOffset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.request.maxBitmapSize
import coil3.size.Dimension
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.KagiriApplication
import ranarth.kagiri.core.DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.MAX_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.MIN_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.normalizeAutoscrollSpeedDpPerSec
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.autoscrollDeltaPx
import java.io.File
import ranarth.kagiri.core.NovelBlock
import ranarth.kagiri.core.NovelMoreSettings
import ranarth.kagiri.core.NovelStyleSettings
import ranarth.kagiri.core.NovelTextKind
import ranarth.kagiri.core.NovelTranslationOverride
import ranarth.kagiri.core.novelTranslationDisplayOrder
import ranarth.kagiri.core.MangaOcrLanguageCodes
import ranarth.kagiri.core.NovelTtsSettings
import ranarth.kagiri.core.TranslationLanguages
import ranarth.kagiri.core.TranslationProviderOptions
import ranarth.kagiri.core.normalizeMangaOcrLanguages
import ranarth.kagiri.core.orderChapters
import ranarth.kagiri.core.translationLanguageName
import ranarth.kagiri.core.updatedRecentLanguagePairs
import ranarth.kagiri.core.translationProviderLabel
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.models.ModelInstallState
import ranarth.kagiri.models.ModelManager
import ranarth.kagiri.models.ModelPackageStatus
import ranarth.kagiri.models.hasVerifiedInstalledPackage
import ranarth.kagiri.network.KagiriHttpClient
import ranarth.kagiri.tts.KagiriSpeech
import ranarth.kagiri.tts.SpeechChapter
import ranarth.kagiri.tts.SpeechSegment
import ranarth.kagiri.tts.SpeechStatus
import ranarth.kagiri.tts.splitSpeechText
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.tr
import ranarth.kagiri.ui.components.BoundedAsyncImage
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.kagiriSliderColors
import ranarth.kagiri.ui.components.kagiriSwitchColors
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.components.OcrFlagChip
import ranarth.kagiri.ui.theme.KagiriDisplayFontFamily
import ranarth.kagiri.ui.theme.KagiriMonoFontFamily
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.visionapp.VisionPageTranslator

@OptIn(ExperimentalFoundationApi::class)
internal fun floatingNavigationBottomPadding(
    showOverlay: Boolean,
    hasPageSlider: Boolean,
    hasChapterNavigation: Boolean,
): androidx.compose.ui.unit.Dp {
    if (!showOverlay) return 24.dp
    var padding = 16.dp + 32.dp + 40.dp + 12.dp
    if (hasPageSlider) padding += 38.dp
    if (hasChapterNavigation) padding += 72.dp
    return padding
}


internal data class MangaReaderSettingsDraft(
    val readingMode: String = "Webtoon",
    val pageDirection: String = "Left to right",
    val doubleTapAction: String = "Nothing",
    val margins: String = "None",
    val pageCounterEnabled: Boolean = true,
    val floatingNavEnabled: Boolean = true,
    val autoscrollFloatingEnabled: Boolean = false,
    val autoscrollSpeedDpPerSec: Int = DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC,
    val brightness: Float = 1f,
    val colorFilter: String = "None",
    val fullscreen: Boolean = false,
)

internal data class MangaTranslationDraft(
    val enabled: Boolean,
    val providerOverride: String = "",
    val sourceOverride: String = "",
    val targetOverride: String = "",
    val mode: String = "per_page",
    val pagesAhead: Int = 4,
    val ocrLanguages: Set<String> = MangaOcrLanguageCodes.toSet(),
) {
    fun normalized(): MangaTranslationDraft = copy(
        mode = if (mode == "whole_chapter") "whole_chapter" else "per_page",
        pagesAhead = pagesAhead.coerceIn(0, 10),
        ocrLanguages = normalizeMangaOcrLanguages(ocrLanguages),
    )
}

internal fun mangaVisionModelsLabel(
    installedCount: Int,
    totalCount: Int,
    checking: Boolean,
    hasManifest: Boolean,
): String = when {
    checking -> tr("Checking\u2026")
    !hasManifest -> tr("Check")
    totalCount == 0 -> tr("No packages")
    installedCount >= totalCount -> tr("Ready")
    installedCount == 0 -> tr("Not downloaded")
    else -> tr("%s / %s installed").format(installedCount, totalCount)
}

internal enum class MangaVisionEngineState { READY, MISSING, NEEDS_OCR_SELECTION }

internal data class MangaVisionModelFilesPresent(
    val bubbleDetector: Boolean = false,
    val textDetector: Boolean = false,
    val inpainter: Boolean = false,
    val mediumRecognizer: Boolean = false,
    val mediumDictionary: Boolean = false,
    val koreanRecognizer: Boolean = false,
    val koreanDictionary: Boolean = false,
) {
    val coreReady: Boolean get() = bubbleDetector && textDetector && inpainter
    val mediumReady: Boolean get() = coreReady && mediumRecognizer && mediumDictionary
    val koreanReady: Boolean get() = coreReady && koreanRecognizer && koreanDictionary
}

internal fun mangaVisionEngineState(
    configuredSource: String,
    enabledOcrLanguages: Set<String>,
    files: MangaVisionModelFilesPresent,
): MangaVisionEngineState {
    val enabled = normalizeMangaOcrLanguages(enabledOcrLanguages)
    if (enabled.isEmpty()) return MangaVisionEngineState.NEEDS_OCR_SELECTION
    val configured = configuredSource.trim().lowercase()
        .substringBefore('-').substringBefore('_')
        .let { if (it == "jp") "ja" else if (it == "kr") "ko" else it }
    if (configured.isNotBlank() && configured != "auto") {
        if (configured in MangaOcrLanguageCodes && configured !in enabled) {
            return MangaVisionEngineState.NEEDS_OCR_SELECTION
        }
        val ready = if (configured == "ko") files.koreanReady else files.mediumReady
        return if (ready) MangaVisionEngineState.READY else MangaVisionEngineState.MISSING
    }
    val anyReady = enabled.any { if (it == "ko") files.koreanReady else files.mediumReady }
    return if (anyReady) MangaVisionEngineState.READY else MangaVisionEngineState.MISSING
}

internal fun mangaVisionModelFilesPresent(modelsDir: File): MangaVisionModelFilesPresent {
    if (!modelsDir.isDirectory) return MangaVisionModelFilesPresent()
    val files = modelsDir.walkTopDown().maxDepth(4)
        .filter { it.isFile && it.length() > 0 }
        .toList()
    fun find(name: String): File? = files.firstOrNull { it.name.equals(name, ignoreCase = true) }
    fun dictionaryNear(recognizer: File?): Boolean {
        val parent = recognizer?.parentFile ?: return false
        return parent.listFiles()?.any {
            it.isFile && it.length() > 0 && it.name.lowercase().endsWith(".txt")
        } == true
    }
    val medium = find("pp-ocrv6_medium_rec.onnx")
    val korean = find("korean_pp-ocrv5_mobile_rec.onnx")
    return MangaVisionModelFilesPresent(
        bubbleDetector = find("detector-v4-s_int8.onnx") != null,
        textDetector = find("ch_PP-OCRv5_mobile_det.onnx") != null,
        inpainter = find("lama-manga_int8.onnx") != null,
        mediumRecognizer = medium != null,
        mediumDictionary = dictionaryNear(medium),
        koreanRecognizer = korean != null,
        koreanDictionary = dictionaryNear(korean),
    )
}

internal fun resumeChapterIndex(
    savedPosition: Int,
    savedTotal: Int,
    currentTotal: Int,
): Int {
    if (savedPosition <= 1 || currentTotal <= 0) return 0
    val scaled = if (savedTotal > 0 && savedTotal != currentTotal) {
        (savedPosition - 1) * currentTotal / savedTotal
    } else {
        savedPosition - 1
    }
    return scaled.coerceIn(0, currentTotal - 1)
}

internal fun mangaChapterWebUrl(rawUrl: String): String? {
    val url = rawUrl.trim()
    return url.takeIf {
        (it.startsWith("https://") || it.startsWith("http://")) &&
            it.substringAfter("://").isNotBlank()
    }
}


internal class EndOverscrollAccumulator(
    private val thresholdPx: Float,
    private val cooldownMs: Long = 1_200L,
) {
    private var accumulatedPx = 0f
    private var lastTriggeredAtMs: Long? = null
    private var awaitingGestureEnd = false
    private var gestureActive = false
    private var gestureStartedAtEnd = false
    private var lastEventAtMs: Long? = null

    fun onPostScroll(
        unconsumedY: Float,
        atEnd: Boolean,
        isDrag: Boolean,
        nowMs: Long,
    ): Boolean {
        if (!isDrag) return false
        val lastEvent = lastEventAtMs
        if (!gestureActive || lastEvent == null ||
            nowMs - lastEvent > GESTURE_GAP_MS
        ) {
            // A new drag: only a drag that begins while already at the
            // exact bottom counts as deliberate overscroll. A drag that
            // merely arrives at the bottom while scrolling content
            // never advances the chapter.
            gestureActive = true
            gestureStartedAtEnd = atEnd
            accumulatedPx = 0f
        }
        lastEventAtMs = nowMs
        if (!atEnd || !gestureStartedAtEnd) {
            accumulatedPx = 0f
            return false
        }
        if (awaitingGestureEnd) return false
        val lastTriggered = lastTriggeredAtMs
        if (lastTriggered != null && nowMs - lastTriggered < cooldownMs) return false
        if (unconsumedY >= 0f) {
            accumulatedPx = (accumulatedPx - unconsumedY).coerceAtLeast(0f)
            return false
        }
        accumulatedPx += -unconsumedY
        if (accumulatedPx < thresholdPx) return false
        accumulatedPx = 0f
        lastTriggeredAtMs = nowMs
        awaitingGestureEnd = true
        return true
    }

    fun onGestureEnd() {
        accumulatedPx = 0f
        awaitingGestureEnd = false
        gestureActive = false
        gestureStartedAtEnd = false
        lastEventAtMs = null
    }

    fun resetChapter() {
        accumulatedPx = 0f
        lastTriggeredAtMs = null
        awaitingGestureEnd = false
        gestureActive = false
        gestureStartedAtEnd = false
        lastEventAtMs = null
    }

    private companion object {
        const val GESTURE_GAP_MS = 350L
    }
}

@Composable
private fun rememberEndOverscrollConnection(
    chapterKey: Any?,
    enabled: Boolean,
    atEnd: () -> Boolean,
    interceptAtVisualEnd: () -> Boolean = { false },
    onNextChapter: () -> Unit,
): NestedScrollConnection {
    val thresholdPx = with(LocalDensity.current) { 144.dp.toPx() }
    val accumulator = remember(chapterKey, thresholdPx) {
        EndOverscrollAccumulator(thresholdPx)
    }
    val currentEnabled by rememberUpdatedState(enabled)
    val currentAtEnd by rememberUpdatedState(atEnd)
    val currentInterceptAtVisualEnd by rememberUpdatedState(interceptAtVisualEnd)
    val currentOnNextChapter by rememberUpdatedState(onNextChapter)
    return remember(accumulator) {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!currentEnabled || source != NestedScrollSource.UserInput ||
                    !currentInterceptAtVisualEnd()
                ) {
                    return Offset.Zero
                }
                if (accumulator.onPostScroll(
                        unconsumedY = available.y,
                        atEnd = true,
                        isDrag = true,
                        nowMs = SystemClock.uptimeMillis(),
                    )
                ) {
                    currentOnNextChapter()
                }
                return if (available.y < 0f) available else Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (currentEnabled && accumulator.onPostScroll(
                        unconsumedY = available.y,
                        atEnd = currentAtEnd(),
                        isDrag = source == NestedScrollSource.UserInput,
                        nowMs = SystemClock.uptimeMillis(),
                    )
                ) {
                    currentOnNextChapter()
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                accumulator.onGestureEnd()
                return Velocity.Zero
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                accumulator.onGestureEnd()
                return Velocity.Zero
            }
        }
    }
}

internal suspend fun scrollLazyListToExactBottom(
    state: LazyListState,
    lastIndex: Int,
) {
    if (lastIndex < 0) return
    var stableFrames = 0
    repeat(30) {
        state.scrollToItem(lastIndex, Int.MAX_VALUE)
        withFrameNanos { }
        val layout = state.layoutInfo
        val lastVisible = layout.visibleItemsInfo.lastOrNull { it.index == lastIndex }
        val exactBottom = !state.canScrollForward &&
            (lastVisible == null ||
                lastVisible.offset + lastVisible.size >= layout.viewportEndOffset - 2 ||
                !state.canScrollBackward)
        stableFrames = if (exactBottom) stableFrames + 1 else 0
        if (stableFrames >= 3) return
    }
}

@Composable
private fun AutoscrollEffect(
    listState: LazyListState,
    running: Boolean,
    speedDpPerSec: () -> Int,
    onFinished: () -> Unit,
) {
    val density = LocalDensity.current.density
    val currentSpeed by rememberUpdatedState(speedDpPerSec)
    val currentOnFinished by rememberUpdatedState(onFinished)
    LaunchedEffect(listState, running, density) {
        if (!running) return@LaunchedEffect
        var lastFrameNanos = withFrameNanos { it }
        var pendingPx = 0f
        while (true) {
            val frameNanos = withFrameNanos { it }
            val elapsedNanos = (frameNanos - lastFrameNanos).coerceAtMost(100_000_000L)
            lastFrameNanos = frameNanos
            if (!listState.canScrollForward) {
                currentOnFinished()
                break
            }
            pendingPx += autoscrollDeltaPx(currentSpeed(), density, elapsedNanos)
            if (pendingPx < 1f) continue
            var consumed = 0f
            listState.scroll { consumed = scrollBy(pendingPx) }
            pendingPx -= consumed
            if (!listState.canScrollForward && (consumed <= 0f || pendingPx > 1f)) {
                currentOnFinished()
                break
            }
            if (consumed <= 0f) pendingPx = 0f
        }
    }
}

private fun Modifier.stopAutoscrollOnDrag(
    running: Boolean,
    onStop: () -> Unit,
): Modifier {
    if (!running) return this
    return this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val downEvent = awaitPointerEvent(
                    androidx.compose.ui.input.pointer.PointerEventPass.Initial,
                )
                val down = downEvent.changes.firstOrNull { it.changedToDown() }
                    ?: continue
                var stopped = false
                var heldPastLongPress = false
                while (true) {
                    val event = if (heldPastLongPress) {
                        awaitPointerEvent(
                            androidx.compose.ui.input.pointer.PointerEventPass.Initial,
                        )
                    } else {
                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            awaitPointerEvent(
                                androidx.compose.ui.input.pointer.PointerEventPass.Initial,
                            )
                        }
                    }
                    if (event == null) {
                        heldPastLongPress = true
                        if (!stopped) {
                            stopped = true
                            onStop()
                        }
                        continue
                    }
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: break
                    if (!change.pressed) break
                    val dragDelta = change.position - down.position
                    val touchSlop = viewConfiguration.touchSlop
                    if (!stopped &&
                        dragDelta.x * dragDelta.x + dragDelta.y * dragDelta.y >
                        touchSlop * touchSlop
                    ) {
                        stopped = true
                        onStop()
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoscrollPill(
    running: Boolean,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    KagiriGlassSurface(
        modifier = modifier
            .size(48.dp)
            .clickable(onClick = onToggle)
            .testTag("autoscrollFloatingButton"),
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        hazeState = hazeState,
        blurRadius = 28.dp,
        tintAlpha = 0.58f,
        frostingAlphaFactor = 0.85f,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                if (running) KagiriIcons.Pause else KagiriIcons.Play,
                contentDescription = if (running) {
                    tr("Pause autoscroll")
                } else {
                    tr("Start autoscroll")
                },
                tint = colors.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun MangaReaderScreen(
    chapterTitle: String,
    bookTitle: String = "",
    pageUrls: List<String> = emptyList(),
    isLoading: Boolean = false,
    loadError: String? = null,
    settingsStore: KagiriSettingsStore? = null,
    bookId: Long? = null,
    chapterId: Long? = null,
    chapters: List<SampleChapterUi> = emptyList(),
    onSelectChapter: (Int) -> Unit = {},
    onAdvanceChapter: (Int, Boolean) -> Unit = { index, _ -> onSelectChapter(index) },
    initialReadingPosition: Int = 0,
    initialReadingTotal: Int = 0,
    onReadingProgress: (Long?, Long?, Int, Int, Boolean) -> Unit = { _, _, _, _, _ -> },
    onBack: () -> Unit,
    onOpenTranslationSettings: (String) -> Unit = {},
    onSessionEnd: (Int) -> Unit = {},
    chapterUrl: String = "",
    onOpenWebPage: (String, String) -> Unit = { _, _ -> },
    onDownloadChapter: (() -> Unit)? = null,
) {
    ReadingSessionTimer(onSessionEnd)
    val colors = LocalKagiriColors.current
    val readerHazeState = rememberHazeState()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val totalPages = pageUrls.size
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalPages })
    var readingMode by remember {
        mutableStateOf(
            if (settingsStore?.mangaReadingMode?.startsWith("paged") == true) "Paged" else "Webtoon",
        )
    }
    var pageDirection by remember {
        mutableStateOf(
            if (settingsStore?.mangaReadingMode == "paged_rtl") "Right to left" else "Left to right",
        )
    }
    val isPaged = readingMode == "Paged"
    val currentPage by remember(totalPages, isPaged) {
        derivedStateOf {
            if (totalPages == 0) 0
            else if (isPaged) (pagerState.currentPage + 1).coerceIn(1, totalPages)
            else (listState.firstVisibleItemIndex + 1).coerceIn(1, totalPages)
        }
    }
    var pendingPageOnModeChange by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(readingMode) {
        val target = pendingPageOnModeChange ?: return@LaunchedEffect
        pendingPageOnModeChange = null
        if (totalPages == 0) return@LaunchedEffect
        val index = target.coerceIn(0, totalPages - 1)
        if (isPaged) pagerState.scrollToPage(index) else listState.scrollToItem(index, 0)
    }
    fun goToPage(index: Int, animate: Boolean) {
        if (totalPages == 0) return
        val target = index.coerceIn(0, totalPages - 1)
        scope.launch {
            if (isPaged) {
                if (animate) pagerState.animateScrollToPage(target) else pagerState.scrollToPage(target)
            } else if (animate) {
                listState.animateScrollToItem(target, 0)
            } else {
                listState.scrollToItem(target, 0)
            }
        }
    }
    var sliderPage by remember { mutableFloatStateOf(1f) }
    var sliderDragging by remember { mutableStateOf(false) }
    LaunchedEffect(currentPage, sliderDragging) {
        if (!sliderDragging && currentPage > 0) sliderPage = currentPage.toFloat()
    }
    val currentMangaProgressCallback by rememberUpdatedState(onReadingProgress)
    val latestMangaProgress = remember(chapterId, totalPages) {
        mutableStateOf<Pair<Int, Boolean>?>(null)
    }
    LaunchedEffect(bookId, chapterId, totalPages, isPaged, isLoading, loadError) {
        if (bookId == null || chapterId == null || totalPages <= 0 ||
            isLoading || loadError != null
        ) {
            return@LaunchedEffect
        }
        snapshotFlow {
            if (isPaged) {
                val position = (pagerState.currentPage + 1).coerceIn(1, totalPages)
                position to (position >= totalPages)
            } else {
                val layout = listState.layoutInfo
                val visible = layout.visibleItemsInfo
                val furthest = visible.maxOfOrNull { it.index + 1 } ?: 0
                val lastVisible = visible.lastOrNull { it.index == totalPages - 1 }
                val atEnd = lastVisible != null && !listState.canScrollForward &&
                    lastVisible.offset + lastVisible.size <=
                    layout.viewportEndOffset + 2
                val position = if (atEnd) {
                    totalPages
                } else {
                    furthest.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                }
                position to atEnd
            }
        }.distinctUntilChanged().collectLatest { progress ->
            delay(350L)
            if (progress.first > 0) {
                latestMangaProgress.value = progress
                currentMangaProgressCallback(
                    bookId,
                    chapterId,
                    progress.first,
                    totalPages,
                    progress.second,
                )
            }
        }
    }
    DisposableEffect(bookId, chapterId, totalPages, latestMangaProgress) {
        onDispose {
            latestMangaProgress.value?.let { progress ->
                currentMangaProgressCallback(
                    bookId,
                    chapterId,
                    progress.first,
                    totalPages,
                    progress.second,
                )
            }
        }
    }

    val downloadedPageFiles = remember(bookId, chapterId, pageUrls) {
        if (bookId == null || chapterId == null) {
            emptyList()
        } else {
            val dir = File(context.filesDir, "downloads/$bookId/$chapterId")
            val byIndex = dir.listFiles()
                ?.mapNotNull { file ->
                    val index = file.name.removePrefix("page-")
                        .substringBefore('.').toIntOrNull()?.minus(1)
                    if (index != null && file.isFile && file.length() > 0) {
                        index to file
                    } else {
                        null
                    }
                }
                ?.toMap()
                .orEmpty()
            pageUrls.indices.map { byIndex[it] }
        }
    }

    var showOverlay by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTranslationSheet by remember { mutableStateOf(false) }
    var showChapterSelection by remember { mutableStateOf(false) }
    var mangaAutoscrollRunning by remember { mutableStateOf(false) }
    var autoscrollFloatingEnabled by remember {
        mutableStateOf(settingsStore?.mangaAutoscrollFloatingEnabled ?: false)
    }
    LaunchedEffect(chapterId, chapterTitle) {
        showChapterSelection = false
        showSettingsSheet = false
        showTranslationSheet = false
        mangaAutoscrollRunning = false
        showOverlay = true
    }
    LaunchedEffect(
        isPaged,
        autoscrollFloatingEnabled,
        showSettingsSheet,
        showTranslationSheet,
        showChapterSelection,
    ) {
        if (isPaged || !autoscrollFloatingEnabled || showSettingsSheet ||
            showTranslationSheet || showChapterSelection
        ) {
            mangaAutoscrollRunning = false
        }
    }
    var restoredMangaChapterKey by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(chapterId, chapterTitle, totalPages, isLoading, loadError) {
        val key = chapterId ?: chapterTitle
        if (totalPages <= 0 || isLoading || loadError != null ||
            restoredMangaChapterKey == key
        ) {
            return@LaunchedEffect
        }
        restoredMangaChapterKey = key
        val index = resumeChapterIndex(
            initialReadingPosition,
            initialReadingTotal,
            totalPages,
        )
        listState.scrollToItem(index, 0)
        pagerState.scrollToPage(index)
    }
    var translationNotice by remember { mutableStateOf<String?>(null) }
    var translationNoticeIsError by remember { mutableStateOf(true) }
    var translatedPages by remember(pageUrls) {
        mutableStateOf<Map<Int, android.graphics.Bitmap>>(emptyMap())
    }
    var translatedIndices by remember(pageUrls) {
        mutableStateOf<Set<Int>>(emptySet())
    }

    // Whole-chapter Vision used to retain every page bitmap; a long
    // chapter is hundreds of MB. Keep a byte-bounded window around the
    // current page, evicted pages reload from the rendered-page cache.
    fun trimTranslatedPages(keepIndex: Int) {
        val budget = ranarth.kagiri.images.KagiriImageBounds
            .visionBitmapBytes(Runtime.getRuntime().maxMemory())
        var total = translatedPages.values.sumOf {
            it.allocationByteCount.toLong()
        }
        if (total <= budget) return
        val evictable = translatedPages.keys
            .filter { kotlin.math.abs(it - keepIndex) > 1 }
            .sortedByDescending { kotlin.math.abs(it - keepIndex) }
        var next = translatedPages
        for (index in evictable) {
            if (total <= budget) break
            val bitmap = next[index] ?: continue
            total -= bitmap.allocationByteCount.toLong()
            next = next - index
            if (!bitmap.isRecycled) bitmap.recycle()
        }
        translatedPages = next
    }
    var translatingPages by remember(pageUrls) { mutableStateOf<Set<Int>>(emptySet()) }
    var translationQueue by remember(pageUrls) {
        mutableStateOf<List<Pair<Int, Boolean>>>(emptyList())
    }
    var translationJob by remember(pageUrls) { mutableStateOf<Job?>(null) }
    var visionActive by remember(pageUrls) { mutableStateOf(false) }
    val translatingPage = translatingPages.isNotEmpty()
    var translationEnabledState by remember(settingsStore) {
        mutableStateOf(settingsStore?.translationEnabled ?: false)
    }
    var mangaTranslationModeState by remember(settingsStore) {
        mutableStateOf(
            if (settingsStore?.mangaTranslationMode == "whole_chapter") {
                "whole_chapter"
            } else {
                "per_page"
            },
        )
    }
    var pagesAheadState by remember(settingsStore) {
        mutableIntStateOf((settingsStore?.pagesAhead ?: 4).coerceIn(0, 10))
    }
    var readerNotice by remember { mutableStateOf<String?>(null) }
    var readerNoticeIsError by remember { mutableStateOf(false) }
    LaunchedEffect(readerNotice) {
        if (readerNotice != null) {
            delay(3_500L)
            readerNotice = null
        }
    }

    fun enqueueVisionPages(indices: List<Int>, forceIndices: Set<Int> = emptySet()): Int {
        val store = settingsStore ?: return 0
        if (!store.translationEnabled) {
            translationNotice = tr("Enable translation first, then translate the page.")
            translationNoticeIsError = true
            visionActive = false
            return 0
        }
        var queue = translationQueue
        var added = 0
        for (index in indices.distinct()) {
            if (index !in pageUrls.indices) continue
            val force = index in forceIndices
            if (!force && translatedPages.containsKey(index)) continue
            if (index in translatingPages) continue
            val queuedAt = queue.indexOfFirst { it.first == index }
            if (queuedAt >= 0) {
                if (force && !queue[queuedAt].second) {
                    queue = queue.toMutableList().also { it[queuedAt] = index to true }
                }
                continue
            }
            queue = queue + (index to force)
            added++
        }
        translationQueue = queue
        if (queue.isEmpty() || translationJob?.isActive == true) return added
        lateinit var self: Job
        self = scope.launch {
            var completed = 0
            var failed = false
            try {
                while (translationQueue.isNotEmpty()) {
                    val (pageIndex, force) = translationQueue.first()
                    translationQueue = translationQueue.drop(1)
                    val pageUrl = pageUrls.getOrNull(pageIndex) ?: continue
                    translatingPages = translatingPages + pageIndex
                    try {
                        VisionPageTranslator.translateCurrentPage(
                            context = context,
                            pageUrl = pageUrl,
                            settingsStore = store,
                            forceRetranslate = force,
                            bookId = bookId,
                            chapterId = chapterId,
                        ).fold(
                            onSuccess = { bitmap ->
                                translatedIndices = translatedIndices + pageIndex
                                translatedPages[pageIndex]
                                    ?.takeIf { it !== bitmap && !it.isRecycled }
                                    ?.recycle()
                                translatedPages = translatedPages + (pageIndex to bitmap)
                                trimTranslatedPages(pageIndex)
                                completed++
                            },
                            onFailure = { error ->
                                if (error is CancellationException) throw error
                                failed = true
                                visionActive = false
                                translationQueue = emptyList()
                                translationNotice = (error.message
                                    ?: tr("Kagiri Vision translation failed.")) +
                                    tr(" Queue stopped at page %s.").format(pageIndex + 1)
                                translationNoticeIsError = true
                            },
                        )
                    } finally {
                        translatingPages = translatingPages - pageIndex
                    }
                }
                if (!failed && completed > 0) {
                    translationNotice =
                        tr("%s / %s pages translated with Kagiri Vision.")
                            .format(translatedIndices.size, totalPages)
                    translationNoticeIsError = false
                }
            } catch (error: CancellationException) {
                throw error
            } finally {
                translatingPages = emptySet()
                if (translationJob === self) translationJob = null
            }
        }
        translationJob = self
        return added
    }

    fun cancelVisionQueue() {
        translationJob?.cancel()
        translationJob = null
        translationQueue = emptyList()
        translatingPages = emptySet()
        visionActive = false
        translationNotice = tr("Translation queue cancelled. %s / %s pages translated.")
            .format(translatedIndices.size, totalPages)
        translationNoticeIsError = false
    }

    fun persistMangaTranslationDraft(draft: MangaTranslationDraft): MangaTranslationDraft {
        val normalized = draft.normalized()
        settingsStore?.let { store ->
            store.translationEnabled = normalized.enabled
            store.setNovelTranslationOverride(
                bookId,
                NovelTranslationOverride(
                    provider = normalized.providerOverride,
                    sourceLang = normalized.sourceOverride,
                    targetLang = normalized.targetOverride,
                ),
            )
            store.mangaTranslationMode = normalized.mode
            store.pagesAhead = normalized.pagesAhead
            store.mangaOcrLanguages = normalized.ocrLanguages
            val source = normalized.sourceOverride.ifBlank { store.translationSourceLang }
            val target = normalized.targetOverride.ifBlank { store.translationTargetLang }
            store.recentLanguagePairs = updatedRecentLanguagePairs(
                store.recentLanguagePairs,
                source to target,
            )
        }
        translationEnabledState = normalized.enabled
        mangaTranslationModeState = normalized.mode
        pagesAheadState = normalized.pagesAhead
        if (!normalized.enabled) {
            visionActive = false
        }
        return normalized
    }

    DisposableEffect(pageUrls) {
        onDispose { translationJob?.cancel() }
    }

    LaunchedEffect(currentPage, visionActive, pageUrls, mangaTranslationModeState, pagesAheadState) {
        if (!visionActive || totalPages == 0) return@LaunchedEffect
        if (mangaTranslationModeState == "whole_chapter") return@LaunchedEffect
        val ahead = pagesAheadState.coerceIn(0, 10)
        val start = (currentPage - 1).coerceAtLeast(0)
        enqueueVisionPages((start..(start + ahead).coerceAtMost(totalPages - 1)).toList())
    }
    var floatingNavEnabled by remember { mutableStateOf(settingsStore?.mangaFloatingNav ?: true) }
    var autoscrollSpeedDpPerSec by remember {
        mutableIntStateOf(
            settingsStore?.mangaAutoscrollSpeedDpPerSec
                ?: DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC,
        )
    }
    var doubleTapAction by remember {
        mutableStateOf(
            if (settingsStore?.mangaDoubleTap == "zoom") "Zoom" else "Nothing",
        )
    }
    var margins by remember {
        mutableStateOf(
            when (settingsStore?.mangaMargins) {
                "small" -> "Small"
                "medium" -> "Medium"
                "large" -> "Large"
                else -> "None"
            },
        )
    }
    var pageCounterEnabled by remember { mutableStateOf(settingsStore?.mangaPageCounter ?: true) }
    var brightness by remember {
        mutableFloatStateOf((settingsStore?.mangaImageBrightness ?: 100) / 100f)
    }
    var colorFilter by remember {
        mutableStateOf(
            when (settingsStore?.mangaColorFilter) {
                "grayscale" -> "Grayscale"
                "sepia" -> "Sepia"
                "invert" -> "Invert"
                else -> "None"
            },
        )
    }
    var fullscreen by remember { mutableStateOf(settingsStore?.mangaFullscreen ?: false) }
    val mangaActivity = context as? Activity
    DisposableEffect(
        mangaActivity,
        fullscreen,
        showOverlay,
        showSettingsSheet,
        showTranslationSheet,
        showChapterSelection,
    ) {
        val window = mangaActivity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen && !showOverlay && !showSettingsSheet &&
                !showTranslationSheet && !showChapterSelection
            ) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    var chapterDownloaded by remember(chapterId) { mutableStateOf(false) }
    var downloadBusy by remember(chapterId) { mutableStateOf(false) }
    LaunchedEffect(chapterId) {
        val id = chapterId ?: return@LaunchedEffect
        val database = (context.applicationContext as? KagiriApplication)?.database
            ?: return@LaunchedEffect
        chapterDownloaded = withContext(Dispatchers.IO) {
            database.chapterDao().getById(id)?.isDownloaded == true
        }
    }
    fun openChapterInBrowser() {
        scope.launch {
            val database = (context.applicationContext as? KagiriApplication)?.database
            val storedUrl = if (chapterUrl.isBlank() && chapterId != null && database != null) {
                withContext(Dispatchers.IO) {
                    database.chapterDao().getById(chapterId)?.url.orEmpty()
                }
            } else {
                chapterUrl
            }
            val webUrl = mangaChapterWebUrl(storedUrl)
            if (webUrl == null) {
                readerNotice = tr("This chapter has no web address to open.")
                readerNoticeIsError = true
                return@launch
            }
            onOpenWebPage(webUrl, bookTitle.ifBlank { chapterTitle })
        }
    }
    fun downloadCurrentChapter() {
        if (onDownloadChapter != null) {
            onDownloadChapter()
            readerNotice = tr("Download queued for this chapter.")
            readerNoticeIsError = false
            return
        }
        val store = settingsStore
        val book = bookId
        val chapter = chapterId
        if (store == null || book == null || chapter == null) {
            readerNotice = tr("This chapter cannot be downloaded from here.")
            readerNoticeIsError = true
            return
        }
        if (chapterDownloaded) {
            readerNotice = tr("This chapter is already downloaded.")
            readerNoticeIsError = false
            return
        }
        if (downloadBusy) return
        downloadBusy = true
        readerNotice = tr("Downloading this chapter\u2026")
        readerNoticeIsError = false
        scope.launch {
            try {
                val database = (context.applicationContext as? KagiriApplication)?.database
                    ?: throw IllegalStateException(
                        tr("Downloads are not ready yet. Try again in a moment."),
                    )
                val repository = KagiriRepository(context.applicationContext, store, database)
                val alreadyQueued = withContext(Dispatchers.IO) {
                    database.downloadQueueDao().getByStatus("PENDING") +
                        database.downloadQueueDao().getByStatus("DOWNLOADING")
                }.any { it.bookId == book && it.chapterId == chapter }
                if (!alreadyQueued) {
                    repository.enqueueDownload(book, chapter)
                }
                val catalog = repository.fetchSourceCatalog().getOrElse { error ->
                    throw IllegalStateException(
                        error.message ?: tr("Source catalog could not be loaded."),
                    )
                }
                repository.processDownloadQueue(catalog)
                chapterDownloaded = withContext(Dispatchers.IO) {
                    database.chapterDao().getById(chapter)?.isDownloaded == true
                }
                readerNotice = if (chapterDownloaded) {
                    tr("Chapter downloaded.")
                } else {
                    tr("Download queued. Check Downloads for its status.")
                }
                readerNoticeIsError = false
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                readerNotice = error.message ?: tr("Chapter download failed.")
                readerNoticeIsError = true
            } finally {
                downloadBusy = false
            }
        }
    }
    var floatingNavVisible by remember { mutableStateOf(true) }
    var floatingNavTouch by remember { mutableIntStateOf(0) }
    val isScrolling = listState.isScrollInProgress || pagerState.isScrollInProgress
    LaunchedEffect(showOverlay, isScrolling, floatingNavTouch) {
        if (showOverlay || isScrolling || floatingNavTouch > 0) floatingNavVisible = true
        delay(1500)
        if (!showOverlay && !isScrolling) floatingNavVisible = false
    }

    val mangaChapterIndex = chapters.indexOfFirst {
        chapterId != null && it.dbId == chapterId
    }.takeIf { it >= 0 } ?: chapters.indexOfFirst {
        it.title == chapterTitle || it.number == chapterTitle
    }
    val mangaEndOverscroll = rememberEndOverscrollConnection(
        chapterKey = chapterId ?: chapterTitle,
        enabled = !isPaged && !isLoading && loadError == null && pageUrls.isNotEmpty() &&
            mangaChapterIndex in 0 until chapters.lastIndex &&
            !showSettingsSheet && !showTranslationSheet && !showChapterSelection,
        atEnd = { !listState.canScrollForward },
        onNextChapter = { onAdvanceChapter(mangaChapterIndex + 1, true) },
    )
    AutoscrollEffect(
        listState = listState,
        running = mangaAutoscrollRunning && !isPaged,
        speedDpPerSec = { autoscrollSpeedDpPerSec },
        onFinished = { mangaAutoscrollRunning = false },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060811)),
    ) {
        if (isPaged && !isLoading && loadError == null && pageUrls.isNotEmpty()) {
            HorizontalPager(
                state = pagerState,
                reverseLayout = pageDirection == "Right to left",
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize().hazeSource(readerHazeState),
                key = { index -> "$index:${pageUrls[index]}" },
            ) { index ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = when (margins) {
                                "Small" -> 8.dp
                                "Medium" -> 16.dp
                                "Large" -> 28.dp
                                else -> 0.dp
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    MangaZoomablePage(
                        pageUrl = pageUrls[index],
                        downloadedFile = downloadedPageFiles.getOrNull(index),
                        settingsStore = settingsStore,
                        translatedBitmap = translatedPages[index],
                        colorFilter = colorFilter,
                        brightness = brightness,
                        doubleTapZoomEnabled = doubleTapAction == "Zoom",
                        paged = true,
                        onTap = { showOverlay = !showOverlay },
                    )
                }
            }
        } else LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(mangaEndOverscroll)
                .hazeSource(readerHazeState)
                .then(
                    Modifier.stopAutoscrollOnDrag(mangaAutoscrollRunning) {
                        mangaAutoscrollRunning = false
                    },
                )
                .testTag("mangaWebtoonReaderList"),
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
            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .clickable { showOverlay = !showOverlay },
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = colors.cyan)
                    }
                }
            } else if (loadError != null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .padding(24.dp)
                            .clickable { showOverlay = !showOverlay },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(loadError, color = colors.danger, fontSize = 14.sp)
                    }
                }
            } else if (pageUrls.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .padding(24.dp)
                            .clickable { showOverlay = !showOverlay },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tr("No pages returned for this chapter."),
                            color = colors.onSurfaceVariant,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            itemsIndexed(pageUrls, key = { index, url -> "$index:$url" }) { index, pageUrl ->
                MangaZoomablePage(
                    pageUrl = pageUrl,
                    downloadedFile = downloadedPageFiles.getOrNull(index),
                    settingsStore = settingsStore,
                    translatedBitmap = translatedPages[index],
                    colorFilter = colorFilter,
                    brightness = brightness,
                    doubleTapZoomEnabled = doubleTapAction == "Zoom",
                    onTap = { showOverlay = !showOverlay },
                )
            }
        }

        AnimatedVisibility(
            visible = floatingNavEnabled && totalPages > 0 && floatingNavVisible &&
                !showSettingsSheet && !showTranslationSheet && !showChapterSelection,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(
                    end = 16.dp,
                    bottom = animateDpAsState(
                        targetValue = floatingNavigationBottomPadding(
                            showOverlay = showOverlay,
                            hasPageSlider = totalPages > 1,
                            hasChapterNavigation = chapters.isNotEmpty(),
                        ),
                        label = "floatingNavigationBottomPadding",
                    ).value,
                )
                .testTag("mangaFloatingNavigation"),
        ) {
            KagiriGlassSurface(
                modifier = Modifier.width(44.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                hazeState = readerHazeState,
                blurRadius = 28.dp,
                tintAlpha = 0.58f,
                frostingAlphaFactor = 0.85f,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable {
                                floatingNavTouch++
                                goToPage(0, animate = true)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.ChevronDown,
                            contentDescription = tr("Scroll to top"),
                            tint = colors.onSurface,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = 180f },
                        )
                    }
                    Box(
                        Modifier
                            .width(24.dp)
                            .height(0.75.dp)
                            .background(colors.onSurface.copy(alpha = 0.20f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable {
                                floatingNavTouch++
                                if (isPaged) {
                                    goToPage(totalPages - 1, animate = true)
                                } else {
                                    scope.launch {
                                        scrollLazyListToExactBottom(
                                            listState,
                                            totalPages - 1,
                                        )
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.ChevronDown,
                            contentDescription = tr("Scroll to chapter bottom"),
                            tint = colors.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = autoscrollFloatingEnabled && !isPaged && totalPages > 0 &&
                !showSettingsSheet && !showTranslationSheet && !showChapterSelection,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    bottom = animateDpAsState(
                        targetValue = floatingNavigationBottomPadding(
                            showOverlay = showOverlay,
                            hasPageSlider = totalPages > 1,
                            hasChapterNavigation = chapters.isNotEmpty(),
                        ),
                        label = "autoscrollFloatingBottomPadding",
                    ).value,
                ),
        ) {
            AutoscrollPill(
                running = mangaAutoscrollRunning,
                hazeState = readerHazeState,
            ) { mangaAutoscrollRunning = !mangaAutoscrollRunning }
        }

        if (pageCounterEnabled && totalPages > 0 && !showOverlay) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x99000000))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = tr("Page %s / %s").format(currentPage, totalPages),
                    color = Color(0xFFF5F7FF),
                    fontSize = 11.sp,
                )
            }
        }

        AnimatedVisibility(
            visible = showOverlay && !showSettingsSheet && !showTranslationSheet && !showChapterSelection,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ReaderTopBar(
                bookTitle = bookTitle,
                chapterTitle = chapterTitle,
                onBack = onBack,
                onTitleClick = if (chapters.isNotEmpty()) {
                    { showChapterSelection = true }
                } else {
                    null
                },
            ) {
                ReaderTopBarIcon(
                    KagiriIcons.Download,
                    if (chapterDownloaded) tr("Chapter downloaded") else tr("Download chapter"),
                    onClick = { downloadCurrentChapter() },
                    tint = if (chapterDownloaded) Color(0xFF00D2FF) else null,
                )
                ReaderTopBarIcon(
                    KagiriIcons.Globe,
                    tr("Open web page"),
                    onClick = { openChapterInBrowser() },
                )
            }
        }

        AnimatedVisibility(
            visible = showOverlay && !showSettingsSheet && !showTranslationSheet && !showChapterSelection,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderBottomPanel(hazeState = readerHazeState) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (totalPages > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.onSurface.copy(alpha = 0.08f))
                                    .border(
                                        0.75.dp,
                                        colors.onSurface.copy(alpha = 0.12f),
                                        CircleShape,
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = tr("Page %s / %s")
                                        .format(sliderPage.toInt().coerceIn(1, totalPages), totalPages),
                                    color = colors.onSurface,
                                    fontFamily = KagiriMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                            ReaderCompactSlider(
                                fraction = (sliderPage - 1f) / (totalPages - 1f),
                                onFractionChange = { fraction ->
                                    sliderDragging = true
                                    sliderPage = 1f + fraction * (totalPages - 1f)
                                },
                                onFinished = {
                                    sliderDragging = false
                                    val target = (sliderPage.toInt() - 1)
                                        .coerceIn(0, totalPages - 1)
                                    goToPage(target, animate = isPaged)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (chapters.isNotEmpty()) {
                        val chapterIndex = mangaChapterIndex
                        ReaderChapterNavRow(
                            currentLabel = chapters.getOrNull(chapterIndex)?.number
                                ?.removePrefix("Ch. ")?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?: (chapterIndex + 1).coerceAtLeast(1).toString(),
                            totalLabel = chapters.size.toString(),
                            percent = if (totalPages > 0) {
                                (currentPage * 100 / totalPages).coerceIn(0, 100)
                            } else {
                                0
                            },
                            canGoPrevious = chapterIndex > 0,
                            canGoNext = chapterIndex in 0 until chapters.lastIndex,
                            onPrevious = { onSelectChapter(chapterIndex - 1) },
                            onNext = {
                                val atEnd = if (isPaged) {
                                    totalPages > 0 && currentPage >= totalPages
                                } else {
                                    val layout = listState.layoutInfo
                                    val lastVisible = layout.visibleItemsInfo
                                        .lastOrNull { it.index == totalPages - 1 }
                                    lastVisible != null &&
                                        !listState.canScrollForward &&
                                        lastVisible.offset + lastVisible.size <=
                                        layout.viewportEndOffset + 2
                                }
                                onAdvanceChapter(chapterIndex + 1, atEnd)
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (BuildConfig.HAS_KAGIRI_VISION) {
                            ReaderActionButton(
                                label = "Translation",
                                icon = KagiriIcons.Translate,
                                selected = showTranslationSheet,
                                onClick = {
                                    showTranslationSheet = true
                                    showSettingsSheet = false
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        ReaderActionButton(
                            label = tr("Settings"),
                            icon = KagiriIcons.Settings,
                            selected = showSettingsSheet,
                            onClick = {
                                showSettingsSheet = true
                                showTranslationSheet = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        readerNotice?.let { notice ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (showOverlay) 92.dp else 18.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xE6000000))
                    .border(
                        0.75.dp,
                        if (readerNoticeIsError) {
                            colors.danger.copy(alpha = 0.55f)
                        } else {
                            colors.cyan.copy(alpha = 0.45f)
                        },
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    notice,
                    color = if (readerNoticeIsError) colors.danger else Color(0xFFF5F7FF),
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (showChapterSelection) {
            MangaChapterSelectionOverlay(
                hazeState = readerHazeState,
                bookTitle = bookTitle,
                chapters = chapters,
                newestFirst = settingsStore?.chapterOrderNewestFirst ?: true,
                currentChapterId = chapterId,
                currentChapterTitle = chapterTitle,
                onDismiss = { showChapterSelection = false },
                onSelectChapter = { index ->
                    showChapterSelection = false
                    onSelectChapter(index)
                },
            )
        }

        if (showSettingsSheet) {
            MangaReaderSettingsSheet(
                hazeState = readerHazeState,
                initial = MangaReaderSettingsDraft(
                    readingMode = readingMode,
                    pageDirection = pageDirection,
                    doubleTapAction = doubleTapAction,
                    margins = margins,
                    pageCounterEnabled = pageCounterEnabled,
                    floatingNavEnabled = floatingNavEnabled,
                    autoscrollFloatingEnabled = autoscrollFloatingEnabled,
                    autoscrollSpeedDpPerSec = autoscrollSpeedDpPerSec,
                    brightness = brightness,
                    colorFilter = colorFilter,
                    fullscreen = fullscreen,
                ),
                onClose = { showSettingsSheet = false },
                onSave = { draft ->
                    if (draft.readingMode != readingMode) {
                        pendingPageOnModeChange = (currentPage - 1).coerceAtLeast(0)
                    }
                    readingMode = draft.readingMode
                    pageDirection = draft.pageDirection
                    doubleTapAction = draft.doubleTapAction
                    margins = draft.margins
                    pageCounterEnabled = draft.pageCounterEnabled
                    floatingNavEnabled = draft.floatingNavEnabled
                    autoscrollFloatingEnabled = draft.autoscrollFloatingEnabled
                    if (!draft.autoscrollFloatingEnabled) mangaAutoscrollRunning = false
                    autoscrollSpeedDpPerSec =
                        normalizeAutoscrollSpeedDpPerSec(draft.autoscrollSpeedDpPerSec)
                    brightness = draft.brightness.coerceIn(0.2f, 1f)
                    colorFilter = draft.colorFilter
                    fullscreen = draft.fullscreen
                    settingsStore?.let { store ->
                        store.mangaReadingMode = when {
                            draft.readingMode != "Paged" -> "webtoon"
                            draft.pageDirection == "Right to left" -> "paged_rtl"
                            else -> "paged"
                        }
                        store.mangaDoubleTap =
                            if (draft.doubleTapAction == "Nothing") "nothing" else "zoom"
                        store.mangaMargins = draft.margins.lowercase()
                        store.mangaPageCounter = draft.pageCounterEnabled
                        store.mangaFloatingNav = draft.floatingNavEnabled
                        store.mangaAutoscrollFloatingEnabled =
                            draft.autoscrollFloatingEnabled
                        store.mangaAutoscrollSpeedDpPerSec =
                            normalizeAutoscrollSpeedDpPerSec(draft.autoscrollSpeedDpPerSec)
                        store.mangaImageBrightness =
                            (draft.brightness * 100).toInt().coerceIn(20, 100)
                        store.mangaColorFilter = draft.colorFilter.lowercase()
                        store.mangaFullscreen = draft.fullscreen
                    }
                    showSettingsSheet = false
                },
            )
        }

        if (showTranslationSheet) {
            MangaTranslationSheet(
                settingsStore = settingsStore,
                bookId = bookId,
                hazeState = readerHazeState,
                onPersistDraft = { draft -> persistMangaTranslationDraft(draft) },
                onSave = { draft ->
                    persistMangaTranslationDraft(draft)
                    showTranslationSheet = false
                },
                onClose = { showTranslationSheet = false },
                onOpenTranslationSettings = onOpenTranslationSettings,
                onVisionModelsDeleted = {
                    cancelVisionQueue()
                    translatedPages.values.forEach {
                        if (!it.isRecycled) it.recycle()
                    }
                    translatedPages = emptyMap()
                    translatedIndices = emptySet()
                    translationNotice =
                        tr("Kagiri Vision models deleted. Download them again to translate pages.")
                    translationNoticeIsError = false
                },
            ) { saveDraft ->
                val wholeChapter = mangaTranslationModeState == "whole_chapter"
                val pagesAhead = pagesAheadState.coerceIn(0, 10)
                if (totalPages > 0) {
                    Text(
                        tr("%s / %s pages translated")
                            .format(translatedIndices.size, totalPages) +
                            if (translationQueue.isNotEmpty()) {
                                tr(" · %s queued").format(translationQueue.size)
                            } else {
                                ""
                            },
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
                translationNotice?.let { notice ->
                    Text(
                        notice,
                        color = if (translationNoticeIsError) colors.danger else colors.cyan,
                        fontSize = 13.sp,
                    )
                }
                if (translatingPage) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            color = colors.cyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            tr("Translating page %s on device…")
                                .format((translatingPages.minOrNull() ?: 0) + 1),
                            color = colors.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }
                }
                KagiriSecondaryButton(
                    text = when {
                        wholeChapter && translatedIndices.size < totalPages ->
                            tr("Translate Chapter")
                        (currentPage - 1) in translatedIndices -> tr("Retranslate Page")
                        else -> tr("Translate Page")
                    },
                    onClick = {
                        val saved = saveDraft()
                        val pageIndex = currentPage - 1
                        if (pageIndex !in pageUrls.indices || settingsStore == null) {
                            translationNotice =
                                tr("Open a manga page first, then translate it.")
                            translationNoticeIsError = true
                            return@KagiriSecondaryButton
                        }
                        if (!saved.enabled) {
                            translationNotice =
                                tr("Enable translation first, then translate the page.")
                            translationNoticeIsError = true
                            return@KagiriSecondaryButton
                        }
                        visionActive = true
                        translationNotice = null
                        val savedWholeChapter = saved.mode == "whole_chapter"
                        val added = if (
                            savedWholeChapter && translatedIndices.size < totalPages
                        ) {
                            enqueueVisionPages(
                                (pageIndex until totalPages).toList() +
                                    (0 until pageIndex).toList(),
                            )
                        } else {
                            enqueueVisionPages(
                                (pageIndex..(pageIndex + saved.pagesAhead)
                                    .coerceAtMost(totalPages - 1)).toList(),
                                forceIndices = if (
                                    pageIndex in translatedIndices &&
                                    translatedPages.containsKey(pageIndex)
                                ) {
                                    setOf(pageIndex)
                                } else {
                                    emptySet()
                                },
                            )
                        }
                        if (added == 0 && !translatingPage) {
                            translationNotice = if (savedWholeChapter) {
                                tr("Chapter is already translated.")
                            } else {
                                tr("Current page and pages ahead are already translated.")
                            }
                            translationNoticeIsError = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (translatingPage || translationQueue.isNotEmpty()) {
                    KagiriSecondaryButton(
                        text = tr("Cancel Translation"),
                        onClick = { cancelVisionQueue() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

// Coil 3 caps decoded bitmaps at 4096x4096 by default, which shrank tall
// webtoon strips below screen width and upscaled them back blurry. Reader
// pages decode width-exact instead, capped only at the GPU texture limit.
private const val ReaderPageMaxBitmapHeightPx = 8192

@Composable
private fun readerTargetWidthPx(): Int {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    return remember(configuration.screenWidthDp, density) {
        (configuration.screenWidthDp * density.density).toInt().coerceAtLeast(1)
    }
}

@Composable
private fun rememberReaderImageRequest(
    data: Any,
    targetWidthPx: Int,
    targetHeightPx: Int? = null,
): ImageRequest {
    val context = LocalContext.current
    return remember(context, data, targetWidthPx, targetHeightPx) {
        ImageRequest.Builder(context)
            .data(data)
            .size(
                Size(
                    targetWidthPx,
                    targetHeightPx?.let { Dimension.Pixels(it) } ?: Dimension.Undefined,
                ),
            )
            .scale(Scale.FIT)
            .precision(Precision.EXACT)
            .maxBitmapSize(Size(targetWidthPx, ReaderPageMaxBitmapHeightPx))
            .allowRgb565(false)
            .memoryCachePolicy(coil3.request.CachePolicy.DISABLED)
            .crossfade(0)
            .build()
    }
}

@Composable
private fun NovelInlineImage(block: NovelBlock.Image) {
    val density = LocalDensity.current
    val request = rememberReaderImageRequest(
        data = block.url,
        targetWidthPx = readerTargetWidthPx(),
        targetHeightPx = remember(density) { with(density) { 560.dp.roundToPx() } },
    )
    AsyncImage(
        model = request,
        contentDescription = block.alt.ifBlank {
            tr("Chapter illustration")
        },
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.High,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 560.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                indication = null,
                interactionSource = remember {
                    MutableInteractionSource()
                },
            ) {},
    )
}

@Composable
private fun MangaZoomablePage(
    pageUrl: String,
    downloadedFile: File? = null,
    settingsStore: KagiriSettingsStore? = null,
    translatedBitmap: android.graphics.Bitmap? = null,
    colorFilter: String,
    brightness: Float,
    doubleTapZoomEnabled: Boolean,
    paged: Boolean = false,
    onTap: () -> Unit,
) {
    var scale by remember(pageUrl, translatedBitmap) { mutableFloatStateOf(1f) }
    var offset by remember(pageUrl, translatedBitmap) { mutableStateOf(Offset.Zero) }
    var pageSize by remember(pageUrl, translatedBitmap) { mutableStateOf(IntSize.Zero) }
    val currentDoubleTapZoom by rememberUpdatedState(doubleTapZoomEnabled)
    val currentOnTap by rememberUpdatedState(onTap)

    fun clampedOffset(candidate: Offset, forScale: Float): Offset {
        if (forScale <= 1f || pageSize == IntSize.Zero) return Offset.Zero
        val maxX = pageSize.width * (forScale - 1f) / 2f
        val maxY = pageSize.height * (forScale - 1f) / 2f
        return Offset(
            candidate.x.coerceIn(-maxX, maxX),
            candidate.y.coerceIn(-maxY, maxY),
        )
    }

    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = newScale
        offset = clampedOffset(offset + offsetChange, newScale)
    }

    Box(
        modifier = (if (paged) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .clip(RoundedCornerShape(0.dp))
            .onSizeChanged { pageSize = it }
            .transformable(state = transformState, canPan = { scale > 1f })
            .pointerInput(pageUrl) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = {
                        if (currentDoubleTapZoom) {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    },
                )
            },
    ) {
        val pageColorFilter = when (colorFilter) {
                "Grayscale" -> ColorFilter.colorMatrix(
                    ColorMatrix().apply { setToSaturation(0f) },
                )
                "Sepia" -> ColorFilter.colorMatrix(
                    ColorMatrix(
                        floatArrayOf(
                            0.393f, 0.769f, 0.189f, 0f, 0f,
                            0.349f, 0.686f, 0.168f, 0f, 0f,
                            0.272f, 0.534f, 0.131f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
                "Invert" -> ColorFilter.colorMatrix(
                    ColorMatrix(
                        floatArrayOf(
                            -1f, 0f, 0f, 0f, 255f,
                            0f, -1f, 0f, 0f, 255f,
                            0f, 0f, -1f, 0f, 255f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
            else -> null
        }
        val pageModifier = (if (paged) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            }
        if (translatedBitmap != null) {
            Image(
                bitmap = translatedBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = if (paged) ContentScale.Fit else ContentScale.FillWidth,
                colorFilter = pageColorFilter,
                filterQuality = FilterQuality.High,
                modifier = pageModifier,
            )
        } else {
            TiledMangaPageImage(
                pageUrl = pageUrl,
                downloadedFile = downloadedFile,
                settingsStore = settingsStore,
                paged = paged,
                scale = scale,
                offset = offset,
                colorFilter = pageColorFilter,
                modifier = if (paged) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            ) { fallbackModifier ->
                AsyncImage(
                    model = rememberReaderImageRequest(
                        data = pageUrl,
                        targetWidthPx = readerTargetWidthPx(),
                    ),
                    contentDescription = null,
                    contentScale = if (paged) {
                        ContentScale.Fit
                    } else {
                        ContentScale.FillWidth
                    },
                    colorFilter = pageColorFilter,
                    filterQuality = FilterQuality.High,
                    modifier = fallbackModifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                )
            }
        }
        if (brightness < 1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 1f - brightness)),
            )
        }
    }
}

private enum class NovelSheet { CHAPTERS, TTS, TRANSLATION, AA, MORE }

@Composable
fun NovelReaderScreen(
    chapterTitle: String,
    bookTitle: String = "",
    paragraphs: List<String> = emptyList(),
    blocks: List<NovelBlock> = emptyList(),
    isLoading: Boolean = false,
    loadError: String? = null,
    fontSizeSp: Int = 17,
    lineHeightPercent: Int = 155,
    settingsStore: KagiriSettingsStore? = null,
    tocEntries: List<String> = emptyList(),
    chapters: List<SampleChapterUi> = emptyList(),
    bookId: Long? = null,
    chapterId: Long? = null,
    onTocEntry: ((Int) -> Unit)? = null,
    onAdvanceChapter: ((Int, Boolean) -> Unit)? = null,
    initialReadingPosition: Int = 0,
    initialReadingTotal: Int = 0,
    onReadingProgress: (Long?, Long?, Int, Int, Boolean) -> Unit = { _, _, _, _, _ -> },
    onTranslate: (suspend (String) -> Result<String>)? = null,
    chapterUrl: String = "",
    onOpenWebPage: (String, String) -> Unit = { _, _ -> },
    onDownloadChapter: () -> Unit = {},
    glossaryItems: List<GlossaryItemUi> = emptyList(),
    globalGlossaryItems: List<GlossaryItemUi> = emptyList(),
    onSaveGlossaryTerm: (GlossaryItemUi) -> Unit = {},
    onDeleteGlossaryTerm: (Long) -> Unit = {},
    onOpenCentralGlossary: () -> Unit = {},
    onBack: () -> Unit,
    onOpenTranslationSettings: (String) -> Unit = {},
    onSessionEnd: (Int) -> Unit = {},
) {
    ReadingSessionTimer(onSessionEnd)
    val colors = LocalKagiriColors.current
    val readerHazeState = rememberHazeState()
    val context = LocalContext.current
    val store = remember(settingsStore, context) {
        settingsStore ?: KagiriSettingsStore(context.applicationContext)
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var showOverlay by remember { mutableStateOf(true) }
    var activeSheet by remember { mutableStateOf<NovelSheet?>(null) }
    var showGlossary by remember { mutableStateOf(false) }
    var novelAutoscrollRunning by remember { mutableStateOf(false) }
    LaunchedEffect(chapterId, chapterTitle) {
        novelAutoscrollRunning = false
    }
    var savedStyle by remember(store) { mutableStateOf(store.novelStyle) }
    var draftStyle by remember(store) { mutableStateOf<NovelStyleSettings?>(null) }
    val style = draftStyle ?: savedStyle
    var savedMore by remember(store) {
        mutableStateOf(
            store.novelMore.copy(
                autoscrollFloatingEnabled = store.novelAutoscrollFloatingEnabled,
                autoscrollSpeedDpPerSec = store.novelAutoscrollSpeedDpPerSec,
            ),
        )
    }
    var draftMore by remember(store) { mutableStateOf<NovelMoreSettings?>(null) }
    val more = draftMore ?: savedMore
    LaunchedEffect(
        savedMore.readingMode,
        savedMore.autoscrollFloatingEnabled,
        activeSheet,
        showGlossary,
    ) {
        if (savedMore.readingMode == "pages" ||
            !savedMore.autoscrollFloatingEnabled || activeSheet != null || showGlossary
        ) {
            novelAutoscrollRunning = false
        }
    }
    var highlights by remember(store, bookId, chapterId) {
        mutableStateOf(store.novelHighlights(bookId, chapterId))
    }
    val customFontFamily = remember(style.customFontPath, style.fontFamily) {
        if (style.fontFamily == "custom" && style.customFontPath.isNotBlank()) {
            runCatching { FontFamily(Font(File(style.customFontPath))) }.getOrNull()
        } else {
            null
        }
    }
    val readerFontFamily = customFontFamily ?: when (style.fontFamily) {
        "serif" -> FontFamily.Serif
        "sans" -> FontFamily.SansSerif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Default
    }

    fun copyPickedFile(uri: Uri, prefix: String): Pair<String, String>? {
        val name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { prefix } ?: prefix
        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(context.filesDir, "novel-reader/$prefix-$safeName")
        return runCatching {
            target.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            target.absolutePath to name
        }.getOrNull()
    }

    val customFontLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            copyPickedFile(uri, "font")?.let { (path, name) ->
                val base = draftStyle ?: savedStyle
                draftStyle = base.copy(
                    fontFamily = "custom",
                    customFontPath = path,
                    customFontName = name,
                )
            }
        }
    }
    val customBackgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            copyPickedFile(uri, "background")?.let { (path, name) ->
                val base = draftStyle ?: savedStyle
                draftStyle = base.copy(
                    customBackgroundPath = path,
                    customBackgroundName = name,
                )
            }
        }
    }

    val activity = context as? Activity
    DisposableEffect(activity, more.keepScreenOn) {
        if (more.keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    DisposableEffect(activity, more.fullscreen, showOverlay, activeSheet) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (more.fullscreen && !showOverlay && activeSheet == null) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    var translationMode by remember(store) { mutableStateOf(store.readingTranslationMode) }
    var novelTranslationEnabled by remember(store) {
        mutableStateOf(store.translationEnabled)
    }
    var savedTranslationOverride by remember(store, bookId) {
        mutableStateOf(store.novelTranslationOverride(bookId))
    }
    var draftTranslationOverride by remember(store, bookId) {
        mutableStateOf<NovelTranslationOverride?>(null)
    }
    var draftTranslationEnabled by remember(store) { mutableStateOf<Boolean?>(null) }
    var draftTranslationMode by remember(store) { mutableStateOf<String?>(null) }
    var recentLanguagePairs by remember(store) {
        mutableStateOf(store.recentLanguagePairs)
    }
    var favoriteLanguages by remember(store) {
        mutableStateOf(store.favoriteLanguages)
    }
    var translatedParagraphs by remember(paragraphs) {
        mutableStateOf<Map<Int, String>>(emptyMap())
    }
    var translating by remember { mutableStateOf(false) }
    var translatedCount by remember { mutableIntStateOf(0) }
    var translationError by remember { mutableStateOf<String?>(null) }
    var translationJob by remember { mutableStateOf<Job?>(null) }

    fun saveTranslationDraft() {
        val override = draftTranslationOverride ?: savedTranslationOverride
        savedTranslationOverride = override
        store.setNovelTranslationOverride(bookId, override)
        draftTranslationMode?.let { mode ->
            translationMode = mode
            store.readingTranslationMode = mode
        }
        draftTranslationEnabled?.let { enabled ->
            novelTranslationEnabled = enabled
            store.translationEnabled = enabled
        }
        val source = override.sourceLang.ifBlank { store.translationSourceLang }
        val target = override.targetLang.ifBlank { store.translationTargetLang }
        recentLanguagePairs = updatedRecentLanguagePairs(
            recentLanguagePairs,
            source to target,
        )
        store.recentLanguagePairs = recentLanguagePairs
        draftTranslationOverride = null
        draftTranslationEnabled = null
        draftTranslationMode = null
    }

    fun translateChapter() {
        if (translating || paragraphs.isEmpty()) return
        saveTranslationDraft()
        translationError = null
        translating = true
        translatedCount = translatedParagraphs.size
        val override = savedTranslationOverride
        translationJob = scope.launch {
            try {
                val repository =
                    (context.applicationContext as? KagiriApplication)?.database?.let { db ->
                        KagiriRepository(context.applicationContext, store, db)
                    }
                val pending = paragraphs.withIndex()
                    .filter { (index, _) -> !translatedParagraphs.containsKey(index) }
                if (repository != null) {
                    val results = repository.translateAll(
                        pending.map { it.value },
                        bookId = bookId,
                        chapterId = chapterId,
                        providerOverride = override.provider,
                        sourceLangOverride = override.sourceLang,
                        targetLangOverride = override.targetLang,
                    ) { position, result ->
                        result.onSuccess { translated ->
                            translatedParagraphs =
                                translatedParagraphs + (pending[position].index to translated)
                            translatedCount = translatedParagraphs.size
                        }
                    }
                    results.firstOrNull { it.isFailure }?.exceptionOrNull()?.let { error ->
                        if (error is CancellationException) throw error
                        translationError = error.message ?: tr("Translation failed.")
                    }
                    return@launch
                }
                val translateFn = onTranslate
                if (translateFn == null) {
                    translationError = tr("Translation is not available yet. Try again in a moment.")
                    return@launch
                }
                for ((index, paragraph) in pending) {
                    val result = translateFn(paragraph)
                    result.fold(
                        onSuccess = { translated ->
                            translatedParagraphs = translatedParagraphs + (index to translated)
                            translatedCount = translatedParagraphs.size
                        },
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            translationError = error.message ?: tr("Translation failed.")
                            return@launch
                        },
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } finally {
                translating = false
                translationJob = null
            }
        }
    }

    var ttsSettings by remember(store) { mutableStateOf(store.novelTts) }
    val speechState by KagiriSpeech.state.collectAsState()
    val speechVoices by KagiriSpeech.voices.collectAsState()
    val speechEngines by KagiriSpeech.engines.collectAsState()
    val ttsReady = speechState.engineReady
    val ttsActive = speechState.isActive
    val ttsSpeaking = speechState.isSpeaking
    val ttsPaused = speechState.isPaused
    val ttsChapterIndex = chapters.indexOfFirst {
        chapterId != null && it.dbId == chapterId
    }.takeIf { it >= 0 } ?: tocEntries.indexOf(chapterTitle)
    val speechForThisChapter = speechState.chapter?.let { playing ->
        (chapterId != null && playing.chapterId == chapterId) ||
            (playing.chapterIndex >= 0 && playing.chapterIndex == ttsChapterIndex &&
                playing.bookId == bookId)
    } ?: false
    val speakingIndex = if (speechForThisChapter && (ttsSpeaking || ttsPaused)) {
        speechState.paragraphIndex
    } else {
        -1
    }
    val ttsParagraphCount = speechState.chapter?.paragraphCount ?: paragraphs.size
    val ttsVoices = speechVoices.map { voice ->
        TtsVoiceUi(
            id = voice.id,
            name = voice.name,
            enginePackage = voice.enginePackage,
            engineLabel = voice.engineLabel,
            locale = Locale.forLanguageTag(voice.localeTag),
            quality = voice.quality,
            networkRequired = voice.networkRequired,
        )
    }
    val ttsEngines = speechEngines.map { TtsEngineUi(it.packageName, it.label) }
    var localTtsError by remember { mutableStateOf<String?>(null) }
    val ttsError = localTtsError ?: speechState.error

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        KagiriSpeech.setNotificationsBlocked(!granted)
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            KagiriSpeech.setNotificationsBlocked(false)
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        KagiriSpeech.setNotificationsBlocked(!granted)
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun updateTtsSettings(value: NovelTtsSettings) {
        ttsSettings = value.normalized()
        store.novelTts = ttsSettings
        KagiriSpeech.applySettings(context, ttsSettings)
    }

    LaunchedEffect(store) {
        KagiriSpeech.prepare(context, ttsSettings)
    }

    val latestOnAdvanceChapter by rememberUpdatedState(onAdvanceChapter)
    val latestOnTocEntry by rememberUpdatedState(onTocEntry)
    DisposableEffect(Unit) {
        val token = KagiriSpeech.registerChapterHandler { index, completedCurrent ->
            val advance = latestOnAdvanceChapter
            if (advance != null) {
                advance.invoke(index, completedCurrent)
            } else {
                latestOnTocEntry?.invoke(index)
            }
        }
        onDispose { KagiriSpeech.unregisterChapterHandler(token) }
    }

    fun speakFrom(startIndex: Int, freshSleepTimer: Boolean = true) {
        if (paragraphs.isEmpty()) {
            localTtsError = tr("No text returned for this chapter.")
            return
        }
        localTtsError = null
        if (freshSleepTimer) requestNotificationPermissionIfNeeded()
        val first = startIndex.coerceIn(0, paragraphs.lastIndex)
        val segments = mutableListOf<SpeechSegment>()
        for (index in first..paragraphs.lastIndex) {
            val original = paragraphs[index]
            val translated = translatedParagraphs[index]
            novelTranslationDisplayOrder(
                translationEnabled = novelTranslationEnabled,
                parallelMode = translationMode,
                hasTranslation = translated != null,
            ).forEach { kind ->
                val isTranslation = kind == NovelTextKind.TRANSLATION
                splitSpeechText(if (isTranslation) translated.orEmpty() else original)
                    .forEach { chunk ->
                        segments += SpeechSegment(index, chunk, isTranslation)
                    }
            }
        }
        KagiriSpeech.startChapter(
            context = context,
            chapter = SpeechChapter(
                bookTitle = bookTitle,
                chapterTitle = chapterTitle,
                bookId = bookId,
                chapterId = chapterId,
                chapterIndex = ttsChapterIndex,
                paragraphCount = paragraphs.size,
                hasPreviousChapter = ttsChapterIndex > 0,
                hasNextChapter = ttsChapterIndex in 0 until tocEntries.lastIndex,
            ),
            chapterSegments = segments,
            newSettings = ttsSettings,
            originalLang = savedTranslationOverride.sourceLang
                .ifBlank { store.translationSourceLang },
            translationLang = savedTranslationOverride.targetLang
                .ifBlank { store.translationTargetLang },
            freshSleepTimer = freshSleepTimer,
        )
    }

    fun pauseTts() = KagiriSpeech.pause()

    fun resumeTts() {
        localTtsError = null
        KagiriSpeech.resume(context)
    }

    fun stopTts() = KagiriSpeech.stop()

    LaunchedEffect(speakingIndex, ttsSpeaking) {
        if (ttsSpeaking) novelAutoscrollRunning = false
        if (ttsSpeaking && speakingIndex >= 0 && more.readingMode == "feed") {
            listState.animateScrollToItem(speakingIndex + 1, 0)
        }
    }

    val displayChapterTitle = readerChapterHeading(chapterTitle)
    val displayParagraphs = remember(paragraphs, chapterTitle) {
        novelParagraphsWithoutDuplicateHeading(paragraphs, chapterTitle)
    }
    val displayBlocks = remember(blocks, paragraphs, chapterTitle) {
        val source = blocks.ifEmpty { paragraphs.map { NovelBlock.Text(it) } }
        var textIndex = -1
        val indexed = source.map { block ->
            if (block is NovelBlock.Text) {
                textIndex += 1
                textIndex to block
            } else {
                -1 to block
            }
        }
        val firstText = indexed.firstOrNull()
            ?.takeIf { it.second is NovelBlock.Text }
        if (firstText != null &&
            isChapterHeadingText(chapterTitle) &&
            readerChapterHeading((firstText.second as NovelBlock.Text).text) ==
            readerChapterHeading(chapterTitle)
        ) {
            indexed - firstText
        } else {
            indexed
        }
    }
    var seekFraction by remember { mutableFloatStateOf(-1f) }
    val progressFraction by remember(displayBlocks.size) {
        derivedStateOf {
            if (displayBlocks.isEmpty()) 0f
            else {
                val visible = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                (visible.toFloat() / displayBlocks.size).coerceIn(0f, 1f)
            }
        }
    }
    val currentNovelProgressCallback by rememberUpdatedState(onReadingProgress)
    val latestNovelProgress = remember(chapterId, displayBlocks.size) {
        mutableStateOf<Pair<Int, Boolean>?>(null)
    }
    LaunchedEffect(bookId, chapterId, displayBlocks.size, isLoading, loadError) {
        val total = displayBlocks.size
        if (bookId == null || chapterId == null || total <= 0 ||
            isLoading || loadError != null
        ) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo
            val furthest = visible.maxOfOrNull { it.index } ?: 0
            val lastVisible = visible.lastOrNull { it.index == total }
            val atEnd = lastVisible != null && !listState.canScrollForward &&
                lastVisible.offset + lastVisible.size <=
                layout.viewportEndOffset + 2
            val position = if (atEnd) {
                total
            } else {
                furthest.coerceIn(0, (total - 1).coerceAtLeast(0))
            }
            position to atEnd
        }.distinctUntilChanged().collectLatest { progress ->
            delay(350L)
            if (progress.first > 0) {
                latestNovelProgress.value = progress
                currentNovelProgressCallback(
                    bookId,
                    chapterId,
                    progress.first,
                    total,
                    progress.second,
                )
            }
        }
    }
    DisposableEffect(bookId, chapterId, displayBlocks.size, latestNovelProgress) {
        val total = displayBlocks.size
        onDispose {
            latestNovelProgress.value?.let { progress ->
                currentNovelProgressCallback(
                    bookId,
                    chapterId,
                    progress.first,
                    total,
                    progress.second,
                )
            }
        }
    }

    val novelChapterIndex = chapters.indexOfFirst {
        chapterId != null && it.dbId == chapterId
    }.takeIf { it >= 0 }
        ?: tocEntries.indexOf(chapterTitle).takeIf { it >= 0 }
        ?: tocEntries.indexOfFirst {
            readerChapterHeading(it) == displayChapterTitle
        }
    LaunchedEffect(
        speechState.status,
        speechState.pendingChapterIndex,
        novelChapterIndex,
        paragraphs,
        isLoading,
        loadError,
    ) {
        if (speechState.status == SpeechStatus.LoadingChapter &&
            speechState.pendingChapterIndex == novelChapterIndex
        ) {
            when {
                loadError != null -> KagiriSpeech.failChapterLoad(loadError)
                !isLoading && paragraphs.isNotEmpty() ->
                    speakFrom(0, freshSleepTimer = false)
            }
        }
    }
    val novelEndOverscroll = rememberEndOverscrollConnection(
        chapterKey = chapterTitle,
        enabled = !isLoading && loadError == null && displayBlocks.isNotEmpty() &&
            novelChapterIndex in 0 until tocEntries.lastIndex && activeSheet == null,
        atEnd = { !listState.canScrollForward },
        onNextChapter = {
            if (onAdvanceChapter != null) {
                onAdvanceChapter.invoke(novelChapterIndex + 1, true)
            } else {
                onTocEntry?.invoke(novelChapterIndex + 1)
            }
        },
    )

    val novelPages = remember(displayBlocks, style.fontSizeSp) {
        novelPages(displayBlocks, style.fontSizeSp)
    }
    val pagerState = rememberPagerState(pageCount = { novelPages.size.coerceAtLeast(1) })
    var restoredNovelChapterKey by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(chapterId, chapterTitle, displayBlocks.size, isLoading, loadError) {
        val key = chapterId ?: chapterTitle
        if (displayBlocks.isEmpty() || isLoading || loadError != null ||
            restoredNovelChapterKey == key
        ) {
            return@LaunchedEffect
        }
        restoredNovelChapterKey = key
        val blockIndex = resumeChapterIndex(
            initialReadingPosition,
            initialReadingTotal,
            displayBlocks.size,
        )
        listState.scrollToItem(blockIndex + 1, 0)
        val pageIndex = novelPages.indexOfFirst { pageBlocks ->
            pageBlocks.any { it.first >= blockIndex }
        }.takeIf { it >= 0 } ?: novelPages.lastIndex.coerceAtLeast(0)
        pagerState.scrollToPage(pageIndex)
    }
    LaunchedEffect(more.readingMode, novelPages.size, speakingIndex) {
        if (more.readingMode == "pages" && speakingIndex >= 0) {
            val page = novelPages.indexOfFirst { pageBlocks ->
                pageBlocks.any { it.first == speakingIndex }
            }
            if (page >= 0 && page != pagerState.currentPage) {
                pagerState.animateScrollToPage(page)
            }
        }
    }
    LaunchedEffect(
        more.readingMode,
        pagerState.currentPage,
        novelPages,
        bookId,
        chapterId,
    ) {
        if (more.readingMode != "pages" || bookId == null || chapterId == null ||
            novelPages.isEmpty()
        ) {
            return@LaunchedEffect
        }
        delay(350L)
        val pageBlocks = novelPages.getOrElse(pagerState.currentPage) { emptyList() }
        val furthestText = pageBlocks.map { it.first }.maxOrNull() ?: 0
        val position = if (pagerState.currentPage == novelPages.lastIndex) {
            displayBlocks.size
        } else {
            (furthestText + 1).coerceIn(
                1,
                (displayBlocks.size - 1).coerceAtLeast(1),
            )
        }
        latestNovelProgress.value =
            position to (pagerState.currentPage == novelPages.lastIndex)
        currentNovelProgressCallback(
            bookId,
            chapterId,
            position,
            displayBlocks.size,
            pagerState.currentPage == novelPages.lastIndex,
        )
    }
    val pageProgressFraction = if (novelPages.isEmpty()) {
        0f
    } else {
        ((pagerState.currentPage + 1).toFloat() / novelPages.size).coerceIn(0f, 1f)
    }
    val shownProgressFraction = if (more.readingMode == "pages") {
        pageProgressFraction
    } else {
        progressFraction
    }
    AutoscrollEffect(
        listState = listState,
        running = novelAutoscrollRunning && more.readingMode != "pages",
        speedDpPerSec = { savedMore.autoscrollSpeedDpPerSec },
        onFinished = { novelAutoscrollRunning = false },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                novelColor(style.backgroundColor, colors.backgroundDeep),
            ),
    ) {
        if (style.customBackgroundPath.isNotBlank()) {
            BoundedAsyncImage(
                data = File(style.customBackgroundPath),
                widthPx = 1080,
                heightPx = 1920,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.backgroundDeep.copy(alpha = 0.42f)),
            )
        }
        val tapModifier = Modifier.pointerInput(more.menuTapCount, activeSheet) {
            detectTapGestures(
                onTap = {
                    if (more.menuTapCount == 1 && activeSheet == null) {
                        showOverlay = !showOverlay
                    }
                },
                onDoubleTap = {
                    if (more.menuTapCount == 2 && activeSheet == null) {
                        showOverlay = !showOverlay
                    }
                },
            )
        }
        if (more.readingMode == "pages") {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(readerHazeState)
                    .testTag("novelReaderPages")
                    .statusBarsPadding()
                    .then(tapModifier),
            ) { page ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = style.leftMarginDp.dp,
                        end = style.rightMarginDp.dp,
                        top = (76 + style.topMarginDp).dp,
                        bottom = (192 + style.bottomMarginDp).dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(
                        style.paragraphSpacingDp.dp,
                    ),
                ) {
                    if (page == 0) {
                        item {
                            Text(
                                displayChapterTitle,
                                color = novelColor(style.textColor, colors.onSurface),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = readerFontFamily,
                            )
                        }
                    }
                    if (isLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = colors.cyan)
                            }
                        }
                    } else if (loadError != null) {
                        item {
                            Text(loadError, color = colors.danger, fontSize = 14.sp)
                        }
                    } else if (displayBlocks.isEmpty()) {
                        item {
                            Text(
                                tr("No content returned for this chapter."),
                                color = colors.onSurfaceVariant,
                                fontSize = 14.sp,
                            )
                        }
                    }
                    itemsIndexed(novelPages.getOrElse(page) { emptyList() }) { _, (index, block) ->
                        if (block is NovelBlock.Image) {
                            NovelInlineImage(block)
                        } else {
                            NovelParagraphBlock(
                                index = index,
                                paragraph = (block as NovelBlock.Text).text,
                                translated = translatedParagraphs[index],
                                translationMode = translationMode,
                                translationEnabled = novelTranslationEnabled,
                                style = style,
                                fontFamily = readerFontFamily,
                                selectable = more.selectableText,
                                highlighted = index in highlights,
                                speaking = ttsSpeaking && speakingIndex == index,
                                onToggleHighlight = if (more.manualHighlight) {
                                    {
                                        highlights = if (index in highlights) {
                                            highlights - index
                                        } else {
                                            highlights + index
                                        }
                                        store.setNovelHighlights(
                                            bookId,
                                            chapterId,
                                            highlights,
                                        )
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(novelEndOverscroll)
                    .hazeSource(readerHazeState)
                    .testTag("novelReaderList")
                    .statusBarsPadding()
                    .then(
                        Modifier.stopAutoscrollOnDrag(novelAutoscrollRunning) {
                            novelAutoscrollRunning = false
                        },
                    )
                    .then(tapModifier),
                contentPadding = PaddingValues(
                    start = style.leftMarginDp.dp,
                    end = style.rightMarginDp.dp,
                    top = (76 + style.topMarginDp).dp,
                    bottom = (192 + style.bottomMarginDp).dp,
                ),
                verticalArrangement = Arrangement.spacedBy(style.paragraphSpacingDp.dp),
            ) {
                item {
                    Text(
                        displayChapterTitle,
                        color = novelColor(style.textColor, colors.onSurface),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = readerFontFamily,
                    )
                }
                if (isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = colors.cyan)
                        }
                    }
                } else if (loadError != null) {
                    item {
                        Text(loadError, color = colors.danger, fontSize = 14.sp)
                    }
                } else if (displayBlocks.isEmpty()) {
                    item {
                        Text(
                            tr("No content returned for this chapter."),
                            color = colors.onSurfaceVariant,
                            fontSize = 14.sp,
                        )
                    }
                }
                itemsIndexed(displayBlocks) { _, (index, block) ->
                    if (block is NovelBlock.Image) {
                        NovelInlineImage(block)
                    } else {
                        NovelParagraphBlock(
                            index = index,
                            paragraph = (block as NovelBlock.Text).text,
                            translated = translatedParagraphs[index],
                            translationMode = translationMode,
                            translationEnabled = novelTranslationEnabled,
                            style = style,
                            fontFamily = readerFontFamily,
                            selectable = more.selectableText,
                            highlighted = index in highlights,
                            speaking = ttsSpeaking && speakingIndex == index,
                            onToggleHighlight = if (more.manualHighlight) {
                                {
                                    highlights = if (index in highlights) {
                                        highlights - index
                                    } else {
                                        highlights + index
                                    }
                                    store.setNovelHighlights(
                                        bookId,
                                        chapterId,
                                        highlights,
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showOverlay && activeSheet == null && !showGlossary,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            ReaderTopBar(
                bookTitle = bookTitle,
                chapterTitle = chapterTitle,
                onBack = onBack,
                onTitleClick = if (tocEntries.isNotEmpty()) {
                    { activeSheet = NovelSheet.CHAPTERS }
                } else {
                    null
                },
                bottomPadding = 16.dp,
                denseScrim = true,
            ) {
                ReaderTopBarIcon(
                    KagiriIcons.Download,
                    tr("Download chapter"),
                    onClick = onDownloadChapter,
                )
                ReaderTopBarIcon(
                    KagiriIcons.Globe,
                    tr("Open web page"),
                    onClick = {
                        mangaChapterWebUrl(chapterUrl)?.let { url ->
                            onOpenWebPage(url, bookTitle.ifBlank { chapterTitle })
                        }
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = savedMore.autoscrollFloatingEnabled &&
                savedMore.readingMode != "pages" && activeSheet == null && !showGlossary,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    bottom = if (showOverlay) 150.dp else 24.dp,
                ),
        ) {
            AutoscrollPill(
                running = novelAutoscrollRunning,
                hazeState = readerHazeState,
            ) { novelAutoscrollRunning = !novelAutoscrollRunning }
        }

        if (ttsSettings.floatingPlayer && ttsActive) {
            KagiriGlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = if (showOverlay) 150.dp else 24.dp),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                hazeState = readerHazeState,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            when {
                                ttsSpeaking -> tr("Reading aloud")
                                ttsPaused -> tr("TTS paused")
                                else -> tr("Loading chapter...")
                            },
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            tr("Paragraph %s / %s").format(
                                (speechState.paragraphIndex + 1).coerceAtLeast(1),
                                ttsParagraphCount,
                            ),
                            color = colors.onSurfaceVariant,
                            fontSize = 11.5.sp,
                        )
                    }
                    Text(
                        if (ttsPaused) tr("Resume") else tr("Pause"),
                        color = colors.cyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                if (ttsPaused) resumeTts() else pauseTts()
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                    Text(
                        tr("Stop"),
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { stopTts() }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showOverlay && activeSheet == null && !showGlossary,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderBottomPanel(hazeState = readerHazeState) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (ttsSettings.miniPlayer) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    when {
                                        ttsSpeaking -> tr("Reading aloud")
                                        ttsPaused -> tr("TTS paused")
                                        ttsActive -> tr("Loading chapter...")
                                        else -> "Text-to-speech"
                                    },
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    if (ttsActive && speechState.paragraphIndex >= 0) {
                                        tr("Paragraph %s / %s").format(
                                            speechState.paragraphIndex + 1,
                                            ttsParagraphCount,
                                        )
                                    } else {
                                        tr("Ready")
                                    },
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                )
                            }
                            Text(
                                when {
                                    ttsPaused -> tr("Resume")
                                    ttsActive -> tr("Pause")
                                    else -> tr("Start")
                                },
                                color = colors.cyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        when {
                                            ttsPaused -> resumeTts()
                                            ttsActive -> pauseTts()
                                            else -> speakFrom(
                                                (listState.firstVisibleItemIndex - 1)
                                                    .coerceIn(
                                                        0,
                                                        (paragraphs.size - 1).coerceAtLeast(0),
                                                    ),
                                            )
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                            if (ttsActive) {
                                Text(
                                    tr("Stop"),
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { stopTts() }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                    if (tocEntries.isNotEmpty()) {
                        val chapterIndex = novelChapterIndex
                        ReaderChapterNavRow(
                            currentLabel = (chapterIndex + 1).coerceAtLeast(1).toString(),
                            totalLabel = tocEntries.size.toString(),
                            percent = (shownProgressFraction * 100).toInt()
                                .coerceIn(0, 100),
                            canGoPrevious = chapterIndex > 0,
                            canGoNext = chapterIndex in 0 until tocEntries.lastIndex,
                            onPrevious = { onTocEntry?.invoke(chapterIndex - 1) },
                            onNext = {
                                val atEnd = if (more.readingMode == "pages") {
                                    novelPages.isNotEmpty() &&
                                        pagerState.currentPage == novelPages.lastIndex
                                } else {
                                    val layout = listState.layoutInfo
                                    val lastVisible = layout.visibleItemsInfo
                                        .lastOrNull {
                                            it.index == displayBlocks.size
                                        }
                                    lastVisible != null &&
                                        !listState.canScrollForward &&
                                        lastVisible.offset + lastVisible.size <=
                                        layout.viewportEndOffset + 2
                                }
                                if (onAdvanceChapter != null) {
                                    onAdvanceChapter.invoke(chapterIndex + 1, atEnd)
                                } else {
                                    onTocEntry?.invoke(chapterIndex + 1)
                                }
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ReaderActionButton(
                            label = "TTS",
                            icon = KagiriIcons.Play,
                            selected = activeSheet == NovelSheet.TTS || ttsActive,
                            onClick = { activeSheet = NovelSheet.TTS },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                        ReaderActionButton(
                            label = "Translation",
                            icon = KagiriIcons.Translate,
                            selected = activeSheet == NovelSheet.TRANSLATION,
                            onClick = {
                                draftTranslationOverride = savedTranslationOverride
                                draftTranslationEnabled = novelTranslationEnabled
                                draftTranslationMode = translationMode
                                activeSheet = NovelSheet.TRANSLATION
                            },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                        ReaderActionButton(
                            label = tr("Style"),
                            icon = null,
                            selected = activeSheet == NovelSheet.AA,
                            onClick = {
                                draftStyle = savedStyle
                                activeSheet = NovelSheet.AA
                            },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                        ReaderActionButton(
                            label = tr("More"),
                            icon = KagiriIcons.MoreVertical,
                            selected = activeSheet == NovelSheet.MORE,
                            onClick = {
                                draftMore = savedMore
                                activeSheet = NovelSheet.MORE
                            },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        when (activeSheet) {
            NovelSheet.CHAPTERS -> ReaderSheet(
                title = tr("Chapters"),
                hazeState = readerHazeState,
                onClose = { activeSheet = null },
            ) {
                if (tocEntries.isNotEmpty()) {
                    val orderedToc = orderChapters(
                        chapters = tocEntries.withIndex().toList(),
                        newestFirst = store.chapterOrderNewestFirst,
                        number = { indexed ->
                            chapters.getOrNull(indexed.index)?.let { chapter ->
                                    chapter.sortNumber
                                        ?: chapter.number.removePrefix("Ch. ").toDoubleOrNull()
                                }
                                ?: indexed.index.toDouble()
                        },
                        tieBreaker = { it.index.toLong() },
                    )
                    orderedToc.forEach { indexed ->
                        val index = indexed.index
                        val entry = indexed.value
                        val chapter = chapters.getOrNull(index)
                        val isCurrent = index == novelChapterIndex || entry == chapterTitle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onTocEntry?.invoke(index)
                                    activeSheet = null
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry,
                                    color = if (isCurrent) colors.selectedNavContent else colors.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = if (isCurrent) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                chapter?.progressPercent?.takeIf { it in 1..99 }?.let {
                                    Text(
                                        tr("%s%% read").format(it),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            if (chapter?.isTranslated == true) {
                                Icon(
                                    KagiriIcons.Translate,
                                    contentDescription = tr("Translation available"),
                                    tint = colors.cyan,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            if (chapter?.isDownloaded == true) {
                                Icon(
                                    KagiriIcons.Download,
                                    contentDescription = tr("Downloaded"),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            when {
                                isCurrent -> Text(
                                    tr("Current"),
                                    color = colors.cyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                chapter?.isRead == true -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        KagiriIcons.Check,
                                        contentDescription = null,
                                        tint = colors.cyan,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        tr("Read"),
                                        color = colors.cyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        chapterTitle,
                        color = colors.cyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        tr("The book chapter list is not available in the reader yet."),
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
                if (paragraphs.size > 1) {
                    var jumpTarget by remember(paragraphs.size) {
                        mutableFloatStateOf(
                            (listState.firstVisibleItemIndex).coerceIn(1, paragraphs.size).toFloat(),
                        )
                    }
                    Text(
                        tr("Jump to paragraph %s / %s").format(jumpTarget.toInt(), paragraphs.size),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    Slider(
                        value = jumpTarget,
                        onValueChange = { jumpTarget = it },
                        valueRange = 1f..paragraphs.size.toFloat(),
                        steps = (paragraphs.size - 2).coerceAtLeast(0),
                        colors = readerSliderColors(),
                    )
                    KagiriPrimaryButton(
                        text = tr("Go"),
                        onClick = {
                            val target = jumpTarget.toInt().coerceIn(1, paragraphs.size)
                            scope.launch { listState.scrollToItem(target, 0) }
                            activeSheet = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            NovelSheet.TTS -> NovelTtsSheet(
                settings = ttsSettings,
                voices = ttsVoices,
                engines = ttsEngines,
                ready = ttsReady,
                speaking = ttsActive && !ttsPaused,
                paused = ttsPaused,
                status = buildString {
                    append(
                        when {
                            speechState.status == SpeechStatus.LoadingChapter ->
                                tr("Loading chapter...")
                            !ttsReady && ttsActive ->
                                tr("Starting text to speech...")
                            ttsSpeaking && speechState.paragraphIndex >= 0 ->
                                tr("Reading paragraph %s / %s").format(
                                    speechState.paragraphIndex + 1,
                                    ttsParagraphCount,
                                )
                            ttsPaused ->
                                tr("Paused at paragraph %s / %s").format(
                                    (speechState.paragraphIndex + 1).coerceAtLeast(1),
                                    ttsParagraphCount,
                                )
                            !ttsReady -> tr("Starting text to speech...")
                            else -> ""
                        },
                    )
                    if (ttsActive && speechState.notificationsBlocked) {
                        if (isNotEmpty()) append(" ")
                        append(
                            tr(
                                "Notifications are off, so playback controls " +
                                    "will not show in the notification shade.",
                            ),
                        )
                    }
                },
                error = ttsError,
                hazeState = readerHazeState,
                onSettingsChange = { updateTtsSettings(it) },
                onStart = {
                    if (ttsPaused) {
                        resumeTts()
                    } else {
                        speakFrom(
                            (listState.firstVisibleItemIndex - 1)
                                .coerceIn(0, (paragraphs.size - 1).coerceAtLeast(0)),
                        )
                    }
                },
                onPause = { pauseTts() },
                onStop = { stopTts() },
                onPreviewVoice = { voice ->
                    KagiriSpeech.previewVoice(
                        context = context,
                        voiceId = voice?.id,
                        localeTag = voice?.locale?.toLanguageTag()
                            ?: Locale.getDefault().toLanguageTag(),
                        text = tr("This is a preview of the selected voice."),
                    )
                },
                onClose = { activeSheet = null },
            )
            NovelSheet.TRANSLATION -> NovelTranslationSheet(
                enabled = draftTranslationEnabled ?: novelTranslationEnabled,
                mode = draftTranslationMode ?: translationMode,
                providerOverride = (draftTranslationOverride
                    ?: savedTranslationOverride).provider,
                globalProvider = store.translationProvider,
                sourceOverride = (draftTranslationOverride
                    ?: savedTranslationOverride).sourceLang,
                targetOverride = (draftTranslationOverride
                    ?: savedTranslationOverride).targetLang,
                globalSource = store.translationSourceLang,
                globalTarget = store.translationTargetLang,
                recentPairs = recentLanguagePairs,
                favoriteLanguages = favoriteLanguages,
                translating = translating,
                translatedCount = translatedParagraphs.size,
                paragraphCount = paragraphs.size,
                error = translationError,
                hazeState = readerHazeState,
                onEnabledChange = { draftTranslationEnabled = it },
                onModeChange = { draftTranslationMode = it },
                onProviderChange = { provider ->
                    draftTranslationOverride = (draftTranslationOverride
                        ?: savedTranslationOverride).copy(provider = provider)
                },
                onLanguagePairChange = { source, target ->
                    draftTranslationOverride = (draftTranslationOverride
                        ?: savedTranslationOverride).copy(
                        sourceLang = source,
                        targetLang = target,
                    )
                },
                onRecentPairsChange = {
                    recentLanguagePairs = it
                    store.recentLanguagePairs = it
                },
                onFavoriteLanguagesChange = {
                    favoriteLanguages = it
                    store.favoriteLanguages = it
                },
                onTranslateChapter = {
                    draftTranslationEnabled = true
                    translateChapter()
                },
                onCancelTranslation = { translationJob?.cancel() },
                onClose = {
                    draftTranslationOverride = null
                    draftTranslationEnabled = null
                    draftTranslationMode = null
                    activeSheet = null
                },
                onSave = {
                    saveTranslationDraft()
                    activeSheet = null
                    if (novelTranslationEnabled && paragraphs.isNotEmpty()) {
                        translateChapter()
                    }
                },
            )
            NovelSheet.AA -> NovelStyleSheet(
                draft = draftStyle ?: savedStyle,
                hazeState = readerHazeState,
                onDraftChange = { draftStyle = it },
                onPickCustomFont = {
                    customFontLauncher.launch(
                        arrayOf(
                            "font/*",
                            "application/x-font-ttf",
                            "application/x-font-otf",
                            "application/octet-stream",
                        ),
                    )
                },
                onPickCustomBackground = {
                    customBackgroundLauncher.launch(arrayOf("image/*"))
                },
                onReset = { draftStyle = NovelStyleSettings() },
                onClose = {
                    draftStyle = null
                    activeSheet = null
                },
                onSave = {
                    savedStyle = (draftStyle ?: savedStyle).normalized()
                    store.novelStyle = savedStyle
                    draftStyle = null
                    activeSheet = null
                },
            )
            NovelSheet.MORE -> NovelMoreSheet(
                draft = draftMore ?: savedMore,
                hazeState = readerHazeState,
                onDraftChange = { draftMore = it },
                onOpenGlossary = {
                    activeSheet = null
                    draftMore = null
                    showGlossary = true
                },
                onClose = {
                    draftMore = null
                    activeSheet = null
                },
                onSave = {
                    savedMore = (draftMore ?: savedMore).normalized()
                    store.novelMore = savedMore
                    store.novelAutoscrollFloatingEnabled =
                        savedMore.autoscrollFloatingEnabled
                    store.novelAutoscrollSpeedDpPerSec =
                        savedMore.autoscrollSpeedDpPerSec
                    if (!savedMore.autoscrollFloatingEnabled) {
                        novelAutoscrollRunning = false
                    }
                    draftMore = null
                    activeSheet = null
                },
            )
            null -> Unit
        }
        if (showGlossary) {
            BookGlossaryOverlay(
                bookTitle = bookTitle,
                bookId = bookId,
                items = glossaryItems,
                globalItems = globalGlossaryItems,
                defaultSourceLang = store.novelTranslationOverride(bookId).sourceLang
                    .ifBlank { store.translationSourceLang },
                defaultTargetLang = store.novelTranslationOverride(bookId).targetLang
                    .ifBlank { store.translationTargetLang },
                onSaveTerm = onSaveGlossaryTerm,
                onDeleteTerm = onDeleteGlossaryTerm,
                onOpenCentralGlossary = {
                    showGlossary = false
                    onOpenCentralGlossary()
                },
                onDismiss = { showGlossary = false },
            )
        }
    }
}

internal fun isChapterHeadingText(title: String): Boolean =
    Regex(
        """(?i)\b(chapter|chap\.?|ch\.?|bab|prologue|epilogue)\b""",
    ).containsMatchIn(title) || title.any { it.isDigit() }

internal fun novelParagraphsWithoutDuplicateHeading(
    paragraphs: List<String>,
    chapterTitle: String,
): List<Pair<Int, String>> {
    val indexed = paragraphs.withIndex().map { it.index to it.value }
    val first = paragraphs.firstOrNull()?.trim().orEmpty()
    if (first.isBlank()) return indexed
    val heading = readerChapterHeading(chapterTitle)
    val titleParts = chapterTitle.split("·").map { it.trim() }.filter { it.isNotEmpty() }
    val duplicates = (titleParts + heading).map { it.lowercase() }.toSet()
    return if (isChapterHeadingText(chapterTitle) &&
        first.lowercase() in duplicates
    ) {
        indexed.drop(1)
    } else {
        indexed
    }
}

internal fun readerChapterHeading(chapterTitle: String): String {
    val parts = chapterTitle.split("·").map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return chapterTitle.trim()
    fun chapterNumber(text: String): String? =
        Regex("""(?i)^(ch\.?|chapter)\s*([0-9]+(?:\.[0-9]+)?)$""")
            .matchEntire(text)?.groupValues?.get(2)
    val numbers = parts.map { chapterNumber(it) }
    if (parts.size > 1 && numbers.all { it != null } &&
        numbers.distinct().size == 1
    ) {
        return "Chapter ${numbers.first()}"
    }
    val firstNumber = numbers.firstOrNull()
    if (firstNumber != null && parts.size > 1) {
        val rest = parts.drop(1).joinToString(" · ")
        val restHasChapterLabel = Regex(
            """(?i)^(ch\.?|chapter)\s*[0-9]+(?:\.[0-9]+)?\b.*""",
        ).matches(rest)
        return if (restHasChapterLabel) rest else "Chapter $firstNumber · $rest"
    }
    if (firstNumber != null) return "Chapter $firstNumber"
    return parts.joinToString(" · ")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderTopBar(
    bookTitle: String,
    chapterTitle: String,
    onBack: () -> Unit,
    onTitleClick: (() -> Unit)? = null,
    bottomPadding: androidx.compose.ui.unit.Dp = 32.dp,
    denseScrim: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    // Reader chrome sits over arbitrary page art, so its scrim and content stay
    // fixed black/white in both themes instead of following Light surfaces.
    val scrim = Color(0xFF000000)
    val contentColor = Color(0xFFF5F7FF)
    val textShadow = if (colors.isDark) {
        null
    } else {
        Shadow(
            color = Color.Black.copy(alpha = 0.45f),
            offset = Offset(0f, 1f),
            blurRadius = 6f,
        )
    }
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        val controller = window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }
        val previousLightStatusBars = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            if (controller != null && previousLightStatusBars != null) {
                controller.isAppearanceLightStatusBars = previousLightStatusBars
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                when {
                    colors.isDark && denseScrim -> Brush.verticalGradient(
                        listOf(
                            scrim.copy(alpha = 0.72f),
                            scrim.copy(alpha = 0.72f),
                        ),
                    )
                    colors.isDark -> Brush.verticalGradient(
                        listOf(
                            scrim.copy(alpha = 0.55f),
                            scrim.copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                    )
                    denseScrim -> Brush.verticalGradient(
                        0f to scrim.copy(alpha = 0.46f),
                        0.72f to scrim.copy(alpha = 0.30f),
                        1f to Color.Transparent,
                    )
                    else -> Brush.verticalGradient(
                        0f to scrim.copy(alpha = 0.46f),
                        0.65f to scrim.copy(alpha = 0.26f),
                        1f to Color.Transparent,
                    )
                },
            )
            .statusBarsPadding()
            .padding(start = 10.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                ReaderChromeIcon(
                    icon = KagiriIcons.ArrowBack,
                    description = tr("Back"),
                    tint = contentColor,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (onTitleClick != null) {
                            Modifier.semantics { contentDescription = tr("Chapter list") }
                        } else {
                            Modifier
                        },
                    )
                    .combinedClickable(
                        enabled = onTitleClick != null,
                        onClick = { onTitleClick?.invoke() },
                        onLongClick = { onTitleClick?.invoke() },
                    ),
            ) {
                if (bookTitle.isNotBlank()) {
                    Text(
                        text = bookTitle,
                        color = contentColor.copy(
                            alpha = when {
                                colors.isDark && denseScrim -> 0.65f
                                colors.isDark -> 0.80f
                                else -> 0.88f
                            },
                        ),
                        style = androidx.compose.ui.text.TextStyle(shadow = textShadow),
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = readerChapterHeading(chapterTitle),
                    color = contentColor,
                    style = androidx.compose.ui.text.TextStyle(shadow = textShadow),
                    fontFamily = KagiriDisplayFontFamily,
                    fontSize = 18.sp,
                    lineHeight = 22.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { trailing() }
        }
    }
}

@Composable
private fun ReaderTopBarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit = {},
    tint: Color? = null,
) {
    Box(
        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ReaderChromeIcon(
            icon = icon,
            description = description,
            tint = tint ?: Color(0xFFF5F7FF),
        )
    }
}

@Composable
private fun ReaderChromeIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
) {
    val colors = LocalKagiriColors.current
    Box(contentAlignment = Alignment.Center) {
        if (!colors.isDark) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.38f),
                modifier = Modifier
                    .offset(x = 0.dp, y = 1.dp)
                    .size(20.dp),
            )
        }
        Icon(
            icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

private val ReaderBadgeSlantShape = GenericShape { size, _ ->
    val slant = size.height / 4f
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
private fun ReaderChapterNavRow(
    currentLabel: String,
    totalLabel: String,
    percent: Int,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.onSurface.copy(alpha = 0.08f))
                .border(0.75.dp, colors.onSurface.copy(alpha = 0.12f), CircleShape)
                .clickable(enabled = canGoPrevious, onClick = onPrevious),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                KagiriIcons.ArrowBack,
                contentDescription = tr("Previous chapter"),
                tint = colors.onSurface.copy(alpha = if (canGoPrevious) 1f else 0.35f),
                modifier = Modifier.size(16.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(modifier = Modifier.background(colors.onSurface.copy(alpha = 0.14f))) {
                Box(
                    modifier = Modifier
                        .clip(ReaderBadgeSlantShape)
                        .background(colors.primaryAction)
                        .padding(start = 10.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    Text(
                        currentLabel,
                        color = Color(0xFFF5F7FF),
                        fontFamily = KagiriMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)) {
                    Text(
                        totalLabel,
                        color = colors.onSurface.copy(alpha = 0.85f),
                        fontFamily = KagiriMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Text(
                "$percent%",
                color = colors.onSurfaceVariant,
                fontFamily = KagiriMonoFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.onSurface.copy(alpha = 0.08f))
                .border(0.75.dp, colors.onSurface.copy(alpha = 0.12f), CircleShape)
                .clickable(enabled = canGoNext, onClick = onNext),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                KagiriIcons.ArrowBack,
                contentDescription = tr("Next chapter"),
                tint = colors.onSurface.copy(alpha = if (canGoNext) 1f else 0.35f),
                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = 180f },
            )
        }
    }
}

@Composable
private fun ReaderBottomPanel(
    hazeState: HazeState,
    content: @Composable BoxScope.() -> Unit,
) {
    KagiriGlassSurface(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(bottom = 16.dp)
            .widthIn(max = 366.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp),
        hazeState = hazeState,
        blurRadius = 32.dp,
        tintAlpha = 0.62f,
        frostingAlphaFactor = 0.9f,
        content = content,
    )
}

@Composable
private fun readerSliderColors() = kagiriSliderColors()

@Composable
private fun ReaderCompactSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    var widthPx by remember { mutableFloatStateOf(1f) }
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(24.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onFractionChange((offset.x / widthPx).coerceIn(0f, 1f))
                    onFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onFractionChange((offset.x / widthPx).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onFractionChange((change.position.x / widthPx).coerceIn(0f, 1f))
                    },
                    onDragEnd = onFinished,
                    onDragCancel = onFinished,
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.onSurface.copy(alpha = 0.28f)),
        )
        Box(
            Modifier
                .fillMaxWidth(clamped)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    colors.primaryActionBrush(),
                ),
        )
        Box(
            Modifier
                .offset(x = with(androidx.compose.ui.platform.LocalDensity.current) {
                    ((widthPx - 18.dp.toPx()) * clamped).toDp()
                })
                .size(18.dp)
                .clip(CircleShape)
                .background(Color(0xFFF5F7FF))
                .border(0.75.dp, Color.Black.copy(alpha = 0.18f), CircleShape),
        )
    }
}

@Composable
private fun ReaderActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(16.dp)
    val surface = modifier
        .height(if (stacked) 50.dp else 40.dp)
        .clip(shape)
        .background(
            when {
                selected -> colors.primary.copy(alpha = 0.35f)
                stacked -> Color.Transparent
                else -> colors.onSurface.copy(alpha = 0.06f)
            },
        )
        .border(
            0.75.dp,
            when {
                selected -> colors.cyan.copy(alpha = 0.45f)
                stacked -> Color.Transparent
                else -> colors.onSurface.copy(alpha = 0.10f)
            },
            shape,
        )
        .clickable(onClick = onClick)
    val glyph: @Composable () -> Unit = {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = colors.cyan,
                modifier = Modifier.size(if (stacked) 20.dp else 16.dp),
            )
        } else {
            Text(
                "Aa",
                color = colors.cyan,
                fontFamily = KagiriDisplayFontFamily,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    if (stacked) {
        Column(
            modifier = surface.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            glyph()
            Spacer(Modifier.height(4.dp))
            Text(
                label,
                color = if (selected) colors.cyan else colors.onSurfaceVariant,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(
            modifier = surface,
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            glyph()
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                color = colors.onSurface,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MangaReaderSettingsSheet(
    hazeState: HazeState,
    initial: MangaReaderSettingsDraft,
    onClose: () -> Unit,
    onSave: (MangaReaderSettingsDraft) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var draft by remember(initial) { mutableStateOf(initial) }
    var expanded by remember { mutableStateOf<String?>(null) }
    fun toggle(name: String) {
        expanded = if (expanded == name) null else name
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.38f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            hazeState = hazeState,
            blurRadius = 36.dp,
            tintAlpha = 0.66f,
            frostingAlphaFactor = 0.95f,
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("Settings"),
                            color = colors.onSurface,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            tr("Reading mode, direction and image display"),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(
                                0.75.dp,
                                colors.cyan.copy(alpha = 0.55f),
                                RoundedCornerShape(50),
                            )
                            .background(colors.cyan.copy(alpha = 0.10f))
                            .clickable { draft = MangaReaderSettingsDraft() }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            tr("Reset"),
                            color = colors.cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                ReaderSettingRow(tr("READING MODE"), draft.readingMode) { toggle("mode") }
                if (expanded == "mode") {
                    ReaderSettingOptions(
                        listOf("Paged", "Webtoon"),
                        draft.readingMode,
                    ) { draft = draft.copy(readingMode = it) }
                    if (draft.readingMode == "Paged") {
                        ReaderSettingOptions(
                            listOf("Left to right", "Right to left"),
                            draft.pageDirection,
                        ) { draft = draft.copy(pageDirection = it) }
                    }
                }
                ReaderSettingRow("DOUBLE TAP", draft.doubleTapAction) { toggle("tap") }
                if (expanded == "tap") {
                    ReaderSettingOptions(
                        listOf("Zoom", "Nothing"),
                        draft.doubleTapAction,
                    ) { draft = draft.copy(doubleTapAction = it) }
                }
                ReaderSettingRow(tr("MARGINS"), draft.margins) { toggle("margins") }
                if (expanded == "margins") {
                    Text(
                        tr("Side margins of the webtoon strip"),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    ReaderSettingOptions(
                        listOf("None", "Small", "Medium", "Large"),
                        draft.margins,
                    ) { draft = draft.copy(margins = it) }
                }
                ReaderSettingRow(
                    tr("PAGE COUNTER"),
                    if (draft.pageCounterEnabled) "On" else "Off",
                ) { toggle("counter") }
                if (expanded == "counter") {
                    ReaderSwitchRow(
                        title = tr("Show number"),
                        description = tr("Show the page number while the menu is hidden"),
                        checked = draft.pageCounterEnabled,
                    ) { draft = draft.copy(pageCounterEnabled = it) }
                }
                ReaderSettingRow(
                    "FLOATING NAVIGATION",
                    if (draft.floatingNavEnabled) "On" else "Off",
                ) { toggle("floating") }
                if (expanded == "floating") {
                    ReaderSettingOptions(
                        listOf("On", "Off"),
                        if (draft.floatingNavEnabled) "On" else "Off",
                    ) { draft = draft.copy(floatingNavEnabled = it == "On") }
                }
                ReaderSettingRow(
                    tr("AUTO SCROLL FLOATING"),
                    if (draft.autoscrollFloatingEnabled) "On" else "Off",
                ) { toggle("autoscroll") }
                if (expanded == "autoscroll") {
                    ReaderSettingOptions(
                        listOf("On", "Off"),
                        if (draft.autoscrollFloatingEnabled) "On" else "Off",
                    ) { draft = draft.copy(autoscrollFloatingEnabled = it == "On") }
                }
                ReaderSettingRow(
                    tr("AUTO SCROLL SPEED"),
                    "${draft.autoscrollSpeedDpPerSec} dp/s",
                ) { toggle("autoscrollSpeed") }
                if (expanded == "autoscrollSpeed") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            tr("Autoscroll speed"),
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        ReaderCompactSlider(
                            fraction = (
                                (draft.autoscrollSpeedDpPerSec -
                                    MIN_AUTOSCROLL_SPEED_DP_PER_SEC).toFloat() /
                                    (MAX_AUTOSCROLL_SPEED_DP_PER_SEC -
                                        MIN_AUTOSCROLL_SPEED_DP_PER_SEC)
                                ).coerceIn(0f, 1f),
                            onFractionChange = { fraction ->
                                draft = draft.copy(
                                    autoscrollSpeedDpPerSec =
                                        normalizeAutoscrollSpeedDpPerSec(
                                            (MIN_AUTOSCROLL_SPEED_DP_PER_SEC +
                                                fraction *
                                                (MAX_AUTOSCROLL_SPEED_DP_PER_SEC -
                                                    MIN_AUTOSCROLL_SPEED_DP_PER_SEC))
                                                .toInt(),
                                        ),
                                )
                            },
                            onFinished = {},
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${draft.autoscrollSpeedDpPerSec} dp/s",
                            color = colors.onSurface,
                            fontSize = 12.sp,
                        )
                    }
                }
                ReaderSettingRow(
                    tr("IMAGE"),
                    "${(draft.brightness * 100).toInt()}%",
                ) { toggle("image") }
                if (expanded == "image") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            tr("Brightness"),
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        ReaderCompactSlider(
                            fraction = ((draft.brightness - 0.2f) / 0.8f)
                                .coerceIn(0f, 1f),
                            onFractionChange = {
                                draft = draft.copy(brightness = 0.2f + it * 0.8f)
                            },
                            onFinished = {},
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${(draft.brightness * 100).toInt()}%",
                            color = colors.onSurface,
                            fontSize = 12.sp,
                        )
                    }
                    ReaderSettingOptions(
                        listOf("None", "Grayscale", "Sepia", "Invert"),
                        draft.colorFilter,
                    ) { draft = draft.copy(colorFilter = it) }
                }
                ReaderSettingRow(
                    tr("SCREEN"),
                    if (draft.fullscreen) "Fullscreen" else "Normal",
                ) { toggle("screen") }
                if (expanded == "screen") {
                    ReaderSwitchRow(
                        title = tr("Fullscreen"),
                        description = tr(
                            "Hide the system bars while reading; they return with the menu",
                        ),
                        checked = draft.fullscreen,
                    ) { draft = draft.copy(fullscreen = it) }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (colors.isDark) {
                                    colors.onSurface.copy(alpha = 0.14f)
                                } else {
                                    colors.secondaryContainer.copy(alpha = 0.72f)
                                },
                            )
                            .border(
                                1.dp,
                                if (colors.isDark) {
                                    colors.onSurface.copy(alpha = 0.40f)
                                } else {
                                    colors.primaryAction.copy(alpha = 0.48f)
                                },
                                RoundedCornerShape(50),
                            )
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tr("Close"),
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                colors.primaryActionBrush(),
                            )
                            .clickable { onSave(draft) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            tr("Save"),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp)
            Text(
                description,
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = kagiriSwitchColors(),
        )
    }
}

@Composable
private fun ReaderSettingRow(label: String, value: String, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = colors.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                modifier = Modifier.weight(1f),
            )
            Text(tr(value), color = colors.onSurface, fontSize = 13.sp)
            Spacer(Modifier.width(6.dp))
            Icon(
                KagiriIcons.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(colors.onSurface.copy(alpha = 0.09f)),
        )
    }
}

@Composable
private fun ReaderSettingOptions(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { option ->
            FilterPill(label = tr(option), selected = option == selected, onClick = { onSelect(option) })
        }
    }
}

internal fun readerChapterSelectionItems(
    chapters: List<SampleChapterUi>,
    query: String,
    newestFirst: Boolean = true,
): List<Pair<Int, SampleChapterUi>> {
    val needle = query.trim().lowercase()
    val ordered = orderChapters(
        chapters = chapters.withIndex().toList(),
        newestFirst = newestFirst,
        number = { it.value.sortNumber ?: it.value.number.removePrefix("Ch. ").toDoubleOrNull() },
        tieBreaker = { it.index.toLong() },
    )
    return ordered
        .filter { (_, chapter) ->
            needle.isEmpty() ||
                chapter.number.lowercase().contains(needle) ||
                chapter.title.lowercase().contains(needle)
        }
        .map { it.index to it.value }
}

@Composable
private fun MangaChapterSelectionOverlay(
    hazeState: HazeState,
    bookTitle: String,
    chapters: List<SampleChapterUi>,
    newestFirst: Boolean = true,
    currentChapterId: Long?,
    currentChapterTitle: String,
    onDismiss: () -> Unit,
    onSelectChapter: (Int) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var query by remember { mutableStateOf("") }
    val visibleChapters = remember(chapters, query, newestFirst) {
        readerChapterSelectionItems(chapters, query, newestFirst)
    }
    val currentIndex = chapters.indexOfFirst { chapter ->
        (currentChapterId != null && chapter.dbId == currentChapterId) ||
            readerChapterHeading(
                if (chapter.title == chapter.number) chapter.number
                else "${chapter.number} · ${chapter.title}",
            ) == readerChapterHeading(currentChapterTitle)
    }
    val initialIndex = visibleChapters.indexOfFirst { it.first == currentIndex }
        .coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    KagiriGlassBottomSheetOverlay(onDismiss = onDismiss, hazeState = hazeState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                tr("Select chapter"),
                color = colors.onSurface,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            if (bookTitle.isNotBlank()) {
                Text(
                    bookTitle,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(colors.onSurface.copy(alpha = 0.07f))
                    .border(
                        0.75.dp,
                        colors.onSurface.copy(alpha = 0.14f),
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    KagiriIcons.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            tr("Search chapters (number or title)..."),
                            color = colors.onSurfaceVariant,
                            fontSize = 13.sp,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = colors.onSurface,
                            fontSize = 13.sp,
                        ),
                        cursorBrush = SolidColor(colors.cyan),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (visibleChapters.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr("No chapters match your search."),
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    itemsIndexed(
                        visibleChapters,
                        key = { _, item -> "${item.first}:${item.second.dbId}:${item.second.url}" },
                    ) { _, item ->
                        val (index, chapter) = item
                        val isCurrent = index == currentIndex
                        val heading = readerChapterHeading(
                            if (chapter.title == chapter.number) chapter.number
                            else "${chapter.number} · ${chapter.title}",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isCurrent) {
                                        colors.solidInLight(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    colors.cyan.copy(alpha = 0.20f),
                                                    colors.indigo.copy(alpha = 0.30f),
                                                ),
                                            ),
                                            colors.selectedNavBackground,
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(Color.Transparent, Color.Transparent),
                                        )
                                    },
                                )
                                .border(
                                    width = if (isCurrent) 0.75.dp else 0.dp,
                                    color = if (isCurrent) {
                                        colors.cyan.copy(alpha = 0.45f)
                                    } else {
                                        Color.Transparent
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { onSelectChapter(index) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    heading,
                                    color = if (isCurrent) colors.selectedNavContent else colors.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = if (isCurrent) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Medium
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val detail = listOfNotNull(
                                    chapter.releaseDate.takeIf { it.isNotBlank() },
                                    chapter.progressPercent.takeIf { it in 1..99 }
                                        ?.let { tr("%s%% read").format(it) },
                                ).joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(
                                        detail,
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            when {
                                isCurrent -> Text(
                                    tr("Current"),
                                    color = colors.cyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                chapter.isRead -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        KagiriIcons.Check,
                                        contentDescription = null,
                                        tint = colors.cyan,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        tr("Read"),
                                        color = colors.cyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            KagiriSecondaryButton(
                text = tr("Close"),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}


@Composable
private fun MangaTranslationSheet(
    settingsStore: KagiriSettingsStore?,
    bookId: Long?,
    hazeState: HazeState,
    onPersistDraft: (MangaTranslationDraft) -> MangaTranslationDraft,
    onSave: (MangaTranslationDraft) -> Unit,
    onClose: () -> Unit,
    onOpenTranslationSettings: (String) -> Unit,
    onVisionModelsDeleted: () -> Unit,
    extraContent: @Composable (() -> MangaTranslationDraft) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember(settingsStore, bookId) {
        val override = settingsStore?.novelTranslationOverride(bookId)
        mutableStateOf(
            MangaTranslationDraft(
                enabled = settingsStore?.translationEnabled ?: false,
                providerOverride = override?.provider.orEmpty(),
                sourceOverride = override?.sourceLang.orEmpty(),
                targetOverride = override?.targetLang.orEmpty(),
                mode = if (settingsStore?.mangaTranslationMode == "whole_chapter") {
                    "whole_chapter"
                } else {
                    "per_page"
                },
                pagesAhead = (settingsStore?.pagesAhead ?: 4).coerceIn(0, 10),
                ocrLanguages = settingsStore?.mangaOcrLanguages
                    ?: MangaOcrLanguageCodes.toSet(),
            ).normalized(),
        )
    }
    var expanded by remember { mutableStateOf<String?>(null) }
    var languagePicker by remember { mutableStateOf<String?>(null) }
    var languageSearch by remember { mutableStateOf("") }
    var modelsExpanded by remember { mutableStateOf(false) }
    var showDeleteVisionDialog by remember { mutableStateOf(false) }
    val globalProvider = settingsStore?.translationProvider ?: "google"
    val globalSource = settingsStore?.translationSourceLang?.ifBlank { "auto" } ?: "auto"
    val globalTarget = settingsStore?.translationTargetLang?.ifBlank { "id" } ?: "id"
    val effectiveSource = draft.sourceOverride.ifBlank { globalSource }
    val effectiveTarget = draft.targetOverride.ifBlank { globalTarget }

    var modelManager by remember { mutableStateOf<ModelManager?>(null) }
    var modelManifest by remember {
        mutableStateOf<ranarth.kagiri.models.ModelManifest?>(null)
    }
    var modelStatuses by remember { mutableStateOf<List<ModelPackageStatus>>(emptyList()) }
    var modelBusyId by remember { mutableStateOf<String?>(null) }
    var modelProgress by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var modelMessage by remember { mutableStateOf<String?>(null) }
    var modelMessageIsError by remember { mutableStateOf(true) }
    var readinessRefresh by remember { mutableIntStateOf(0) }
    val visionFiles = remember(context.filesDir, readinessRefresh) {
        if (BuildConfig.HAS_KAGIRI_VISION) {
            mangaVisionModelFilesPresent(File(context.filesDir, "models"))
        } else {
            MangaVisionModelFilesPresent()
        }
    }
    val visionEngineState = mangaVisionEngineState(
        configuredSource = effectiveSource,
        enabledOcrLanguages = draft.ocrLanguages,
        files = visionFiles,
    )
    val showMissingEngine = BuildConfig.HAS_KAGIRI_VISION &&
        visionEngineState == MangaVisionEngineState.MISSING &&
        languagePicker == null

    suspend fun refreshModelStatuses() {
        val manager = modelManager ?: return
        val manifest = modelManifest ?: return
        val cached = withContext(Dispatchers.IO) { manager.loadCachedManifest() }
        modelStatuses = manager.statuses(manifest, cached)
    }

    LaunchedEffect(settingsStore) {
        val store = settingsStore ?: return@LaunchedEffect
        val manager = withContext(Dispatchers.IO) {
            ModelManager(
                modelsDir = File(context.filesDir, "models"),
                httpClient = KagiriHttpClient.fromSettings(store),
            )
        }
        modelManager = manager
        val cached = withContext(Dispatchers.IO) { manager.loadCachedManifest() }
        if (cached != null) {
            modelManifest = cached
            modelStatuses = manager.statuses(cached, cached)
        }
    }

    fun checkForModels() {
        if (modelBusyId != null) return
        val manager = modelManager
        if (manager == null) {
            modelMessage = tr("Model manager is still starting. Try again in a moment.")
            modelMessageIsError = true
            return
        }
        modelBusyId = "manifest"
        modelMessage = null
        scope.launch {
            manager.fetchManifest()
                .onSuccess { manifest ->
                    modelManifest = manifest
                    val cached = withContext(Dispatchers.IO) {
                        manager.loadCachedManifest()
                    }
                    modelStatuses = manager.statuses(manifest, cached)
                    if (manifest.packages.isEmpty()) {
                        modelMessage = tr("The model manifest lists no packages yet.")
                        modelMessageIsError = true
                    }
                }
                .onFailure { error ->
                    modelMessage = (error.message
                        ?: tr("Could not fetch the model manifest.")) +
                        if (modelManifest != null) {
                            tr(" Showing the last downloaded manifest.")
                        } else {
                            ""
                        }
                    modelMessageIsError = true
                }
            modelBusyId = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (showMissingEngine) 560.dp else 420.dp)
                .navigationBarsPadding()
                .padding(
                    horizontal = if (showMissingEngine) 0.dp else 12.dp,
                    vertical = if (showMissingEngine) 0.dp else 12.dp,
                )
                .clickable(enabled = false) {},
            shape = if (showMissingEngine) {
                RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            } else {
                RoundedCornerShape(24.dp)
            },
            contentPadding = PaddingValues(
                horizontal = if (showMissingEngine) 20.dp else 18.dp,
                vertical = if (showMissingEngine) 14.dp else 16.dp,
            ),
            hazeState = hazeState,
            blurRadius = 36.dp,
            tintAlpha = if (showMissingEngine) 0.82f else 0.66f,
            frostingAlphaFactor = 0.95f,
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 680.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showMissingEngine) {
                    MangaVisionMissingEngineContent(
                        onInstall = {
                            onClose()
                            onOpenTranslationSettings("manga")
                        },
                        onClose = onClose,
                    )
                } else if (languagePicker != null) {
                    val pickingSource = languagePicker == "source"
                    Text(
                        if (pickingSource) tr("Source language") else tr("Target language"),
                        color = colors.onSurface,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        tr(
                            "Applies to this book only. Global follows Settings > Translation.",
                        ),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.5.sp,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(colors.onSurface.copy(alpha = 0.07f))
                            .border(
                                0.75.dp,
                                colors.onSurface.copy(alpha = 0.14f),
                                RoundedCornerShape(50),
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            KagiriIcons.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (languageSearch.isEmpty()) {
                                Text(
                                    tr("Search languages"),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                )
                            }
                            BasicTextField(
                                value = languageSearch,
                                onValueChange = { languageSearch = it },
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                ),
                                cursorBrush = SolidColor(colors.cyan),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    MangaRadioRow(
                        title = "Global \u2014 " + translationLanguageName(
                            if (pickingSource) globalSource else globalTarget,
                        ),
                        description = null,
                        selected = if (pickingSource) {
                            draft.sourceOverride.isBlank()
                        } else {
                            draft.targetOverride.isBlank()
                        },
                    ) {
                        draft = if (pickingSource) {
                            draft.copy(sourceOverride = "")
                        } else {
                            draft.copy(targetOverride = "")
                        }
                        languagePicker = null
                        languageSearch = ""
                    }
                    TranslationLanguages
                        .filter { pickingSource || it.code != "auto" }
                        .filter {
                            languageSearch.isBlank() ||
                                it.name.contains(languageSearch, ignoreCase = true) ||
                                it.code.contains(languageSearch, ignoreCase = true)
                        }
                        .forEach { language ->
                            val overrideCode = if (pickingSource) {
                                draft.sourceOverride
                            } else {
                                draft.targetOverride
                            }
                            MangaRadioRow(
                                title = "${language.name} (${language.code})",
                                description = null,
                                selected = overrideCode == language.code,
                            ) {
                                draft = if (pickingSource) {
                                    draft.copy(sourceOverride = language.code)
                                } else {
                                    draft.copy(targetOverride = language.code)
                                }
                                languagePicker = null
                                languageSearch = ""
                            }
                        }
                    KagiriSecondaryButton(
                        text = tr("Close"),
                        onClick = {
                            languagePicker = null
                            languageSearch = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Column {
                        Text(
                            "Translation",
                            color = colors.onSurface,
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            tr(
                                "Text on manga pages is recognised and lettered on the device; " +
                                    "only the recognised text is sent to the translation provider chosen.",
                            ),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tr("Enable translation"),
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Switch(
                            checked = draft.enabled,
                            onCheckedChange = { draft = draft.copy(enabled = it) },
                            colors = kagiriSwitchColors(),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.onSurface.copy(alpha = 0.04f))
                            .border(
                                1.dp,
                                colors.onSurface.copy(alpha = 0.08f),
                                RoundedCornerShape(12.dp),
                            ),
                    ) {
                        ReaderTranslationRow(
                            label = tr("Translation Service"),
                            value = if (draft.providerOverride.isBlank()) {
                                "Global \u2014 " + translationProviderLabel(globalProvider)
                            } else {
                                translationProviderLabel(draft.providerOverride)
                            },
                            onClick = {
                                expanded = if (expanded == "provider") null else "provider"
                            },
                        )
                        if (expanded == "provider") {
                            Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                                MangaRadioRow(
                                    title = "Global \u2014 " +
                                        translationProviderLabel(globalProvider),
                                    description = tr("Follow Settings > Translation"),
                                    selected = draft.providerOverride.isBlank(),
                                ) { draft = draft.copy(providerOverride = "") }
                                TranslationProviderOptions.forEach { option ->
                                    MangaRadioRow(
                                        title = option.label,
                                        description = if (option.requiresApiKey) {
                                            tr("Uses the API key from Settings > Translation")
                                        } else {
                                            null
                                        },
                                        selected = draft.providerOverride == option.id,
                                    ) { draft = draft.copy(providerOverride = option.id) }
                                }
                            }
                        }
                        ReaderTranslationDivider()
                        ReaderTranslationRow(
                            label = tr("Language Pair"),
                            value = "${translationLanguageName(effectiveSource)} " +
                                "\u2192 ${translationLanguageName(effectiveTarget)}",
                            onClick = {
                                expanded = if (expanded == "language") null else "language"
                            },
                        )
                        if (expanded == "language") {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = 10.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(
                                                0.75.dp,
                                                colors.glassBorder,
                                                RoundedCornerShape(16.dp),
                                            )
                                            .clickable { languagePicker = "source" }
                                            .padding(12.dp),
                                    ) {
                                        Text(
                                            tr("Source language"),
                                            color = colors.onSurfaceVariant,
                                            fontSize = 11.5.sp,
                                        )
                                        Text(
                                            (if (draft.sourceOverride.isBlank()) {
                                                "Global \u2014 "
                                            } else {
                                                ""
                                            }) + translationLanguageName(effectiveSource),
                                            color = colors.onSurface,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text("\u2192", color = colors.onSurfaceVariant)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(
                                                0.75.dp,
                                                colors.glassBorder,
                                                RoundedCornerShape(16.dp),
                                            )
                                            .clickable { languagePicker = "target" }
                                            .padding(12.dp),
                                    ) {
                                        Text(
                                            tr("Target language"),
                                            color = colors.onSurfaceVariant,
                                            fontSize = 11.5.sp,
                                        )
                                        Text(
                                            (if (draft.targetOverride.isBlank()) {
                                                "Global \u2014 "
                                            } else {
                                                ""
                                            }) + translationLanguageName(effectiveTarget),
                                            color = colors.onSurface,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Text(
                                    tr(
                                        "Saved for this book only; Global follows Settings > Translation.",
                                    ),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        ReaderTranslationDivider()
                        ReaderTranslationRow(
                            label = tr("Manga Translation"),
                            value = if (draft.mode == "whole_chapter") {
                                "Whole chapter"
                            } else {
                                "Per page"
                            },
                            onClick = {
                                expanded = if (expanded == "manga") null else "manga"
                            },
                        )
                        if (expanded == "manga") {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = 10.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MangaRadioRow(
                                    title = tr("Per page"),
                                    description = tr(
                                        "The visible page first, then the following ones — " +
                                            "about 1–2 s per page once the engine has started",
                                    ),
                                    selected = draft.mode != "whole_chapter",
                                ) { draft = draft.copy(mode = "per_page") }
                                MangaRadioRow(
                                    title = tr("Whole chapter"),
                                    description = tr(
                                        "Translates the whole chapter up front; " +
                                            "the first page waits for the engine to start",
                                    ),
                                    selected = draft.mode == "whole_chapter",
                                ) { draft = draft.copy(mode = "whole_chapter") }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "Pages ahead",
                                            color = colors.onSurface,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            draft.pagesAhead.toString(),
                                            color = colors.cyan,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Text(
                                        tr(
                                            "How many pages after the visible one are prepared in advance. " +
                                                "On 4 GB keep 2–5 pages; on 8 GB up to 10.",
                                        ),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                    )
                                    ReaderCompactSlider(
                                        fraction = draft.pagesAhead / 10f,
                                        onFractionChange = { fraction ->
                                            draft = draft.copy(
                                                pagesAhead = (fraction * 10f)
                                                    .toInt()
                                                    .coerceIn(0, 10),
                                            )
                                        },
                                        onFinished = {},
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        tr("OCR models"),
                                        color = colors.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        tr("Which source scripts can be recognised on this device"),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        MangaOcrLanguageCodes.forEach { code ->
                                            val selected = code in draft.ocrLanguages
                                            val downloaded = if (code == "ko") {
                                                visionFiles.koreanRecognizer &&
                                                    visionFiles.koreanDictionary
                                            } else {
                                                visionFiles.mediumRecognizer &&
                                                    visionFiles.mediumDictionary
                                            }
                                            OcrFlagChip(
                                                languageName = translationLanguageName(code),
                                                code = code,
                                                downloaded = downloaded,
                                                selected = downloaded && selected,
                                                onClick = {
                                                    if (downloaded) {
                                                        draft = draft.copy(
                                                            ocrLanguages = if (selected) {
                                                                draft.ocrLanguages - code
                                                            } else {
                                                                draft.ocrLanguages + code
                                                            },
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    if (draft.ocrLanguages.isEmpty()) {
                                        Text(
                                            tr("No OCR language is enabled, so manga pages cannot be recognised."),
                                            color = colors.danger,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                modelsExpanded = !modelsExpanded
                                                if (modelsExpanded &&
                                                    modelManifest == null
                                                ) {
                                                    checkForModels()
                                                }
                                            }
                                            .padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            tr("Kagiri Vision models"),
                                            color = colors.onSurface,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                mangaVisionModelsLabel(
                                                    installedCount = modelStatuses.count {
                                                        it.state ==
                                                            ModelInstallState.INSTALLED
                                                    },
                                                    totalCount = modelStatuses.size,
                                                    checking = modelBusyId == "manifest",
                                                    hasManifest = modelManifest != null,
                                                ),
                                                color = colors.cyan,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Icon(
                                                KagiriIcons.ChevronRight,
                                                contentDescription = null,
                                                tint = colors.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    if (modelsExpanded) {
                                        if (!BuildConfig.HAS_KAGIRI_VISION) {
                                            Text(
                                                tr(
                                                    "Kagiri Vision is not included in the Lite build, " +
                                                        "so no OCR models can be downloaded here.",
                                                ),
                                                color = colors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                            )
                                        } else {
                                            Text(
                                                tr(
                                                    "OCR and core engine packages download from Kagiri-Models " +
                                                        "and are verified by SHA-256 before use. None are bundled.",
                                                ),
                                                color = colors.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                            )
                                            KagiriSecondaryButton(
                                                text = if (modelBusyId == "manifest") {
                                                    tr("Checking\u2026")
                                                } else {
                                                    tr("Check for models")
                                                },
                                                onClick = { checkForModels() },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            modelStatuses.forEach { status ->
                                                val pkg = status.pkg
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement =
                                                        Arrangement.SpaceBetween,
                                                    verticalAlignment =
                                                        Alignment.CenterVertically,
                                                ) {
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        Text(
                                                            pkg.name,
                                                            color = colors.onSurface,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Medium,
                                                        )
                                                        Text(
                                                            "v${pkg.version} \u00b7 " +
                                                                "${mangaModelSizeLabel(pkg.sizeBytes)} \u00b7 " +
                                                                when (status.state) {
                                                                    ModelInstallState.INSTALLED ->
                                                                        tr("Installed")
                                                                    ModelInstallState.UPDATE_AVAILABLE ->
                                                                        tr("Update available")
                                                                    ModelInstallState.CORRUPT ->
                                                                        tr("Downloaded file does not match its checksum")
                                                                    ModelInstallState.NOT_INSTALLED ->
                                                                        tr("Not downloaded")
                                                                },
                                                            color = colors.onSurfaceVariant,
                                                            fontSize = 11.sp,
                                                        )
                                                        if (modelBusyId == pkg.id &&
                                                            modelProgress != null
                                                        ) {
                                                            val (done, total) =
                                                                modelProgress!!
                                                            Text(
                                                                tr("Downloading %s of %s").format(
                                                                    mangaModelSizeLabel(done),
                                                                    mangaModelSizeLabel(total),
                                                                ),
                                                                color = colors.cyan,
                                                                fontSize = 11.sp,
                                                            )
                                                        }
                                                    }
                                                    FilterPill(
                                                        label = when {
                                                            modelBusyId == pkg.id ->
                                                                if (status.state == ModelInstallState.INSTALLED) tr("Deleting\u2026") else tr("Downloading\u2026")
                                                            status.state ==
                                                                ModelInstallState.INSTALLED ->
                                                                tr("Delete")
                                                            status.state ==
                                                                ModelInstallState.NOT_INSTALLED ->
                                                                tr("Download")
                                                            else -> tr("Re-download")
                                                        },
                                                        selected = status.state ==
                                                            ModelInstallState.INSTALLED,
                                                        onClick = {
                                                            if (modelBusyId == null) {
                                                                modelBusyId = pkg.id
                                                                modelMessage = null
                                                                scope.launch {
                                                                    if (status.state ==
                                                                        ModelInstallState.INSTALLED
                                                                    ) {
                                                                        modelManager
                                                                            ?.delete(pkg)
                                                                    } else {
                                                                        modelProgress =
                                                                            0L to pkg.sizeBytes
                                                                        modelManager
                                                                            ?.downloadAndVerify(
                                                                                pkg,
                                                                            ) { done, total ->
                                                                                modelProgress =
                                                                                    done to total
                                                                            }
                                                                            ?.onFailure { error ->
                                                                                modelMessage =
                                                                                    error.message
                                                                                        ?: tr("Model download failed.")
                                                                                modelMessageIsError =
                                                                                    true
                                                                            }
                                                                        modelProgress = null
                                                                    }
                                                                    refreshModelStatuses()
                                                                    readinessRefresh++
                                                                    modelBusyId = null
                                                                }
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    modelMessage?.let { message ->
                                        Text(
                                            message,
                                            color = if (modelMessageIsError) {
                                                colors.danger
                                            } else {
                                                colors.cyan
                                            },
                                            fontSize = 12.sp,
                                        )
                                    }
                                    if (modelStatuses.hasVerifiedInstalledPackage()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(colors.danger.copy(alpha = 0.85f))
                                                .clickable(
                                                    enabled = modelBusyId == null,
                                                ) { showDeleteVisionDialog = true },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                tr("Delete Kagiri Vision"),
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    extraContent { onPersistDraft(draft) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KagiriSecondaryButton(
                            text = tr("Close"),
                            onClick = onClose,
                            modifier = Modifier.weight(1f),
                        )
                        KagiriPrimaryButton(
                            text = tr("Save"),
                            onClick = { onSave(draft) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (showDeleteVisionDialog) {
        val colors = LocalKagiriColors.current
        KagiriGlassBottomSheetOverlay(
            onDismiss = { showDeleteVisionDialog = false },
            bottomPadding = 16.dp,
            cornerRadius = 26.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr("Delete Kagiri Vision?"), color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                    Text(tr("Removes downloaded ONNX core engine and OCR packages. Translations and glossary terms are kept."), color = colors.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KagiriSecondaryButton(tr("Cancel"), { showDeleteVisionDialog = false }, Modifier.weight(1f))
                    Box(
                        modifier = Modifier.weight(1f).height(40.dp).clip(CircleShape)
                            .background(colors.danger.copy(alpha = 0.18f))
                            .border(0.75.dp, colors.danger.copy(alpha = 0.55f), CircleShape)
                            .clickable {
                        showDeleteVisionDialog = false
                        if (modelBusyId == null) {
                            modelBusyId = "delete-all"
                            modelMessage = null
                            scope.launch {
                                val manager = modelManager
                                val cleared = if (manager != null) {
                                    manager.deleteAll()
                                } else {
                                    withContext(Dispatchers.IO) {
                                        File(context.filesDir, "models")
                                            .deleteRecursively()
                                    }
                                }
                                refreshModelStatuses()
                                readinessRefresh++
                                modelBusyId = null
                                if (cleared) {
                                    onVisionModelsDeleted()
                                } else {
                                    modelMessage =
                                        tr("Some Kagiri Vision model files could not be deleted.")
                                    modelMessageIsError = true
                                }
                            }
                        }
                                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(tr("Delete"), color = colors.danger, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MangaVisionMissingEngineContent(
    onInstall: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Text(
        "Translation",
        color = colors.onSurface,
        fontFamily = KagiriDisplayFontFamily,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        tr(
            "Text on manga pages is recognised and lettered on the device; " +
                "only the recognised text is sent to the translation provider chosen.",
        ),
        color = colors.onSurfaceVariant,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.onSurface.copy(alpha = 0.045f))
            .border(
                0.75.dp,
                colors.primaryAction.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            Icon(
                KagiriIcons.Download,
                contentDescription = null,
                tint = colors.cyan,
                modifier = Modifier.size(38.dp).offset(x = (-6).dp, y = (-4).dp),
            )
            Icon(
                KagiriIcons.Eye,
                contentDescription = null,
                tint = colors.primaryAction,
                modifier = Modifier
                    .size(27.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-2).dp, y = (-2).dp),
            )
        }
        Text(
            tr("Kagiri Vision is not installed yet"),
            color = colors.onSurface,
            fontFamily = KagiriDisplayFontFamily,
            fontSize = 20.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            tr("Install it first to translate your manga"),
            color = colors.onSurfaceVariant,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    colors.primaryActionBrush(),
                )
                .clickable(onClick = onInstall),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tr("Install Kagiri Vision"),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (colors.isDark) {
                        colors.onSurface.copy(alpha = 0.14f)
                    } else {
                        colors.secondaryContainer.copy(alpha = 0.72f)
                    },
                )
                .border(
                    1.dp,
                    if (colors.isDark) {
                        colors.onSurface.copy(alpha = 0.40f)
                    } else {
                        colors.primaryAction.copy(alpha = 0.48f)
                    },
                    RoundedCornerShape(14.dp),
                )
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tr("Close"),
                color = colors.onSurface,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.onSurface.copy(alpha = 0.07f))
                .border(
                    1.dp,
                    colors.onSurface.copy(alpha = 0.22f),
                    RoundedCornerShape(14.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tr("Translate Page"),
                color = colors.onSurfaceVariant.copy(alpha = 0.55f),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MangaRadioRow(
    title: String,
    description: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) (if (colors.isDark) colors.primaryAction else colors.primary).copy(alpha = 0.18f) else Color.Transparent,
            )
            .border(
                0.75.dp,
                if (selected) colors.cyan.copy(alpha = 0.45f) else Color.Transparent,
                RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .border(
                    1.5.dp,
                    if (selected) colors.cyan else colors.onSurfaceVariant,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(colors.cyan),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
            if (!description.isNullOrBlank()) {
                Text(
                    description,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

internal fun mangaModelSizeLabel(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L ->
        String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L ->
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun ReaderTranslationRow(
    label: String,
    value: String?,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(),
            color = colors.onSurfaceVariant,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.05f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1.45f),
        ) {
            if (!value.isNullOrBlank()) {
                Text(
                    tr(value),
                    color = colors.cyan,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            Icon(
                KagiriIcons.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ReaderTranslationDivider() {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.onSurface.copy(alpha = 0.08f)),
    )
}

@Composable
private fun ReaderSheet(
    title: String,
    hazeState: HazeState,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.38f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            hazeState = hazeState,
            blurRadius = 36.dp,
            tintAlpha = 0.66f,
            frostingAlphaFactor = 0.95f,
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.onSurface.copy(alpha = 0.08f))
                            .border(0.75.dp, colors.onSurface.copy(alpha = 0.16f), CircleShape)
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.Close,
                            contentDescription = tr("Close"),
                            tint = colors.onSurface,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                content()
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
                FilterPill(label = tr(option), selected = option == selected, onClick = { onSelect(option) })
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
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = kagiriSwitchColors())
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

internal fun novelPages(
    blocks: List<Pair<Int, NovelBlock>>,
    fontSizeSp: Int,
): List<List<Pair<Int, NovelBlock>>> {
    if (blocks.isEmpty()) return emptyList()
    val capacity = (2600 - (fontSizeSp - 17) * 90).coerceIn(1200, 3400)
    val pages = mutableListOf<MutableList<Pair<Int, NovelBlock>>>()
    var current = mutableListOf<Pair<Int, NovelBlock>>()
    var chars = 0
    fun flush() {
        if (current.isNotEmpty()) {
            pages += current
            current = mutableListOf()
            chars = 0
        }
    }
    blocks.forEach { item ->
        val block = item.second
        if (block is NovelBlock.Image) {
            flush()
            pages += mutableListOf(item)
            return@forEach
        }
        val length = (block as NovelBlock.Text).text.length
        if (current.isNotEmpty() && chars + length > capacity) flush()
        current += item
        chars += length
    }
    flush()
    return pages
}

internal fun novelColor(value: String, fallback: Color): Color {
    if (value == "theme" || value.isBlank()) return fallback
    val hex = value.removePrefix("#")
    val parsed = hex.toLongOrNull(16) ?: return fallback
    return if (hex.length == 6) Color(0xFF000000 or parsed) else Color(parsed)
}

@Composable
private fun NovelStyledText(
    text: String,
    style: NovelStyleSettings,
    fontFamily: FontFamily,
    color: Color,
    secondary: Boolean = false,
) {
    val displayText = remember(text, style.splitSentences, style.paragraphIndent) {
        val split = if (style.splitSentences) {
            text.replace(Regex("(?<=[.!?…])\\s+(?=[\"“'A-Z0-9])"), "\n")
        } else {
            text
        }
        if (style.paragraphIndent) "    $split" else split
    }
    val annotated = remember(displayText, style.firstLetterBold) {
        if (!style.firstLetterBold || displayText.isBlank()) {
            AnnotatedString(displayText)
        } else {
            val first = displayText.indexOfFirst { !it.isWhitespace() }
            if (first < 0) {
                AnnotatedString(displayText)
            } else {
                buildAnnotatedString {
                    append(displayText.substring(0, first))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(displayText[first].toString())
                    }
                    append(displayText.substring(first + 1))
                }
            }
        }
    }
    val fontSize = if (secondary) {
        (style.fontSizeSp - 1).coerceAtLeast(12)
    } else {
        style.fontSizeSp
    }
    Text(
        text = annotated,
        style = androidx.compose.ui.text.TextStyle(
            color = color,
            fontSize = fontSize.sp,
            lineHeight = (fontSize * style.lineHeightPercent / 100f).sp,
            fontFamily = fontFamily,
            fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
            letterSpacing = (style.letterSpacingEm100 / 100f).sp,
            textDecoration = if (style.underline) {
                TextDecoration.Underline
            } else {
                TextDecoration.None
            },
            textAlign = if (style.justify) TextAlign.Justify else TextAlign.Start,
            hyphens = if (style.hyphenation) Hyphens.Auto else Hyphens.None,
            lineBreak = if (style.hyphenation) {
                LineBreak.Paragraph
            } else {
                LineBreak.Simple
            },
            shadow = if (style.shadow) {
                Shadow(
                    color = Color.Black.copy(alpha = 0.55f),
                    offset = ComposeOffset(1f, 2f),
                    blurRadius = 3f,
                )
            } else {
                null
            },
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NovelParagraphBlock(
    index: Int,
    paragraph: String,
    translated: String?,
    translationMode: String,
    translationEnabled: Boolean,
    style: NovelStyleSettings,
    fontFamily: FontFamily,
    selectable: Boolean,
    highlighted: Boolean,
    speaking: Boolean,
    onToggleHighlight: (() -> Unit)?,
) {
    val colors = LocalKagiriColors.current
    val textColor = novelColor(style.textColor, colors.onSurface.copy(alpha = 0.88f))
    val secondaryColor = if (style.textColor == "theme") {
        colors.onSurfaceVariant.copy(alpha = 0.78f)
    } else {
        textColor.copy(alpha = 0.72f)
    }
    val content: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            novelTranslationDisplayOrder(
                translationEnabled = translationEnabled,
                parallelMode = translationMode,
                hasTranslation = translated != null,
            ).forEachIndexed { position, kind ->
                val isTranslation = kind == NovelTextKind.TRANSLATION
                NovelStyledText(
                    if (isTranslation) translated.orEmpty() else paragraph,
                    style,
                    fontFamily,
                    when {
                        position == 0 -> textColor
                        isTranslation && style.textColor == "theme" -> colors.cyan
                        else -> secondaryColor
                    },
                    secondary = position > 0,
                )
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    speaking -> colors.secondaryContainer.copy(alpha = 0.45f)
                    highlighted -> colors.warning.copy(alpha = 0.22f)
                    else -> Color.Transparent
                },
            )
            .combinedClickable(
                onClick = {},
                onLongClick = onToggleHighlight,
            )
            .padding(
                horizontal = if (speaking || highlighted) 10.dp else 0.dp,
                vertical = 4.dp,
            ),
    ) {
        if (selectable) {
            SelectionContainer { content() }
        } else {
            content()
        }
    }
}
