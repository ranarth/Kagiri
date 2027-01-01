package ranarth.kagiri.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import ranarth.kagiri.auth.TrackerId
import ranarth.kagiri.auth.TrackerListStatus
import ranarth.kagiri.auth.TrackerSearchResult
import ranarth.kagiri.auth.supportsLinking
import ranarth.kagiri.ui.BookReadStatsUi
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.TrackerLinkUi
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriBlurSource
import ranarth.kagiri.ui.components.KagiriGlassDialogOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BookDetailScreen(
    book: SampleBookUi,
    onBack: () -> Unit,
    onReadChapter: (SampleChapterUi) -> Unit,
    onDownloadChapter: (SampleChapterUi) -> Unit,
    onRemoveFromLibrary: () -> Unit = {},
    onMarkChaptersRead: (List<SampleChapterUi>, Boolean) -> Unit = { _, _ -> },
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
    readStats: BookReadStatsUi = BookReadStatsUi(),
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    var chapterFilter by remember { mutableStateOf("All") }
    var chapterQuery by remember { mutableStateOf("") }
    var newestFirst by remember { mutableStateOf(true) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedChapterIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showTools by remember { mutableStateOf(false) }
    var synopsisExpanded by remember { mutableStateOf(false) }
    var showGlossaryOverlay by remember { mutableStateOf(false) }
    var showTrackerOverlay by remember { mutableStateOf(false) }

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
    val continueChapter = book.chapters.firstOrNull { !it.isRead }
        ?: book.chapters.lastOrNull()
    val hasReadingProgress = book.lastReadAt > 0L || book.progressPercent > 0 ||
        readStats.totalMinutes > 0 || book.chapters.any { it.isRead || it.progressPercent > 0 }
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
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(384.dp),
                ) {
                if (!book.coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = book.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(1.15f)
                            .blur(22.dp),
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
                                colors = listOf(
                                    colors.backgroundDeep.copy(alpha = 0.25f),
                                    colors.backgroundDeep.copy(alpha = 0.55f),
                                    colors.backgroundDeep,
                                ),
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
                            modifier = Modifier.weight(1f),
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
                                fontWeight = FontWeight.Bold,
                                lineHeight = 25.sp,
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
                                text = if (continueChapter != null) {
                                    "$primaryVerb · ${chapterShortLabel(continueChapter)}"
                                } else {
                                    strings.noChaptersYet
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
                                tint = colors.cyan,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                strings.inLibrary,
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
                            selected = false,
                            onClick = { continueChapter?.let(onReadChapter) },
                            icon = KagiriIcons.BookOpen,
                            trailingIcon = KagiriIcons.ChevronDown,
                        )
                    }
                    item {
                        FilterPill(
                            label = strings.glossary,
                            selected = false,
                            onClick = { showGlossaryOverlay = true },
                            icon = KagiriIcons.Check,
                        )
                    }
                    item {
                        FilterPill(
                            label = strings.tracker,
                            selected = trackerLinks.isNotEmpty(),
                            onClick = { showTrackerOverlay = true },
                            icon = KagiriIcons.Tracker,
                        )
                    }
                    item {
                        FilterPill(
                            label = strings.options,
                            selected = showTools,
                            onClick = { showTools = !showTools },
                            icon = KagiriIcons.Settings,
                            trailingIcon = KagiriIcons.ChevronDown,
                        )
                    }
                }

                if (showTools) {
                    KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                strings.bookTools,
                                color = colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            listOf(
                                strings.glossaryForThisBook to { showGlossaryOverlay = true },
                                strings.markAllRead to {
                                    onMarkChaptersRead(book.chapters, true)
                                },
                                strings.markAllUnread to {
                                    onMarkChaptersRead(book.chapters, false)
                                },
                                strings.downloadUnread to {
                                    book.chapters.filter { !it.isRead }
                                        .forEach(onDownloadChapter)
                                },
                                strings.removeFromLibrary to onRemoveFromLibrary,
                            ).forEach { (label, action) ->
                                Text(
                                    label,
                                    color = if (label == strings.removeFromLibrary) {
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
                                        .padding(vertical = 12.dp),
                                )
                            }
                        }
                    }
                }

                if (book.description.isNotBlank()) {
                    KagiriGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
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
                            fontWeight = FontWeight.Bold,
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
                            label = if (selectionMode) strings.done else strings.select,
                            selected = selectionMode,
                            icon = KagiriIcons.Check,
                            onClick = {
                                selectionMode = !selectionMode
                                if (!selectionMode) selectedChapterIds = emptySet()
                            },
                        )
                    }
                    if (selectionMode && selectedChapterIds.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterPill(
                                label = strings.markRead,
                                selected = false,
                                onClick = {
                                    onMarkChaptersRead(
                                        book.chapters.filter {
                                            it.dbId in selectedChapterIds
                                        },
                                        true,
                                    )
                                    selectedChapterIds = emptySet()
                                    selectionMode = false
                                },
                            )
                            FilterPill(
                                label = strings.markUnread,
                                selected = false,
                                onClick = {
                                    onMarkChaptersRead(
                                        book.chapters.filter {
                                            it.dbId in selectedChapterIds
                                        },
                                        false,
                                    )
                                    selectedChapterIds = emptySet()
                                    selectionMode = false
                                },
                            )
                            FilterPill(
                                label = strings.download,
                                selected = false,
                                onClick = {
                                    book.chapters.filter {
                                        it.dbId in selectedChapterIds
                                    }.forEach(onDownloadChapter)
                                    selectedChapterIds = emptySet()
                                    selectionMode = false
                                },
                            )
                        }
                    }
                    if (visibleChapters.isEmpty()) {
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
                            selectionMode = selectionMode,
                            selected = chapter.dbId in selectedChapterIds,
                            onClick = {
                                if (selectionMode) {
                                    selectedChapterIds =
                                        if (chapter.dbId in selectedChapterIds) {
                                            selectedChapterIds - chapter.dbId
                                        } else {
                                            selectedChapterIds + chapter.dbId
                                        }
                                } else {
                                    onReadChapter(chapter)
                                }
                            },
                            onDownload = { onDownloadChapter(chapter) },
                        )
                    }
                }
            }
        }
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

@Composable
private fun ChapterRow(
    chapter: SampleChapterUi,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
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
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
            selectionMode -> Icon(
                KagiriIcons.Check,
                contentDescription = null,
                tint = if (selected) {
                    colors.cyan
                } else {
                    colors.onSurfaceVariant.copy(alpha = 0.35f)
                },
                modifier = Modifier.size(19.dp),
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
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = rating?.takeIf { it > 0f }
                        ?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                    color = colors.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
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
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .height(34.dp)
                    .background(colors.glassBorder),
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(colors.glassSurface)
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(percent = 50))
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                ) {
                    Text(
                        "$readCount  /  ${book.chapters.size}",
                        color = colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    "$progress% ${strings.statsRead.lowercase()}",
                    color = colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .height(34.dp)
                    .background(colors.glassBorder),
            )
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    "${book.chapters.size}",
                    color = colors.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    strings.chapters,
                    color = colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(colors.glassBorder.copy(alpha = 0.55f)),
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
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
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
            modifier = Modifier.fillMaxWidth(),
        )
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
