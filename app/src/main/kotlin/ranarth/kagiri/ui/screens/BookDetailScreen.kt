package ranarth.kagiri.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ranarth.kagiri.auth.TrackerId
import ranarth.kagiri.auth.TrackerListStatus
import ranarth.kagiri.auth.TrackerSearchResult
import ranarth.kagiri.auth.supportsLinking
import ranarth.kagiri.ui.BookExportFormatUi
import ranarth.kagiri.ui.BookReadStatsUi
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.TrackerLinkUi
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.MigrationCandidateUi
import ranarth.kagiri.ui.MigrationPreviewUi
import ranarth.kagiri.ui.MigrationSearchUi
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriBlurSource
import ranarth.kagiri.ui.components.KagiriGlassDialogOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriInWindowOverlay
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChapterRangeAction {
    TRANSLATE,
    DELETE_TRANSLATIONS,
    DOWNLOAD,
    DELETE_DOWNLOADS,
    MARK_READ,
    MARK_UNREAD,
}

internal fun chapterNumberValue(chapter: SampleChapterUi, fallbackIndex: Int): Double =
    chapter.number.removePrefix("Ch. ").trim().toDoubleOrNull()
        ?: Regex("""\d+(?:\.\d+)?""").find(chapter.title)?.value?.toDoubleOrNull()
        ?: (fallbackIndex + 1).toDouble()

internal fun chaptersInRange(
    chapters: List<SampleChapterUi>,
    from: Double,
    to: Double,
): List<SampleChapterUi> {
    if (!from.isFinite() || !to.isFinite() || from > to) return emptyList()
    return chapters.withIndex()
        .filter { (index, chapter) ->
            chapterNumberValue(chapter, index) in from..to
        }
        .map { it.value }
}

internal fun formatChapterRangeValue(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

internal fun chapterSelectionKey(chapter: SampleChapterUi): String =
    listOf(
        chapter.dbId.toString(),
        chapter.url,
        chapter.number,
        chapter.title,
    ).joinToString("|")

internal fun toggleChapterSelection(
    selectedKeys: Set<String>,
    chapter: SampleChapterUi,
): Set<String> {
    val key = chapterSelectionKey(chapter)
    return if (key in selectedKeys) selectedKeys - key else selectedKeys + key
}

internal fun selectedChaptersInBookOrder(
    chapters: List<SampleChapterUi>,
    selectedKeys: Set<String>,
): List<SampleChapterUi> =
    chapters.filter { chapterSelectionKey(it) in selectedKeys }


internal fun hasActualReadingProgress(
    book: SampleBookUi,
    readStats: BookReadStatsUi = BookReadStatsUi(),
): Boolean =
    book.chapters.any { it.isRead || it.progressPercent > 0 } ||
        book.chapters.any { it.dbId != 0L && it.dbId == book.lastChapterId } ||
        readStats.totalMinutes > 0

internal fun continueChapterFor(book: SampleBookUi): SampleChapterUi? {
    if (book.chapters.isEmpty()) return null
    val ordered = book.chapters.withIndex()
        .sortedWith(compareBy({ chapterNumberValue(it.value, it.index) }, { it.value.dbId }))
        .map { it.value }
    val historyChapter = ordered.firstOrNull {
        it.dbId != 0L && it.dbId == book.lastChapterId
    }
    if (historyChapter != null && !historyChapter.isRead) return historyChapter
    ordered.firstOrNull { !it.isRead && it.progressPercent in 1..99 }
        ?.let { return it }
    val lastReadIndex = ordered.indexOfLast { it.isRead }
    if (lastReadIndex >= 0) {
        return ordered.drop(lastReadIndex + 1).firstOrNull { !it.isRead }
            ?: ordered.first()
    }
    return ordered.first()
}

private fun Modifier.fadeBottomEdge(): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Black,
                        0.72f to Color.Black,
                        1f to Color.Transparent,
                    ),
                ),
                blendMode = BlendMode.DstIn,
            )
        }

@Composable
fun BookDetailScreen(
    book: SampleBookUi,
    onBack: () -> Unit,
    onReadChapter: (SampleChapterUi) -> Unit,
    onDownloadChapter: (SampleChapterUi) -> Unit,
    onToggleLibrary: () -> Unit = {},
    onMarkChaptersRead: (List<SampleChapterUi>, Boolean) -> Unit = { _, _ -> },
    onChapterRangeAction: (ChapterRangeAction, List<SampleChapterUi>) -> Unit = { _, _ -> },
    onOpenGlossary: () -> Unit = {},
    onRefreshChapters: (() -> Unit)? = null,
    rating: Float? = null,
    ratingCount: Int? = null,
    glossaryItems: List<GlossaryItemUi> = emptyList(),
    onSaveGlossaryTerm: (GlossaryItemUi) -> Unit = {},
    onDeleteGlossaryTerm: (Long) -> Unit = {},
    trackerLinks: List<TrackerLinkUi> = emptyList(),
    trackerUsernames: Map<String, String?> = emptyMap(),
    onSearchTracker: suspend (TrackerId, String) -> Result<List<TrackerSearchResult>> =
        { tracker, _ ->
            Result.failure(
                IllegalStateException(
                    "${tracker.displayName} search is not available here.",
                ),
            )
        },
    onLinkTracker: suspend (
        TrackerSearchResult,
        Int?,
        TrackerListStatus?,
        Double?,
    ) -> Result<Unit> = { result, _, _, _ ->
        Result.failure(
            IllegalStateException(
                "${result.tracker.displayName} linking is not available here.",
            ),
        )
    },
    onSyncTracker: suspend (
        TrackerId,
        Int?,
        TrackerListStatus?,
        Double?,
    ) -> Result<Unit> = { tracker, _, _, _ ->
        Result.failure(
            IllegalStateException("${tracker.displayName} sync is not available here."),
        )
    },
    onUnlinkTracker: suspend (TrackerId, Boolean) -> Result<Unit> = { tracker, _ ->
        Result.failure(
            IllegalStateException(
                "${tracker.displayName} unlinking is not available here.",
            ),
        )
    },
    onOpenTrackerSettings: () -> Unit = {},
    translationEnabled: Boolean = false,
    onOpenTranslation: () -> Unit = {},
    onExportBook: suspend (
        BookExportFormatUi,
        Uri?,
        (Int, Int, String) -> Unit,
    ) -> Result<String> = { _, _, _ ->
        Result.failure(IllegalStateException("Export is not available here."))
    },
    onSearchMigration: suspend () -> Result<MigrationSearchUi> = {
        Result.failure(IllegalStateException("Migration is not available here."))
    },
    onPreviewMigration: suspend (MigrationCandidateUi) -> Result<MigrationPreviewUi> = {
        Result.failure(IllegalStateException("Migration is not available here."))
    },
    onMigrateBook: suspend (MigrationPreviewUi) -> Result<String> = {
        Result.failure(IllegalStateException("Migration is not available here."))
    },
    readStats: BookReadStatsUi = BookReadStatsUi(),
    isRefreshing: Boolean = false,
    refreshError: String? = null,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    var chapterFilter by remember { mutableStateOf("All") }
    var chapterQuery by remember { mutableStateOf("") }
    var newestFirst by remember { mutableStateOf(true) }
    var showSelectChapters by remember { mutableStateOf(false) }
    var chapterSelectionMode by remember(book.title, book.source) {
        mutableStateOf(false)
    }
    var selectedChapterKeys by remember(book.title, book.source) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var showTools by remember { mutableStateOf(false) }
    var synopsisExpanded by remember { mutableStateOf(false) }
    var showGlossaryOverlay by remember { mutableStateOf(false) }
    var showTrackerOverlay by remember { mutableStateOf(false) }
    var exportChoice by remember(book.dbId) {
        mutableStateOf<BookExportFormatUi?>(null)
    }
    var exportJob by remember(book.dbId) { mutableStateOf<Job?>(null) }
    var exportProgress by remember(book.dbId) {
        mutableStateOf<Triple<Int, Int, String>?>(null)
    }
    var exportMessage by remember(book.dbId) { mutableStateOf<String?>(null) }
    var showMigration by remember(book.dbId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val downloadedCount = if (book.sourceId == "local") {
        book.chapters.size
    } else {
        book.chapters.count { it.isDownloaded }
    }
    val cbzCount = if (book.isLightNovel) 0 else downloadedCount
    val epubCount = downloadedCount

    fun startExport(format: BookExportFormatUi, destination: Uri?) {
        exportChoice = null
        exportMessage = null
        exportProgress = Triple(0, maxOf(1, downloadedCount), book.title)
        exportJob = scope.launch {
            try {
                val result = onExportBook(format, destination) { done, total, label ->
                    exportProgress = Triple(done, total, label)
                }
                exportMessage = result.fold(
                    onSuccess = { it },
                    onFailure = { it.message ?: "Export failed" },
                )
            } catch (e: CancellationException) {
                exportMessage = "Export cancelled. A partial file may remain " +
                    "at the selected destination."
            } finally {
                exportProgress = null
                exportJob = null
            }
        }
    }
    val createCbz = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-cbz"),
    ) { uri ->
        if (uri != null) startExport(BookExportFormatUi.CBZ, uri)
    }
    val createEpub = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/epub+zip"),
    ) { uri ->
        if (uri != null) startExport(BookExportFormatUi.EPUB, uri)
    }

    val sortedChapters = remember(book.chapters, newestFirst) {
        val byNumber = book.chapters.sortedWith(
            compareBy<SampleChapterUi> {
                it.number.removePrefix("Ch. ").toDoubleOrNull() ?: Double.MAX_VALUE
            }.thenBy { it.dbId },
        )
        if (newestFirst) byNumber.reversed() else byNumber
    }
    val visibleChapters = sortedChapters.filter { chapter ->
        val matchesFilter = when (chapterFilter) {
            "Unread" -> !chapter.isRead
            "Read" -> chapter.isRead
            else -> true
        }
        val matchesQuery = chapterQuery.isBlank() ||
            chapter.title.contains(chapterQuery, ignoreCase = true) ||
            chapter.number.contains(chapterQuery, ignoreCase = true)
        matchesFilter && matchesQuery
    }
    val selectedChapters = selectedChaptersInBookOrder(
        book.chapters,
        selectedChapterKeys,
    )
    BackHandler(enabled = chapterSelectionMode) {
        chapterSelectionMode = false
        selectedChapterKeys = emptySet()
    }
    val continueChapter = continueChapterFor(book)
    val hasReadingProgress = hasActualReadingProgress(book, readStats)
    val allChaptersRead = book.chapters.isNotEmpty() && book.chapters.all { it.isRead }
    val primaryVerb = when {
        allChaptersRead -> strings.readAgainVerb
        hasReadingProgress -> strings.continueVerb
        else -> strings.readVerb
    }
    val effectiveRating = rating ?: book.rating
    val effectiveRatingCount = ratingCount ?: book.ratingCount

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = if (chapterSelectionMode) 264.dp else 48.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.ui.graphics.RectangleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(384.dp)
                        .clip(androidx.compose.ui.graphics.RectangleShape)
                        .fadeBottomEdge(),
                ) {
                if (!book.coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = book.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 1f,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(1.02f)
                            .blur(2.5.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        colors.primary.copy(alpha = 0.75f),
                                        colors.secondaryContainer,
                                        colors.backgroundDeep,
                                    ),
                                ),
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = if (colors.isDark) {
                                    arrayOf(
                                        0f to colors.backgroundDeep.copy(alpha = 0.22f),
                                        0.35f to colors.backgroundDeep.copy(alpha = 0.30f),
                                        0.65f to colors.backgroundDeep.copy(alpha = 0.62f),
                                        1f to colors.backgroundDeep.copy(alpha = 0.92f),
                                    )
                                } else {
                                    arrayOf(
                                        0f to colors.backgroundDeep.copy(alpha = 0.34f),
                                        0.35f to colors.backgroundDeep.copy(alpha = 0.44f),
                                        0.65f to colors.backgroundDeep.copy(alpha = 0.72f),
                                        1f to colors.backgroundDeep.copy(alpha = 0.95f),
                                    )
                                },
                            ),
                        ),
                )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = KagiriDimens.PageMargin),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(Modifier.height(8.dp))
                    Icon(
                        KagiriIcons.ArrowBack,
                        contentDescription = strings.back,
                        tint = colors.onSurface,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(onClick = onBack)
                            .padding(2.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        BookCoverStub(
                            title = book.title,
                            isLightNovel = book.isLightNovel,
                            coverUrl = book.coverUrl,
                            cornerRadius = 16.dp,
                            showTypeBadge = false,
                            modifier = Modifier
                                .width(96.dp)
                                .height(144.dp),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(colors.backgroundDeep.copy(alpha = 0.55f))
                                    .border(
                                        0.75.dp,
                                        colors.glassBorder,
                                        RoundedCornerShape(percent = 50),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(colors.cyan),
                                    )
                                    Text(
                                        book.source.uppercase(),
                                        color = colors.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text(
                                text = book.title,
                                color = colors.onSurface,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 26.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (book.author.isNotBlank()) {
                                Text(
                                    text = "by ${book.author}",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (book.isCompleted) {
                                                colors.cyan
                                            } else {
                                                colors.success
                                            },
                                        ),
                                )
                                if (book.status.isNotBlank()) Text(
                                    book.status,
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                if (book.genres.isNotEmpty()) {
                    LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(book.genres) { genre ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(colors.glassSurface)
                                    .border(
                                        0.75.dp,
                                        colors.glassBorder,
                                        RoundedCornerShape(percent = 50),
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    genre,
                                    color = colors.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.55f)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(colors.primary, colors.indigo),
                                ),
                            )
                            .clickable(enabled = continueChapter != null) {
                                continueChapter?.let(onReadChapter)
                            }
                            .height(44.dp)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (continueChapter != null) {
                                Icon(
                                    KagiriIcons.Play,
                                    contentDescription = null,
                                    tint = Color(0xFFF5F7FF),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = when {
                                    continueChapter != null ->
                                        "$primaryVerb · ${chapterShortLabel(continueChapter)}"
                                    isRefreshing -> strings.loading
                                    else -> strings.noChaptersYet
                                },
                                color = Color(0xFFF5F7FF),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(colors.glassSurface)
                            .border(
                                0.75.dp,
                                colors.glassBorder,
                                RoundedCornerShape(percent = 50),
                            )
                            .clickable(enabled = book.dbId != 0L, onClick = onToggleLibrary)
                            .height(44.dp)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                KagiriIcons.Bookmark,
                                contentDescription = null,
                                tint = if (book.isInLibrary) colors.cyan else colors.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                if (book.isInLibrary) strings.inLibrary else strings.addToLibrary,
                                color = colors.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurface)
                            .border(0.75.dp, colors.glassBorder, CircleShape)
                            .clickable {
                                book.chapters.filter { !it.isRead }
                                    .forEach(onDownloadChapter)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.Download,
                            contentDescription = strings.downloadUnread,
                            tint = colors.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                BookStatsCard(
                    book = book,
                    rating = effectiveRating,
                    ratingCount = effectiveRatingCount,
                    readStats = readStats,
                )

                LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterPill(
                            label = strings.reading,
                            height = 36.dp,
                            fontSize = 12.5.sp,
                            selected = false,
                            onClick = { continueChapter?.let(onReadChapter) },
                            icon = KagiriIcons.BookOpen,
                            trailingIcon = KagiriIcons.ChevronDown,
                        )
                    }
                    item {
                        FilterPill(
                            label = strings.tracker,
                            height = 36.dp,
                            fontSize = 12.5.sp,
                            selected = trackerLinks.isNotEmpty(),
                            onClick = { showTrackerOverlay = true },
                            icon = KagiriIcons.Tracker,
                        )
                    }
                    item {
                        FilterPill(
                            label = strings.options,
                            height = 36.dp,
                            fontSize = 12.5.sp,
                            selected = showTools,
                            onClick = { showTools = !showTools },
                            icon = KagiriIcons.Settings,
                            trailingIcon = KagiriIcons.ChevronDown,
                        )
                    }
                }

                if (showTools) {
                    KagiriGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    strings.bookTools.uppercase(),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(colors.onSurface.copy(alpha = 0.05f))
                                        .border(
                                            0.75.dp,
                                            colors.onSurface.copy(alpha = 0.10f),
                                            RoundedCornerShape(percent = 50),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        strings.thisTitleOnly,
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            val tiles: List<@Composable (Modifier) -> Unit> = listOf(
                                { modifier ->
                                    BookToolTile(
                                        modifier = modifier,
                                        icon = KagiriIcons.Translate,
                                        badge = if (translationEnabled) "On" else "Off",
                                        title = strings.mangaTranslator,
                                        subtitle = strings.languagePairing,
                                        onClick = onOpenTranslation,
                                    )
                                },
                                { modifier ->
                                    BookToolTile(
                                        modifier = modifier,
                                        icon = KagiriIcons.Download,
                                        badge = "$cbzCount ch.",
                                        title = strings.exportToCbz,
                                        subtitle = if (cbzCount == 0) {
                                            strings.noDownloadsYet
                                        } else if (book.sourceId == "local") {
                                            strings.localChapters
                                        } else {
                                            strings.downloadedChapters
                                        },
                                        enabled = cbzCount > 0 && exportJob == null,
                                        onClick = {
                                            exportChoice = BookExportFormatUi.CBZ
                                        },
                                    )
                                },
                                { modifier ->
                                    BookToolTile(
                                        modifier = modifier,
                                        icon = null,
                                        badge = "${glossaryItems.size} terms",
                                        title = strings.glossary,
                                        subtitle = strings.titleOnlyRules,
                                        onClick = { showGlossaryOverlay = true },
                                    )
                                },
                                { modifier ->
                                    BookToolTile(
                                        modifier = modifier,
                                        icon = KagiriIcons.ArrowLeftRight,
                                        badge = strings.source,
                                        title = strings.migrateBook,
                                        subtitle = strings.switchSource,
                                        enabled = book.dbId != 0L &&
                                            book.sourceId != "local",
                                        onClick = { showMigration = true },
                                    )
                                },
                                { modifier ->
                                    BookToolTile(
                                        modifier = modifier,
                                        icon = KagiriIcons.FileText,
                                        badge = "$epubCount ch.",
                                        title = strings.exportToEpub,
                                        subtitle = if (epubCount == 0) {
                                            strings.noDownloadsYet
                                        } else if (book.sourceId == "local") {
                                            strings.localChapters
                                        } else {
                                            strings.downloadedChapters
                                        },
                                        enabled = epubCount > 0 && exportJob == null,
                                        onClick = {
                                            exportChoice = BookExportFormatUi.EPUB
                                        },
                                    )
                                },
                                { modifier ->
                                    val unread = book.chapters.count { !it.isRead }
                                    BookToolTile(
                                        modifier = modifier,
                                        icon = KagiriIcons.Download,
                                        badge = "$unread ch.",
                                        title = strings.downloadUnread,
                                        subtitle = strings.chapters,
                                        enabled = unread > 0,
                                        onClick = {
                                            book.chapters.filter { !it.isRead }
                                                .forEach(onDownloadChapter)
                                        },
                                    )
                                },
                            )
                            tiles.chunked(2).forEach { rowTiles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    rowTiles.forEach { tile ->
                                        tile(Modifier.weight(1f))
                                    }
                                    if (rowTiles.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            if (exportMessage != null) {
                                Text(
                                    exportMessage.orEmpty(),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                            Column {
                                listOf(
                                    strings.markAllRead to {
                                        onMarkChaptersRead(book.chapters, true)
                                    },
                                    strings.markAllUnread to {
                                        onMarkChaptersRead(book.chapters, false)
                                    },
                                    (if (book.isInLibrary) {
                                        strings.removeFromLibrary
                                    } else {
                                        strings.addToLibrary
                                    }) to onToggleLibrary,
                                ).forEach { (label, action) ->
                                    Text(
                                        label,
                                        color = if (
                                            label == strings.removeFromLibrary
                                        ) {
                                            colors.danger
                                        } else {
                                            colors.onSurface
                                        },
                                        fontSize = 13.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showTools = false
                                                action()
                                            }
                                            .padding(vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (book.description.isNotBlank()) {
                    KagiriGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    strings.synopsis.uppercase(),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    strings.readMore,
                                    color = colors.cyan,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        synopsisExpanded = !synopsisExpanded
                                    },
                                )
                            }
                            Text(
                                book.description,
                                color = colors.onSurface.copy(alpha = 0.9f),
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp,
                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        }

        item {
            Spacer(Modifier.height(16.dp))
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KagiriDimens.PageMargin),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${strings.chapters} (${book.chapters.size})",
                            color = colors.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (onRefreshChapters != null) {
                            Icon(
                                KagiriIcons.Refresh,
                                contentDescription = strings.updates,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable(onClick = onRefreshChapters)
                                    .padding(2.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        FilterPill(
                            label = strings.newest,
                            height = 32.dp,
                            fontSize = 12.5.sp,
                            selected = newestFirst,
                            onClick = { newestFirst = !newestFirst },
                            icon = KagiriIcons.ArrowDown,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.glassSurface)
                            .border(0.75.dp, colors.glassBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            KagiriIcons.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (chapterQuery.isEmpty()) {
                                Text(
                                    strings.searchChapters,
                                    color = colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            androidx.compose.foundation.text.BasicTextField(
                                value = chapterQuery,
                                onValueChange = { chapterQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.cyan),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("All", "Unread", "Read").forEach { label ->
                            FilterPill(
                                label = when (label) {
                                    "Unread" -> strings.unread
                                    "Read" -> strings.readStatus
                                    else -> strings.all
                                },
                                selected = chapterFilter == label,
                                onClick = { chapterFilter = label },
                                filledWhenSelected = true,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        FilterPill(
                            label = strings.select,
                            selected = false,
                            icon = KagiriIcons.Check,
                            onClick = { showSelectChapters = true },
                        )
                    }
                    if (isRefreshing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                color = colors.cyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                strings.loading,
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (refreshError != null && !isRefreshing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                refreshError,
                                color = colors.danger,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                            if (onRefreshChapters != null) {
                                Text(
                                    strings.retry,
                                    color = colors.cyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clickable(onClick = onRefreshChapters)
                                        .padding(6.dp),
                                )
                            }
                        }
                    }
                    if (visibleChapters.isEmpty() && !isRefreshing) {
                        Text(
                            strings.noChaptersYet,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                    visibleChapters.forEachIndexed { index, chapter ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.75.dp)
                                    .background(colors.glassBorder.copy(alpha = 0.55f)),
                            )
                        }
                        ChapterRow(
                            chapter = chapter,
                            selectionMode = chapterSelectionMode,
                            selected = chapterSelectionKey(chapter) in
                                selectedChapterKeys,
                            onClick = {
                                if (chapterSelectionMode) {
                                    selectedChapterKeys = toggleChapterSelection(
                                        selectedChapterKeys,
                                        chapter,
                                    )
                                } else {
                                    onReadChapter(chapter)
                                }
                            },
                            onLongClick = {
                                chapterSelectionMode = true
                                selectedChapterKeys = selectedChapterKeys +
                                    chapterSelectionKey(chapter)
                            },
                            onDownload = { onDownloadChapter(chapter) },
                        )
                    }
                }
            }
        }
    }

    exportChoice?.let { format ->
        ExportChoiceOverlay(
            book = book,
            format = format,
            chapterCount = if (format == BookExportFormatUi.CBZ) cbzCount else epubCount,
            onDismiss = { exportChoice = null },
            onSave = {
                val fileName = exportFileName(book.title, format)
                exportChoice = null
                when (format) {
                    BookExportFormatUi.CBZ -> createCbz.launch(fileName)
                    BookExportFormatUi.EPUB -> createEpub.launch(fileName)
                }
            },
            onShare = { startExport(format, null) },
        )
    }
    exportProgress?.let { progress ->
        ExportProgressOverlay(
            progress = progress,
            onCancel = { exportJob?.cancel() },
        )
    }
    if (showMigration) {
        MigrationOverlay(
            book = book,
            onDismiss = { showMigration = false },
            onSearchMigration = onSearchMigration,
            onPreviewMigration = onPreviewMigration,
            onMigrateBook = onMigrateBook,
        )
    }
    if (chapterSelectionMode) {
        KagiriInWindowOverlay {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 16.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                ChapterSelectionPanel(
                    selectedCount = selectedChapters.size,
                    onClose = {
                        chapterSelectionMode = false
                        selectedChapterKeys = emptySet()
                    },
                    onSelectAll = {
                        selectedChapterKeys = selectedChapterKeys +
                            visibleChapters.map(::chapterSelectionKey)
                    },
                    onClear = { selectedChapterKeys = emptySet() },
                    onAction = { action ->
                        if (selectedChapters.isNotEmpty()) {
                            onChapterRangeAction(action, selectedChapters)
                            chapterSelectionMode = false
                            selectedChapterKeys = emptySet()
                        }
                    },
                )
            }
        }
    }
    if (showSelectChapters) {
        SelectChaptersOverlay(
            chapters = book.chapters,
            onDismiss = { showSelectChapters = false },
            onApply = { action, chapters ->
                showSelectChapters = false
                onChapterRangeAction(action, chapters)
            },
        )
    }
    if (showGlossaryOverlay) {
        BookGlossaryOverlay(
            book = book,
            items = glossaryItems,
            onSaveTerm = onSaveGlossaryTerm,
            onDeleteTerm = onDeleteGlossaryTerm,
            onOpenCentralGlossary = {
                showGlossaryOverlay = false
                onOpenGlossary()
            },
            onDismiss = { showGlossaryOverlay = false },
        )
    }
    if (showTrackerOverlay) {
        BookTrackerOverlay(
            book = book,
            links = trackerLinks,
            usernames = trackerUsernames,
            onSearchTracker = onSearchTracker,
            onLinkTracker = onLinkTracker,
            onSyncTracker = onSyncTracker,
            onUnlinkTracker = onUnlinkTracker,
            onOpenTrackerSettings = {
                showTrackerOverlay = false
                onOpenTrackerSettings()
            },
            onDismiss = { showTrackerOverlay = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChapterRow(
    chapter: SampleChapterUi,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onDownload: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val dateLabel = chapter.releaseDateMillis?.takeIf { it > 0L }?.let {
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(it))
    } ?: chapter.releaseDate.takeIf { it.isNotBlank() }
    val titleLabel = when {
        chapter.title.isBlank() -> chapter.number
        chapter.title == chapter.number -> chapter.title
        chapter.title.startsWith(chapter.number) -> chapter.title
        chapter.title.startsWith("Chapter", ignoreCase = true) -> chapter.title
        chapter.title.startsWith("Bab", ignoreCase = true) -> chapter.title
        else -> "${chapter.number} · ${chapter.title}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selectionMode && selected) {
                    colors.cyan.copy(alpha = 0.12f)
                } else {
                    Color.Transparent
                },
            )
            .border(
                0.75.dp,
                if (selectionMode && selected) {
                    colors.cyan.copy(alpha = 0.35f)
                } else {
                    Color.Transparent
                },
                RoundedCornerShape(8.dp),
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(
                horizontal = if (selectionMode && selected) 12.dp else 8.dp,
                vertical = if (selectionMode) 12.dp else 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.cyan else Color.Transparent)
                    .border(
                        if (selected) 0.dp else 2.dp,
                        if (selected) {
                            Color.Transparent
                        } else {
                            colors.onSurface.copy(alpha = 0.40f)
                        },
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        KagiriIcons.Check,
                        contentDescription = null,
                        tint = colors.backgroundDeep,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = titleLabel,
                color = if (chapter.isRead) {
                    colors.onSurfaceVariant
                } else {
                    colors.onSurface
                },
                fontSize = 14.sp,
                fontWeight = if (chapter.isRead) FontWeight.Medium else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOfNotNull(
                dateLabel,
                chapter.sizeBytes?.takeIf { it > 0L }
                    ?.let { formatChapterSize(it) },
                chapter.progressPercent.takeIf { it in 1..99 }
                    ?.let { "$it% ${strings.percentComplete}" },
            ).joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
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
                    strings.readStatus,
                    color = colors.cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            else -> Icon(
                KagiriIcons.Download,
                contentDescription = strings.downloadChapter,
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onDownload)
                    .padding(2.dp),
            )
        }
    }
}

@Composable
private fun BookStatsCard(
    book: SampleBookUi,
    rating: Float?,
    ratingCount: Int?,
    readStats: BookReadStatsUi = BookReadStatsUi(),
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val readCount = book.chapters.count { it.isRead }
    val progress = when {
        book.chapters.isNotEmpty() -> readCount * 100 / book.chapters.size
        else -> book.progressPercent
    }.coerceIn(0, 100)
    KagiriGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = rating?.takeIf { it > 0f }
                        ?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                    color = colors.onSurface,
                    fontSize = 18.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        KagiriIcons.Star,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = if (ratingCount != null && ratingCount > 0) {
                            "${strings.rating} · $ratingCount"
                        } else {
                            strings.rating
                        },
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .height(36.dp)
                    .background(colors.glassBorder),
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "$readCount / ${book.chapters.size}",
                    color = colors.onSurface,
                    fontSize = 18.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    "$progress% ${strings.statsRead.lowercase()}",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .height(36.dp)
                    .background(colors.glassBorder),
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "${book.chapters.size}",
                    color = colors.onSurface,
                    fontSize = 18.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    strings.chapters,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .height(0.75.dp)
                .background(colors.glassBorder.copy(alpha = 0.4f)),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Read time",
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (readStats.totalMinutes > 0) {
                    formatReadTime(readStats.totalMinutes) +
                        if (readStats.sessions > 0) {
                            " · ${readStats.sessions} " +
                                if (readStats.sessions == 1) "session" else "sessions"
                        } else {
                            ""
                        }
                } else {
                    "No reading time recorded yet"
                },
                color = colors.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(2f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        }
    }
}

private fun chapterShortLabel(chapter: SampleChapterUi): String =
    when {
        chapter.title.startsWith("Chapter", ignoreCase = true) -> chapter.title
        chapter.title.startsWith("Bab", ignoreCase = true) -> chapter.title
        chapter.number.isNotBlank() -> "Chapter ${chapter.number.removePrefix("Ch. ")}"
        else -> chapter.title
    }

private fun formatChapterSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> trimSizeNumber(bytes / 1024.0) + " KB"
    else -> trimSizeNumber(bytes / (1024.0 * 1024.0)) + " MB"
}

private fun trimSizeNumber(value: Double): String =
    String.format(Locale.US, "%.1f", value).removeSuffix(".0")

private fun formatReadTime(totalMinutes: Int): String {
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0 -> "${minutes}m"
        minutes == 0 -> "${hours}h"
        else -> "${hours}h ${minutes}m"
    }
}

private fun furthestReadChapter(book: SampleBookUi): Int {
    val fromNumbers = book.chapters.filter { it.isRead }
        .mapNotNull {
            it.number.removePrefix("Ch. ").trim().toDoubleOrNull()
        }
        .maxOrNull()
    return fromNumbers?.toInt()
        ?: book.chapters.count { it.isRead }
}

@Composable
private fun OverlayTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    immediateStyle: Boolean = false,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .heightIn(min = if (immediateStyle) 44.dp else 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glassSurface)
            .border(0.75.dp, colors.glassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                placeholder,
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.onSurface, fontSize = 13.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.cyan),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}


@Composable
private fun ChapterSelectionPanel(
    selectedCount: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    onAction: (ChapterRangeAction) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    KagiriGlassSurface(
        modifier = Modifier
            .widthIn(max = 362.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(16.dp),
        borderWidth = 1.dp,
        blurSource = KagiriBlurSource.CONTENT,
        blurRadius = 24.dp,
        tintAlpha = 0.28f,
        frostingAlphaFactor = 0.18f,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    KagiriIcons.Close,
                    contentDescription = strings.close,
                    tint = colors.onSurface,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose)
                        .padding(5.dp),
                )
                Text(
                    text = "$selectedCount " + if (selectedCount == 1) {
                        strings.chapterSelected
                    } else {
                        strings.chaptersSelected
                    },
                    color = colors.onSurface,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    strings.selectAll,
                    color = colors.cyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable(onClick = onSelectAll)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                )
                Text(
                    strings.clear,
                    color = colors.cyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable(onClick = onClear)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(colors.onSurface.copy(alpha = 0.12f)),
            )
            ChapterActionGrid(
                selectedAction = null,
                enabled = selectedCount > 0,
                immediateStyle = true,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun ChapterActionGrid(
    selectedAction: ChapterRangeAction?,
    enabled: Boolean = true,
    immediateStyle: Boolean = false,
    onAction: (ChapterRangeAction) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val actions = listOf(
        ChapterRangeAction.TRANSLATE to
            (strings.translate to KagiriIcons.Translate),
        ChapterRangeAction.DELETE_TRANSLATIONS to
            (strings.deleteTranslations to KagiriIcons.Trash),
        ChapterRangeAction.DOWNLOAD to
            (strings.download to KagiriIcons.Download),
        ChapterRangeAction.DELETE_DOWNLOADS to
            (strings.deleteDownloads to KagiriIcons.Trash),
        ChapterRangeAction.MARK_READ to
            (strings.markRead to KagiriIcons.CheckCircle),
        ChapterRangeAction.MARK_UNREAD to
            (strings.markUnread to KagiriIcons.MinusCircle),
    )
    Column(verticalArrangement = Arrangement.spacedBy(if (immediateStyle) 10.dp else 10.dp)) {
        actions.chunked(2).forEach { rowActions ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowActions.forEach { (candidate, labelAndIcon) ->
                    val (label, icon) = labelAndIcon
                    val isSelected = selectedAction == candidate
                    val destructive = candidate ==
                        ChapterRangeAction.DELETE_TRANSLATIONS ||
                        candidate == ChapterRangeAction.DELETE_DOWNLOADS
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                when {
                                    isSelected -> Brush.horizontalGradient(
                                        listOf(
                                            colors.cyan.copy(alpha = 0.55f),
                                            colors.primary,
                                        ),
                                    )
                                    immediateStyle && destructive ->
                                        Brush.horizontalGradient(
                                            listOf(
                                                colors.danger.copy(alpha = 0.10f),
                                                colors.danger.copy(alpha = 0.10f),
                                            ),
                                        )
                                    immediateStyle -> Brush.horizontalGradient(
                                        listOf(
                                            colors.onSurface.copy(alpha = 0.06f),
                                            colors.onSurface.copy(alpha = 0.06f),
                                        ),
                                    )
                                    else -> Brush.horizontalGradient(
                                        listOf(
                                            colors.glassSurface,
                                            colors.glassSurface,
                                        ),
                                    )
                                },
                            )
                            .border(
                                0.75.dp,
                                when {
                                    isSelected -> colors.cyan.copy(alpha = 0.65f)
                                    immediateStyle && destructive ->
                                        colors.danger.copy(alpha = 0.30f)
                                    immediateStyle &&
                                        candidate != ChapterRangeAction.MARK_UNREAD ->
                                        colors.cyan.copy(alpha = 0.40f)
                                    immediateStyle ->
                                        colors.onSurface.copy(alpha = 0.22f)
                                    else -> colors.glassBorder
                                },
                                RoundedCornerShape(percent = 50),
                            )
                            .clickable(enabled = enabled) { onAction(candidate) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = when {
                                !enabled -> colors.onSurfaceVariant.copy(alpha = 0.45f)
                                isSelected -> Color(0xFFF5F7FF)
                                destructive -> colors.danger.copy(alpha = 0.85f)
                                immediateStyle -> colors.cyan
                                else -> colors.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            label,
                            color = when {
                                !enabled -> colors.onSurfaceVariant.copy(alpha = 0.45f)
                                isSelected -> Color(0xFFF5F7FF)
                                destructive -> colors.danger
                                else -> colors.onSurface
                            },
                            fontSize = if (immediateStyle && destructive) 12.sp else 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectChaptersOverlay(
    chapters: List<SampleChapterUi>,
    onDismiss: () -> Unit,
    onApply: (ChapterRangeAction, List<SampleChapterUi>) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val numbers = remember(chapters) {
        chapters.mapIndexed { index, chapter -> chapterNumberValue(chapter, index) }
    }
    var fromText by remember(chapters) {
        mutableStateOf(formatChapterRangeValue(numbers.minOrNull() ?: 1.0))
    }
    var toText by remember(chapters) {
        mutableStateOf(formatChapterRangeValue(numbers.maxOrNull() ?: 1.0))
    }
    var action by remember { mutableStateOf(ChapterRangeAction.MARK_READ) }
    val from = fromText.trim().toDoubleOrNull()
    val to = toText.trim().toDoubleOrNull()
    val rangeValid = from != null && to != null && from.isFinite() &&
        to.isFinite() && from <= to
    val selected = if (rangeValid) {
        chaptersInRange(chapters, from!!, to!!)
    } else {
        emptyList()
    }
    val error = when {
        !rangeValid -> strings.invalidChapterRange
        selected.isEmpty() -> strings.noChaptersInRange
        else -> null
    }

    KagiriGlassDialogOverlay(onDismiss = onDismiss) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(18.dp),
            borderWidth = 1.dp,
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 24.dp,
            tintAlpha = 0.52f,
            frostingAlphaFactor = 0.25f,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        strings.selectChapters,
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        strings.selectChaptersHint,
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            strings.fromChapterNo,
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                        OverlayTextField(
                            value = fromText,
                            onValueChange = { value ->
                                fromText = value.filter {
                                    it.isDigit() || it == '.'
                                }
                            },
                            placeholder = "1",
                            keyboardType = KeyboardType.Decimal,
                            immediateStyle = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            strings.toChapterNo,
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                        OverlayTextField(
                            value = toText,
                            onValueChange = { value ->
                                toText = value.filter {
                                    it.isDigit() || it == '.'
                                }
                            },
                            placeholder = "1",
                            keyboardType = KeyboardType.Decimal,
                            immediateStyle = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Text(
                    strings.action,
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
                ChapterActionGrid(
                    selectedAction = action,
                    onAction = { action = it },
                )
                error?.let {
                    Text(
                        it,
                        color = colors.danger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OverlaySecondaryButton(
                        label = strings.close,
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss,
                    )
                    OverlayPrimaryButton(
                        label = strings.apply,
                        enabled = error == null,
                        modifier = Modifier.weight(1f),
                    ) {
                        onApply(action, selected)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayPrimaryButton(
    label: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(colors.primary, colors.indigo))
                } else {
                    Brush.horizontalGradient(
                        listOf(colors.glassSurface, colors.glassSurface),
                    )
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (enabled) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun OverlaySecondaryButton(
    label: String,
    danger: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(colors.glassSurface)
            .border(0.75.dp, colors.glassBorder, RoundedCornerShape(percent = 50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (danger) colors.danger else colors.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun BookGlossaryOverlay(
    book: SampleBookUi,
    items: List<GlossaryItemUi>,
    onSaveTerm: (GlossaryItemUi) -> Unit,
    onDeleteTerm: (Long) -> Unit,
    onOpenCentralGlossary: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    var editingId by remember(book.dbId) { mutableStateOf(0L) }
    var sourceTerm by remember(book.dbId) { mutableStateOf("") }
    var targetTerm by remember(book.dbId) { mutableStateOf("") }
    var sourceLang by remember(book.dbId) { mutableStateOf("auto") }
    var targetLang by remember(book.dbId) { mutableStateOf("id") }
    var type by remember(book.dbId) { mutableStateOf("Term") }
    var caseSensitive by remember(book.dbId) { mutableStateOf(false) }
    var message by remember(book.dbId) { mutableStateOf<String?>(null) }

    fun clearForm() {
        editingId = 0L
        sourceTerm = ""
        targetTerm = ""
        type = "Term"
        caseSensitive = false
    }

    KagiriGlassDialogOverlay(onDismiss = onDismiss) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(18.dp),
            borderWidth = 1.dp,
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 24.dp,
            tintAlpha = 0.52f,
            frostingAlphaFactor = 0.25f,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    strings.glossaryForThisBook,
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    book.title,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Terms here apply only to this book and override global " +
                        "terms with the same source. Leave the replacement " +
                        "blank to keep a term as-is.",
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (items.isEmpty()) {
                        Text(
                            "No terms for this book yet.",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                    items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.glassSurface.copy(alpha = 0.65f))
                                .border(
                                    0.75.dp,
                                    colors.glassBorder,
                                    RoundedCornerShape(14.dp),
                                )
                                .clickable {
                                    editingId = item.id
                                    sourceTerm = item.sourceTerm
                                    targetTerm = item.targetTerm
                                    sourceLang = item.sourceLang
                                    targetLang = item.targetLang
                                    type = item.type
                                    caseSensitive = item.caseSensitive
                                    message = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = item.sourceTerm + " → " +
                                        item.targetTerm.ifBlank { "Keep as-is" },
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOf(
                                        item.pairLabel,
                                        item.type,
                                        if (item.caseSensitive) {
                                            "Case sensitive"
                                        } else {
                                            null
                                        },
                                    ).filterNotNull().joinToString(" · "),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                            }
                            Icon(
                                KagiriIcons.Trash,
                                contentDescription = "Delete term",
                                tint = colors.danger,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable {
                                        onDeleteTerm(item.id)
                                        if (editingId == item.id) clearForm()
                                        message = "Term deleted."
                                    }
                                    .padding(2.dp),
                            )
                        }
                    }
                    OverlayTextField(
                        value = sourceTerm,
                        onValueChange = { sourceTerm = it },
                        placeholder = "Source term",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OverlayTextField(
                        value = targetTerm,
                        onValueChange = { targetTerm = it },
                        placeholder = "Replacement (blank = keep as-is)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OverlayTextField(
                            value = sourceLang,
                            onValueChange = { sourceLang = it },
                            placeholder = "From (auto)",
                            modifier = Modifier.weight(1f),
                        )
                        OverlayTextField(
                            value = targetLang,
                            onValueChange = { targetLang = it },
                            placeholder = "To (id)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Term", "Name", "Place", "Other")) { option ->
                            FilterPill(
                                label = option,
                                selected = type == option,
                                filledWhenSelected = true,
                                onClick = { type = option },
                            )
                        }
                        item {
                            FilterPill(
                                label = "Case sensitive",
                                selected = caseSensitive,
                                filledWhenSelected = true,
                                onClick = { caseSensitive = !caseSensitive },
                            )
                        }
                    }
                    if (editingId != 0L) {
                        Text(
                            "Editing term · tap to cancel",
                            color = colors.cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { clearForm() },
                        )
                    }
                    message?.let {
                        Text(
                            it,
                            color = colors.cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        "Open central Glossary",
                        color = colors.cyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onOpenCentralGlossary),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OverlayPrimaryButton(
                        label = if (editingId == 0L) "Add term" else "Save term",
                        enabled = sourceTerm.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        onSaveTerm(
                            GlossaryItemUi(
                                id = editingId,
                                bookId = book.dbId.takeIf { it != 0L },
                                sourceTerm = sourceTerm.trim(),
                                targetTerm = targetTerm.trim(),
                                pairLabel = "",
                                type = type,
                                note = items.firstOrNull { it.id == editingId }
                                    ?.note.orEmpty(),
                                sourceLang = sourceLang.trim().ifBlank { "auto" },
                                targetLang = targetLang.trim().ifBlank { "id" },
                                caseSensitive = caseSensitive,
                            ),
                        )
                        message = if (editingId == 0L) {
                            "Term added for this book."
                        } else {
                            "Term saved."
                        }
                        clearForm()
                    }
                    OverlaySecondaryButton(
                        label = strings.close,
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookTrackerOverlay(
    book: SampleBookUi,
    links: List<TrackerLinkUi>,
    usernames: Map<String, String?>,
    onSearchTracker: suspend (TrackerId, String) -> Result<List<TrackerSearchResult>>,
    onLinkTracker: suspend (
        TrackerSearchResult,
        Int?,
        TrackerListStatus?,
        Double?,
    ) -> Result<Unit>,
    onSyncTracker: suspend (
        TrackerId,
        Int?,
        TrackerListStatus?,
        Double?,
    ) -> Result<Unit>,
    onUnlinkTracker: suspend (TrackerId, Boolean) -> Result<Unit>,
    onOpenTrackerSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val scope = rememberCoroutineScope()
    var expandedTracker by remember(book.dbId) { mutableStateOf<TrackerId?>(null) }
    var query by remember(book.dbId) { mutableStateOf(book.title) }
    var results by remember(book.dbId) {
        mutableStateOf<List<TrackerSearchResult>>(emptyList())
    }
    var selectedResult by remember(book.dbId) {
        mutableStateOf<TrackerSearchResult?>(null)
    }
    var status by remember(book.dbId) {
        mutableStateOf(
            if (furthestReadChapter(book) > 0) {
                TrackerListStatus.READING
            } else {
                TrackerListStatus.PLAN_TO_READ
            },
        )
    }
    var chaptersText by remember(book.dbId) {
        mutableStateOf(furthestReadChapter(book).toString())
    }
    var scoreText by remember(book.dbId) { mutableStateOf("") }
    var busy by remember(book.dbId) { mutableStateOf(false) }
    var message by remember(book.dbId) { mutableStateOf<String?>(null) }
    var confirmUnlink by remember(book.dbId) { mutableStateOf<TrackerId?>(null) }

    fun parsedChapters(): Int? = chaptersText.trim().toIntOrNull()
        ?.coerceAtLeast(0)
    fun parsedScore(): Double? = scoreText.trim().replace(',', '.')
        .toDoubleOrNull()?.coerceIn(0.0, 10.0)

    fun runAction(action: suspend () -> Result<Unit>, successMessage: String) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            val result = action()
            busy = false
            message = result.fold(
                onSuccess = { successMessage },
                onFailure = { it.message ?: "Tracker action failed." },
            )
            if (result.isSuccess) {
                selectedResult = null
                results = emptyList()
                confirmUnlink = null
            }
        }
    }

    KagiriGlassDialogOverlay(onDismiss = onDismiss) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(18.dp),
            borderWidth = 1.dp,
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 24.dp,
            tintAlpha = 0.52f,
            frostingAlphaFactor = 0.25f,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    strings.tracker,
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    book.title,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TrackerId.entries.forEach { tracker ->
                        val link = links.firstOrNull { it.trackerSlug == tracker.slug }
                        val username = usernames[tracker.slug]
                        val expanded = expandedTracker == tracker
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.glassSurface.copy(alpha = 0.65f))
                                .border(
                                    0.75.dp,
                                    if (link != null) {
                                        colors.cyan.copy(alpha = 0.55f)
                                    } else {
                                        colors.glassBorder
                                    },
                                    RoundedCornerShape(16.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.secondaryContainer)
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        tracker.badge,
                                        color = colors.cyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        tracker.displayName,
                                        color = colors.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = when {
                                            !tracker.supportsLinking ->
                                                "Login and sync are not implemented yet."
                                            link != null -> link.remoteTitle
                                            username != null -> "Connected as $username"
                                            else -> "Not connected"
                                        },
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (link != null) {
                                        Text(
                                            text = listOfNotNull(
                                                TrackerListStatus
                                                    .fromName(link.status)?.label,
                                                link.chaptersRead
                                                    ?.let { "Ch. $it" },
                                                link.score?.takeIf { it > 0.0 }
                                                    ?.let {
                                                        "Score " +
                                                            trimSizeNumber(it)
                                                    },
                                                link.lastSyncedAt.takeIf { it > 0L }
                                                    ?.let {
                                                        "Synced " +
                                                            SimpleDateFormat(
                                                                "dd MMM yyyy",
                                                                Locale.ENGLISH,
                                                            ).format(Date(it))
                                                    } ?: "Not synced yet",
                                            ).joinToString(" · "),
                                            color = colors.onSurfaceVariant,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                when {
                                    !tracker.supportsLinking -> Unit
                                    username == null -> FilterPill(
                                        label = "Log in",
                                        selected = false,
                                        onClick = onOpenTrackerSettings,
                                    )
                                    link == null -> FilterPill(
                                        label = if (expanded) "Close" else "Link",
                                        selected = expanded,
                                        icon = KagiriIcons.Link,
                                        onClick = {
                                            expandedTracker =
                                                if (expanded) null else tracker
                                            selectedResult = null
                                            results = emptyList()
                                            query = book.title
                                            message = null
                                        },
                                    )
                                    else -> FilterPill(
                                        label = if (expanded) "Close" else "Edit",
                                        selected = expanded,
                                        onClick = {
                                            expandedTracker =
                                                if (expanded) null else tracker
                                            if (!expanded) {
                                                status = TrackerListStatus
                                                    .fromName(link.status)
                                                    ?: TrackerListStatus.READING
                                                chaptersText = (
                                                    link.chaptersRead
                                                        ?: furthestReadChapter(book)
                                                    ).toString()
                                                scoreText = link.score
                                                    ?.takeIf { it > 0.0 }
                                                    ?.let { trimSizeNumber(it) }
                                                    .orEmpty()
                                            }
                                            message = null
                                        },
                                    )
                                }
                            }
                            if (expanded && tracker.supportsLinking && username != null) {
                                if (link == null) {
                                    Row(
                                        horizontalArrangement =
                                            Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OverlayTextField(
                                            value = query,
                                            onValueChange = { query = it },
                                            placeholder = "Search title",
                                            modifier = Modifier.weight(1f),
                                        )
                                        OverlayPrimaryButton(
                                            label = if (busy) "Searching…" else "Search",
                                            enabled = !busy && query.isNotBlank(),
                                        ) {
                                            busy = true
                                            message = null
                                            selectedResult = null
                                            scope.launch {
                                                val result =
                                                    onSearchTracker(tracker, query)
                                                busy = false
                                                result.fold(
                                                    onSuccess = { found ->
                                                        results = found
                                                        if (found.isEmpty()) {
                                                            message =
                                                                "No matches on " +
                                                                    tracker.displayName +
                                                                    "."
                                                        }
                                                    },
                                                    onFailure = { error ->
                                                        results = emptyList()
                                                        message = error.message
                                                            ?: "Search failed."
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    results.forEach { result ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (selectedResult == result) {
                                                        colors.secondaryContainer
                                                            .copy(alpha = 0.65f)
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                )
                                                .border(
                                                    0.75.dp,
                                                    if (selectedResult == result) {
                                                        colors.cyan
                                                    } else {
                                                        colors.glassBorder
                                                    },
                                                    RoundedCornerShape(12.dp),
                                                )
                                                .clickable {
                                                    selectedResult = result
                                                }
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement =
                                                Arrangement.spacedBy(10.dp),
                                        ) {
                                            if (!result.coverUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = result.coverUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .width(36.dp)
                                                        .height(52.dp)
                                                        .clip(RoundedCornerShape(6.dp)),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    result.title,
                                                    color = colors.onSurface,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (result.subtitle.isNotBlank()) {
                                                    Text(
                                                        result.subtitle,
                                                        color = colors.onSurfaceVariant,
                                                        fontSize = 11.sp,
                                                    )
                                                }
                                            }
                                            if (selectedResult == result) {
                                                Icon(
                                                    KagiriIcons.Check,
                                                    contentDescription = null,
                                                    tint = colors.cyan,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    items(TrackerListStatus.entries) { option ->
                                        FilterPill(
                                            label = option.label,
                                            selected = status == option,
                                            filledWhenSelected = true,
                                            onClick = { status = option },
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OverlayTextField(
                                        value = chaptersText,
                                        onValueChange = { value ->
                                            chaptersText =
                                                value.filter { it.isDigit() }
                                        },
                                        placeholder = "Chapters read",
                                        modifier = Modifier.weight(1f),
                                    )
                                    OverlayTextField(
                                        value = scoreText,
                                        onValueChange = { value ->
                                            scoreText = value.filter {
                                                it.isDigit() || it == '.' || it == ','
                                            }
                                        },
                                        placeholder = "Score 0–10",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (link == null) {
                                    OverlayPrimaryButton(
                                        label = if (busy) {
                                            "Linking…"
                                        } else {
                                            "Link & sync"
                                        },
                                        enabled = !busy && selectedResult != null,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        val result = selectedResult
                                            ?: return@OverlayPrimaryButton
                                        runAction(
                                            action = {
                                                onLinkTracker(
                                                    result,
                                                    parsedChapters(),
                                                    status,
                                                    parsedScore(),
                                                )
                                            },
                                            successMessage = "Linked to " +
                                                tracker.displayName + " and synced.",
                                        )
                                    }
                                } else {
                                    Row(
                                        horizontalArrangement =
                                            Arrangement.spacedBy(8.dp),
                                    ) {
                                        OverlayPrimaryButton(
                                            label = if (busy) {
                                                "Syncing…"
                                            } else {
                                                "Save & sync"
                                            },
                                            enabled = !busy,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            runAction(
                                                action = {
                                                    onSyncTracker(
                                                        tracker,
                                                        parsedChapters(),
                                                        status,
                                                        parsedScore(),
                                                    )
                                                },
                                                successMessage = "Synced to " +
                                                    tracker.displayName + ".",
                                            )
                                        }
                                        OverlaySecondaryButton(
                                            label = "Unlink",
                                            danger = true,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            confirmUnlink = tracker
                                        }
                                    }
                                    if (confirmUnlink == tracker) {
                                        Text(
                                            "Unlink this book from " +
                                                tracker.displayName + "?",
                                            color = colors.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Row(
                                            horizontalArrangement =
                                                Arrangement.spacedBy(8.dp),
                                        ) {
                                            OverlaySecondaryButton(
                                                label = "Kagiri only",
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                runAction(
                                                    action = {
                                                        onUnlinkTracker(
                                                            tracker,
                                                            false,
                                                        )
                                                    },
                                                    successMessage =
                                                        "Unlinked in Kagiri. The " +
                                                            tracker.displayName +
                                                            " entry was kept.",
                                                )
                                            }
                                            OverlaySecondaryButton(
                                                label = "Remove there too",
                                                danger = true,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                runAction(
                                                    action = {
                                                        onUnlinkTracker(
                                                            tracker,
                                                            true,
                                                        )
                                                    },
                                                    successMessage = "Removed from " +
                                                        tracker.displayName +
                                                        " and unlinked.",
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (link != null && tracker.supportsLinking &&
                                username != null
                            ) {
                                OverlaySecondaryButton(
                                    label = if (busy) "Syncing…" else "Sync now",
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    runAction(
                                        action = {
                                            onSyncTracker(
                                                tracker,
                                                maxOf(
                                                    furthestReadChapter(book),
                                                    link.chaptersRead ?: 0,
                                                ),
                                                TrackerListStatus
                                                    .fromName(link.status),
                                                link.score,
                                            )
                                        },
                                        successMessage = "Synced to " +
                                            tracker.displayName + ".",
                                    )
                                }
                            }
                        }
                    }
                    message?.let {
                        Text(
                            it,
                            color = colors.cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                OverlaySecondaryButton(
                    label = strings.done,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss,
                )
            }
        }
    }
}

private fun exportFileName(title: String, format: BookExportFormatUi): String {
    val safe = title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .replace(Regex("\\s+"), " ")
        .trim(' ', '.')
        .take(120)
        .ifBlank { "Kagiri book" }
    return "$safe.${format.name.lowercase()}"
}

@Composable
private fun BookToolTile(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    badge: String,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.onSurface.copy(alpha = if (enabled) 0.05f else 0.04f))
            .border(
                0.75.dp,
                colors.onSurface.copy(alpha = if (enabled) 0.08f else 0.06f),
                RoundedCornerShape(8.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.indigo.copy(alpha = if (enabled) 0.20f else 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                if (icon == null) {
                    Text(
                        "Aa",
                        color = colors.cyan,
                        fontSize = 14.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (enabled) colors.cyan else colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(percent = 50))
                    .background(colors.onSurface.copy(alpha = 0.07f))
                    .border(
                        0.75.dp,
                        colors.onSurface.copy(alpha = 0.10f),
                        RoundedCornerShape(percent = 50),
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    badge,
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
        Column {
            Text(
                title,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExportChoiceOverlay(
    book: SampleBookUi,
    format: BookExportFormatUi,
    chapterCount: Int,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    KagiriGlassDialogOverlay(onDismiss = onDismiss, horizontalPadding = 14.dp) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Export to ${format.name}",
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    book.title,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "$chapterCount downloaded or local chapter(s) will be included. " +
                        "Chapters that are not downloaded will be skipped and reported " +
                        "after export.",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
                OverlayActionButton("Save to device", primary = true, onClick = onSave)
                OverlayActionButton("Share", primary = false, onClick = onShare)
                OverlayActionButton("Cancel", primary = false, onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun ExportProgressOverlay(
    progress: Triple<Int, Int, String>,
    onCancel: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    KagiriGlassDialogOverlay(onDismiss = {}, horizontalPadding = 14.dp) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Exporting book",
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${progress.first} / ${progress.second} · ${progress.third}",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                LinearProgressIndicator(
                    progress = {
                        if (progress.second <= 0) {
                            0f
                        } else {
                            progress.first.toFloat() / progress.second.toFloat()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.cyan,
                    trackColor = colors.onSurface.copy(alpha = 0.12f),
                )
                OverlayActionButton("Cancel export", primary = false, onClick = onCancel)
            }
        }
    }
}

@Composable
private fun OverlayActionButton(
    label: String,
    primary: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (primary) {
                    Brush.horizontalGradient(listOf(colors.primary, colors.indigo))
                } else {
                    Brush.horizontalGradient(
                        listOf(colors.glassSurface, colors.glassSurface),
                    )
                },
            )
            .border(
                0.75.dp,
                if (primary) Color.Transparent else colors.glassBorder,
                RoundedCornerShape(percent = 50),
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (primary) Color(0xFFF5F7FF) else colors.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun MigrationOverlay(
    book: SampleBookUi,
    onDismiss: () -> Unit,
    onSearchMigration: suspend () -> Result<MigrationSearchUi>,
    onPreviewMigration: suspend (MigrationCandidateUi) -> Result<MigrationPreviewUi>,
    onMigrateBook: suspend (MigrationPreviewUi) -> Result<String>,
) {
    val colors = LocalKagiriColors.current
    val scope = rememberCoroutineScope()
    var loading by remember(book.dbId) { mutableStateOf(true) }
    var search by remember(book.dbId) { mutableStateOf<MigrationSearchUi?>(null) }
    var preview by remember(book.dbId) { mutableStateOf<MigrationPreviewUi?>(null) }
    var message by remember(book.dbId) { mutableStateOf<String?>(null) }
    var working by remember(book.dbId) { mutableStateOf(false) }

    fun loadCandidates() {
        loading = true
        message = null
        preview = null
        scope.launch {
            onSearchMigration()
                .onSuccess { search = it }
                .onFailure { message = it.message ?: "Migration search failed" }
            loading = false
        }
    }

    androidx.compose.runtime.LaunchedEffect(book.dbId) {
        loadCandidates()
    }

    KagiriGlassDialogOverlay(
        onDismiss = { if (!working) onDismiss() },
        horizontalPadding = 14.dp,
    ) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Migrate book",
                            color = colors.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Current source: ${book.source}",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        KagiriIcons.Close,
                        contentDescription = "Close",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(enabled = !working, onClick = onDismiss),
                    )
                }

                when {
                    loading || working -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = colors.cyan,
                                strokeWidth = 2.dp,
                            )
                            Text(
                                if (working) {
                                    "Working…"
                                } else {
                                    "Searching installed sources…"
                                },
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    preview != null -> {
                        val current = preview!!
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                current.candidate.title,
                                color = colors.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                current.candidate.sourceName,
                                color = colors.cyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            MigrationDetailRow(
                                "Target chapters",
                                current.targetChapterCount.toString(),
                            )
                            MigrationDetailRow(
                                "Matched chapters",
                                current.matchedChapters.toString(),
                            )
                            MigrationDetailRow(
                                "Read chapters",
                                current.readChapters.toString(),
                            )
                            MigrationDetailRow(
                                "History entries",
                                current.historyEntries.toString(),
                            )
                            MigrationDetailRow(
                                "Downloaded chapters copied",
                                current.downloadedChapters.toString(),
                            )
                            MigrationDetailRow(
                                "Glossary terms",
                                current.glossaryTerms.toString(),
                            )
                            MigrationDetailRow(
                                "Tracker links",
                                current.trackerLinks.toString(),
                            )
                            MigrationDetailRow(
                                "Library category",
                                current.category ?: "Not in library",
                            )
                            Text(
                                "Library status, category, read progress, history, " +
                                    "downloads, glossary, tracker links, and reading " +
                                    "stats will move to the target. The original cached " +
                                    "copy is kept, so unmatched data is not deleted.",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                            if (message != null) {
                                Text(
                                    message.orEmpty(),
                                    color = colors.danger,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                        OverlayActionButton(
                            "Migrate to ${current.candidate.sourceName}",
                            primary = true,
                            onClick = {
                                working = true
                                message = null
                                scope.launch {
                                    onMigrateBook(current)
                                        .onFailure {
                                            message = it.message ?: "Migration failed"
                                            working = false
                                        }
                                }
                            },
                        )
                        OverlayActionButton(
                            "Back to results",
                            primary = false,
                            onClick = {
                                preview = null
                                message = null
                            },
                        )
                    }
                    else -> {
                        val result = search
                        if (message != null) {
                            Text(
                                message.orEmpty(),
                                color = colors.danger,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                        }
                        if (result?.warnings?.isNotEmpty() == true) {
                            Text(
                                result.warnings.joinToString("\n"),
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (result == null || result.candidates.isEmpty()) {
                            Text(
                                "No matching title was found in the other installed sources.",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                            OverlayActionButton(
                                "Search again",
                                primary = true,
                                onClick = { loadCandidates() },
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                result.candidates.forEach { candidate ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                colors.onSurface.copy(alpha = 0.05f),
                                            )
                                            .border(
                                                0.75.dp,
                                                colors.onSurface.copy(alpha = 0.08f),
                                                RoundedCornerShape(12.dp),
                                            )
                                            .clickable {
                                                working = true
                                                message = null
                                                scope.launch {
                                                    onPreviewMigration(candidate)
                                                        .onSuccess { preview = it }
                                                        .onFailure {
                                                            message = it.message
                                                                ?: "Could not load target chapters"
                                                        }
                                                    working = false
                                                }
                                            }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        BookCoverStub(
                                            title = candidate.title,
                                            isLightNovel = book.isLightNovel,
                                            coverUrl = candidate.coverUrl,
                                            cornerRadius = 8.dp,
                                            showTypeBadge = false,
                                            modifier = Modifier
                                                .width(44.dp)
                                                .height(66.dp),
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                candidate.title,
                                                color = colors.onSurface,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                candidate.sourceName,
                                                color = colors.cyan,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            if (candidate.author.isNotBlank()) {
                                                Text(
                                                    candidate.author,
                                                    color = colors.onSurfaceVariant,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MigrationDetailRow(label: String, value: String) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = colors.onSurfaceVariant, fontSize = 12.sp)
        Text(
            value,
            color = colors.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
