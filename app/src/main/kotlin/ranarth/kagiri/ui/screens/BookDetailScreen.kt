package ranarth.kagiri.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun BookDetailScreen(
    book: SampleBookUi,
    onBack: () -> Unit,
    onReadChapter: (SampleChapterUi) -> Unit,
    onDownloadChapter: (SampleChapterUi) -> Unit,
    onRemoveFromLibrary: () -> Unit = {},
    onMarkChaptersRead: (List<SampleChapterUi>, Boolean) -> Unit = { _, _ -> },
    onOpenGlossary: () -> Unit = {},
    rating: Float? = null,
    ratingCount: Int? = null,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    var chapterFilter by remember { mutableStateOf("All") }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedChapterIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showTools by remember { mutableStateOf(false) }
    val visibleChapters = when (chapterFilter) {
        "Unread" -> book.chapters.filter { !it.isRead }
        "Read" -> book.chapters.filter { it.isRead }
        "Newest" -> book.chapters.sortedByDescending { it.releaseDateMillis ?: 0L }
        else -> book.chapters
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(1.12f)
                        .blur(18.dp)
                        .background(
                            Brush.linearGradient(
                                if (book.isLightNovel) {
                                    listOf(colors.secondaryContainer, colors.indigo, colors.backgroundDeep)
                                } else {
                                    listOf(colors.primary, colors.cyan.copy(alpha = 0.55f), colors.backgroundDeep)
                                },
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    colors.backgroundDeep.copy(alpha = 0.45f),
                                    colors.backgroundDeep,
                                ),
                            ),
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = KagiriDimens.PageMargin, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.glassSurface)
                                .border(0.75.dp, colors.glassBorder, CircleShape)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(KagiriIcons.ArrowBack, contentDescription = strings.back, tint = colors.onSurface, modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.glassSurface)
                                .border(0.75.dp, colors.glassBorder, CircleShape)
                                .clickable { showTools = !showTools }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(strings.options, color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (showTools) {
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(strings.bookTools, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                listOf(
                                    strings.glossaryForThisBook to onOpenGlossary,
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
                                        color = if (label == strings.removeFromLibrary) colors.danger else colors.onSurface,
                                        fontSize = 14.sp,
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        BookCoverStub(
                            title = book.title,
                            isLightNovel = book.isLightNovel,
                                coverUrl = book.coverUrl,
                            modifier = Modifier
                                .width(106.dp)
                                .height(152.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.secondaryContainer)
                                    .border(0.75.dp, colors.activeBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(book.source, color = Color(0xFFF5F7FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                text = book.title,
                                color = colors.onSurface,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 25.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                ),
                            )
                            if (book.author.isNotBlank()) {
                                Text(book.author, color = colors.onSurfaceVariant, fontSize = 13.sp)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (book.isCompleted) colors.cyan else colors.success),
                                )
                                Text(book.status, color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KagiriDimens.PageMargin, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BookStatsRow(book = book, rating = rating, ratingCount = ratingCount)
                if (book.genres.isNotEmpty()) FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    book.genres.forEach { genre ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.glassSurface)
                                .border(0.75.dp, colors.glassBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(genre, color = colors.onSurface, fontSize = 11.sp)
                        }
                    }
                }

                if (book.description.isNotBlank()) {
                    Text(book.description, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                }

                val firstChapter = book.chapters.firstOrNull { !it.isRead } ?: book.chapters.firstOrNull()
                KagiriPrimaryButton(
                    text = if (firstChapter != null) "${strings.readVerb} ${firstChapter.number}" else strings.noChaptersYet,
                    onClick = { firstChapter?.let(onReadChapter) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = firstChapter != null,
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${strings.chapters} (${book.chapters.size})",
                        color = colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (selectionMode) strings.done else strings.select,
                        color = colors.cyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                selectionMode = !selectionMode
                                if (!selectionMode) selectedChapterIds = emptySet()
                            }
                            .padding(6.dp),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("All", "Newest", "Unread", "Read").forEach { label ->
                        FilterPill(
                            label = when (label) {
                                "Newest" -> strings.newest
                                "Unread" -> strings.unread
                                "Read" -> strings.readStatus
                                else -> strings.all
                            },
                            selected = chapterFilter == label,
                            onClick = { chapterFilter = label },
                        )
                    }
                }
                if (selectionMode && selectedChapterIds.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPill(label = strings.markRead, selected = false, onClick = {
                            onMarkChaptersRead(
                                book.chapters.filter { it.dbId in selectedChapterIds },
                                true,
                            )
                            selectedChapterIds = emptySet()
                            selectionMode = false
                        })
                        FilterPill(label = strings.markUnread, selected = false, onClick = {
                            onMarkChaptersRead(
                                book.chapters.filter { it.dbId in selectedChapterIds },
                                false,
                            )
                            selectedChapterIds = emptySet()
                            selectionMode = false
                        })
                        FilterPill(label = strings.download, selected = false, onClick = {
                            book.chapters.filter { it.dbId in selectedChapterIds }
                                .forEach(onDownloadChapter)
                            selectedChapterIds = emptySet()
                            selectionMode = false
                        })
                    }
                }
            }
        }

        items(visibleChapters) { chapter ->
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KagiriDimens.PageMargin, vertical = 5.dp)
                    .clickable {
                        if (selectionMode) {
                            selectedChapterIds = if (chapter.dbId in selectedChapterIds) {
                                selectedChapterIds - chapter.dbId
                            } else {
                                selectedChapterIds + chapter.dbId
                            }
                        } else {
                            onReadChapter(chapter)
                        }
                    },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${chapter.number} — ${chapter.title}",
                            color = if (chapter.isRead) colors.onSurfaceVariant else colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = listOf(
                                chapter.releaseDate,
                                if (chapter.progressPercent > 0) {
                                    "${chapter.progressPercent}% ${strings.percentComplete}"
                                } else {
                                    ""
                                },
                            ).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    if (selectionMode) {
                        Icon(
                            KagiriIcons.Check,
                            contentDescription = null,
                            tint = if (chapter.dbId in selectedChapterIds) {
                                colors.cyan
                            } else {
                                colors.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurface)
                            .border(0.75.dp, colors.glassBorder, CircleShape)
                            .clickable { onDownloadChapter(chapter) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(KagiriIcons.Download, contentDescription = strings.downloadChapter, tint = colors.cyan, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BookStatsRow(book: SampleBookUi, rating: Float?, ratingCount: Int?) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val readCount = book.chapters.count { it.isRead }
    val progress = when {
        book.chapters.isNotEmpty() -> readCount * 100 / book.chapters.size
        else -> book.progressPercent
    }.coerceIn(0, 100)
    val latestMillis = book.chapters.mapNotNull { it.releaseDateMillis }.maxOrNull()
    val latest = latestMillis?.takeIf { it > 0L }?.let {
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(it))
    } ?: book.chapters.map { it.releaseDate }.firstOrNull { it.isNotBlank() }
    val stats = buildList {
        if (rating != null && rating > 0f) {
            add(
                strings.rating to buildString {
                    append(String.format(Locale.US, "%.1f", rating))
                    append(" / 5")
                    if (ratingCount != null && ratingCount > 0) {
                        append(" \u00b7 $ratingCount ${strings.ratingsCount}")
                    }
                },
            )
        }
        add(strings.chapters to book.chapters.size.toString())
        add(strings.statsRead to "$readCount / ${book.chapters.size}")
        add(strings.statsProgress to "$progress%")
        if (!latest.isNullOrBlank()) add(strings.statsLatest to latest)
    }
    KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            stats.forEach { (label, value) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        value,
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(label, color = colors.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}
