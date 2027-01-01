package ranarth.kagiri.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    book: SampleBookUi,
    onBack: () -> Unit,
    onReadChapter: (SampleChapterUi) -> Unit,
    onDownloadChapter: (SampleChapterUi) -> Unit,
) {
    val colors = LocalKagiriColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item {
            // Zoomed, blurred cover backdrop hero fading into the page background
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurface)
                            .border(0.75.dp, colors.glassBorder, CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(KagiriIcons.ArrowBack, contentDescription = "Back", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        BookCoverStub(
                            title = book.title,
                            isLightNovel = book.isLightNovel,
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
                FlowRow(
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
                    text = if (firstChapter != null) "Read ${firstChapter.number}" else "No chapters yet",
                    onClick = { firstChapter?.let(onReadChapter) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = firstChapter != null,
                )

                Text(
                    text = "Chapters (${book.chapters.size})",
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        items(book.chapters) { chapter ->
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KagiriDimens.PageMargin, vertical = 5.dp)
                    .clickable { onReadChapter(chapter) },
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
                            text = chapter.releaseDate,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurface)
                            .border(0.75.dp, colors.glassBorder, CircleShape)
                            .clickable { onDownloadChapter(chapter) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(KagiriIcons.Download, contentDescription = "Download chapter", tint = colors.cyan, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
