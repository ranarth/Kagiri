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
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.KagiriThemeMode
import ranarth.kagiri.ui.theme.LocalKagiriColors

@Composable
fun DashboardScreen(
    books: List<SampleBookUi>,
    onOpenBook: (String) -> Unit,
    onContinueBook: (SampleBookUi) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val continueBook = books.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(listOf(colors.indigo, colors.cyan)),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("K", color = Color(0xFF0A0E1B), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    }
                    Column {
                        Text("Kagiri", color = colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (BuildConfig.HAS_KAGIRI_VISION) "Full Vision" else "Lite Reader",
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        item {
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reading Activity", color = colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text("42 min", color = colors.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("Today · 3 chapters read", color = colors.cyan, fontSize = 12.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                            listOf(18, 28, 12, 34, 24, 42, 30).forEachIndexed { idx, h ->
                                Box(
                                    modifier = Modifier
                                        .width(8.dp)
                                        .height(h.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (idx == 5) colors.cyan else colors.indigo.copy(alpha = 0.55f),
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (continueBook != null) {
            item {
                Text("Continue Reading", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                KagiriGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onContinueBook(continueBook) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BookCoverStub(
                            title = continueBook.title,
                            isLightNovel = continueBook.isLightNovel,
                            modifier = Modifier
                                .width(64.dp)
                                .height(92.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(continueBook.source, color = colors.cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(continueBook.title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(continueBook.chapters.firstOrNull()?.let { "${it.number} · ${it.title}" } ?: "", color = colors.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            KagiriPrimaryButton(
                                text = "Resume",
                                onClick = { onContinueBook(continueBook) },
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Latest Updates", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }

        items(books) { book ->
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenBook(book.id) },
                contentPadding = PaddingValues(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BookCoverStub(
                        title = book.title,
                        isLightNovel = book.isLightNovel,
                        modifier = Modifier
                            .width(48.dp)
                            .height(68.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(book.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${book.author} · ${book.source}", color = colors.onSurfaceVariant, fontSize = 12.sp)
                        Text(book.chapters.firstOrNull()?.let { "${it.number} · ${it.releaseDate}" } ?: "", color = colors.cyan, fontSize = 11.sp)
                    }
                    Icon(KagiriIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    books: List<SampleBookUi>,
    onOpenBook: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }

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

        // Import Local Books inline with Completed filter
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(listOf("All", "Reading", "Completed")) { item ->
                FilterPill(
                    label = item,
                    selected = filter == item,
                    onClick = { filter = item },
                )
            }
            item {
                FilterPill(
                    label = "Import local books",
                    selected = false,
                    onClick = { /* Wired to Storage Access Framework in Stage 4 */ },
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 112.dp),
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
                                .height(152.dp),
                        )
                        Text(book.title, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${book.source} · ${book.status}", color = colors.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun FinderScreen(
    books: List<SampleBookUi>,
    onOpenBook: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    var lang by remember { mutableStateOf("ID") }

    val sources = remember(lang) {
        when (lang) {
            "ID" -> listOf("Komiku (komiku.org / komiku.to)", "BacaKomik", "Kiryuu", "Shinigami", "Softkomik")
            "EN" -> listOf("AsuraScans", "Comix", "Royal Road", "NovelBin", "ScribbleHub")
            else -> listOf("Catalog expanding after ID/EN")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = KagiriDimens.PageMargin,
            end = KagiriDimens.PageMargin,
            top = 12.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Finder", color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ID", "EN").forEach { code ->
                    FilterPill(label = code, selected = lang == code, onClick = { lang = code })
                }
            }
        }

        items(sources) { src ->
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { books.firstOrNull()?.let { onOpenBook(it.id) } },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(src, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Lua plugin catalog · $lang", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Icon(KagiriIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    themeMode: KagiriThemeMode,
    backgroundMode: KagiriBackgroundMode,
    glassBlurMode: GlassBlurMode,
    onThemeModeChange: (KagiriThemeMode) -> Unit,
    onBackgroundModeChange: (KagiriBackgroundMode) -> Unit,
    onGlassBlurModeChange: (GlassBlurMode) -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenGlossary: () -> Unit,
    onOpenTranslation: () -> Unit,
    onOpenTracker: () -> Unit,
    onOpenDownloads: () -> Unit,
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
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Settings", color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        // App group
        item {
            SettingsGroupHeader("App")
            Spacer(Modifier.height(8.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Theme", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KagiriThemeMode.entries.forEach { mode ->
                                FilterPill(
                                    label = if (mode == KagiriThemeMode.FROSTED_DARK) "Dark Glass" else "Light Glass",
                                    selected = themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Background", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KagiriBackgroundMode.entries.forEach { mode ->
                                FilterPill(
                                    label = mode.label,
                                    selected = backgroundMode == mode,
                                    onClick = { onBackgroundModeChange(mode) },
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Glass blur", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassBlurMode.entries.forEach { mode ->
                                FilterPill(
                                    label = mode.label,
                                    selected = glassBlurMode == mode,
                                    onClick = { onGlassBlurModeChange(mode) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reading group
        item {
            SettingsGroupHeader("Reading")
            Spacer(Modifier.height(8.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow(
                        title = "Translation",
                        subtitle = "Provider, Manga Vision & Setup",
                        icon = KagiriIcons.Translate,
                        onClick = onOpenTranslation,
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = "Glossary",
                        subtitle = "Central Global & Per-book terms",
                        icon = KagiriIcons.BookOpen,
                        onClick = onOpenGlossary,
                    )
                }
            }
        }

        // System group
        item {
            SettingsGroupHeader("System")
            Spacer(Modifier.height(8.dp))
            KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                Column {
                    SettingsNavRow(
                        title = "Network",
                        subtitle = "DNS over HTTPS & Custom URL",
                        icon = KagiriIcons.Globe,
                        onClick = onOpenNetwork,
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = "Tracker",
                        subtitle = "AniList, MyAnimeList & MangaUpdates",
                        icon = KagiriIcons.BookOpen,
                        onClick = onOpenTracker,
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        title = "Downloads",
                        subtitle = "Queue & notification status",
                        icon = KagiriIcons.Download,
                        onClick = onOpenDownloads,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupHeader(title: String) {
    val colors = LocalKagiriColors.current
    Text(
        text = title,
        color = colors.cyan,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp),
    )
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = title, tint = colors.cyan, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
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
            .padding(horizontal = 16.dp)
            .height(0.75.dp)
            .background(colors.glassBorder),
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
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    if (isLightNovel) {
                        listOf(colors.secondaryContainer, colors.indigo)
                    } else {
                        listOf(colors.primary, Color(0xFF0E2A47))
                    },
                ),
            )
            .border(0.75.dp, colors.glassBorder, RoundedCornerShape(14.dp))
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(CircleShape)
                .background(Color(0x55000000))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = if (isLightNovel) "LN" else "MG",
                color = Color(0xFFF5F7FF),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = title.take(18),
            color = Color(0xFFF5F7FF),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}
