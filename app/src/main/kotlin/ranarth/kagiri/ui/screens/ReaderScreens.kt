package ranarth.kagiri.ui.screens

import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.KagiriApplication
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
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


internal class EndOverscrollAccumulator(
    private val thresholdPx: Float,
    private val cooldownMs: Long = 1_200L,
) {
    private var accumulatedPx = 0f
    private var lastTriggeredAtMs: Long? = null
    private var awaitingGestureEnd = false

    fun onPostScroll(
        unconsumedY: Float,
        atEnd: Boolean,
        isDrag: Boolean,
        nowMs: Long,
    ): Boolean {
        if (!atEnd) {
            accumulatedPx = 0f
            return false
        }
        if (!isDrag) return false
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
    }

    fun resetChapter() {
        accumulatedPx = 0f
        lastTriggeredAtMs = null
        awaitingGestureEnd = false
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
    val thresholdPx = with(LocalDensity.current) { 88.dp.toPx() }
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
    onBack: () -> Unit,
    onSessionEnd: (Int) -> Unit = {},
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

    var showOverlay by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTranslationSheet by remember { mutableStateOf(false) }
    var showChapterSelection by remember { mutableStateOf(false) }
    LaunchedEffect(chapterId, chapterTitle) {
        showChapterSelection = false
        showSettingsSheet = false
        showTranslationSheet = false
        showOverlay = true
        listState.scrollToItem(0, 0)
        if (totalPages > 0) pagerState.scrollToPage(0)
    }
    var translationNotice by remember { mutableStateOf<String?>(null) }
    var translationNoticeIsError by remember { mutableStateOf(true) }
    var translatedPages by remember(pageUrls) {
        mutableStateOf<Map<Int, android.graphics.Bitmap>>(emptyMap())
    }
    var translatingPages by remember(pageUrls) { mutableStateOf<Set<Int>>(emptySet()) }
    var translationQueue by remember(pageUrls) {
        mutableStateOf<List<Pair<Int, Boolean>>>(emptyList())
    }
    var translationJob by remember(pageUrls) { mutableStateOf<Job?>(null) }
    var visionActive by remember(pageUrls) { mutableStateOf(false) }
    val translatingPage = translatingPages.isNotEmpty()

    fun enqueueVisionPages(indices: List<Int>, forceIndices: Set<Int> = emptySet()): Int {
        val store = settingsStore ?: return 0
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
                                translatedPages = translatedPages + (pageIndex to bitmap)
                                completed++
                            },
                            onFailure = { error ->
                                if (error is CancellationException) throw error
                                failed = true
                                visionActive = false
                                translationQueue = emptyList()
                                translationNotice = (error.message
                                    ?: "Kagiri Vision translation failed.") +
                                    " Queue stopped at page ${pageIndex + 1}."
                                translationNoticeIsError = true
                            },
                        )
                    } finally {
                        translatingPages = translatingPages - pageIndex
                    }
                }
                if (!failed && completed > 0) {
                    translationNotice =
                        "${translatedPages.size} / $totalPages pages translated with Kagiri Vision."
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
        translationNotice = "Translation queue cancelled. " +
            "${translatedPages.size} / $totalPages pages translated."
        translationNoticeIsError = false
    }

    DisposableEffect(pageUrls) {
        onDispose { translationJob?.cancel() }
    }

    LaunchedEffect(currentPage, visionActive, pageUrls) {
        if (!visionActive || totalPages == 0) return@LaunchedEffect
        if (settingsStore?.mangaTranslationMode == "whole_chapter") return@LaunchedEffect
        val ahead = (settingsStore?.pagesAhead ?: 4).coerceIn(0, 10)
        val start = (currentPage - 1).coerceAtLeast(0)
        enqueueVisionPages((start..(start + ahead).coerceAtMost(totalPages - 1)).toList())
    }
    var floatingNavEnabled by remember { mutableStateOf(settingsStore?.mangaFloatingNav ?: true) }
    var doubleTapAction by remember {
        mutableStateOf(
            if (settingsStore?.mangaDoubleTap == "nothing") "Nothing" else "Zoom",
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
        onNextChapter = { onSelectChapter(mangaChapterIndex + 1) },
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
                            "No pages returned for this chapter.",
                            color = colors.onSurfaceVariant,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            itemsIndexed(pageUrls, key = { index, url -> "$index:$url" }) { index, pageUrl ->
                MangaZoomablePage(
                    pageUrl = pageUrl,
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
                            contentDescription = "Scroll to top",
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
                            contentDescription = "Scroll to chapter bottom",
                            tint = colors.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        if (pageCounterEnabled && totalPages > 0 && !showOverlay) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 14.dp, bottom = 16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x990A0E1B))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "$currentPage / $totalPages",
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
                ReaderTopBarIcon(KagiriIcons.Download, "Download chapter")
                ReaderTopBarIcon(KagiriIcons.Globe, "Open in browser")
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
                                    text = "Page ${sliderPage.toInt().coerceIn(1, totalPages)} / $totalPages",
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
                            onNext = { onSelectChapter(chapterIndex + 1) },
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
                            label = "Settings",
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

        if (showChapterSelection) {
            MangaChapterSelectionOverlay(
                hazeState = readerHazeState,
                bookTitle = bookTitle,
                chapters = chapters,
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
                readingMode = readingMode,
                pageDirection = pageDirection,
                doubleTapAction = doubleTapAction,
                margins = margins,
                pageCounterEnabled = pageCounterEnabled,
                floatingNavEnabled = floatingNavEnabled,
                brightness = brightness,
                colorFilter = colorFilter,
                fullscreen = fullscreen,
                onReadingMode = {
                    if (it != readingMode) {
                        pendingPageOnModeChange = (currentPage - 1).coerceAtLeast(0)
                        readingMode = it
                    }
                },
                onPageDirection = { pageDirection = it },
                onDoubleTap = { doubleTapAction = it },
                onMargins = { margins = it },
                onPageCounter = { pageCounterEnabled = it },
                onFloatingNav = { floatingNavEnabled = it },
                onBrightness = { brightness = it },
                onColorFilter = { colorFilter = it },
                onFullscreen = { fullscreen = it },
                onReset = {
                    readingMode = "Webtoon"
                    pageDirection = "Left to right"
                    doubleTapAction = "Zoom"
                    margins = "None"
                    pageCounterEnabled = true
                    floatingNavEnabled = true
                    brightness = 1f
                    colorFilter = "None"
                    fullscreen = false
                },
                onClose = { showSettingsSheet = false },
                onSave = {
                    settingsStore?.let { store ->
                        store.mangaReadingMode = when {
                            readingMode != "Paged" -> "webtoon"
                            pageDirection == "Right to left" -> "paged_rtl"
                            else -> "paged"
                        }
                        store.mangaDoubleTap =
                            if (doubleTapAction == "Nothing") "nothing" else "zoom"
                        store.mangaMargins = margins.lowercase()
                        store.mangaPageCounter = pageCounterEnabled
                        store.mangaFloatingNav = floatingNavEnabled
                        store.mangaImageBrightness =
                            (brightness * 100).toInt().coerceIn(20, 100)
                        store.mangaColorFilter = colorFilter.lowercase()
                        store.mangaFullscreen = fullscreen
                    }
                    showSettingsSheet = false
                },
            )
        }

        if (showTranslationSheet) {
            ReaderSheet(
                title = "Translation",
                hazeState = readerHazeState,
                onClose = { showTranslationSheet = false },
            ) {
                val wholeChapter = settingsStore?.mangaTranslationMode == "whole_chapter"
                val pagesAhead = (settingsStore?.pagesAhead ?: 4).coerceIn(0, 10)
                Text(
                    "Provider: ${settingsStore?.translationProvider ?: "google"} · " +
                        if (wholeChapter) "Whole chapter" else "Per page · Pages ahead: $pagesAhead",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
                if (totalPages > 0) {
                    Text(
                        "${translatedPages.size} / $totalPages pages translated" +
                            if (translationQueue.isNotEmpty()) {
                                " · ${translationQueue.size} queued"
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
                        CircularProgressIndicator(color = colors.cyan, modifier = Modifier.size(18.dp))
                        Text(
                            "Translating page ${(translatingPages.minOrNull() ?: 0) + 1} on device\u2026",
                            color = colors.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KagiriSecondaryButton(
                        text = when {
                            wholeChapter && translatedPages.size < totalPages -> "Translate Chapter"
                            translatedPages.containsKey(currentPage - 1) -> "Retranslate Page"
                            else -> "Translate Page"
                        },
                        onClick = {
                            val pageIndex = currentPage - 1
                            if (pageIndex !in pageUrls.indices || settingsStore == null) {
                                translationNotice = "Open a manga page first, then translate it."
                                translationNoticeIsError = true
                                return@KagiriSecondaryButton
                            }
                            visionActive = true
                            translationNotice = null
                            val added = if (wholeChapter && translatedPages.size < totalPages) {
                                enqueueVisionPages(
                                    (pageIndex until totalPages).toList() +
                                        (0 until pageIndex).toList(),
                                )
                            } else {
                                enqueueVisionPages(
                                    (pageIndex..(pageIndex + pagesAhead)
                                        .coerceAtMost(totalPages - 1)).toList(),
                                    forceIndices = if (translatedPages.containsKey(pageIndex)) {
                                        setOf(pageIndex)
                                    } else {
                                        emptySet()
                                    },
                                )
                            }
                            if (added == 0 && !translatingPage) {
                                translationNotice = if (wholeChapter) {
                                    "Chapter is already translated."
                                } else {
                                    "Current page and pages ahead are already translated."
                                }
                                translationNoticeIsError = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    KagiriPrimaryButton(
                        text = "Close",
                        onClick = { showTranslationSheet = false },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (translatingPage || translationQueue.isNotEmpty()) {
                    KagiriSecondaryButton(
                        text = "Cancel Translation",
                        onClick = { cancelVisionQueue() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MangaZoomablePage(
    pageUrl: String,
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
                modifier = pageModifier,
            )
        } else {
            AsyncImage(
                model = pageUrl,
                contentDescription = null,
                contentScale = if (paged) ContentScale.Fit else ContentScale.FillWidth,
                colorFilter = pageColorFilter,
                modifier = pageModifier,
            )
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

private enum class NovelSheet { CHAPTERS, TTS, TRANSLATION, AA, SETTINGS }

@Composable
fun NovelReaderScreen(
    chapterTitle: String,
    bookTitle: String = "",
    paragraphs: List<String> = emptyList(),
    isLoading: Boolean = false,
    loadError: String? = null,
    fontSizeSp: Int = 17,
    lineHeightPercent: Int = 155,
    settingsStore: KagiriSettingsStore? = null,
    tocEntries: List<String> = emptyList(),
    onTocEntry: ((Int) -> Unit)? = null,
    onTranslate: (suspend (String) -> Result<String>)? = null,
    onBack: () -> Unit,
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
    var progressBarEnabled by remember(store) { mutableStateOf(store.novelProgressBarEnabled) }
    var readerFontSize by remember(store, fontSizeSp) {
        mutableIntStateOf(store.readerFontSizeSp.takeIf { settingsStore != null } ?: fontSizeSp)
    }
    var readerLineHeight by remember(store, lineHeightPercent) {
        mutableIntStateOf(
            store.readerLineHeightPercent.takeIf { settingsStore != null } ?: lineHeightPercent,
        )
    }
    var paragraphSpacing by remember(store) { mutableIntStateOf(store.readerParagraphSpacingDp) }
    var fontFamilyName by remember(store) { mutableStateOf(store.readerFontFamily) }
    val readerFontFamily = when (fontFamilyName) {
        "serif" -> FontFamily.Serif
        "sans" -> FontFamily.SansSerif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Default
    }

    var translationMode by remember(store) { mutableStateOf(store.readingTranslationMode) }
    var translatedParagraphs by remember(paragraphs) {
        mutableStateOf<Map<Int, String>>(emptyMap())
    }
    var translating by remember { mutableStateOf(false) }
    var translatedCount by remember { mutableIntStateOf(0) }
    var translationError by remember { mutableStateOf<String?>(null) }
    var translationJob by remember { mutableStateOf<Job?>(null) }

    fun translateChapter() {
        if (translating || paragraphs.isEmpty()) return
        translationError = null
        translating = true
        translatedCount = translatedParagraphs.size
        translationJob = scope.launch {
            try {
                val translateFn: (suspend (String) -> Result<String>)? = onTranslate
                    ?: (context.applicationContext as? KagiriApplication)?.database?.let { db ->
                        val repository = KagiriRepository(context.applicationContext, store, db)
                        val fn: suspend (String) -> Result<String> = { repository.translate(it) }
                        fn
                    }
                if (translateFn == null) {
                    translationError = "Translation is not available yet. Try again in a moment."
                    return@launch
                }
                for ((index, paragraph) in paragraphs.withIndex()) {
                    if (translatedParagraphs.containsKey(index)) continue
                    val result = translateFn(paragraph)
                    result.fold(
                        onSuccess = { translated ->
                            translatedParagraphs = translatedParagraphs + (index to translated)
                            translatedCount = translatedParagraphs.size
                        },
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            translationError = error.message ?: "Translation failed."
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

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsError by remember { mutableStateOf<String?>(null) }
    var ttsSpeaking by remember { mutableStateOf(false) }
    var ttsPaused by remember { mutableStateOf(false) }
    var speakingIndex by remember { mutableIntStateOf(-1) }
    var lastUtteranceId by remember { mutableStateOf<String?>(null) }
    var speechRatePercent by remember(store) {
        mutableIntStateOf(store.novelTtsSpeechRatePercent)
    }

    DisposableEffect(context, store) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val sourceLang = store.translationSourceLang
                val locale = if (sourceLang.isNotBlank() && sourceLang != "auto") {
                    Locale.forLanguageTag(sourceLang)
                } else {
                    Locale.getDefault()
                }
                val languageResult = engine?.setLanguage(locale)
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    engine?.setLanguage(Locale.getDefault())
                    ttsError = "TTS voice for ${locale.displayLanguage} is not available; " +
                        "using the device default voice."
                }
                engine?.setSpeechRate(store.novelTtsSpeechRatePercent / 100f)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        speakingIndex = utteranceId
                            ?.removePrefix("p")?.substringBefore("_")?.toIntOrNull() ?: speakingIndex
                        ttsSpeaking = true
                        ttsPaused = false
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId != null && utteranceId == lastUtteranceId) {
                            ttsSpeaking = false
                            ttsPaused = false
                            speakingIndex = -1
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        ttsError = "Text to speech stopped with an error."
                        ttsSpeaking = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        ttsError = "Text to speech stopped with an error."
                        ttsSpeaking = false
                    }
                })
                ttsReady = true
            } else {
                ttsError = "Text to speech is not available on this device."
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
            tts = null
            ttsReady = false
        }
    }

    fun speakFrom(startIndex: Int) {
        val engine = tts
        if (engine == null || !ttsReady) {
            ttsError = "Text to speech is still starting. Try again in a moment."
            return
        }
        if (paragraphs.isEmpty()) {
            ttsError = "No text returned for this chapter."
            return
        }
        ttsError = null
        engine.stop()
        engine.setSpeechRate(speechRatePercent / 100f)
        val first = startIndex.coerceIn(0, paragraphs.lastIndex)
        var queued = false
        for (index in first..paragraphs.lastIndex) {
            val displayText = if (translationMode == "replace") {
                translatedParagraphs[index] ?: paragraphs[index]
            } else {
                paragraphs[index]
            }
            splitForSpeech(displayText).forEachIndexed { chunkIndex, chunk ->
                lastUtteranceId = "p${index}_$chunkIndex"
                val result = engine.speak(
                    chunk,
                    if (queued) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH,
                    Bundle(),
                    "p${index}_$chunkIndex",
                )
                if (result == TextToSpeech.SUCCESS) queued = true
            }
        }
        if (queued) {
            speakingIndex = first
            ttsSpeaking = true
            ttsPaused = false
        } else {
            ttsError = "Text to speech could not start."
        }
    }

    LaunchedEffect(speakingIndex, ttsSpeaking) {
        if (ttsSpeaking && speakingIndex >= 0) {
            listState.animateScrollToItem(speakingIndex + 1, 0)
        }
    }

    var seekFraction by remember { mutableFloatStateOf(-1f) }
    val progressFraction by remember(paragraphs.size) {
        derivedStateOf {
            if (paragraphs.isEmpty()) 0f
            else {
                val visible = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                (visible.toFloat() / paragraphs.size).coerceIn(0f, 1f)
            }
        }
    }

    val displayChapterTitle = readerChapterHeading(chapterTitle)
    val displayParagraphs = remember(paragraphs, chapterTitle) {
        novelParagraphsWithoutDuplicateHeading(paragraphs, chapterTitle)
    }

    val novelChapterIndex = tocEntries.indexOf(chapterTitle).takeIf { it >= 0 }
        ?: tocEntries.indexOfFirst {
            readerChapterHeading(it) == displayChapterTitle
        }
    val novelEndOverscroll = rememberEndOverscrollConnection(
        chapterKey = chapterTitle,
        enabled = !isLoading && loadError == null && paragraphs.isNotEmpty() &&
            novelChapterIndex in 0 until tocEntries.lastIndex && activeSheet == null,
        atEnd = { !listState.canScrollForward },
        interceptAtVisualEnd = {
            val lastContentIndex = displayParagraphs.size
            val layout = listState.layoutInfo
            layout.visibleItemsInfo.any { item ->
                item.index == lastContentIndex &&
                    item.offset + item.size <= layout.viewportEndOffset + 2
            }
        },
        onNextChapter = { onTocEntry?.invoke(novelChapterIndex + 1) },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundDeep),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(novelEndOverscroll)
                .hazeSource(readerHazeState)
                .testTag("novelReaderList")
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .clickable { showOverlay = !showOverlay },
            contentPadding = PaddingValues(top = 76.dp, bottom = 192.dp),
            verticalArrangement = Arrangement.spacedBy(paragraphSpacing.dp),
        ) {
            item {
                Text(displayChapterTitle, color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = colors.cyan)
                    }
                }
            } else if (loadError != null) {
                item {
                    Text(loadError, color = colors.danger, fontSize = 14.sp)
                }
            } else if (paragraphs.isEmpty()) {
                item {
                    Text(
                        "No text returned for this chapter.",
                        color = colors.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }
            }
            itemsIndexed(displayParagraphs) { _, (index, paragraph) ->
                val translated = translatedParagraphs[index]
                val isSpeaking = ttsSpeaking && speakingIndex == index
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSpeaking) colors.secondaryContainer.copy(alpha = 0.45f)
                            else Color.Transparent,
                        )
                        .padding(horizontal = if (isSpeaking) 10.dp else 0.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (translationMode) {
                        "replace" -> Text(
                            text = translated ?: paragraph,
                            color = colors.onSurface.copy(alpha = 0.88f),
                            fontSize = readerFontSize.sp,
                            lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                            fontFamily = readerFontFamily,
                        )
                        "translation_first" -> {
                            if (translated != null) {
                                Text(
                                    text = translated,
                                    color = colors.onSurface.copy(alpha = 0.92f),
                                    fontSize = readerFontSize.sp,
                                    lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                                    fontFamily = readerFontFamily,
                                )
                            }
                            Text(
                                text = paragraph,
                                color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                                fontSize = (readerFontSize - 1).coerceAtLeast(12).sp,
                                lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                                fontFamily = readerFontFamily,
                            )
                        }
                        "original_first" -> {
                            Text(
                                text = paragraph,
                                color = colors.onSurface.copy(alpha = 0.88f),
                                fontSize = readerFontSize.sp,
                                lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                                fontFamily = readerFontFamily,
                            )
                            if (translated != null) {
                                Text(
                                    text = translated,
                                    color = colors.cyan.copy(alpha = 0.9f),
                                    fontSize = (readerFontSize - 1).coerceAtLeast(12).sp,
                                    lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                                    fontFamily = readerFontFamily,
                                )
                            }
                        }
                        else -> Text(
                            text = paragraph,
                            color = colors.onSurface.copy(alpha = 0.88f),
                            fontSize = readerFontSize.sp,
                            lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                            fontFamily = readerFontFamily,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showOverlay && activeSheet == null,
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
                solidBackground = true,
            ) {
                ReaderTopBarIcon(KagiriIcons.Download, "Download chapter")
                ReaderTopBarIcon(KagiriIcons.Globe, "Open in browser")
            }
        }

        AnimatedVisibility(
            visible = showOverlay && activeSheet == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ReaderBottomPanel(hazeState = readerHazeState) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (tocEntries.isNotEmpty()) {
                        val chapterIndex = novelChapterIndex
                        ReaderChapterNavRow(
                            currentLabel = (chapterIndex + 1).coerceAtLeast(1).toString(),
                            totalLabel = tocEntries.size.toString(),
                            percent = (progressFraction * 100).toInt().coerceIn(0, 100),
                            canGoPrevious = chapterIndex > 0,
                            canGoNext = chapterIndex in 0 until tocEntries.lastIndex,
                            onPrevious = { onTocEntry?.invoke(chapterIndex - 1) },
                            onNext = { onTocEntry?.invoke(chapterIndex + 1) },
                        )
                    }
                    if (progressBarEnabled && paragraphs.isNotEmpty()) {
                        val shownFraction =
                            if (seekFraction >= 0f) seekFraction else progressFraction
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
                                    text = "${(shownFraction * 100).toInt()}%",
                                    color = colors.onSurface,
                                    fontFamily = KagiriMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                            ReaderCompactSlider(
                                fraction = shownFraction,
                                onFractionChange = { seekFraction = it },
                                onFinished = {
                                    val target = (seekFraction * paragraphs.size)
                                        .toInt()
                                        .coerceIn(0, paragraphs.lastIndex)
                                    seekFraction = -1f
                                    scope.launch { listState.scrollToItem(target + 1, 0) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ReaderActionButton(
                            label = "TTS",
                            icon = KagiriIcons.Play,
                            selected = activeSheet == NovelSheet.TTS || ttsSpeaking,
                            onClick = { activeSheet = NovelSheet.TTS },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                        ReaderActionButton(
                            label = "Translation",
                            icon = KagiriIcons.Translate,
                            selected = activeSheet == NovelSheet.TRANSLATION,
                            onClick = { activeSheet = NovelSheet.TRANSLATION },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                        ReaderActionButton(
                            label = "Style",
                            icon = null,
                            selected = activeSheet == NovelSheet.AA,
                            onClick = { activeSheet = NovelSheet.AA },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                        ReaderActionButton(
                            label = "Settings",
                            icon = KagiriIcons.Settings,
                            selected = activeSheet == NovelSheet.SETTINGS,
                            onClick = { activeSheet = NovelSheet.SETTINGS },
                            stacked = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        when (activeSheet) {
            NovelSheet.CHAPTERS -> ReaderSheet(
                title = "Chapters",
                hazeState = readerHazeState,
                onClose = { activeSheet = null },
            ) {
                if (tocEntries.isNotEmpty()) {
                    tocEntries.forEachIndexed { index, entry ->
                        val isCurrent = entry == chapterTitle
                        Text(
                            text = entry,
                            color = if (isCurrent) colors.cyan else colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onTocEntry?.invoke(index)
                                    activeSheet = null
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        )
                    }
                } else {
                    Text(
                        chapterTitle,
                        color = colors.cyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "The book chapter list is not available in the reader yet.",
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
                        "Jump to paragraph ${jumpTarget.toInt()} / ${paragraphs.size}",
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
                        text = "Go",
                        onClick = {
                            val target = jumpTarget.toInt().coerceIn(1, paragraphs.size)
                            scope.launch { listState.scrollToItem(target, 0) }
                            activeSheet = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            NovelSheet.TTS -> ReaderSheet(
                title = "TTS",
                hazeState = readerHazeState,
                onClose = { activeSheet = null },
            ) {
                Text(
                    when {
                        ttsError != null -> ttsError.orEmpty()
                        !ttsReady -> "Starting text to speech..."
                        ttsSpeaking && speakingIndex >= 0 ->
                            "Reading paragraph ${speakingIndex + 1} / ${paragraphs.size}"
                        ttsPaused -> "Paused at paragraph ${(speakingIndex + 1).coerceAtLeast(1)} / ${paragraphs.size}"
                        else -> "Reads this chapter aloud from the paragraph on screen."
                    },
                    color = if (ttsError != null) colors.danger else colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
                Column {
                    Text(
                        "Speech rate $speechRatePercent%",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    Slider(
                        value = speechRatePercent.toFloat(),
                        onValueChange = {
                            speechRatePercent = it.toInt()
                            store.novelTtsSpeechRatePercent = speechRatePercent
                            tts?.setSpeechRate(speechRatePercent / 100f)
                        },
                        valueRange = 50f..200f,
                        steps = 14,
                        colors = readerSliderColors(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (ttsSpeaking) {
                        KagiriPrimaryButton(
                            text = "Pause",
                            onClick = {
                                tts?.stop()
                                ttsSpeaking = false
                                ttsPaused = true
                            },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        KagiriPrimaryButton(
                            text = if (ttsPaused) "Resume" else "Play",
                            onClick = {
                                val start = if (ttsPaused && speakingIndex >= 0) {
                                    speakingIndex
                                } else {
                                    (listState.firstVisibleItemIndex - 1)
                                        .coerceIn(0, (paragraphs.size - 1).coerceAtLeast(0))
                                }
                                speakFrom(start)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    KagiriSecondaryButton(
                        text = "Stop",
                        onClick = {
                            tts?.stop()
                            ttsSpeaking = false
                            ttsPaused = false
                            speakingIndex = -1
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            NovelSheet.TRANSLATION -> ReaderSheet(
                title = "Translation",
                hazeState = readerHazeState,
                onClose = { activeSheet = null },
            ) {
                Text(
                    "Provider: ${store.translationProvider} · " +
                        "${store.translationSourceLang} → ${store.translationTargetLang}",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
                SettingChoiceRow(
                    title = "Display",
                    options = listOf("Off", "Replace", "Bilingual"),
                    selected = when (translationMode) {
                        "replace" -> "Replace"
                        "translation_first", "original_first" -> "Bilingual"
                        else -> "Off"
                    },
                ) { choice ->
                    translationMode = when (choice) {
                        "Replace" -> "replace"
                        "Bilingual" -> if (translationMode == "original_first") {
                            "original_first"
                        } else {
                            "translation_first"
                        }
                        else -> "off"
                    }
                    store.readingTranslationMode = translationMode
                }
                if (translationMode == "translation_first" || translationMode == "original_first") {
                    SettingChoiceRow(
                        title = "Order",
                        options = listOf("Translation first", "Original first"),
                        selected = if (translationMode == "original_first") {
                            "Original first"
                        } else {
                            "Translation first"
                        },
                    ) { choice ->
                        translationMode = if (choice == "Original first") {
                            "original_first"
                        } else {
                            "translation_first"
                        }
                        store.readingTranslationMode = translationMode
                    }
                }
                if (translating) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = colors.cyan, modifier = Modifier.size(18.dp))
                        Text(
                            "Translating $translatedCount / ${paragraphs.size}",
                            color = colors.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }
                } else if (translatedParagraphs.isNotEmpty()) {
                    Text(
                        "Translated ${translatedParagraphs.size} / ${paragraphs.size} paragraphs.",
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
                translationError?.let { error ->
                    Text(error, color = colors.danger, fontSize = 13.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (translating) {
                        KagiriSecondaryButton(
                            text = "Cancel",
                            onClick = { translationJob?.cancel() },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        KagiriPrimaryButton(
                            text = if (translatedParagraphs.isEmpty()) {
                                "Translate chapter"
                            } else {
                                "Translate remaining"
                            },
                            onClick = { translateChapter() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    KagiriSecondaryButton(
                        text = "Close",
                        onClick = { activeSheet = null },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            NovelSheet.AA -> ReaderSheet(
                title = "Aa Style",
                hazeState = readerHazeState,
                onClose = { activeSheet = null },
            ) {
                Text(
                    text = paragraphs.firstOrNull()?.take(160) ?: chapterTitle,
                    color = colors.onSurface.copy(alpha = 0.88f),
                    fontSize = readerFontSize.sp,
                    lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                    fontFamily = readerFontFamily,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Column {
                    Text("Font size $readerFontSize", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    Slider(
                        value = readerFontSize.toFloat(),
                        onValueChange = {
                            readerFontSize = it.toInt()
                            store.readerFontSizeSp = readerFontSize
                        },
                        valueRange = 13f..24f,
                        steps = 10,
                        colors = readerSliderColors(),
                    )
                }
                Column {
                    Text(
                        "Line height $readerLineHeight%",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    Slider(
                        value = readerLineHeight.toFloat(),
                        onValueChange = {
                            readerLineHeight = it.toInt()
                            store.readerLineHeightPercent = readerLineHeight
                        },
                        valueRange = 120f..200f,
                        steps = 15,
                        colors = readerSliderColors(),
                    )
                }
                Column {
                    Text(
                        "Paragraph spacing $paragraphSpacing",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    Slider(
                        value = paragraphSpacing.toFloat(),
                        onValueChange = {
                            paragraphSpacing = it.toInt()
                            store.readerParagraphSpacingDp = paragraphSpacing
                        },
                        valueRange = 4f..40f,
                        steps = 17,
                        colors = readerSliderColors(),
                    )
                }
                SettingChoiceRow(
                    title = "Font",
                    options = listOf("Default", "Serif", "Sans", "Mono"),
                    selected = when (fontFamilyName) {
                        "serif" -> "Serif"
                        "sans" -> "Sans"
                        "mono" -> "Mono"
                        else -> "Default"
                    },
                ) { choice ->
                    fontFamilyName = when (choice) {
                        "Serif" -> "serif"
                        "Sans" -> "sans"
                        "Mono" -> "mono"
                        else -> "default"
                    }
                    store.readerFontFamily = fontFamilyName
                }
            }
            NovelSheet.SETTINGS -> ReaderSheet(
                title = "Settings",
                hazeState = readerHazeState,
                onClose = { activeSheet = null },
            ) {
                SettingToggleRow("Progress bar", progressBarEnabled) { enabled ->
                    progressBarEnabled = enabled
                    store.novelProgressBarEnabled = enabled
                }
                Text(
                    "The progress bar is off by default and only shows in the reader overlay.",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KagiriSecondaryButton(
                        text = "Reset style",
                        onClick = {
                            readerFontSize = 17
                            readerLineHeight = 155
                            paragraphSpacing = 16
                            fontFamilyName = "default"
                            progressBarEnabled = false
                            store.readerFontSizeSp = readerFontSize
                            store.readerLineHeightPercent = readerLineHeight
                            store.readerParagraphSpacingDp = paragraphSpacing
                            store.readerFontFamily = fontFamilyName
                            store.novelProgressBarEnabled = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    KagiriPrimaryButton(
                        text = "Close",
                        onClick = { activeSheet = null },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            null -> Unit
        }
    }
}

private fun splitForSpeech(text: String): List<String> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return emptyList()
    val sentences = trimmed.split(Regex("(?<=[.!?…])\\s+"))
    val chunks = mutableListOf<String>()
    var current = StringBuilder()
    for (sentence in sentences) {
        if (sentence.length > 1000) {
            if (current.isNotEmpty()) {
                chunks += current.toString()
                current = StringBuilder()
            }
            chunks += sentence.chunked(1000)
            continue
        }
        if (current.length + sentence.length + 1 > 1000 && current.isNotEmpty()) {
            chunks += current.toString()
            current = StringBuilder()
        }
        if (current.isNotEmpty()) current.append(' ')
        current.append(sentence)
    }
    if (current.isNotEmpty()) chunks += current.toString()
    return chunks
}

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
    return if (first.lowercase() in duplicates) indexed.drop(1) else indexed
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
    solidBackground: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (solidBackground) {
                    Brush.verticalGradient(
                        listOf(
                            colors.backgroundDeep.copy(alpha = 0.95f),
                            colors.backgroundDeep.copy(alpha = 0.95f),
                        ),
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            colors.backgroundDeep.copy(alpha = 0.85f),
                            colors.backgroundDeep.copy(alpha = 0.50f),
                            Color.Transparent,
                        ),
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
                Icon(
                    KagiriIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (onTitleClick != null) {
                            Modifier.semantics { contentDescription = "Chapter list" }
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
                        color = colors.onSurface.copy(alpha = if (solidBackground) 0.65f else 0.80f),
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = readerChapterHeading(chapterTitle),
                    color = colors.onSurface,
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
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier.size(36.dp).clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = colors.onSurface, modifier = Modifier.size(20.dp))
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
                contentDescription = "Previous chapter",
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
                        .background(colors.primary)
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
                contentDescription = "Next chapter",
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
private fun readerSliderColors() = SliderDefaults.colors(
    thumbColor = LocalKagiriColors.current.indigo,
    activeTrackColor = LocalKagiriColors.current.indigo,
    inactiveTrackColor = LocalKagiriColors.current.onSurface.copy(alpha = 0.18f),
    activeTickColor = Color.Transparent,
    inactiveTickColor = LocalKagiriColors.current.onSurface.copy(alpha = 0.3f),
)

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
                    Brush.horizontalGradient(listOf(colors.cyan, colors.indigo)),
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
    readingMode: String,
    pageDirection: String,
    doubleTapAction: String,
    margins: String,
    pageCounterEnabled: Boolean,
    floatingNavEnabled: Boolean,
    brightness: Float,
    colorFilter: String,
    fullscreen: Boolean,
    onReadingMode: (String) -> Unit,
    onPageDirection: (String) -> Unit,
    onDoubleTap: (String) -> Unit,
    onMargins: (String) -> Unit,
    onPageCounter: (Boolean) -> Unit,
    onFloatingNav: (Boolean) -> Unit,
    onBrightness: (Float) -> Unit,
    onColorFilter: (String) -> Unit,
    onFullscreen: (Boolean) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalKagiriColors.current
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
                            "Settings",
                            color = colors.onSurface,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Reading mode, direction and image display",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(0.75.dp, colors.cyan.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .background(colors.cyan.copy(alpha = 0.10f))
                            .clickable(onClick = onReset)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text("Reset", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                ReaderSettingRow("READING MODE", readingMode) { toggle("mode") }
                if (expanded == "mode") {
                    ReaderSettingOptions(listOf("Webtoon", "Paged"), readingMode, onReadingMode)
                    if (readingMode == "Paged") {
                        ReaderSettingOptions(
                            listOf("Left to right", "Right to left"),
                            pageDirection,
                            onPageDirection,
                        )
                    }
                }
                ReaderSettingRow("DOUBLE TAP", doubleTapAction) { toggle("tap") }
                if (expanded == "tap") {
                    ReaderSettingOptions(listOf("Zoom", "Nothing"), doubleTapAction, onDoubleTap)
                }
                ReaderSettingRow("MARGINS", margins) { toggle("margins") }
                if (expanded == "margins") {
                    ReaderSettingOptions(
                        listOf("None", "Small", "Medium", "Large"),
                        margins,
                        onMargins,
                    )
                }
                ReaderSettingRow(
                    "PAGE COUNTER",
                    if (pageCounterEnabled) "On" else "Off",
                ) { onPageCounter(!pageCounterEnabled) }
                ReaderSettingRow(
                    "FLOATING NAVIGATION",
                    if (floatingNavEnabled) "On" else "Off",
                ) { onFloatingNav(!floatingNavEnabled) }
                ReaderSettingRow("IMAGE", "${(brightness * 100).toInt()}%") { toggle("image") }
                if (expanded == "image") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Brightness", color = colors.onSurfaceVariant, fontSize = 12.sp)
                        ReaderCompactSlider(
                            fraction = ((brightness - 0.2f) / 0.8f).coerceIn(0f, 1f),
                            onFractionChange = { onBrightness(0.2f + it * 0.8f) },
                            onFinished = {},
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${(brightness * 100).toInt()}%",
                            color = colors.onSurface,
                            fontSize = 12.sp,
                        )
                    }
                    ReaderSettingOptions(
                        listOf("None", "Grayscale", "Sepia", "Invert"),
                        colorFilter,
                        onColorFilter,
                    )
                }
                ReaderSettingRow(
                    "SCREEN",
                    if (fullscreen) "Fullscreen" else "Normal",
                ) { toggle("screen") }
                if (expanded == "screen") {
                    ReaderSettingOptions(
                        listOf("Normal", "Fullscreen"),
                        if (fullscreen) "Fullscreen" else "Normal",
                    ) { onFullscreen(it == "Fullscreen") }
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
                            .background(colors.onSurface.copy(alpha = 0.08f))
                            .border(
                                0.75.dp,
                                colors.onSurface.copy(alpha = 0.18f),
                                RoundedCornerShape(50),
                            )
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Close", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(colors.secondaryContainer, colors.primary),
                                ),
                            )
                            .clickable(onClick = onSave),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Save", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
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
            Text(value, color = colors.onSurface, fontSize = 13.sp)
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
            FilterPill(label = option, selected = option == selected, onClick = { onSelect(option) })
        }
    }
}

internal fun readerChapterSelectionItems(
    chapters: List<SampleChapterUi>,
    query: String,
): List<Pair<Int, SampleChapterUi>> {
    val needle = query.trim().lowercase()
    return chapters.withIndex()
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
    currentChapterId: Long?,
    currentChapterTitle: String,
    onDismiss: () -> Unit,
    onSelectChapter: (Int) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var query by remember { mutableStateOf("") }
    val visibleChapters = remember(chapters, query) {
        readerChapterSelectionItems(chapters, query)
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
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.onSurfaceVariant.copy(alpha = 0.45f)),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Select chapter",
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
                            "Search chapters (number or title)...",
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
                        "No chapters match your search.",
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
                                        Brush.horizontalGradient(
                                            listOf(
                                                colors.cyan.copy(alpha = 0.20f),
                                                colors.indigo.copy(alpha = 0.30f),
                                            ),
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
                                    color = if (isCurrent) colors.cyan else colors.onSurface,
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
                                        ?.let { "$it% read" },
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
                                    "Current",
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
                                        "Read",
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
                text = "Close",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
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
                            contentDescription = "Close",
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
