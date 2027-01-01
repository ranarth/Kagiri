package ranarth.kagiri.ui.screens

import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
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
import ranarth.kagiri.ui.components.KagiriBlurSource
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.visionapp.VisionPageTranslator

@OptIn(ExperimentalFoundationApi::class)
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
                modifier = Modifier.fillMaxSize(),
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
            modifier = Modifier.fillMaxSize(),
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
                .align(Alignment.CenterEnd)
                .offset(y = 72.dp)
                .padding(end = 12.dp),
        ) {
            KagiriGlassSurface(
                modifier = Modifier.width(38.dp),
                shape = RoundedCornerShape(19.dp),
                contentPadding = PaddingValues(0.dp),
                blurSource = KagiriBlurSource.CONTENT,
                blurRadius = 18.dp,
                tintAlpha = 0.34f,
                frostingAlphaFactor = 0.35f,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(width = 38.dp, height = 40.dp)
                            .clickable {
                                floatingNavTouch++
                                goToPage(0, animate = true)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.ChevronDown,
                            contentDescription = "Scroll to top",
                            tint = Color.White,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = 180f },
                        )
                    }
                    Box(
                        Modifier
                            .width(20.dp)
                            .height(0.75.dp)
                            .background(Color.White.copy(alpha = 0.22f)),
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 38.dp, height = 40.dp)
                            .clickable {
                                floatingNavTouch++
                                if (isPaged) {
                                    goToPage(totalPages - 1, animate = true)
                                } else {
                                    scope.launch {
                                        listState.scrollToItem(
                                            (totalPages - 1).coerceAtLeast(0),
                                            Int.MAX_VALUE,
                                        )
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.ChevronDown,
                            contentDescription = "Scroll to chapter bottom",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.62f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 22.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                enabled = chapters.isNotEmpty(),
                                onClick = { showChapterSelection = true },
                                onLongClick = { showChapterSelection = true },
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        if (bookTitle.isNotBlank()) {
                            Text(
                                text = bookTitle,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = readerChapterHeading(chapterTitle),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        KagiriIcons.Download,
                        contentDescription = "Download chapter",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Icon(
                        KagiriIcons.Globe,
                        contentDescription = "Open in browser",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showOverlay && !showSettingsSheet && !showTranslationSheet && !showChapterSelection,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                shape = RoundedCornerShape(22.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                blurSource = KagiriBlurSource.CONTENT,
                blurRadius = 22.dp,
                tintAlpha = 0.38f,
                frostingAlphaFactor = 0.35f,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (totalPages > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .border(
                                        0.75.dp,
                                        Color.White.copy(alpha = 0.35f),
                                        RoundedCornerShape(50),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "Page ${sliderPage.toInt().coerceIn(1, totalPages)} / $totalPages",
                                    color = Color.White,
                                    fontSize = 11.sp,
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (BuildConfig.HAS_KAGIRI_VISION) {
                            MangaReaderActionButton(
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
                        MangaReaderActionButton(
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
            ReaderSheet(title = "Translation", onClose = { showTranslationSheet = false }) {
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

private enum class NovelSheet { TOC, TTS, TRANSLATION, AA, SETTINGS }

@Composable
fun NovelReaderScreen(
    chapterTitle: String,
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

    val progressFraction by remember(paragraphs.size) {
        derivedStateOf {
            if (paragraphs.isEmpty()) 0f
            else {
                val visible = (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                (visible.toFloat() / paragraphs.size).coerceIn(0f, 1f)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundDeep),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .clickable { showOverlay = !showOverlay },
            contentPadding = PaddingValues(top = 76.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(paragraphSpacing.dp),
        ) {
            item {
                Text(chapterTitle, color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
            itemsIndexed(paragraphs) { index, paragraph ->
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Chapter progress", color = colors.onSurfaceVariant, fontSize = 11.sp)
                                Text(
                                    "${(progressFraction * 100).toInt()}%",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.glassBorder),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressFraction)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(colors.cyan),
                                )
                            }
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
                        ReaderDockItem("TOC", activeSheet == NovelSheet.TOC) {
                            activeSheet = NovelSheet.TOC
                        }
                        ReaderDockItem("TTS", activeSheet == NovelSheet.TTS || ttsSpeaking) {
                            activeSheet = NovelSheet.TTS
                        }
                        ReaderDockItem("Translation", activeSheet == NovelSheet.TRANSLATION) {
                            activeSheet = NovelSheet.TRANSLATION
                        }
                        ReaderDockItem("Aa Style", activeSheet == NovelSheet.AA) {
                            activeSheet = NovelSheet.AA
                        }
                        ReaderDockItem("Settings", activeSheet == NovelSheet.SETTINGS) {
                            activeSheet = NovelSheet.SETTINGS
                        }
                    }
                }
            }
        }

        when (activeSheet) {
            NovelSheet.TOC -> ReaderSheet(
                title = "Table of Contents",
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
            NovelSheet.TTS -> ReaderSheet(title = "TTS", onClose = { activeSheet = null }) {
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
            NovelSheet.AA -> ReaderSheet(title = "Aa Style", onClose = { activeSheet = null }) {
                Text(
                    text = paragraphs.firstOrNull()?.take(160) ?: chapterTitle,
                    color = colors.onSurface.copy(alpha = 0.88f),
                    fontSize = readerFontSize.sp,
                    lineHeight = (readerFontSize * readerLineHeight / 100f).sp,
                    fontFamily = readerFontFamily,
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
        return "Chapter $firstNumber · ${parts.drop(1).joinToString(" · ")}"
    }
    if (firstNumber != null) return "Chapter $firstNumber"
    return parts.joinToString(" · ")
}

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
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.28f)),
        )
        Box(
            Modifier
                .fillMaxWidth(clamped)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(listOf(colors.cyan, colors.indigo)),
                ),
        )
        Box(
            Modifier
                .offset(x = with(androidx.compose.ui.platform.LocalDensity.current) {
                    ((widthPx - 16.dp.toPx()) * clamped).toDp()
                })
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(0.75.dp, Color.Black.copy(alpha = 0.18f), CircleShape),
        )
    }
}

@Composable
private fun MangaReaderActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(
                if (selected) colors.primary.copy(alpha = 0.35f)
                else Color.White.copy(alpha = 0.08f),
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MangaReaderSettingsSheet(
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
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 24.dp,
            tintAlpha = 0.40f,
            frostingAlphaFactor = 0.32f,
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
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(
                                0.75.dp,
                                Color.White.copy(alpha = 0.18f),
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
                .background(Color.White.copy(alpha = 0.09f)),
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

@Composable
private fun ReaderDockItem(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) colors.secondaryContainer.copy(alpha = 0.55f)
                else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            color = if (selected) colors.cyan else colors.onSurface,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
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

    KagiriGlassBottomSheetOverlay(onDismiss = onDismiss) {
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
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 24.dp,
            tintAlpha = 0.40f,
            frostingAlphaFactor = 0.32f,
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
