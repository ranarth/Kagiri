package ranarth.kagiri.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ranarth.kagiri.data.ReadingStats
import ranarth.kagiri.data.SourceCatalogEntry
import coil3.compose.AsyncImage
import ranarth.kagiri.sourceapi.PagedResult
import ranarth.kagiri.sourceapi.SourceBook
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriBlurSource
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.KagiriGlassDialogOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriInWindowOverlay
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriLogo
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.KagiriBodyFontFamily
import ranarth.kagiri.ui.theme.KagiriDisplayFontFamily
import ranarth.kagiri.ui.theme.KagiriMonoFontFamily
import ranarth.kagiri.ui.theme.LocalKagiriColors

@Composable
fun DashboardScreen(
    books: List<SampleBookUi>,
    stats: ReadingStats,
    goalReminderEnabled: Boolean,
    goalReminderHour: Int,
    goalReminderMinute: Int,
    onSaveGoal: (Int, Boolean) -> Unit,
    onOpenBook: (String) -> Unit,
    onContinueBook: (SampleBookUi) -> Unit,
    hasInstalledSource: Boolean = false,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    var showGoalSheet by remember { mutableStateOf(false) }
    val history = remember(books) {
        books.filter { it.lastReadAt > 0L }.sortedByDescending { it.lastReadAt }
    }
    val continueBook = history.firstOrNull()
    val updates = remember(books) {
        books.filter { it.isInLibrary }.flatMap { book ->
            book.chapters
                .filter { it.releaseDateMillis != null }
                .map { chapter -> book to chapter }
        }.sortedByDescending { it.second.releaseDateMillis ?: 0L }.take(30)
    }
    val updateGroups = remember(updates) {
        updates.groupBy { (book, chapter) -> book.source to dayGroupLabel(chapter.releaseDateMillis ?: 0L, strings.today, strings.yesterday) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KagiriLogo(size = 28.dp)
                Text("Kagiri", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Text(strings.readingActivity, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            ReadingActivityCard(stats = stats, onClick = { showGoalSheet = true })
        }

        item {
            Text(strings.continueReading, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (continueBook == null) {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(KagiriIcons.BookOpen, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(36.dp))
                        Text(strings.noBooksYet, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(
                            strings.noBooksYetHint,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                val chapter = continueChapterOf(continueBook)
                val percent = chapter?.progressPercent?.takeIf { it > 0 } ?: continueBook.progressPercent
                KagiriGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onContinueBook(continueBook) },
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BookCoverStub(
                            title = continueBook.title,
                            isLightNovel = continueBook.isLightNovel,
                            coverUrl = continueBook.coverUrl,
                            modifier = Modifier.width(56.dp).height(80.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(continueBook.title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (chapter != null) "${chapter.number} \u00b7 $percent% ${strings.percentComplete}" else "$percent% ${strings.percentComplete}",
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.glassBorder),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(percent.coerceIn(0, 100) / 100f)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(Brush.horizontalGradient(listOf(colors.indigo, colors.cyan))),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary)))
                                .border(0.75.dp, colors.activeBorder, CircleShape)
                                .clickable { onContinueBook(continueBook) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text("${strings.resume} \u2192", color = Color(0xFFF5F7FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            Text(strings.recentHistory, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (history.isEmpty()) {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(KagiriIcons.Library, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(28.dp))
                        Text(
                            strings.booksAppearHere,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(history.take(10), key = { "history-${it.id}" }) { book ->
                        val readCount = book.chapters.count { it.isRead }
                        Column(
                            modifier = Modifier
                                .width(108.dp)
                                .clickable { onOpenBook(book.id) },
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BookCoverStub(
                                title = book.title,
                                isLightNovel = book.isLightNovel,
                                coverUrl = book.coverUrl,
                                rating = book.rating,
                                modifier = Modifier.fillMaxWidth().height(162.dp),
                            )
                            Text(book.title, color = colors.onSurface, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            SourceChapterMetaRow(
                                source = book.source,
                                readCount = readCount,
                                chapterCount = book.chapters.size,
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(strings.updates, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Icon(KagiriIcons.Refresh, contentDescription = strings.updates, tint = colors.cyan, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(8.dp))
            if (updateGroups.isEmpty()) {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(KagiriIcons.Compass, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(28.dp))
                        Text(
                            if (hasInstalledSource) strings.noUpdatesYet else strings.noSourceInstalled,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                        if (hasInstalledSource) {
                            Text(
                                strings.newChaptersAppearHere,
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        updateGroups.forEach { (groupKey, entries) ->
            val (source, dayLabel) = groupKey
            item(key = "updates-$source-$dayLabel") {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colors.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(KagiriIcons.BookOpen, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                            }
                            Text(source, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.secondaryContainer)
                                    .border(0.75.dp, colors.activeBorder, CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text("${entries.size} ${strings.newLabel}", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(dayLabel, color = colors.onSurfaceVariant, fontSize = 11.sp)
                        }
                        entries.forEach { (book, chapter) ->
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(book.title, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${chapter.number} \u00b7 ${relativeTimeLabel(chapter.releaseDateMillis ?: 0L, strings.justNow)}",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.secondaryContainer)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text("+1", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoalSheet) {
        ReadingGoalSheet(
            initialGoal = stats.goalMinutes,
            reminderEnabled = goalReminderEnabled,
            reminderHour = goalReminderHour,
            reminderMinute = goalReminderMinute,
            onDismiss = { showGoalSheet = false },
            onSave = { goal, reminder ->
                onSaveGoal(goal, reminder)
                showGoalSheet = false
            },
        )
    }
}

@Composable
private fun ReadingActivityCard(stats: ReadingStats, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val diff = stats.todayMinutes - stats.yesterdayMinutes
    val week = (stats.weekMinutes + List(7) { 0 }).take(7)
    val maxMinutes = (week.maxOrNull() ?: 0).coerceAtLeast(stats.goalMinutes).coerceAtLeast(1)
    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val ringFraction = if (stats.goalMinutes > 0) {
        (stats.todayMinutes.toFloat() / stats.goalMinutes).coerceIn(0f, 1f)
    } else {
        (stats.todayMinutes.toFloat() / maxOf(60, week.maxOrNull() ?: 0))
            .coerceIn(0f, 1f)
    }

    KagiriGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 9.dp.toPx()
                    drawArc(
                        color = colors.glassBorder,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    if (ringFraction > 0f) {
                        drawArc(
                            brush = Brush.sweepGradient(listOf(colors.indigo, colors.cyan, colors.indigo)),
                            startAngle = -90f,
                            sweepAngle = 360f * ringFraction,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${stats.todayMinutes} ${strings.minShort}", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (stats.goalMinutes > 0) {
                            "${strings.goalLabel}: ${stats.goalMinutes}m"
                        } else {
                            strings.todayLabel
                        },
                        color = colors.onSurfaceVariant,
                        fontSize = 10.sp,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (stats.goalMinutes > 0) {
                    Text("${strings.targetLabel}: ${stats.goalMinutes}m", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = when {
                        diff > 0 -> "+${diff}m ${strings.vsYesterday}"
                        diff < 0 -> "${diff}m ${strings.vsYesterday}"
                        else -> strings.sameAsYesterday
                    },
                    color = if (diff < 0) colors.warning else colors.success,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when (stats.chaptersReadToday) {
                        0 -> strings.noChaptersToday
                        1 -> "1 ${strings.chapterReadToday}"
                        else -> "${stats.chaptersReadToday} ${strings.chaptersReadToday}"
                    },
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    week.forEachIndexed { index, minutes ->
                        val barHeight = (5 + 32f * minutes / maxMinutes).dp
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(9.dp)
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(
                                        if (minutes > 0) {
                                            Brush.verticalGradient(listOf(colors.cyan, colors.indigo))
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(
                                                    colors.primary.copy(alpha = 0.45f),
                                                    colors.primary.copy(alpha = 0.25f),
                                                ),
                                            )
                                        },
                                    ),
                            )
                            Text(dayLabels[index], color = colors.onSurfaceVariant, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingGoalSheet(
    initialGoal: Int,
    reminderEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Boolean) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    var enabled by remember(initialGoal) { mutableStateOf(initialGoal > 0) }
    var goal by remember(initialGoal) {
        mutableIntStateOf(if (initialGoal > 0) initialGoal.coerceIn(5, 240) else 30)
    }
    var reminder by remember(reminderEnabled) { mutableStateOf(reminderEnabled) }

    KagiriGlassBottomSheetOverlay(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    strings.dailyReadingGoal,
                    color = colors.onSurface,
                    fontFamily = KagiriDisplayFontFamily,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.4.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    strings.dailyGoalHint,
                    color = colors.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    strings.readingGoalToggle,
                    color = colors.onSurface,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
                GoalToggle(checked = enabled, onCheckedChange = { enabled = it })
            }
            KagiriGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    GoalStepButton(icon = KagiriIcons.Minus, description = strings.decreaseGoal) {
                        if (enabled) goal = (goal - 5).coerceAtLeast(5)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "$goal ${strings.minShort}",
                            color = colors.onSurface,
                            fontFamily = KagiriDisplayFontFamily,
                            fontSize = 26.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "${strings.perDay} \u00b7 ~${goal * 7} ${strings.minShort} / ${strings.perWeek}",
                            color = colors.cyan,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                        )
                    }
                    GoalStepButton(icon = KagiriIcons.Plus, description = strings.increaseGoal) {
                        if (enabled) goal = (goal + 5).coerceAtMost(240)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    strings.quickPresets,
                    color = colors.onSurfaceVariant,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { preset ->
                        val selected = enabled && goal == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        Brush.horizontalGradient(
                                            listOf(colors.secondaryContainer, colors.primary),
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(
                                                colors.onSurface.copy(alpha = 0.06f),
                                                colors.onSurface.copy(alpha = 0.06f),
                                            ),
                                        )
                                    },
                                )
                                .border(
                                    0.75.dp,
                                    if (selected) Color.Transparent else colors.glassBorder,
                                    CircleShape,
                                )
                                .clickable { enabled = true; goal = preset }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${preset}m",
                                color = if (selected) Color(0xFFF5F7FF) else colors.onSurface,
                                fontFamily = KagiriMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            KagiriGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.cyan.copy(alpha = 0.15f))
                            .border(0.75.dp, colors.cyan.copy(alpha = 0.30f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(KagiriIcons.Bell, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(14.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.dailyReminder,
                            color = colors.onSurface,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            ("%02d:%02d \u00b7 " + strings.eveningNudge).format(reminderHour, reminderMinute),
                            color = colors.onSurfaceVariant,
                            fontFamily = KagiriMonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                        )
                    }
                    GoalToggle(
                        checked = enabled && reminder,
                        onCheckedChange = { reminder = it },
                        enabled = enabled,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                        .border(0.75.dp, colors.glassBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(strings.close, color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary)))
                        .border(0.75.dp, colors.activeBorder, CircleShape)
                        .clickable { onSave(if (enabled) goal else 0, enabled && reminder) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (enabled) strings.saveGoal else strings.turnOffGoal, color = Color(0xFFF5F7FF), fontFamily = KagiriDisplayFontFamily, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GoalStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(colors.onSurface.copy(alpha = 0.08f))
            .border(0.75.dp, colors.glassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = colors.onSurface, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun GoalToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 24.dp)
            .clip(CircleShape)
            .background(
                if (checked) {
                    Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary))
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            colors.onSurface.copy(alpha = 0.12f),
                            colors.onSurface.copy(alpha = 0.12f),
                        ),
                    )
                },
            )
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0xFFF5F7FF)),
        )
    }
}

private fun continueChapterOf(book: SampleBookUi): SampleChapterUi? =
    book.chapters.firstOrNull { it.dbId != 0L && it.dbId == book.lastChapterId }
        ?: book.chapters.firstOrNull { !it.isRead }
        ?: book.chapters.lastOrNull()

private fun relativeTimeLabel(millis: Long, justNow: String): String {
    if (millis <= 0L) return ""
    val minutes = (System.currentTimeMillis() - millis) / 60_000L
    return when {
        minutes < 1L -> justNow
        minutes < 60L -> "${minutes}m ago"
        minutes < 60L * 24L -> "${minutes / 60L}h ago"
        minutes < 60L * 24L * 7L -> "${minutes / (60L * 24L)}d ago"
        else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
    }
}

private fun dayGroupLabel(millis: Long, todayLabel: String, yesterdayLabel: String): String {
    if (millis <= 0L) return ""
    val startOfDay = { time: Long ->
        Calendar.getInstance().apply {
            timeInMillis = time
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val today = startOfDay(System.currentTimeMillis())
    val day = startOfDay(millis)
    return when (day) {
        today -> todayLabel
        today - 86_400_000L -> yesterdayLabel
        else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ImportLocalBooksOverlay(
    onDismiss: () -> Unit,
    onChooseFiles: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    KagiriGlassDialogOverlay(onDismiss = onDismiss, horizontalPadding = 20.dp, maxWidth = 350.dp) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(20.dp),
            borderWidth = 1.dp,
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 24.dp,
            tintAlpha = 0.52f,
            frostingAlphaFactor = 0.25f,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        strings.importLocalBooks,
                        color = colors.onSurface,
                        fontFamily = KagiriDisplayFontFamily,
                        fontSize = 18.sp,
                        lineHeight = 22.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        strings.importLocalBooksHint,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.onSurface.copy(alpha = 0.04f))
                        .drawBehind {
                            val strokeWidth = 1.dp.toPx()
                            drawRoundRect(
                                color = colors.onSurfaceVariant.copy(alpha = 0.45f),
                                topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                                size = Size(
                                    size.width - strokeWidth,
                                    size.height - strokeWidth,
                                ),
                                cornerRadius = CornerRadius(18.dp.toPx()),
                                style = Stroke(
                                    width = strokeWidth,
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(10f, 8f),
                                    ),
                                ),
                            )
                        }
                        .clickable(onClick = onChooseFiles)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(colors.secondaryContainer, colors.primary),
                                    ),
                                )
                                .border(
                                    0.75.dp,
                                    colors.glassBorder,
                                    RoundedCornerShape(14.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                KagiriIcons.Upload,
                                contentDescription = null,
                                tint = Color(0xFFF5F7FF),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                strings.chooseImportFiles,
                                color = colors.onSurface,
                                fontFamily = KagiriDisplayFontFamily,
                                fontSize = 13.5.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                strings.importFilesSubtitle,
                                color = colors.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                            listOf("EPUB", "FB2", "TXT", "PDF").forEach { format ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(colors.glassSurface.copy(alpha = 0.55f))
                                        .border(
                                            0.75.dp,
                                            colors.glassBorder,
                                            RoundedCornerShape(percent = 50),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        format,
                                        color = colors.onSurfaceVariant,
                                        fontFamily = KagiriMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(colors.onSurface.copy(alpha = 0.08f))
                            .border(
                                0.75.dp,
                                colors.glassBorder,
                                RoundedCornerShape(percent = 50),
                            )
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            strings.cancel,
                            color = colors.onSurface,
                            fontFamily = KagiriDisplayFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(colors.secondaryContainer, colors.primary),
                                ),
                            )
                            .clickable(onClick = onChooseFiles),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            strings.done,
                            color = Color(0xFFF5F7FF),
                            fontFamily = KagiriDisplayFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    books: List<SampleBookUi>,
    columns: Int = 3,
    viewMode: String = "grid",
    onViewModeChange: (String) -> Unit = {},
    sortMode: String = "recent",
    onOpenBook: (String) -> Unit,
    onImportBooks: (List<Uri>) -> Unit,
    onRemoveBooks: (List<Long>) -> Unit = {},
    shelves: List<String> = emptyList(),
    onMoveBooksToShelf: (List<Long>, String) -> Unit = { _, _ -> },
    onMarkBooksRead: (List<Long>, Boolean) -> Unit = { _, _ -> },
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var sourceFilter by remember { mutableStateOf<Set<String>>(emptySet()) }
    var genreFilter by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sortOverride by remember { mutableStateOf<String?>(null) }
    var sortFlipped by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf<String?>(null) }
    var currentViewMode by remember(viewMode) {
        mutableStateOf(if (viewMode == "list") "list" else "grid")
    }
    var showImportOverlay by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showShelfDialog by remember { mutableStateOf(false) }
    var shelfName by remember { mutableStateOf("") }
    val selectedDbIds = books.filter { it.id in selectedIds && it.dbId != 0L }.map { it.dbId }
    val effectiveSort = sortOverride ?: sortMode
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onImportBooks(uris)
    }

    val filtered = remember(books, query, filter, effectiveSort, sortFlipped, sourceFilter, genreFilter) {
        books.filter { book ->
            val matchesQuery = query.isBlank() ||
                book.title.contains(query, ignoreCase = true) ||
                book.author.contains(query, ignoreCase = true) ||
                book.source.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                "Reading" -> !book.isCompleted
                "Completed" -> book.isCompleted
                else -> true
            }
            val matchesSource = sourceFilter.isEmpty() || book.source in sourceFilter
            val matchesGenre = genreFilter.isEmpty() ||
                book.genres.any { genre -> genreFilter.any { it.equals(genre, ignoreCase = true) } }
            matchesQuery && matchesFilter && matchesSource && matchesGenre
        }.let { list ->
            val sorted = when (effectiveSort) {
                "title" -> list.sortedBy { it.title.lowercase() }
                "source" -> list.sortedBy { it.source.lowercase() }
                "unread" -> list.sortedByDescending { book -> book.chapters.count { !it.isRead } }
                else -> list.sortedByDescending { it.lastReadAt }
            }
            if (sortFlipped) sorted.reversed() else sorted
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = KagiriDimens.PageMargin),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            strings.library,
            color = colors.onSurface,
            fontFamily = KagiriDisplayFontFamily,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.2).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(percent = 50))
                .background(colors.glassSurface.copy(alpha = 0.65f))
                .border(
                    0.75.dp,
                    colors.glassBorder,
                    RoundedCornerShape(percent = 50),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                if (query.isEmpty()) {
                    Text(
                        strings.searchLibrary,
                        color = colors.onSurfaceVariant,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = colors.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    ),
                    cursorBrush = SolidColor(colors.cyan),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(
                modifier = Modifier.size(24.dp).clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    KagiriIcons.Settings,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyRow(
            modifier = Modifier.layout { measurable, constraints ->
                val bleed = 16.dp.roundToPx()
                val placeable = measurable.measure(
                    constraints.copy(maxWidth = constraints.maxWidth + bleed * 2),
                )
                layout(constraints.maxWidth, placeable.height) {
                    placeable.place(-bleed, 0)
                }
            },
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(listOf("All", "Reading", "Completed")) { item ->
                val count = when (item) {
                    "Reading" -> books.count { !it.isCompleted }
                    "Completed" -> books.count { it.isCompleted }
                    else -> books.size
                }
                FilterPill(
                    label = "${when (item) {
                        "Reading" -> strings.reading
                        "Completed" -> strings.completed
                        else -> strings.all
                    }} ($count)",
                    selected = filter == item,
                    onClick = { filter = item },
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "${strings.source}: ${if (sourceFilter.isEmpty()) strings.all else sourceFilter.joinToString(", ")}",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.2.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { overlay = "source" },
                )
                Text("•", color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 14.sp)
                Text(
                    "${strings.genres}: ${if (genreFilter.isEmpty()) strings.all else genreFilter.joinToString(", ")}",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.2.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { overlay = "genre" },
                )
                Text("•", color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 14.sp)
                Text(
                    if (currentViewMode == "list") "List" else "Grid",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.2.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            currentViewMode = if (currentViewMode == "list") "grid" else "list"
                            onViewModeChange(currentViewMode)
                        }
                        .semantics {
                            contentDescription = if (currentViewMode == "list") {
                                "List view. Switch to grid view"
                            } else {
                                "Grid view. Switch to list view"
                            }
                        }
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                )
                Text("•", color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 14.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.clickable { overlay = "sort" },
                ) {
                    Text(
                        strings.sort,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.2.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    Icon(
                        KagiriIcons.ArrowUpDown,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.glassSurface.copy(alpha = 0.65f))
                    .border(0.75.dp, colors.glassBorder, RoundedCornerShape(6.dp))
                    .clickable { showImportOverlay = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    KagiriIcons.FolderPlus,
                    contentDescription = strings.importLocalBooks,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        KagiriIcons.Library,
                        contentDescription = null,
                        tint = colors.cyan,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        if (books.isEmpty()) strings.libraryEmpty else strings.noMatchingBooks,
                        color = colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        if (books.isEmpty()) strings.libraryEmptyHint else strings.noMatchingHint,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else if (currentViewMode == "list") {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 112.dp),
            ) {
                items(filtered, key = { it.id }) { book ->
                    val readCount = book.chapters.count { it.isRead }
                    KagiriGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    if (selectedIds.isNotEmpty()) {
                                        selectedIds = if (book.id in selectedIds) {
                                            selectedIds - book.id
                                        } else {
                                            selectedIds + book.id
                                        }
                                    } else {
                                        onOpenBook(book.id)
                                    }
                                },
                                onLongClick = { selectedIds = selectedIds + book.id },
                            ),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(10.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BookCoverStub(
                                title = book.title,
                                isLightNovel = book.isLightNovel,
                                coverUrl = book.coverUrl,
                                rating = book.rating,
                                cornerRadius = 10.dp,
                                selectionMode = selectedIds.isNotEmpty(),
                                selected = book.id in selectedIds,
                                modifier = Modifier.width(62.dp).height(88.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    book.title,
                                    color = colors.onSurface,
                                    fontFamily = KagiriDisplayFontFamily,
                                    fontSize = 14.5.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.onSurface.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            if (book.isLightNovel) KagiriIcons.BookOpen else KagiriIcons.Library,
                                            contentDescription = null,
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.onSurface.copy(alpha = 0.08f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            book.source,
                                            color = colors.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    ChapterCountBadge(
                                        readCount = readCount,
                                        chapterCount = book.chapters.size,
                                    )
                                }
                            }
                            if (book.id in selectedIds) {
                                Icon(
                                    KagiriIcons.Check,
                                    contentDescription = strings.selected,
                                    tint = colors.cyan,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns.coerceIn(2, 4)),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 112.dp),
            ) {
                items(filtered, key = { it.id }) { book ->
                    val readCount = book.chapters.count { it.isRead }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    if (selectedIds.isNotEmpty()) {
                                        selectedIds = if (book.id in selectedIds) {
                                            selectedIds - book.id
                                        } else {
                                            selectedIds + book.id
                                        }
                                    } else {
                                        onOpenBook(book.id)
                                    }
                                },
                                onLongClick = { selectedIds = selectedIds + book.id },
                            ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BookCoverStub(
                            title = book.title,
                            isLightNovel = book.isLightNovel,
                            coverUrl = book.coverUrl,
                            rating = book.rating,
                            showTypeBadge = false,
                            selectionMode = selectedIds.isNotEmpty(),
                            selected = book.id in selectedIds,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f),
                        )
                        Text(
                            book.title,
                            color = colors.onSurface,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        SourceChapterMetaRow(
                            source = book.source,
                            readCount = readCount,
                            chapterCount = book.chapters.size,
                        )
                    }
                }
            }
        }
    }

    if (selectedIds.isNotEmpty()) {
        KagiriInWindowOverlay {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                KagiriGlassSurface(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 90.dp)
                        .widthIn(max = 362.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(16.dp),
                    borderWidth = 1.dp,
                    blurSource = KagiriBlurSource.CONTENT,
                    blurRadius = 32.dp,
                    tintAlpha = 0.55f,
                    frostingAlphaFactor = 0.85f,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = (-4).dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { selectedIds = emptySet() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        KagiriIcons.Close,
                                        contentDescription = strings.clear,
                                        tint = colors.onSurface.copy(alpha = 0.85f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    "${selectedIds.size} ${strings.selected}",
                                    color = colors.onSurface,
                                    fontFamily = KagiriDisplayFontFamily,
                                    fontSize = 15.5.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(
                                    "Select all",
                                    color = colors.cyan,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        selectedIds = filtered.map { it.id }.toSet()
                                    },
                                )
                                Text(
                                    strings.clear,
                                    color = colors.cyan,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { selectedIds = emptySet() },
                                )
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(0.75.dp)
                                .background(colors.onSurface.copy(alpha = 0.10f)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LibrarySelectionAction(
                                    label = "Move to shelf",
                                    icon = KagiriIcons.FolderInput,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    shelfName = ""
                                    showShelfDialog = true
                                }
                                LibrarySelectionAction(
                                    label = strings.delete,
                                    icon = KagiriIcons.Trash,
                                    danger = true,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    onRemoveBooks(selectedDbIds)
                                    selectedIds = emptySet()
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LibrarySelectionAction(
                                    label = strings.markRead,
                                    icon = KagiriIcons.CheckCircle,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    onMarkBooksRead(selectedDbIds, true)
                                    selectedIds = emptySet()
                                }
                                LibrarySelectionAction(
                                    label = strings.markUnread,
                                    icon = KagiriIcons.MinusCircle,
                                    neutral = true,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    onMarkBooksRead(selectedDbIds, false)
                                    selectedIds = emptySet()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportOverlay) {
        ImportLocalBooksOverlay(
            onDismiss = { showImportOverlay = false },
            onChooseFiles = {
                showImportOverlay = false
                importLauncher.launch(arrayOf("*/*"))
            },
        )
    }

    if (showShelfDialog) {
        KagiriGlassDialogOverlay(onDismiss = { showShelfDialog = false }) {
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Move to shelf",
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${selectedIds.size} ${strings.selected}",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    if (shelves.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shelves) { shelf ->
                                FilterPill(
                                    label = shelf,
                                    selected = shelfName == shelf,
                                    onClick = { shelfName = shelf },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = shelfName,
                        onValueChange = { shelfName = it },
                        singleLine = true,
                        placeholder = { Text("Shelf name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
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
                                .clickable { showShelfDialog = false }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                strings.cancel,
                                color = colors.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(colors.secondaryContainer, colors.primary),
                                    ),
                                )
                                .clickable(enabled = shelfName.isNotBlank()) {
                                    onMoveBooksToShelf(selectedDbIds, shelfName.trim())
                                    selectedIds = emptySet()
                                    showShelfDialog = false
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                strings.done,
                                color = Color(0xFFF5F7FF),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (overlay != null) {
        KagiriGlassBottomSheetOverlay(onDismiss = { overlay = null }, bottomPadding = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        when (overlay) {
                            "source" -> strings.source
                            "genre" -> strings.genresTags
                            else -> strings.sortOrder
                        },
                        color = colors.onSurface,
                        fontFamily = KagiriDisplayFontFamily,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        strings.reset,
                        color = colors.cyan,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            when (overlay) {
                                "source" -> sourceFilter = emptySet()
                                "genre" -> genreFilter = emptySet()
                                else -> {
                                    sortOverride = null
                                    sortFlipped = false
                                }
                            }
                        },
                    )
                }
                Text(
                    when (overlay) {
                        "source" -> strings.sourceFilterHint
                        "genre" -> strings.genreFilterHint
                        else -> strings.sortHint
                    },
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                val options: List<Pair<String, Boolean>> = when (overlay) {
                    "source" -> listOf(strings.all to sourceFilter.isEmpty()) +
                        books.map { it.source }.distinct().sorted()
                            .map { it to (it in sourceFilter) }
                    "genre" -> listOf(strings.all to genreFilter.isEmpty()) +
                        books.flatMap { it.genres }.distinct().sorted()
                            .map { it to (it in genreFilter) }
                    else -> listOf(
                        strings.sortRecent to (effectiveSort == "recent"),
                        strings.sortTitle to (effectiveSort == "title"),
                        strings.sortUnread to (effectiveSort == "unread"),
                        strings.source to (effectiveSort == "source"),
                    )
                }
                if (options.size <= 1 && overlay != "sort") {
                    Text(
                        strings.nothingToFilter,
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    options.forEach { (label, selected) ->
                        LibraryFilterChip(
                            label = if (overlay == "sort" && selected) {
                                "$label ${if (sortFlipped) "\u2191" else "\u2193"}"
                            } else {
                                label
                            },
                            selected = selected,
                            horizontalPadding = if (overlay == "genre" && label != strings.all) 14 else 16,
                        ) {
                            when (overlay) {
                                "source" -> sourceFilter = when {
                                    label == strings.all -> emptySet()
                                    label in sourceFilter -> sourceFilter - label
                                    else -> sourceFilter + label
                                }
                                "genre" -> genreFilter = when {
                                    label == strings.all -> emptySet()
                                    label in genreFilter -> genreFilter - label
                                    else -> genreFilter + label
                                }
                                else -> {
                                    val value = when (label) {
                                        strings.sortTitle -> "title"
                                        strings.sortUnread -> "unread"
                                        strings.source -> "source"
                                        else -> "recent"
                                    }
                                    if (effectiveSort == value) {
                                        sortFlipped = !sortFlipped
                                    } else {
                                        sortOverride = value
                                        sortFlipped = false
                                    }
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(0.75.dp)
                        .background(colors.onSurface.copy(alpha = 0.12f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(colors.backgroundDeep.copy(alpha = 0.35f))
                        .border(0.75.dp, colors.onSurface.copy(alpha = 0.18f), CircleShape)
                        .clickable { overlay = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        strings.close,
                        color = colors.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryFilterChip(
    label: String,
    selected: Boolean,
    horizontalPadding: Int,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(
                if (selected) colors.primary
                else colors.backgroundDeep.copy(alpha = 0.35f),
            )
            .border(
                0.75.dp,
                if (selected) colors.indigo.copy(alpha = 0.70f)
                else colors.onSurface.copy(alpha = 0.18f),
                CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color(0xFFF5F7FF) else colors.onSurface,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun LibrarySelectionAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    neutral: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val contentColor = if (danger) colors.danger else colors.onSurface
    val iconColor = when {
        danger -> colors.danger
        neutral -> colors.onSurface.copy(alpha = 0.80f)
        else -> colors.cyan
    }
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(
                if (danger) colors.danger.copy(alpha = 0.14f)
                else colors.backgroundDeep.copy(alpha = 0.35f),
            )
            .border(
                0.75.dp,
                when {
                    danger -> colors.danger.copy(alpha = 0.40f)
                    neutral -> colors.onSurface.copy(alpha = 0.18f)
                    else -> colors.cyan.copy(alpha = 0.40f)
                },
                CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = contentColor,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun sourceLanguageLabel(language: String): String = language.trim().uppercase()

private fun sourceContentTypeLabel(contentType: String): String {
    val normalized = contentType.trim().lowercase()
    return when {
        normalized.contains("novel") -> "Novel"
        normalized.contains("manga") -> "Manga"
        normalized.isBlank() -> "Manga"
        else -> contentType.trim().replaceFirstChar { it.uppercase() }
    }
}

private fun sourceVersionLabel(version: String): String {
    val trimmed = version.trim()
    return when {
        trimmed.isBlank() -> ""
        trimmed.startsWith("v", ignoreCase = true) -> trimmed
        else -> "v$trimmed"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FinderScreen(
    installedCatalog: List<SourceCatalogEntry>,
    savedCounts: Map<String, Int>,
    spotlightBooks: List<SampleBookUi>,
    pinnedSourceIds: Set<String>,
    onTogglePin: (String) -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenBook: (String) -> Unit,
    onBrowseSource: (SourceCatalogEntry) -> Unit = {},
    onGlobalSearch: (suspend (SourceCatalogEntry, String) -> Result<PagedResult<SourceBook>>)? = null,
    onOpenSourceBook: ((SourceCatalogEntry, SourceBook) -> Unit)? = null,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val scope = rememberCoroutineScope()
    var globalQuery by remember { mutableStateOf<String?>(null) }
    var globalSearching by remember { mutableStateOf(false) }
    var globalResults by remember {
        mutableStateOf<List<Pair<SourceCatalogEntry, List<SourceBook>>>>(emptyList())
    }
    var globalErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var lang by remember { mutableStateOf("All") }
    var type by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var showMoreLangs by remember { mutableStateOf(false) }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }

    val pinned = installedCatalog.filter { it.id in pinnedSourceIds }
    val languages = remember(installedCatalog) {
        installedCatalog.map { sourceLanguageLabel(it.language) }.distinct().sorted()
    }
    val primaryLangs = listOf("All", "ID", "EN", "JP")
    val extraLangs = languages.filter { it !in primaryLangs }
    val sources = installedCatalog.filter { entry ->
        (lang == "All" || sourceLanguageLabel(entry.language) == lang) &&
            (type == "All" || sourceContentTypeLabel(entry.contentType) == type) &&
            (selectedSourceId == null || entry.id == selectedSourceId) &&
            (query.isBlank() || entry.name.contains(query, ignoreCase = true))
    }
    val globalTargets = installedCatalog.filter { entry ->
        (lang == "All" || sourceLanguageLabel(entry.language) == lang) &&
            (type == "All" || sourceContentTypeLabel(entry.contentType) == type)
    }

    fun runGlobalSearch() {
        val search = onGlobalSearch ?: return
        val submitted = query.trim()
        if (submitted.isBlank() || globalSearching) return
        globalQuery = submitted
        globalSearching = true
        globalResults = emptyList()
        globalErrors = emptyMap()
        scope.launch {
            val outcomes = coroutineScope {
                globalTargets.map { entry ->
                    async { entry to search(entry, submitted) }
                }.awaitAll()
            }
            globalResults = outcomes.mapNotNull { (entry, result) ->
                result.getOrNull()?.let { entry to it.items }
            }
            globalErrors = outcomes.mapNotNull { (entry, result) ->
                result.exceptionOrNull()?.let {
                    entry.id to (it.message ?: "${strings.couldNotLoad} ${entry.name}")
                }
            }.toMap()
            globalSearching = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 0.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Text(
                strings.finder,
                color = colors.onSurface,
                fontFamily = KagiriDisplayFontFamily,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface.copy(alpha = 0.65f))
                        .border(1.dp, colors.glassBorder, CircleShape)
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
                        if (query.isEmpty()) {
                            Text(
                                strings.findHint,
                                color = colors.onSurfaceVariant,
                                fontFamily = KagiriBodyFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = colors.onSurface,
                                fontFamily = KagiriBodyFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            ),
                            cursorBrush = SolidColor(colors.cyan),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runGlobalSearch() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenExtensions),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.Link,
                            contentDescription = strings.manageExtensions,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface.copy(alpha = 0.65f))
                        .border(1.dp, colors.glassBorder, CircleShape)
                        .padding(4.dp),
                ) {
                    listOf("All", "Manga", "Novel").forEach { label ->
                        val selected = type == label
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(if (selected) colors.primary else Color.Transparent)
                                .clickable { type = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                when (label) {
                                    "All" -> strings.all
                                    "Novel" -> strings.novel
                                    else -> strings.manga
                                },
                                color = if (selected) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
                                fontFamily = KagiriBodyFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        if (globalQuery != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.globalSearch, color = colors.onSurface, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "\u201c${globalQuery.orEmpty()}\u201d \u00b7 ${globalTargets.size} ${strings.source}",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilterPill(
                        label = strings.clearSearch,
                        selected = false,
                        height = 24.dp,
                        onClick = {
                            globalQuery = null
                            globalResults = emptyList()
                            globalErrors = emptyMap()
                        },
                    )
                }
            }
        }

        if (globalQuery != null) {
            if (globalSearching) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Spacer(Modifier.height(24.dp))
                        CircularProgressIndicator(color = colors.cyan)
                        Text(strings.searchingSources, color = colors.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            } else if (globalResults.all { it.second.isEmpty() } && globalErrors.isEmpty()) {
                item {
                    Text(strings.noGlobalResults, color = colors.onSurfaceVariant, fontSize = 13.sp)
                }
            }
            globalResults.filter { it.second.isNotEmpty() }.forEach { (entry, found) ->
                item(key = "global-head-${entry.id}") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(entry.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${found.size} ${strings.results}",
                            color = colors.cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            strings.browse,
                            color = colors.cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { onBrowseSource(entry) }
                                .padding(6.dp),
                        )
                    }
                }
                items(found.chunked(3), key = { row ->
                    "global-${entry.id}-" + row.joinToString { it.url }
                }) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { book ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        val open = onOpenSourceBook
                                        if (open == null) {
                                            onBrowseSource(entry)
                                        } else {
                                            open(entry, book)
                                        }
                                    },
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                BookCoverStub(
                                    title = book.title,
                                    isLightNovel = book.mediaType.name == "LIGHT_NOVEL" ||
                                        entry.contentType.contains("novel", ignoreCase = true),
                                    coverUrl = book.coverUrl,
                                    modifier = Modifier.fillMaxWidth().height(150.dp),
                                )
                                Text(
                                    book.title,
                                    color = colors.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!book.author.isNullOrBlank()) {
                                    Text(
                                        book.author.orEmpty(),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            globalErrors.forEach { (sourceId, message) ->
                item(key = "global-error-$sourceId") {
                    val name = installedCatalog.firstOrNull { it.id == sourceId }?.name ?: sourceId
                    Text("$name: $message", color = colors.danger, fontSize = 12.sp)
                }
            }
        } else {
        if (installedCatalog.isNotEmpty()) {
            item {
                Text(strings.pinnedSources, color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                if (pinned.isEmpty()) {
                    Text(
                        strings.pinnedHint,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(pinned, key = { "pinned-${it.id}" }) { src ->
                            Column(
                                modifier = Modifier
                                    .width(64.dp)
                                    .combinedClickable(
                                        onClick = { onBrowseSource(src) },
                                        onLongClick = { onTogglePin(src.id) },
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val (sourceIcon, sourceTint) = finderSourceIcon(src, colors)
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.glassSurface.copy(alpha = 0.65f))
                                        .border(
                                            width = 1.dp,
                                            color = if (selectedSourceId == src.id) colors.cyan.copy(alpha = 0.4f) else colors.glassBorder,
                                            shape = RoundedCornerShape(16.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(sourceIcon, contentDescription = null, tint = sourceTint, modifier = Modifier.size(24.dp))
                                }
                                Text(
                                    src.name,
                                    color = colors.onSurface,
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (spotlightBooks.isNotEmpty()) {
            item {
                Text(strings.spotlightPicks, color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(spotlightBooks.take(6), key = { "spotlight-${it.id}" }) { book ->
                        Box(
                            modifier = Modifier
                                .width(288.dp)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenBook(book.id) },
                        ) {
                            BookCoverStub(
                                title = book.title,
                                isLightNovel = book.isLightNovel,
                                coverUrl = book.coverUrl,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xCC0A0E1B)),
                                        ),
                                    ),
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(book.title, color = Color(0xFFF5F7FF), fontFamily = KagiriDisplayFontFamily, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (book.isLightNovel) strings.novel else strings.manga, color = colors.cyan, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFF0A0E1B).copy(alpha = 0.8f))
                                        .border(1.dp, colors.glassBorder, CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(book.source, color = Color(0xFFF5F7FF), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(strings.sourceDirectory, color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.glassSurface.copy(alpha = 0.65f))
                        .border(1.dp, colors.glassBorder, CircleShape)
                        .clickable(onClick = onOpenExtensions)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(KagiriIcons.Extensions, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(14.dp))
                        Text(strings.extensions, color = colors.cyan, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(primaryLangs) { code ->
                    FilterPill(label = code, selected = lang == code, filledWhenSelected = true, height = 24.dp, onClick = { lang = code })
                }
                if (true) {
                    item {
                        FilterPill(
                            label = if (showMoreLangs) strings.less else "${strings.more} \u25be",
                            selected = lang in extraLangs,
                            filledWhenSelected = true,
                            height = 24.dp,
                            onClick = { showMoreLangs = !showMoreLangs },
                        )
                    }
                }
                if (showMoreLangs) {
                    items(extraLangs) { code ->
                        FilterPill(label = code, selected = lang == code, filledWhenSelected = true, height = 24.dp, onClick = { lang = code })
                    }
                }
            }
            if (selectedSourceId != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    strings.showingPinnedOnly,
                    color = colors.cyan,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (installedCatalog.isEmpty()) {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(KagiriIcons.Compass, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(40.dp))
                        Text(strings.noSourcesInstalled, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(
                            strings.noSourcesHint,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                        KagiriPrimaryButton(text = strings.extensions, onClick = onOpenExtensions)
                    }
                }
            } else if (sources.isEmpty()) {
                Text(strings.noSourcesMatch, color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 14.sp)
            } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sources.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { src ->
                    val saved = savedCounts[src.id] ?: 0
                    val (sourceIcon, sourceTint) = finderSourceIcon(src, colors)
                    KagiriGlassSurface(
                        modifier = Modifier
                            .weight(1f)
                            .height(116.dp)
                            .combinedClickable(
                                onClick = { onBrowseSource(src) },
                                onLongClick = { onTogglePin(src.id) },
                            ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(sourceTint.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(sourceIcon, contentDescription = null, tint = sourceTint, modifier = Modifier.size(16.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.onSurface.copy(alpha = 0.10f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        sourceLanguageLabel(src.language),
                                        color = colors.onSurfaceVariant,
                                        fontFamily = KagiriMonoFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Column {
                                Text(
                                    src.name,
                                    color = colors.onSurface,
                                    fontFamily = KagiriDisplayFontFamily,
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${sourceContentTypeLabel(src.contentType)} \u00b7 $saved ${strings.saved}",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
                }
            }
            }
        }
        }
    }
}

private fun finderSourceIcon(
    entry: SourceCatalogEntry,
    colors: ranarth.kagiri.ui.theme.KagiriColors,
): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    val key = "${entry.id} ${entry.name} ${entry.icon}".lowercase()
    return when {
        "local" in key || "vault" in key -> KagiriIcons.Folder to colors.cyan
        "shinigami" in key || "ghost" in key -> KagiriIcons.Ghost to Color(0xFFFFB780)
        "asura" in key || "sword" in key -> KagiriIcons.Swords to colors.indigo
        "kiryuu" in key || "flame" in key -> KagiriIcons.Flame to colors.cyan
        "chikari" in key || "sparkle" in key -> KagiriIcons.Sparkles to colors.onSurface
        "opds" in key || "rss" in key -> KagiriIcons.Rss to colors.cyan
        "syosetsu" in key || "feather" in key -> KagiriIcons.Feather to colors.onSurface
        else -> when (entry.id.hashCode().mod(6)) {
            0 -> KagiriIcons.Flame to colors.cyan
            1 -> KagiriIcons.Swords to colors.indigo
            2 -> KagiriIcons.Ghost to Color(0xFFFFB780)
            3 -> KagiriIcons.Feather to colors.onSurface
            4 -> KagiriIcons.Sparkles to colors.cyan
            else -> KagiriIcons.BookOpen to colors.indigo
        }
    }
}

@Composable
fun SettingsScreen(
    appearanceSubtitle: String,
    librarySubtitle: String,
    updatesSubtitle: String,
    readerSubtitle: String,
    trackerSubtitle: String,
    translationSubtitle: String,
    glossarySubtitle: String,
    networkSubtitle: String,
    storageSubtitle: String,
    backupSubtitle: String,
    aboutSubtitle: String,
    onOpenAppearance: () -> Unit,
    onOpenLibrarySettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenReader: () -> Unit,
    onOpenTracker: () -> Unit,
    onOpenTranslation: () -> Unit,
    onOpenGlossary: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenDataStorage: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Text(strings.settings, color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(strings.settingsSubtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
        }

        item {
            SettingsGroupHeader(strings.appGroup, strings.appGroupSubtitle)
            Spacer(Modifier.height(10.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow(strings.appearance, appearanceSubtitle, KagiriIcons.Sparkles, onOpenAppearance)
                    SettingsDivider()
                    SettingsNavRow(strings.library, librarySubtitle, KagiriIcons.Library, onOpenLibrarySettings)
                    SettingsDivider()
                    SettingsNavRow(strings.updates, updatesSubtitle, KagiriIcons.Refresh, onOpenUpdates)
                    SettingsDivider()
                    SettingsNavRow(strings.downloads, strings.queueAndHistory, KagiriIcons.Download, onOpenDownloads)
                }
            }
        }

        item {
            SettingsGroupHeader(strings.readingGroup, strings.readingGroupSubtitle)
            Spacer(Modifier.height(10.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow(strings.reader, readerSubtitle, KagiriIcons.BookOpen, onOpenReader)
                    SettingsDivider()
                    SettingsNavRow(strings.tracker, trackerSubtitle, KagiriIcons.Tracker, onOpenTracker)
                    SettingsDivider()
                    SettingsNavRow(strings.translation, translationSubtitle, KagiriIcons.Translate, onOpenTranslation)
                    SettingsDivider()
                    SettingsNavRow(strings.glossary, glossarySubtitle, KagiriIcons.Library, onOpenGlossary)
                }
            }
        }

        item {
            SettingsGroupHeader(strings.systemGroup, strings.systemGroupSubtitle)
            Spacer(Modifier.height(10.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow(strings.network, networkSubtitle, KagiriIcons.Globe, onOpenNetwork)
                    SettingsDivider()
                    SettingsNavRow(strings.dataAndStorage, storageSubtitle, KagiriIcons.Database, onOpenDataStorage)
                    SettingsDivider()
                    SettingsNavRow("Backup", backupSubtitle, KagiriIcons.Download, onOpenBackup)
                    SettingsDivider()
                    SettingsNavRow(strings.about, aboutSubtitle, KagiriIcons.Info, onOpenAbout)
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String, subtitle: String) {
    val colors = LocalKagiriColors.current
    Column(modifier = Modifier.padding(start = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.primary.copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = title, tint = colors.cyan, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(KagiriIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsDivider() {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 70.dp, end = 16.dp)
            .height(0.75.dp)
            .background(colors.glassBorder.copy(alpha = 0.6f)),
    )
}

@Composable
fun FilterPill(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    filledWhenSelected: Boolean = false,
    height: androidx.compose.ui.unit.Dp? = null,
    fontSize: androidx.compose.ui.unit.TextUnit = 12.sp,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(KagiriDimens.PillRadius)
    val contentColor = when {
        selected && filledWhenSelected -> Color(0xFFF5F7FF)
        selected -> colors.onSurface
        else -> colors.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(
                when {
                    selected && filledWhenSelected -> Brush.horizontalGradient(
                        listOf(colors.primary, colors.indigo),
                    )
                    selected -> Brush.horizontalGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.25f),
                            colors.primary.copy(alpha = 0.25f),
                        ),
                    )
                    else -> Brush.horizontalGradient(
                        listOf(
                            colors.glassSurface.copy(alpha = 0.65f),
                            colors.glassSurface.copy(alpha = 0.65f),
                        ),
                    )
                },
            )
            .border(
                1.dp,
                if (selected && !filledWhenSelected) colors.indigo else colors.glassBorder,
                shape,
            )
            .clickable(onClick = onClick)
            .then(
                if (height != null) {
                    Modifier.height(height).padding(horizontal = 12.dp)
                } else {
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = label,
                color = contentColor,
                fontSize = fontSize,
                lineHeight = (fontSize.value * 4f / 3f).sp,
                letterSpacing = 0.1.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            if (trailingIcon != null) {
                Icon(
                    trailingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

private val ChapterBadgeSlantShape = GenericShape { size, _ ->
    val slant = size.height * 5f / 14f
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - slant, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
private fun SourceChapterMetaRow(source: String, readCount: Int, chapterCount: Int) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            source,
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ChapterCountBadge(readCount = readCount, chapterCount = chapterCount)
    }
}

@Composable
private fun ChapterCountBadge(readCount: Int, chapterCount: Int) {
    if (chapterCount <= 0) return
    val colors = LocalKagiriColors.current
    Row(modifier = Modifier.background(colors.onSurface.copy(alpha = 0.14f))) {
        Box(
            modifier = Modifier
                .clip(ChapterBadgeSlantShape)
                .background(colors.primary)
                .padding(start = 6.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
        ) {
            Text(
                readCount.toString(),
                color = Color(0xFFF5F7FF),
                fontFamily = KagiriMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box(modifier = Modifier.padding(start = 2.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)) {
            Text(
                chapterCount.toString(),
                color = colors.onSurface.copy(alpha = 0.85f),
                fontFamily = KagiriMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 10.sp,
            )
        }
    }
}

@Composable
fun BookCoverStub(
    title: String,
    isLightNovel: Boolean,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    rating: Float? = null,
    cornerRadius: androidx.compose.ui.unit.Dp = 12.dp,
    showTypeBadge: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    if (isLightNovel) {
                        listOf(colors.secondaryContainer, colors.indigo)
                    } else {
                        listOf(colors.primary, Color(0xFF0E2A47))
                    },
                ),
            )
            .border(
                if (selected) 2.dp else 0.75.dp,
                if (selected) colors.cyan else colors.glassBorder,
                shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (coverUrl.isNullOrBlank()) {
            Icon(
                KagiriIcons.BookOpen,
                contentDescription = title,
                tint = Color(0xFFF5F7FF).copy(alpha = 0.85f),
                modifier = Modifier.size(28.dp),
            )
        }
        if (showTypeBadge) Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .clip(CircleShape)
                .background(Color(0x66000000))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = if (isLightNovel) "LN" else "MG",
                color = Color(0xFFF5F7FF),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) colors.primary
                        else colors.backgroundDeep.copy(alpha = 0.45f),
                    )
                    .border(
                        if (selected) 0.75.dp else 2.dp,
                        if (selected) colors.cyan.copy(alpha = 0.60f)
                        else colors.onSurface.copy(alpha = 0.75f),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        KagiriIcons.Check,
                        contentDescription = null,
                        tint = Color(0xFFF5F7FF),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        } else if (rating != null && rating > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color(0xBF0A0E1B))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        KagiriIcons.Star,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(10.dp),
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%.1f", rating),
                        color = Color(0xFFF5F7FF),
                        fontFamily = KagiriMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
fun ManageExtensionsScreen(
    installedSourceIds: Set<String>,
    onFetchCatalog: suspend () -> Result<List<SourceCatalogEntry>>,
    onInstallSource: suspend (SourceCatalogEntry) -> Result<Unit>,
    onRemoveSource: suspend (String) -> Result<Unit>,
    onBack: () -> Unit,
    installedSourceVersions: Map<String, String> = emptyMap(),
    extensionRepositories: List<String> = emptyList(),
    onAddRepository: (String) -> Result<String> = {
        Result.failure(IllegalStateException("Repositories are not available"))
    },
    onRemoveRepository: (String) -> Unit = {},
    onSideloadSource: (suspend (Uri) -> Result<SourceCatalogEntry>)? = null,
    disabledSourceIds: Set<String> = emptySet(),
    onSetSourceEnabled: (String, Boolean) -> Unit = { _, _ -> },
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("All") }
    var typeFilter by remember { mutableStateOf("All") }
    var installedFilter by remember { mutableStateOf("All") }
    var showFilters by remember { mutableStateOf(false) }
    var draftLang by remember { mutableStateOf("All") }
    var draftType by remember { mutableStateOf("All") }
    var showRepositories by remember { mutableStateOf(false) }
    var menuEntry by remember { mutableStateOf<SourceCatalogEntry?>(null) }
    var catalog by remember { mutableStateOf<List<SourceCatalogEntry>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var repositories by remember(extensionRepositories) {
        mutableStateOf(extensionRepositories)
    }
    var repositoryUrl by remember { mutableStateOf("") }
    var checkingUpdates by remember { mutableStateOf(false) }

    fun loadCatalog() {
        loadError = null
        scope.launch {
            onFetchCatalog()
                .onSuccess { catalog = it }
                .onFailure { error ->
                    catalog = null
                    loadError = error.message ?: "Could not load the extension repository."
                }
        }
    }

    fun checkUpdates() {
        if (checkingUpdates) return
        checkingUpdates = true
        actionError = null
        actionMessage = null
        scope.launch {
            onFetchCatalog()
                .onSuccess { fresh ->
                    catalog = fresh
                    loadError = null
                    val updates = fresh.count { entry ->
                        val installedVersion = installedSourceVersions[entry.id]
                        entry.id in installedSourceIds &&
                            !installedVersion.isNullOrBlank() &&
                            entry.version.isNotBlank() &&
                            entry.version != installedVersion
                    }
                    actionMessage = if (updates == 0) {
                        "All installed extensions are up to date."
                    } else {
                        "$updates extension update(s) available."
                    }
                }
                .onFailure { error ->
                    actionError = error.message
                        ?: "Could not check for extension updates."
                }
            checkingUpdates = false
        }
    }

    fun install(entry: SourceCatalogEntry, update: Boolean) {
        if (entry.id in busyIds) return
        busyIds = busyIds + entry.id
        actionError = null
        actionMessage = null
        scope.launch {
            onInstallSource(entry)
                .onSuccess {
                    if (update) {
                        actionMessage = "Updated ${entry.name} to ${entry.version}."
                        loadCatalog()
                    }
                }
                .onFailure { error ->
                    actionError = error.message
                        ?: if (update) {
                            "Could not update ${entry.name}."
                        } else {
                            "Could not install ${entry.name}."
                        }
                }
            busyIds = busyIds - entry.id
        }
    }

    fun remove(entry: SourceCatalogEntry) {
        if (entry.id in busyIds) return
        busyIds = busyIds + entry.id
        actionError = null
        actionMessage = null
        scope.launch {
            onRemoveSource(entry.id)
                .onFailure { error ->
                    actionError = error.message ?: "Could not remove ${entry.name}."
                }
            busyIds = busyIds - entry.id
        }
    }

    val sideloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val sideload = onSideloadSource
        if (uri != null && sideload != null) {
            actionError = null
            actionMessage = null
            scope.launch {
                sideload(uri)
                    .onSuccess { entry ->
                        actionMessage = "Installed ${entry.name} from file."
                        loadCatalog()
                    }
                    .onFailure { error ->
                        actionError = error.message ?: "Could not install the .lua file."
                    }
            }
        }
    }

    LaunchedEffect(Unit) { loadCatalog() }

    fun updateAvailable(entry: SourceCatalogEntry): Boolean {
        val installedVersion = installedSourceVersions[entry.id]
        return entry.id in installedSourceIds &&
            !installedVersion.isNullOrBlank() &&
            entry.version.isNotBlank() &&
            entry.version != installedVersion
    }

    val allEntries = catalog ?: emptyList()
    val visibleBase = allEntries.filter { entry ->
        (lang == "All" || sourceLanguageLabel(entry.language) == lang) &&
            (typeFilter == "All" || extensionTypeLabel(entry.contentType) == typeFilter) &&
            (query.isBlank() || entry.name.contains(query, ignoreCase = true))
    }
    val installedEntries = visibleBase.filter { entry ->
        entry.id in installedSourceIds && when (installedFilter) {
            "Enabled" -> entry.id !in disabledSourceIds
            "Disabled" -> entry.id in disabledSourceIds
            "Has updates" -> updateAvailable(entry)
            else -> true
        }
    }
    val repositoryEntries = visibleBase.filter { it.id !in installedSourceIds }
    val installedTotal = allEntries.count { it.id in installedSourceIds }
        .takeIf { catalog != null } ?: installedSourceIds.size
    val repositoryTotal = allEntries.count { it.id !in installedSourceIds }
    val filtersActive = lang != "All" || typeFilter != "All"

    Column(modifier = Modifier.fillMaxSize()) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(0.dp),
            contentPadding = PaddingValues(0.dp),
            borderWidth = 0.dp,
            blurRadius = 24.dp,
            tintAlpha = 0.30f,
            frostingAlphaFactor = 0.18f,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = KagiriDimens.PageMargin)
                .padding(top = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = (-6).dp)
                        .size(36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        KagiriIcons.ArrowBack,
                        contentDescription = strings.back,
                        tint = colors.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        strings.manageExtensions,
                        color = colors.onSurface,
                        fontFamily = KagiriDisplayFontFamily,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        strings.repositoryAndPlugins,
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(colors.glassSurface.copy(alpha = 0.65f))
                        .border(
                            0.75.dp,
                            colors.onSurface.copy(alpha = 0.10f),
                            RoundedCornerShape(percent = 50),
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        KagiriIcons.Search,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                strings.searchExtensions,
                                color = colors.onSurfaceVariant.copy(alpha = 0.80f),
                                fontSize = 13.5.sp,
                                lineHeight = 17.sp,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = colors.onSurface,
                                fontSize = 13.5.sp,
                                lineHeight = 17.sp,
                            ),
                            cursorBrush = SolidColor(colors.cyan),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                ExtensionHeaderButton(
                    icon = KagiriIcons.SlidersHorizontal,
                    description = strings.filters,
                    active = filtersActive,
                    onClick = {
                        draftLang = lang
                        draftType = typeFilter
                        showFilters = true
                    },
                )
                ExtensionHeaderButton(
                    icon = KagiriIcons.Refresh,
                    description = "Check updates",
                    active = checkingUpdates,
                    onClick = { checkUpdates() },
                )
            }
        }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = KagiriDimens.PageMargin,
                end = KagiriDimens.PageMargin,
                top = 4.dp,
                bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExtensionActionPill(
                        label = strings.repository,
                        icon = KagiriIcons.Code,
                        selected = showRepositories,
                        modifier = Modifier.weight(1f),
                        onClick = { showRepositories = !showRepositories },
                    )
                    ExtensionActionPill(
                        label = "Add extension",
                        icon = KagiriIcons.Plus,
                        selected = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (onSideloadSource != null) {
                                sideloadLauncher.launch(arrayOf("*/*"))
                            } else {
                                actionError = "Sideloading .lua files is not available."
                            }
                        },
                    )
                }
            }

            if (showRepositories) {
                item {
                    KagiriGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(14.dp),
                        tintAlpha = 0.65f,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Extension repositories",
                                    color = colors.onSurface,
                                    fontFamily = KagiriDisplayFontFamily,
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "Add a repository index.yaml URL, or a base URL containing one.",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(colors.glassSurface.copy(alpha = 0.65f))
                                    .border(
                                        0.75.dp,
                                        colors.onSurface.copy(alpha = 0.10f),
                                        RoundedCornerShape(percent = 50),
                                    )
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (repositoryUrl.isEmpty()) {
                                        Text(
                                            "https://example.com/sources",
                                            color = colors.onSurfaceVariant.copy(alpha = 0.80f),
                                            fontSize = 13.5.sp,
                                            lineHeight = 17.sp,
                                            maxLines = 1,
                                        )
                                    }
                                    BasicTextField(
                                        value = repositoryUrl,
                                        onValueChange = { repositoryUrl = it },
                                        singleLine = true,
                                        textStyle = androidx.compose.ui.text.TextStyle(
                                            color = colors.onSurface,
                                            fontSize = 13.5.sp,
                                            lineHeight = 17.sp,
                                        ),
                                        cursorBrush = SolidColor(colors.cyan),
                                        keyboardOptions = KeyboardOptions(
                                            imeAction = ImeAction.Done,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            ExtensionFilterChip(
                                label = "Add repository",
                                selected = true,
                                onClick = {
                                    actionError = null
                                    actionMessage = null
                                    onAddRepository(repositoryUrl)
                                        .onSuccess { added ->
                                            if (added !in repositories) {
                                                repositories = repositories + added
                                            }
                                            repositoryUrl = ""
                                            actionMessage = "Repository added."
                                            loadCatalog()
                                        }
                                        .onFailure { error ->
                                            actionError = error.message
                                                ?: "Could not add the repository."
                                        }
                                },
                            )
                            repositories.forEach { repository ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        repository,
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ExtensionFilterChip(
                                        label = strings.remove,
                                        selected = false,
                                        onClick = {
                                            onRemoveRepository(repository)
                                            repositories = repositories - repository
                                            loadCatalog()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (actionError != null || actionMessage != null) {
                item {
                    Text(
                        actionError ?: actionMessage.orEmpty(),
                        color = if (actionError != null) colors.danger else colors.success,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            when {
                catalog == null && loadError == null -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Spacer(Modifier.height(24.dp))
                            CircularProgressIndicator(color = colors.cyan)
                            Text(
                                strings.loadingExtensions,
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
                loadError != null -> {
                    item {
                        KagiriGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(14.dp),
                            tintAlpha = 0.65f,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    strings.couldNotLoadExtensions,
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    loadError.orEmpty(),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                )
                                KagiriPrimaryButton(
                                    text = strings.retry,
                                    onClick = { loadCatalog() },
                                )
                            }
                        }
                    }
                }
                else -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "${strings.installed} ($installedTotal)",
                                color = colors.onSurface,
                                fontFamily = KagiriDisplayFontFamily,
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                            KagiriGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(0.dp),
                                tintAlpha = 0.65f,
                            ) {
                                Column {
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            start = 14.dp,
                                            end = 14.dp,
                                            top = 14.dp,
                                            bottom = 12.dp,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        items(
                                            listOf("All", "Enabled", "Disabled", "Has updates"),
                                        ) { label ->
                                            ExtensionFilterChip(
                                                label = label,
                                                selected = installedFilter == label,
                                                onClick = { installedFilter = label },
                                            )
                                        }
                                    }
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(0.75.dp)
                                            .background(colors.onSurface.copy(alpha = 0.06f)),
                                    )
                                    if (installedEntries.isEmpty()) {
                                        Text(
                                            strings.noExtensionsMatch,
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            modifier = Modifier.padding(14.dp),
                                        )
                                    } else {
                                        installedEntries.forEachIndexed { index, entry ->
                                            ExtensionRow(
                                                entry = entry,
                                                trailing = {
                                                    Row(
                                                        horizontalArrangement =
                                                            Arrangement.spacedBy(8.dp),
                                                        verticalAlignment =
                                                            Alignment.CenterVertically,
                                                    ) {
                                                        ExtensionSwitch(
                                                            enabled =
                                                                entry.id !in disabledSourceIds,
                                                            onClick = {
                                                                onSetSourceEnabled(
                                                                    entry.id,
                                                                    entry.id in disabledSourceIds,
                                                                )
                                                            },
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .clickable {
                                                                    menuEntry = entry
                                                                },
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Icon(
                                                                KagiriIcons.MoreVertical,
                                                                contentDescription =
                                                                    "More options for ${entry.name}",
                                                                tint = colors.onSurfaceVariant,
                                                                modifier = Modifier.size(16.dp),
                                                            )
                                                        }
                                                    }
                                                },
                                            )
                                            if (index != installedEntries.lastIndex) {
                                                ExtensionDivider()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "${strings.repository} ($repositoryTotal)",
                                color = colors.onSurface,
                                fontFamily = KagiriDisplayFontFamily,
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                            KagiriGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(0.dp),
                                tintAlpha = 0.65f,
                            ) {
                                Column {
                                    if (repositoryEntries.isEmpty()) {
                                        Text(
                                            if (allEntries.isEmpty()) {
                                                strings.noExtensionsAvailable
                                            } else {
                                                strings.noExtensionsMatch
                                            },
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            modifier = Modifier.padding(14.dp),
                                        )
                                    } else {
                                        repositoryEntries.forEachIndexed { index, entry ->
                                            val busy = entry.id in busyIds
                                            ExtensionRow(
                                                entry = entry,
                                                trailing = {
                                                    ExtensionInstallPill(
                                                        label = if (busy) {
                                                            strings.working
                                                        } else {
                                                            strings.install
                                                        },
                                                        enabled = !busy,
                                                        onClick = { install(entry, false) },
                                                    )
                                                },
                                            )
                                            if (index != repositoryEntries.lastIndex) {
                                                ExtensionDivider()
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
    }

    menuEntry?.let { entry ->
        KagiriGlassDialogOverlay(onDismiss = { menuEntry = null }) {
            KagiriGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp),
                tintAlpha = 0.65f,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        entry.name,
                        color = colors.onSurface,
                        fontFamily = KagiriDisplayFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (updateAvailable(entry)) {
                        ExtensionMenuAction("Update to ${entry.version}") {
                            menuEntry = null
                            install(entry, true)
                        }
                    }
                    ExtensionMenuAction(
                        if (entry.id in disabledSourceIds) "Enable" else "Disable",
                    ) {
                        onSetSourceEnabled(entry.id, entry.id in disabledSourceIds)
                        menuEntry = null
                    }
                    ExtensionMenuAction(strings.remove, danger = true) {
                        menuEntry = null
                        remove(entry)
                    }
                    ExtensionMenuAction(strings.close) { menuEntry = null }
                }
            }
        }
    }

    if (showFilters) {
        KagiriGlassBottomSheetOverlay(
            onDismiss = { showFilters = false },
            bottomPadding = 14.dp,
            cornerRadius = 26.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        strings.filters,
                        color = colors.onSurface,
                        fontFamily = KagiriDisplayFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    ExtensionFilterChip(
                        label = "Reset",
                        selected = false,
                        compact = true,
                        onClick = {
                            draftLang = "All"
                            draftType = "All"
                        },
                    )
                }
                Text(
                    "Type and language for the list. The query stays in the search field above.",
                    color = colors.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.offset(y = (-6).dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        strings.typeLabel.uppercase(),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Novels", "Manga", "Video").forEach { label ->
                            ExtensionFilterChip(
                                label = label,
                                selected = draftType == label,
                                onClick = {
                                    draftType = if (draftType == label) "All" else label
                                },
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        strings.languageLabel.uppercase(),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    val languages = (
                        listOf("All") +
                            allEntries.map { sourceLanguageLabel(it.language) } +
                            listOf("AR", "EN", "ES", "FR", "ID", "JP", "KR", "MTL", "RU", "CN")
                        ).filter { it.isNotBlank() }.distinct()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        languages.forEach { code ->
                            ExtensionFilterChip(
                                label = code,
                                selected = draftLang == code,
                                compact = true,
                                onClick = { draftLang = code },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(colors.onSurface.copy(alpha = 0.07f))
                            .border(
                                0.75.dp,
                                colors.onSurface.copy(alpha = 0.20f),
                                RoundedCornerShape(percent = 50),
                            )
                            .clickable { showFilters = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            strings.close,
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(colors.secondaryContainer, colors.primary),
                                ),
                            )
                            .clickable {
                                lang = draftLang
                                typeFilter = draftType
                                showFilters = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Apply",
                            color = Color(0xFFF5F7FF),
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

private fun extensionTypeLabel(contentType: String): String {
    val normalized = contentType.trim().lowercase()
    return when {
        normalized.contains("video") -> "Video"
        normalized.contains("novel") -> "Novels"
        else -> "Manga"
    }
}

@Composable
private fun ExtensionHeaderButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (active) colors.cyan.copy(alpha = 0.15f)
                else colors.glassSurface.copy(alpha = 0.65f),
            )
            .border(
                0.75.dp,
                if (active) colors.cyan.copy(alpha = 0.60f)
                else colors.onSurface.copy(alpha = 0.10f),
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) colors.cyan else colors.onSurface,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ExtensionActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (selected) colors.cyan.copy(alpha = 0.15f)
                else colors.glassSurface.copy(alpha = 0.65f),
            )
            .border(
                0.75.dp,
                if (selected) colors.cyan.copy(alpha = 0.45f)
                else colors.onSurface.copy(alpha = 0.10f),
                RoundedCornerShape(percent = 50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            color = colors.onSurface,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExtensionFilterChip(
    label: String,
    selected: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (selected) {
                    Brush.horizontalGradient(
                        listOf(colors.secondaryContainer, colors.primary),
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            colors.onSurface.copy(alpha = 0.07f),
                            colors.onSurface.copy(alpha = 0.07f),
                        ),
                    )
                },
            )
            .border(
                0.75.dp,
                if (selected) Color.Transparent else colors.onSurface.copy(alpha = 0.15f),
                RoundedCornerShape(percent = 50),
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = if (compact) 4.dp else 6.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExtensionRow(
    entry: SourceCatalogEntry,
    trailing: @Composable () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.linearGradient(
                        listOf(colors.secondaryContainer, colors.primary),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                entry.name.take(1).uppercase(),
                color = Color(0xFFF5F7FF),
                fontFamily = KagiriDisplayFontFamily,
                fontSize = 16.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.name,
                color = colors.onSurface,
                fontFamily = KagiriDisplayFontFamily,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(
                    sourceLanguageLabel(entry.language),
                    sourceVersionLabel(entry.version),
                    extensionTypeLabel(entry.contentType),
                ).filter { it.isNotBlank() }.joinToString(" · "),
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
private fun ExtensionDivider() {
    val colors = LocalKagiriColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 64.dp, end = 16.dp)
            .height(0.75.dp)
            .background(colors.onSurface.copy(alpha = 0.06f)),
    )
}

@Composable
private fun ExtensionSwitch(enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(colors.cyan, colors.indigo))
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            colors.onSurface.copy(alpha = 0.15f),
                            colors.onSurface.copy(alpha = 0.15f),
                        ),
                    )
                },
            )
            .clickable(onClick = onClick)
            .padding(2.dp),
        contentAlignment = if (enabled) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(colors.onSurface),
        )
    }
}

@Composable
private fun ExtensionInstallPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(colors.cyan.copy(alpha = 0.10f))
            .border(
                0.75.dp,
                colors.cyan.copy(alpha = 0.35f),
                RoundedCornerShape(percent = 50),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = colors.cyan.copy(alpha = if (enabled) 1f else 0.55f),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ExtensionMenuAction(
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Text(
        label,
        color = if (danger) colors.danger else colors.onSurface,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
    )
}

@Composable
fun SourceBrowseScreen(
    entry: SourceCatalogEntry,
    onBrowse: suspend (Int) -> Result<PagedResult<SourceBook>>,
    onSearch: suspend (String, Int) -> Result<PagedResult<SourceBook>>,
    onOpenSourceBook: (SourceBook) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var books by remember { mutableStateOf<List<SourceBook>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var hasNext by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(targetPage: Int, searchQuery: String) {
        loading = true
        error = null
        scope.launch {
            val result = if (searchQuery.isBlank()) {
                onBrowse(targetPage)
            } else {
                onSearch(searchQuery, targetPage)
            }
            result.onSuccess { paged ->
                books = if (targetPage == 1) {
                    paged.items
                } else {
                    (books + paged.items).distinctBy { it.url }
                }
                page = targetPage
                hasNext = paged.hasNextPage
            }.onFailure { failure ->
                error = failure.message ?: "${strings.couldNotLoad} ${entry.name}"
            }
            loading = false
        }
    }

    LaunchedEffect(entry.id) { load(1, "") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 40.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    Icon(
                        KagiriIcons.ArrowBack,
                        contentDescription = strings.back,
                        tint = colors.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text(
                        entry.name,
                        color = colors.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        listOf(
                            sourceLanguageLabel(entry.language),
                            sourceContentTypeLabel(entry.contentType),
                            sourceVersionLabel(entry.version),
                        ).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        "${strings.search} ${entry.name}...",
                        color = colors.onSurfaceVariant,
                    )
                },
                leadingIcon = {
                    Icon(
                        KagiriIcons.Search,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                trailingIcon = {
                    Text(
                        strings.search,
                        color = colors.cyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { load(1, query.trim()) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.cyan.copy(alpha = 0.6f),
                    unfocusedBorderColor = colors.glassBorder,
                    focusedTextColor = colors.onSurface,
                    unfocusedTextColor = colors.onSurface,
                    focusedContainerColor = colors.glassSurface,
                    unfocusedContainerColor = colors.glassSurface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    error.orEmpty(),
                    color = colors.danger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                KagiriPrimaryButton(
                    text = strings.retry,
                    onClick = { load(1, query.trim()) },
                )
            }
        }

        if (loading && books.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Spacer(Modifier.height(24.dp))
                    CircularProgressIndicator(color = colors.cyan)
                    Text(strings.loading, color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        } else if (!loading && books.isEmpty() && error == null) {
            item {
                Text(
                    "${strings.noTitlesReturned} ${entry.name}.",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }

        items(books.chunked(3), key = { row -> row.joinToString { it.url } }) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { book ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenSourceBook(book) },
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BookCoverStub(
                            title = book.title,
                            isLightNovel = entry.contentType.contains("novel", ignoreCase = true),
                            coverUrl = book.coverUrl,
                            modifier = Modifier.fillMaxWidth().height(150.dp),
                        )
                        Text(
                            book.title,
                            color = colors.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        if (hasNext && !loading) {
            item {
                KagiriPrimaryButton(
                    text = strings.loadMore,
                    onClick = { load(page + 1, query.trim()) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
