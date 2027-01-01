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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import ranarth.kagiri.data.ReadingStats
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.theme.KagiriDimens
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
) {
    val colors = LocalKagiriColors.current
    var showGoalSheet by remember { mutableStateOf(false) }
    val history = remember(books) {
        books.filter { it.lastReadAt > 0L }.sortedByDescending { it.lastReadAt }
    }
    val continueBook = history.firstOrNull()
    val updates = remember(books) {
        books.flatMap { book ->
            book.chapters
                .filter { it.releaseDateMillis != null }
                .map { chapter -> book to chapter }
        }.sortedByDescending { it.second.releaseDateMillis ?: 0L }.take(30)
    }
    val updateGroups = remember(updates) {
        updates.groupBy { (book, chapter) -> book.source to dayGroupLabel(chapter.releaseDateMillis ?: 0L) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 152.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Brush.linearGradient(listOf(colors.indigo, colors.cyan))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("K", color = Color(0xFF0A0E1B), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                }
                Text("Kagiri", color = colors.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Text("Reading Activity", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            ReadingActivityCard(stats = stats, onClick = { showGoalSheet = true })
        }

        item {
            Text("Continue Reading", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (continueBook == null) {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(KagiriIcons.BookOpen, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(36.dp))
                        Text("No books yet", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(
                            "Find a title in Finder or import local books from Library.",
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
                            modifier = Modifier.width(56.dp).height(80.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(continueBook.title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (chapter != null) "${chapter.number} \u00b7 $percent% complete" else "$percent% complete",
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
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text("Resume \u2192", color = Color(0xFFF5F7FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            Text("Recent History", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (history.isEmpty()) {
                Text("Books you open will appear here.", color = colors.onSurfaceVariant, fontSize = 12.sp)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(history.take(10), key = { "history-${it.id}" }) { book ->
                        val readCount = book.chapters.count { it.isRead }
                        Column(
                            modifier = Modifier
                                .width(108.dp)
                                .clickable { onOpenBook(book.id) },
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            BookCoverStub(
                                title = book.title,
                                isLightNovel = book.isLightNovel,
                                modifier = Modifier.fillMaxWidth().height(if (columns >= 4) 116.dp else if (columns == 3) 140.dp else 172.dp),
                            )
                            Text(book.title, color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(book.source, color = colors.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                                if (book.chapters.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(colors.primary)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text("$readCount", color = Color(0xFFF5F7FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text("${book.chapters.size}", color = colors.onSurfaceVariant, fontSize = 10.sp)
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
                Text("Updates", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Icon(KagiriIcons.Refresh, contentDescription = "Updates", tint = colors.cyan, modifier = Modifier.size(18.dp))
            }
            if (updateGroups.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("New chapters from your library will appear here.", color = colors.onSurfaceVariant, fontSize = 12.sp)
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
                                Text("${entries.size} new", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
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
                                    modifier = Modifier.width(42.dp).height(60.dp),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(book.title, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${chapter.number} \u00b7 ${relativeTimeLabel(chapter.releaseDateMillis ?: 0L)}",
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
    val diff = stats.todayMinutes - stats.yesterdayMinutes
    val week = (stats.weekMinutes + List(7) { 0 }).take(7)
    val maxMinutes = (week.maxOrNull() ?: 0).coerceAtLeast(stats.goalMinutes).coerceAtLeast(1)
    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val ringFraction = if (stats.goalMinutes > 0) {
        (stats.todayMinutes.toFloat() / stats.goalMinutes).coerceIn(0f, 1f)
    } else {
        0f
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
                    Text("${stats.todayMinutes} min", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Goal: ${stats.goalMinutes}m", color = colors.onSurfaceVariant, fontSize = 10.sp)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Target: ${stats.goalMinutes}m", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = when {
                        diff > 0 -> "+${diff}m vs yesterday"
                        diff < 0 -> "${diff}m vs yesterday"
                        else -> "Same as yesterday"
                    },
                    color = if (diff < 0) colors.warning else colors.success,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when (stats.chaptersReadToday) {
                        0 -> "No chapters read today"
                        1 -> "1 chapter read today"
                        else -> "${stats.chaptersReadToday} chapters read today"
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
    var goal by remember { mutableIntStateOf(initialGoal.coerceIn(5, 240)) }
    var reminder by remember { mutableStateOf(reminderEnabled) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.backgroundMid,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("DAILY READING GOAL", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                "Set your daily reading target to keep your streak and progress ring on track",
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
            )
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    GoalStepButton(icon = KagiriIcons.Minus, description = "Decrease goal") {
                        goal = (goal - 5).coerceAtLeast(5)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$goal min", color = colors.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Text("per day \u00b7 ~${goal * 7} min / week", color = colors.cyan, fontSize = 11.sp)
                    }
                    GoalStepButton(icon = KagiriIcons.Plus, description = "Increase goal") {
                        goal = (goal + 5).coerceAtMost(240)
                    }
                }
            }
            Text("Quick presets", color = colors.onSurfaceVariant, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60).forEach { preset ->
                    FilterPill(label = "${preset}m", selected = goal == preset, onClick = { goal = preset })
                }
            }
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(KagiriIcons.Bell, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily reminder", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "%02d:%02d \u00b7 Evening nudge".format(reminderHour, reminderMinute),
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                    }
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.glassSurface)
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Close", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary)))
                        .border(0.75.dp, colors.activeBorder, RoundedCornerShape(16.dp))
                        .clickable { onSave(goal, reminder) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Save goal", color = Color(0xFFF5F7FF), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.glassSurface)
            .border(0.75.dp, colors.glassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = colors.onSurface, modifier = Modifier.size(20.dp))
    }
}

private fun continueChapterOf(book: SampleBookUi): SampleChapterUi? =
    book.chapters.firstOrNull { it.dbId != 0L && it.dbId == book.lastChapterId }
        ?: book.chapters.firstOrNull { !it.isRead }
        ?: book.chapters.lastOrNull()

private fun relativeTimeLabel(millis: Long): String {
    if (millis <= 0L) return ""
    val minutes = (System.currentTimeMillis() - millis) / 60_000L
    return when {
        minutes < 1L -> "just now"
        minutes < 60L -> "${minutes}m ago"
        minutes < 60L * 24L -> "${minutes / 60L}h ago"
        minutes < 60L * 24L * 7L -> "${minutes / (60L * 24L)}d ago"
        else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
    }
}

private fun dayGroupLabel(millis: Long): String {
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
        today -> "Today"
        today - 86_400_000L -> "Yesterday"
        else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
    }
}

@Composable
fun LibraryScreen(
    books: List<SampleBookUi>,
    columns: Int = 3,
    viewMode: String = "grid",
    onOpenBook: (String) -> Unit,
    onImportBooks: (List<Uri>) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onImportBooks(uris)
    }

    val filtered = remember(books, query, filter) {
        books.filter { book ->
            val matchesQuery = query.isBlank() ||
                book.title.contains(query, ignoreCase = true) ||
                book.author.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                "Reading" -> !book.isCompleted
                "Completed" -> book.isCompleted
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = KagiriDimens.PageMargin),
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Library", color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search library", color = colors.onSurfaceVariant) },
            leadingIcon = { Icon(KagiriIcons.Search, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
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

        Spacer(Modifier.height(10.dp))

        LazyRow(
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
                    label = "$item ($count)",
                    selected = filter == item,
                    onClick = { filter = item },
                )
            }
            item {
                FilterPill(
                    label = "Import local books",
                    selected = false,
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                )
            }
        }

        Spacer(Modifier.height(14.dp))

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
                        if (books.isEmpty()) "Your library is empty" else "No matching books",
                        color = colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        if (books.isEmpty()) {
                            "Add a title from Finder or import local books to start reading."
                        } else {
                            "Try a different search or filter."
                        },
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else if (viewMode == "list") {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 152.dp),
            ) {
                items(filtered, key = { it.id }) { book ->
                    KagiriGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenBook(book.id) },
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BookCoverStub(
                                title = book.title,
                                isLightNovel = book.isLightNovel,
                                modifier = Modifier.width(46.dp).height(64.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(book.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${book.source} \u00b7 ${book.status}", color = colors.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                            }
                            Icon(KagiriIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns.coerceIn(2, 4)),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 152.dp),
            ) {
                items(filtered, key = { it.id }) { book ->
                    KagiriGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenBook(book.id) },
                        contentPadding = PaddingValues(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookCoverStub(
                                title = book.title,
                                isLightNovel = book.isLightNovel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (columns >= 4) 116.dp else if (columns == 3) 140.dp else 172.dp),
                            )
                            Text(book.title, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${book.source} · ${book.status}", color = colors.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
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
) {
    val colors = LocalKagiriColors.current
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 152.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Finder", color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Find manga, novels, or sources...", color = colors.onSurfaceVariant) },
                leadingIcon = { Icon(KagiriIcons.Search, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    Icon(
                        KagiriIcons.Link,
                        contentDescription = "Manage Extensions",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onOpenExtensions),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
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
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.glassSurface)
                    .border(0.75.dp, colors.glassBorder, RoundedCornerShape(24.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("All", "Manga", "Novel").forEach { label ->
                    val selected = type == label
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(listOf(colors.indigo, colors.primary))
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                },
                            )
                            .clickable { type = label }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = if (selected) Color(0xFFF5F7FF) else colors.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (installedCatalog.isNotEmpty()) {
            item {
                Text("Pinned Sources", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                if (pinned.isEmpty()) {
                    Text(
                        "Long-press a source in the directory to pin it here.",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(pinned, key = { "pinned-${it.id}" }) { src ->
                            Column(
                                modifier = Modifier
                                    .width(62.dp)
                                    .clickable {
                                        selectedSourceId = if (selectedSourceId == src.id) null else src.id
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.linearGradient(listOf(colors.secondaryContainer, colors.primary)))
                                        .border(
                                            width = if (selectedSourceId == src.id) 1.5.dp else 0.75.dp,
                                            color = if (selectedSourceId == src.id) colors.cyan else colors.glassBorder,
                                            shape = RoundedCornerShape(16.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(src.name.take(1), color = Color(0xFFF5F7FF), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    src.name,
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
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
                Text("Spotlight Picks", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(spotlightBooks.take(6), key = { "spotlight-${it.id}" }) { book ->
                        Box(
                            modifier = Modifier
                                .width(272.dp)
                                .height(156.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenBook(book.id) },
                        ) {
                            BookCoverStub(
                                title = book.title,
                                isLightNovel = book.isLightNovel,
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
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(book.title, color = Color(0xFFF5F7FF), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (book.isLightNovel) "Novel" else "Manga", color = colors.cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0x66000000))
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(book.source, color = Color(0xFFF5F7FF), fontSize = 10.sp)
                                    }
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
                Text("Source Directory", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.secondaryContainer)
                        .border(0.75.dp, colors.activeBorder, CircleShape)
                        .clickable(onClick = onOpenExtensions)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(KagiriIcons.Extensions, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(14.dp))
                        Text("Extensions", color = colors.cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(primaryLangs) { code ->
                    FilterPill(label = code, selected = lang == code, onClick = { lang = code })
                }
                if (extraLangs.isNotEmpty()) {
                    item {
                        FilterPill(
                            label = if (showMoreLangs) "Less" else "More \u25be",
                            selected = lang in extraLangs,
                            onClick = { showMoreLangs = !showMoreLangs },
                        )
                    }
                }
                if (showMoreLangs) {
                    items(extraLangs) { code ->
                        FilterPill(label = code, selected = lang == code, onClick = { lang = code })
                    }
                }
            }
            if (selectedSourceId != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Showing pinned source only. Tap it again to clear.",
                    color = colors.cyan,
                    fontSize = 11.sp,
                )
            }
        }

        if (installedCatalog.isEmpty()) {
            item {
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(KagiriIcons.Compass, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(40.dp))
                        Text("No sources installed", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(
                            "Install a source from Extensions to start browsing manga and novels.",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                        KagiriPrimaryButton(text = "Extensions", onClick = onOpenExtensions)
                    }
                }
            }
        } else if (sources.isEmpty()) {
            item {
                Text("No installed sources match these filters.", color = colors.onSurfaceVariant, fontSize = 12.sp)
            }
        }

        items(sources.chunked(2), key = { row -> row.joinToString { it.id } }) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { src ->
                    val saved = savedCounts[src.id] ?: 0
                    KagiriGlassSurface(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                onClick = {
                                    selectedSourceId = if (selectedSourceId == src.id) null else src.id
                                },
                                onLongClick = { onTogglePin(src.id) },
                            ),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Brush.linearGradient(listOf(colors.secondaryContainer, colors.primary))),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(src.name.take(1), color = Color(0xFFF5F7FF), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.glassSurface)
                                        .border(0.75.dp, colors.glassBorder, CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(sourceLanguageLabel(src.language), color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(src.name, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${sourceContentTypeLabel(src.contentType)} \u00b7 $saved saved",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                            if (src.id in pinnedSourceIds) {
                                Text("Pinned", color = colors.cyan, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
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
    onOpenAbout: () -> Unit,
) {
    val colors = LocalKagiriColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 152.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Text("Settings", color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Reading, appearance and data", color = colors.onSurfaceVariant, fontSize = 12.sp)
        }

        item {
            SettingsGroupHeader("App", "Look, library and updates")
            Spacer(Modifier.height(10.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow("Appearance", appearanceSubtitle, KagiriIcons.Sparkles, onOpenAppearance)
                    SettingsDivider()
                    SettingsNavRow("Library", librarySubtitle, KagiriIcons.Library, onOpenLibrarySettings)
                    SettingsDivider()
                    SettingsNavRow("Updates", updatesSubtitle, KagiriIcons.Refresh, onOpenUpdates)
                    SettingsDivider()
                    SettingsNavRow("Downloads", "Queue and history", KagiriIcons.Download, onOpenDownloads)
                }
            }
        }

        item {
            SettingsGroupHeader("Reading", "Reader, tracker and translation")
            Spacer(Modifier.height(10.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow("Reader", readerSubtitle, KagiriIcons.BookOpen, onOpenReader)
                    SettingsDivider()
                    SettingsNavRow("Tracker", trackerSubtitle, KagiriIcons.Tracker, onOpenTracker)
                    SettingsDivider()
                    SettingsNavRow("Translation", translationSubtitle, KagiriIcons.Translate, onOpenTranslation)
                    SettingsDivider()
                    SettingsNavRow("Glossary", glossarySubtitle, KagiriIcons.Library, onOpenGlossary)
                }
            }
        }

        item {
            SettingsGroupHeader("System", "Network, storage and about")
            Spacer(Modifier.height(10.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow("Network", networkSubtitle, KagiriIcons.Globe, onOpenNetwork)
                    SettingsDivider()
                    SettingsNavRow("Data and storage", storageSubtitle, KagiriIcons.Database, onOpenDataStorage)
                    SettingsDivider()
                    SettingsNavRow("About", aboutSubtitle, KagiriIcons.Info, onOpenAbout)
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
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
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
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(KagiriDimens.PillRadius)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) {
                    Brush.horizontalGradient(listOf(colors.secondaryContainer, colors.primary))
                } else {
                    Brush.horizontalGradient(listOf(colors.glassSurface, colors.glassSurface))
                },
            )
            .border(1.dp, if (selected) colors.activeBorder else colors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFFF5F7FF) else colors.onSurface,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
fun BookCoverStub(
    title: String,
    isLightNovel: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(14.dp)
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
            .border(0.75.dp, colors.glassBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            KagiriIcons.BookOpen,
            contentDescription = title,
            tint = Color(0xFFF5F7FF).copy(alpha = 0.85f),
            modifier = Modifier.size(28.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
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
    }
}

@Composable
fun ManageExtensionsScreen(
    installedSourceIds: Set<String>,
    onFetchCatalog: suspend () -> Result<List<SourceCatalogEntry>>,
    onInstallSource: suspend (SourceCatalogEntry) -> Result<Unit>,
    onRemoveSource: suspend (String) -> Result<Unit>,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("All") }
    var catalog by remember { mutableStateOf<List<SourceCatalogEntry>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }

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

    LaunchedEffect(Unit) { loadCatalog() }

    val visible = (catalog ?: emptyList()).filter { entry ->
        (lang == "All" || sourceLanguageLabel(entry.language) == lang) &&
            (query.isBlank() || entry.name.contains(query, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    Icon(KagiriIcons.ArrowBack, contentDescription = "Back", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("Manage Extensions", color = colors.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Repository and plugins", color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search extensions", color = colors.onSurfaceVariant) },
                leadingIcon = { Icon(KagiriIcons.Search, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp)) },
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
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "ID", "EN").forEach { code ->
                    FilterPill(label = code, selected = lang == code, onClick = { lang = code })
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (catalog == null) {
                    "Installed (${installedSourceIds.size})"
                } else {
                    "Installed (${installedSourceIds.size}) \u00b7 Repository (${catalog?.size ?: 0})"
                },
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
            )
            if (actionError != null) {
                Spacer(Modifier.height(6.dp))
                Text(actionError.orEmpty(), color = colors.danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                        Text("Loading extensions...", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }
            loadError != null -> {
                item {
                    KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Could not load extensions",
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
                            KagiriPrimaryButton(text = "Retry", onClick = { loadCatalog() })
                        }
                    }
                }
            }
            visible.isEmpty() -> {
                item {
                    Text(
                        text = if ((catalog ?: emptyList()).isEmpty()) {
                            "No extensions available yet."
                        } else {
                            "No extensions match your search."
                        },
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        items(visible, key = { it.id }) { src ->
            val installed = src.id in installedSourceIds
            val busy = src.id in busyIds
            KagiriGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(colors.secondaryContainer, colors.primary))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(src.name.take(1), color = Color(0xFFF5F7FF), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(src.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(
                                sourceLanguageLabel(src.language),
                                sourceVersionLabel(src.version),
                                sourceContentTypeLabel(src.contentType),
                            ).filter { it.isNotBlank() }.joinToString(" \u00b7 "),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                    FilterPill(
                        label = when {
                            busy -> "Working..."
                            installed -> "Remove"
                            else -> "Install"
                        },
                        selected = !installed && !busy,
                        onClick = {
                            if (!busy) {
                                busyIds = busyIds + src.id
                                actionError = null
                                scope.launch {
                                    val result = if (installed) onRemoveSource(src.id) else onInstallSource(src)
                                    result.onFailure { error ->
                                        actionError = error.message
                                            ?: if (installed) "Could not remove ${src.name}." else "Could not install ${src.name}."
                                    }
                                    busyIds = busyIds - src.id
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
