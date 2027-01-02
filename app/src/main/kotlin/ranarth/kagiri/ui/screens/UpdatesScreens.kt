package ranarth.kagiri.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.SourceIcon
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.ui.tr

internal typealias UpdateEntry = Pair<SampleBookUi, SampleChapterUi>

internal class BookUpdateStack(
    val book: SampleBookUi,
    val entries: List<UpdateEntry>,
) {
    val latest: UpdateEntry get() = entries.first()
    val latestMillis: Long get() = latest.second.releaseDateMillis ?: 0L
}

internal class SourceUpdateStack(
    val sourceKey: String,
    val sourceName: String,
    val sourceIconUrl: String?,
    val books: List<BookUpdateStack>,
) {
    val totalChapters: Int get() = books.sumOf { it.entries.size }
    val latestMillis: Long get() = books.maxOfOrNull { it.latestMillis } ?: 0L
}

internal fun SampleBookUi.updateSourceKey(): String = sourceId.ifBlank { source }

/**
 * The existing Home updates feed: dated chapters of library books, newest
 * first, capped at 30 entries. The stack UI only regroups these entries,
 * so a book's "+N Chapters" is exactly its rows in this feed.
 */
internal fun buildUpdateEntries(books: List<SampleBookUi>): List<UpdateEntry> =
    books.filter { it.isInLibrary }.flatMap { book ->
        book.chapters
            .filter { it.releaseDateMillis != null }
            .map { chapter -> book to chapter }
    }.sortedByDescending { it.second.releaseDateMillis ?: 0L }.take(30)

internal fun buildSourceUpdateStacks(books: List<SampleBookUi>): List<SourceUpdateStack> {
    val entries = buildUpdateEntries(books)
    return entries.groupBy { it.first.updateSourceKey() }.map { (sourceKey, sourceEntries) ->
        val bookStacks = sourceEntries
            .groupBy { it.first.id }
            .values
            .map { bookEntries -> BookUpdateStack(bookEntries.first().first, bookEntries) }
            .sortedByDescending { it.latestMillis }
        val firstBook = bookStacks.first().book
        SourceUpdateStack(
            sourceKey = sourceKey,
            sourceName = firstBook.source,
            sourceIconUrl = bookStacks.firstNotNullOfOrNull { it.book.sourceIconUrl },
            books = bookStacks,
        )
    }.sortedByDescending { it.latestMillis }
}

@Composable
internal fun SourceUpdateStackCard(
    stack: SourceUpdateStack,
    onOpenBook: (String) -> Unit,
    onSeeAllUpdates: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val pagerState = rememberPagerState(pageCount = { stack.books.size })
    val scope = rememberCoroutineScope()
    val cardShape = RoundedCornerShape(22.dp)
    val accentText = if (colors.isDark) colors.cyan else colors.primaryAction
    // One peeking photo layer per extra book, capped at two, so depth is honest.
    val layerCount = (stack.books.size - 1).coerceIn(0, 2)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.secondaryContainer.copy(alpha = 0.65f))
                    .border(0.75.dp, colors.glassBorder, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                SourceIcon(
                    name = stack.sourceName,
                    iconUrl = stack.sourceIconUrl,
                    size = 24.dp,
                    cornerRadius = 7.dp,
                )
            }
            Text(
                stack.sourceName,
                color = colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.primaryAction.copy(alpha = 0.16f))
                    .border(0.75.dp, colors.activeBorder, CircleShape)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    "${stack.totalChapters} ${strings.newLabel}",
                    color = accentText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSeeAllUpdates(stack.sourceKey) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    tr("See all updates"),
                    color = accentText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Icon(
                    KagiriIcons.ChevronRight,
                    contentDescription = null,
                    tint = accentText,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(264.dp)
                .padding(horizontal = 6.dp),
        ) {
            // Photo-stack layers behind the main card, using the next books'
            // covers dimmed; they stay put while the top card swipes.
            for (layer in layerCount downTo 1) {
                val layerBook = stack.books[
                    (pagerState.currentPage + layer) % stack.books.size
                ].book
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .height(252.dp)
                        .padding(
                            start = if (layer == 2) 26.dp else 14.dp,
                            end = if (layer == 2) 2.dp else 12.dp,
                            top = if (layer == 2) 0.dp else 5.dp,
                        )
                        .graphicsLayer {
                            rotationZ = if (layer == 2) 3.2f else -2f
                        }
                        .clip(cardShape)
                        .background(colors.contentSurfaceElevated)
                        .border(0.75.dp, colors.glassBorder, cardShape),
                ) {
                    BookCoverStub(
                        title = layerBook.title,
                        isLightNovel = layerBook.isLightNovel,
                        coverUrl = layerBook.coverUrl,
                        cornerRadius = 22.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.38f)),
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                key = { page -> stack.books[page].book.id },
                pageSpacing = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(252.dp)
                    .padding(end = if (layerCount > 0) 20.dp else 0.dp),
            ) { page ->
                val bookStack = stack.books[page]
                val book = bookStack.book
                val chapter = bookStack.latest.second
                val pageOffset = (
                    (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    ).absoluteValue.coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val scale = 1f - 0.03f * pageOffset
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - 0.25f * pageOffset
                        }
                        .shadow(elevation = 14.dp, shape = cardShape, clip = false)
                        .clip(cardShape)
                        .background(colors.contentSurfaceElevated)
                        .border(0.75.dp, colors.glassBorder, cardShape)
                        .clickable { onOpenBook(book.id) },
                ) {
                    BookCoverStub(
                        title = book.title,
                        isLightNovel = book.isLightNovel,
                        coverUrl = book.coverUrl,
                        cornerRadius = 22.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.45f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.85f),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            book.title,
                            color = Color.White,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "${chapter.number} \u00b7 " +
                                    relativeTimeLabel(
                                        chapter.releaseDateMillis ?: 0L,
                                        strings.justNow,
                                    ),
                                color = Color(0xFF64D2FF),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.primaryAction)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    if (bookStack.entries.size == 1) {
                                        tr("+%d Chapter").format(1)
                                    } else {
                                        tr("+%d Chapters").format(bookStack.entries.size)
                                    },
                                    color = colors.onPrimaryAction,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .border(
                                        0.75.dp,
                                        Color.White.copy(alpha = 0.25f),
                                        CircleShape,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    stack.sourceName,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (stack.books.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    stack.books.forEachIndexed { index, _ ->
                        val selected = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (selected) 20.dp else 6.dp,
                            label = "updateStackDotWidth",
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (selected) {
                                colors.primaryAction
                            } else {
                                colors.onSurface.copy(alpha = 0.28f)
                            },
                            label = "updateStackDotColor",
                        )
                        Box(
                            modifier = Modifier
                                .width(dotWidth)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                },
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "${pagerState.currentPage + 1}/${stack.books.size}",
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
fun AllUpdatesScreen(
    books: List<SampleBookUi>,
    initialSourceKey: String?,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val stacks = remember(books) { buildSourceUpdateStacks(books) }
    val entries = remember(books) { buildUpdateEntries(books) }
    var selectedSourceKey by remember(initialSourceKey) { mutableStateOf(initialSourceKey) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val filteredEntries = remember(entries, selectedSourceKey) {
        if (selectedSourceKey == null) {
            entries
        } else {
            entries.filter { it.first.updateSourceKey() == selectedSourceKey }
        }
    }
    val dayGroups = remember(filteredEntries, strings) {
        filteredEntries.groupBy {
            dayGroupLabel(it.second.releaseDateMillis ?: 0L, strings.today, strings.yesterday)
        }
    }
    val selectedSourceName = stacks.firstOrNull { it.sourceKey == selectedSourceKey }?.sourceName

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        KagiriIcons.ArrowBack,
                        contentDescription = tr("Back"),
                        tint = colors.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        strings.updates,
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        selectedSourceName ?: strings.allSources,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.secondaryContainer)
                        .border(0.75.dp, colors.activeBorder, CircleShape)
                        .clickable { showFilterSheet = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        KagiriIcons.Funnel,
                        contentDescription = tr("Filter by source"),
                        tint = colors.primaryAction,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }

        if (dayGroups.isEmpty()) {
            item {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            KagiriIcons.Compass,
                            contentDescription = null,
                            tint = colors.cyan,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            strings.noUpdatesYet,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        dayGroups.forEach { (dayLabel, dayEntries) ->
            item(key = "all-updates-$dayLabel") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        dayLabel,
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    KagiriGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            dayEntries.forEach { (book, chapter) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenBook(book.id) },
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BookCoverStub(
                                        title = book.title,
                                        isLightNovel = book.isLightNovel,
                                        coverUrl = book.coverUrl,
                                        modifier = Modifier.width(42.dp).height(60.dp),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            book.title,
                                            color = colors.onSurface,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            buildString {
                                                append(chapter.number)
                                                append(" \u00b7 ")
                                                append(
                                                    relativeTimeLabel(
                                                        chapter.releaseDateMillis ?: 0L,
                                                        strings.justNow,
                                                    ),
                                                )
                                                if (selectedSourceKey == null) {
                                                    append(" \u00b7 ")
                                                    append(book.source)
                                                }
                                            },
                                            color = colors.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!chapter.isRead) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(colors.primaryAction),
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

    if (showFilterSheet) {
        KagiriGlassBottomSheetOverlay(onDismiss = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    tr("Filter by source"),
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                UpdateSourceFilterRow(
                    label = strings.allSources,
                    iconUrl = null,
                    count = entries.size,
                    selected = selectedSourceKey == null,
                    onClick = {
                        selectedSourceKey = null
                        showFilterSheet = false
                    },
                )
                stacks.forEach { stack ->
                    UpdateSourceFilterRow(
                        label = stack.sourceName,
                        iconUrl = stack.sourceIconUrl,
                        count = stack.totalChapters,
                        selected = selectedSourceKey == stack.sourceKey,
                        onClick = {
                            selectedSourceKey = stack.sourceKey
                            showFilterSheet = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateSourceFilterRow(
    label: String,
    iconUrl: String?,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) colors.secondaryContainer
                else colors.onSurface.copy(alpha = 0.04f),
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SourceIcon(name = label, iconUrl = iconUrl, size = 28.dp, cornerRadius = 8.dp)
        Text(
            label,
            color = colors.onSurface,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            count.toString(),
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
        )
        if (selected) {
            Icon(
                KagiriIcons.Check,
                contentDescription = null,
                tint = colors.primaryAction,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
