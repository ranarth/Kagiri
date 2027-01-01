package ranarth.kagiri.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import java.io.File
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.scheduleUpdatesCheck
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import kotlinx.coroutines.launch
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.KagiriThemeMode
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.theme.LocalKagiriColors

@Composable
private fun Batch3Header(title: String, subtitle: String, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = KagiriDimens.PageMargin, vertical = 12.dp),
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
            Text(title, color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    val colors = LocalKagiriColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.5.sp)
    }
}

@Composable
private fun ScaleSlider(label: String, percent: Int, onChange: (Int) -> Unit) {
    val colors = LocalKagiriColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("$percent%", color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange((it / 5f).toInt() * 5) },
            valueRange = 50f..150f,
            steps = 19,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFF5F7FF),
                activeTrackColor = colors.indigo,
                inactiveTrackColor = colors.glassBorder,
            ),
        )
    }
}

@Composable
fun AppearanceSettingsScreen(
    settingsStore: KagiriSettingsStore,
    themeMode: KagiriThemeMode,
    backgroundMode: KagiriBackgroundMode,
    glassBlurMode: GlassBlurMode,
    onThemeModeChange: (KagiriThemeMode) -> Unit,
    onBackgroundModeChange: (KagiriBackgroundMode) -> Unit,
    onGlassBlurModeChange: (GlassBlurMode) -> Unit,
    onScaleChange: () -> Unit,
    onCustomBackgroundChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit = {},
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    var language by remember { mutableStateOf(settingsStore.appLanguage) }
    var showLanguages by remember { mutableStateOf(false) }
    var textScale by remember { mutableIntStateOf(settingsStore.textScalePercent) }
    var uiScale by remember { mutableIntStateOf(settingsStore.uiScalePercent) }
    var customPath by remember { mutableStateOf(settingsStore.customBackgroundPath) }

    val backgroundPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val dir = File(context.filesDir, "backgrounds").apply { mkdirs() }
                val target = File(dir, "custom_background.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Could not read image")
                settingsStore.customBackgroundPath = target.absolutePath
                customPath = target.absolutePath
                onCustomBackgroundChange(target.absolutePath)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Appearance", "Language, scale and theme", onBack)
        LazyColumn(
            contentPadding = PaddingValues(
                start = KagiriDimens.PageMargin,
                end = KagiriDimens.PageMargin,
                top = 4.dp,
                bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle("Language", "The language of the app interface")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLanguages = !showLanguages }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.primary.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(KagiriIcons.Globe, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(20.dp))
                            }
                            Text("App language", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(
                                if (language == "id") "Bahasa Indonesia" else "English",
                                color = colors.cyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(KagiriIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        if (showLanguages) {
                            listOf("en" to "English", "id" to "Bahasa Indonesia").forEach { (code, label) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            language = code
                                            settingsStore.appLanguage = code
                                            onLanguageChange(code)
                                            showLanguages = false
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(label, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    if (language == code) {
                                        Icon(KagiriIcons.Check, contentDescription = "Selected", tint = colors.cyan, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(
                                "Interface language applies immediately.",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle("Scale", "Text and interface size from 50% to 150%, in 5% steps.")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ScaleSlider("Text scale", textScale) { value ->
                            textScale = value
                            settingsStore.textScalePercent = value
                            onScaleChange()
                        }
                        ScaleSlider("UI scale", uiScale) { value ->
                            uiScale = value
                            settingsStore.uiScalePercent = value
                            onScaleChange()
                        }
                    }
                }
            }

            item {
                SectionTitle("Theme", "How the app looks while you read")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Classic", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(KagiriThemeMode.entries) { mode ->
                                ThemePreviewCard(
                                    label = when (mode) { KagiriThemeMode.FROSTED_DARK -> "iOS Dark Glass"; KagiriThemeMode.FROSTED_LIGHT -> "iOS Frosted Glass"; KagiriThemeMode.SYSTEM -> "System" },
                                    dark = mode != KagiriThemeMode.FROSTED_LIGHT,
                                    selected = themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Text(
                                "Auto turns blur off while battery saver is on.",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle("My backgrounds", "Choose a custom background from your device")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KagiriBackgroundMode.entries.forEach { mode ->
                                FilterPill(
                                    label = mode.label,
                                    selected = backgroundMode == mode && customPath.isBlank(),
                                    onClick = {
                                        settingsStore.customBackgroundPath = ""
                                        customPath = ""
                                        onCustomBackgroundChange("")
                                        onBackgroundModeChange(mode)
                                    },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(88.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(16.dp))
                                    .clickable { backgroundPicker.launch(arrayOf("image/*")) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(KagiriIcons.Plus, contentDescription = "Add background", tint = colors.cyan, modifier = Modifier.size(22.dp))
                                    Text("Add", color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(88.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.glassSurface)
                                    .border(0.75.dp, colors.glassBorder, RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bitmap = remember(customPath) {
                                    customPath.takeIf { it.isNotBlank() }
                                        ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
                                }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Custom background",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        "No custom\nbackground added yet",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                        if (customPath.isNotBlank()) {
                            Text(
                                "Remove custom background",
                                color = colors.danger,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable {
                                    runCatching { File(customPath).delete() }
                                    settingsStore.customBackgroundPath = ""
                                    customPath = ""
                                    onCustomBackgroundChange("")
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(label: String, dark: Boolean, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    val cardBg = if (dark) Color(0xFF111629) else Color(0xFFE8E2F4)
    val barColor = if (dark) Color(0xFF1A2038) else Color(0xFFFFFFFF)
    Column(
        modifier = Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(
                width = if (selected) 2.dp else 0.75.dp,
                color = if (selected) colors.cyan else colors.glassBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(barColor)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(if (dark) colors.cyan else colors.indigo),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (dark) Color(0xFF2F3659) else Color(0xFFC9D2E4)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (dark) Color(0xFF2F3659) else Color(0xFFC9D2E4)),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                label,
                color = if (dark) Color(0xFFF5F7FF) else Color(0xFF18202C),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.cyan),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(KagiriIcons.Check, contentDescription = "Selected", tint = Color(0xFF0A0E1B), modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

@Composable
fun LibrarySettingsScreen(settingsStore: KagiriSettingsStore, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    var columns by remember { mutableIntStateOf(settingsStore.libraryColumns) }
    var viewMode by remember { mutableStateOf(settingsStore.libraryViewMode) }
    var sort by remember { mutableStateOf(settingsStore.librarySort) }
    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Library", "Grid and layout", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle("View", "How books are shown in your library")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterPill("Grid", viewMode == "grid") {
                                viewMode = "grid"
                                settingsStore.libraryViewMode = "grid"
                            }
                            FilterPill("List", viewMode == "list") {
                                viewMode = "list"
                                settingsStore.libraryViewMode = "list"
                            }
                        }
                        Text("Columns", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Default sort", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("recent" to "Recent", "title" to "Title", "source" to "Source").forEach { (value, label) ->
                                FilterPill(label, sort == value) {
                                    sort = value
                                    settingsStore.librarySort = value
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 3, 4).forEach { value ->
                                FilterPill("$value columns", columns == value) {
                                    columns = value
                                    settingsStore.libraryColumns = value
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
fun UpdatesSettingsScreen(settingsStore: KagiriSettingsStore, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    var interval by remember { mutableIntStateOf(settingsStore.updatesIntervalHours) }
    var autoCheck by remember { mutableStateOf(settingsStore.updatesAutoCheck) }
    var notify by remember { mutableStateOf(settingsStore.updatesNotify) }
    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Updates", "Library chapter checks", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle("Check for updates", "New chapters from sources in your library")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Automatic checks", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Check in the background on this schedule", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(
                                checked = autoCheck,
                                onCheckedChange = {
                                    autoCheck = it
                                    settingsStore.updatesAutoCheck = it
                                    scheduleUpdatesCheck(context)
                                },
                            )
                        }
                        Text("Interval", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(6, 12, 24).forEach { hours ->
                                FilterPill("Every ${hours}h", interval == hours) {
                                    interval = hours
                                    settingsStore.updatesIntervalHours = hours
                                    scheduleUpdatesCheck(context)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Notify on new chapters", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Send a notification when updates are found", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(checked = notify, onCheckedChange = { notify = it; settingsStore.updatesNotify = it })
                        }
                        Text(
                            "Checks run in the background for installed sources in your library.",
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReaderSettingsScreen(settingsStore: KagiriSettingsStore, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    var fontSize by remember { mutableIntStateOf(settingsStore.readerFontSizeSp) }
    var lineHeight by remember { mutableIntStateOf(settingsStore.readerLineHeightPercent) }
    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Reader", "Text size and spacing", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle("Light novel text", "Applied in the novel reader")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Font size", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("$fontSize sp", color = colors.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Slider(
                            value = fontSize.toFloat(),
                            onValueChange = {
                                fontSize = it.toInt()
                                settingsStore.readerFontSizeSp = fontSize
                            },
                            valueRange = 13f..24f,
                            steps = 10,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFF5F7FF),
                                activeTrackColor = colors.indigo,
                                inactiveTrackColor = colors.glassBorder,
                            ),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Line height", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("$lineHeight%", color = colors.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Slider(
                            value = lineHeight.toFloat(),
                            onValueChange = {
                                lineHeight = (it / 5f).toInt() * 5
                                settingsStore.readerLineHeightPercent = lineHeight
                            },
                            valueRange = 120f..200f,
                            steps = 15,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFF5F7FF),
                                activeTrackColor = colors.indigo,
                                inactiveTrackColor = colors.glassBorder,
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "The rain had stopped by the time she reached the old observatory, and the whole valley smelled of wet pine.",
                            color = colors.onSurface,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * lineHeight / 100f).sp,
                        )
                    }
                }
            }

            item {
                var mangaMode by remember { mutableStateOf(settingsStore.mangaReadingMode) }
                var margins by remember { mutableStateOf(settingsStore.mangaMargins) }
                var pageCounter by remember { mutableStateOf(settingsStore.mangaPageCounter) }
                var floatingNav by remember { mutableStateOf(settingsStore.mangaFloatingNav) }
                var doubleTap by remember { mutableStateOf(settingsStore.mangaDoubleTap) }
                var brightness by remember { mutableIntStateOf(settingsStore.mangaImageBrightness) }
                var colorFilter by remember { mutableStateOf(settingsStore.mangaColorFilter) }
                var fullscreen by remember { mutableStateOf(settingsStore.mangaFullscreen) }
                SectionTitle("Manga reader", "Defaults for the manga Settings sheet")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Reading mode", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("webtoon" to "Webtoon", "paged" to "Paged").forEach { (value, label) ->
                                FilterPill(label, mangaMode == value) { mangaMode = value; settingsStore.mangaReadingMode = value }
                            }
                        }
                        Text("Double tap", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("zoom" to "Zoom", "nothing" to "Nothing").forEach { (value, label) ->
                                FilterPill(label, doubleTap == value) { doubleTap = value; settingsStore.mangaDoubleTap = value }
                            }
                        }
                        Text("Margins", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("none" to "None", "small" to "Small", "medium" to "Medium", "large" to "Large").forEach { (value, label) ->
                                FilterPill(label, margins == value) { margins = value; settingsStore.mangaMargins = value }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Page counter", color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Switch(checked = pageCounter, onCheckedChange = { pageCounter = it; settingsStore.mangaPageCounter = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Floating Navigation", color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Switch(checked = floatingNav, onCheckedChange = { floatingNav = it; settingsStore.mangaFloatingNav = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Image brightness", color = colors.onSurface, fontSize = 14.sp)
                            Text("$brightness%", color = colors.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Slider(
                            value = brightness.toFloat(),
                            onValueChange = { brightness = it.toInt(); settingsStore.mangaImageBrightness = brightness },
                            valueRange = 50f..150f,
                            colors = SliderDefaults.colors(thumbColor = Color(0xFFF5F7FF), activeTrackColor = colors.indigo, inactiveTrackColor = colors.glassBorder),
                        )
                        Text("Color filter", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("none" to "None", "grayscale" to "Grayscale", "sepia" to "Sepia", "invert" to "Invert").forEach { (value, label) ->
                                FilterPill(label, colorFilter == value) { colorFilter = value; settingsStore.mangaColorFilter = value }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Fullscreen", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Hide system bars while the menu is closed", color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(checked = fullscreen, onCheckedChange = { fullscreen = it; settingsStore.mangaFullscreen = it })
                        }
                    }
                }
            }
        }
    }
}

private fun directorySize(file: File): Long =
    if (!file.exists()) {
        0L
    } else if (file.isFile) {
        file.length()
    } else {
        file.listFiles()?.sumOf { directorySize(it) } ?: 0L
    }

fun formatStorageSize(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> "%.1f GB".format(bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000L -> "%.1f KB".format(bytes / 1_000.0)
    else -> "$bytes B"
}

@Composable
fun DataStorageSettingsScreen(
    settingsStore: KagiriSettingsStore,
    onBack: () -> Unit,
    onExportBackupData: (suspend () -> Result<String>)? = null,
    onImportBackupData: (suspend (String) -> Result<String>)? = null,
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshTick by remember { mutableIntStateOf(0) }
    val categories = remember(refreshTick) {
        listOf(
            "Cache" to directorySize(context.cacheDir),
            "Downloads and imports" to directorySize(File(context.filesDir, "imports")) + directorySize(File(context.filesDir, "downloads")),
            "Source plugins" to directorySize(File(context.filesDir, "sources")),
            "Kagiri Vision models" to directorySize(File(context.filesDir, "models")),
            "Backgrounds" to directorySize(File(context.filesDir, "backgrounds")),
            "Other app data" to (directorySize(context.filesDir) -
                directorySize(File(context.filesDir, "imports")) - directorySize(File(context.filesDir, "downloads")) -
                directorySize(File(context.filesDir, "sources")) -
                directorySize(File(context.filesDir, "models")) -
                directorySize(File(context.filesDir, "backgrounds"))).coerceAtLeast(0L),
        )
    }
    val total = categories.sumOf { it.second }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Data and storage", "Cache, downloads and backup", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle("Device storage", "${formatStorageSize(total)} used by Kagiri")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        categories.forEachIndexed { index, (label, size) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(label, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(formatStorageSize(size), color = colors.onSurfaceVariant, fontSize = 12.sp)
                            }
                            if (index < categories.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .height(0.75.dp)
                                        .background(colors.glassBorder.copy(alpha = 0.6f)),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                KagiriPrimaryButton(
                    text = "Clear cache",
                    onClick = {
                        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                        refreshTick++
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Clearing cache never deletes downloads, imports, or final translations.",
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(20.dp))
                SectionTitle("Backup", "Export or restore library, glossary and settings")
                Spacer(Modifier.height(10.dp))
                var backupMessage by remember { mutableStateOf<String?>(null) }
                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json"),
                ) { uri: Uri? ->
                    if (uri != null) {
                        scope.launch {
                            backupMessage = runCatching {
                                val settingsJson = org.json.JSONObject()
                                settingsJson.put("theme", settingsStore.themeMode.name)
                                settingsJson.put("background", settingsStore.backgroundMode.name)
                                settingsJson.put("glassBlur", settingsStore.glassBlurMode.name)
                                settingsJson.put("language", settingsStore.appLanguage)
                                settingsJson.put("textScale", settingsStore.textScalePercent)
                                settingsJson.put("uiScale", settingsStore.uiScalePercent)
                                settingsJson.put("libraryColumns", settingsStore.libraryColumns)
                                settingsJson.put("libraryView", settingsStore.libraryViewMode)
                                settingsJson.put("librarySort", settingsStore.librarySort)
                                settingsJson.put("readingGoal", settingsStore.readingGoalMinutes)
                                settingsJson.put("dohProvider", settingsStore.dohProvider.name)
                                settingsJson.put("customDohUrl", settingsStore.customDohUrl)
                                settingsJson.put("translationProvider", settingsStore.translationProvider)
                                settingsJson.put("translationSource", settingsStore.translationSourceLang)
                                settingsJson.put("translationTarget", settingsStore.translationTargetLang)
                                val json = onExportBackupData?.invoke()
                                    ?.getOrThrow()
                                    ?.let { org.json.JSONObject(it) }
                                    ?: settingsJson
                                if (json !== settingsJson) json.put("settings", settingsJson)
                                context.contentResolver.openOutputStream(uri)?.use { out ->
                                    out.write(json.toString(2).toByteArray())
                                } ?: error("Could not write backup")
                                "Backup exported."
                            }.getOrElse { "Export failed: ${it.message}" }
                        }
                    }
                }
                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri: Uri? ->
                    if (uri != null) {
                        scope.launch {
                            backupMessage = runCatching {
                                val text = context.contentResolver.openInputStream(uri)
                                    ?.bufferedReader()?.readText() ?: error("Could not read backup")
                                val root = org.json.JSONObject(text)
                                val dataMessage = if (root.optString("format") == "kagiri-backup") {
                                    onImportBackupData?.invoke(text)?.getOrThrow()
                                        ?: error("Backup restore is not available")
                                } else {
                                    null
                                }
                                val json = root.optJSONObject("settings") ?: root
                                json.optString("language").takeIf { it.isNotBlank() }?.let { settingsStore.appLanguage = it }
                                if (json.has("textScale")) settingsStore.textScalePercent = json.optInt("textScale", 100)
                                if (json.has("uiScale")) settingsStore.uiScalePercent = json.optInt("uiScale", 100)
                                if (json.has("libraryColumns")) settingsStore.libraryColumns = json.optInt("libraryColumns", 3)
                                json.optString("libraryView").takeIf { it.isNotBlank() }?.let { settingsStore.libraryViewMode = it }
                                json.optString("librarySort").takeIf { it.isNotBlank() }?.let { settingsStore.librarySort = it }
                                if (json.has("readingGoal")) settingsStore.readingGoalMinutes = json.optInt("readingGoal", 45)
                                if (json.has("customDohUrl")) settingsStore.customDohUrl = json.optString("customDohUrl")
                                json.optString("translationProvider").takeIf { it.isNotBlank() }?.let { settingsStore.translationProvider = it }
                                json.optString("translationSource").takeIf { it.isNotBlank() }?.let { settingsStore.translationSourceLang = it }
                                json.optString("translationTarget").takeIf { it.isNotBlank() }?.let { settingsStore.translationTargetLang = it }
                                listOfNotNull(
                                    dataMessage,
                                    "Settings restored. Reopen Settings to see the values.",
                                ).joinToString(" ")
                            }.getOrElse { "Restore failed: ${it.message}" }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KagiriPrimaryButton(text = "Export backup", onClick = { exportLauncher.launch("kagiri-backup.json") }, modifier = Modifier.weight(1f))
                    KagiriPrimaryButton(text = "Restore backup", onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.weight(1f))
                }
                if (backupMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(backupMessage.orEmpty(), color = colors.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun AboutSettingsScreen(
    onExportLogs: suspend () -> String?,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var supportMessage by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    val buildType = if (BuildConfig.DEBUG) "debug" else "release"
    val versionValue = "${BuildConfig.VERSION_NAME} \u00b7 $buildType \u00b7 " +
        BuildConfig.VERSION_CODE

    fun openLink(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            supportMessage = strings.openLinkFailed
        }
    }

    fun checkUpdates() {
        if (checking) return
        checking = true
        updateMessage = strings.checkingUpdates
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val message = runCatching {
                val conn = java.net.URL(
                    "https://api.github.com/repos/ranarth/Kagiri/releases/latest",
                ).openConnection() as java.net.HttpURLConnection
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                if (conn.responseCode == 404) {
                    "No release published yet. You are on v${BuildConfig.VERSION_NAME}."
                } else {
                    val body = conn.inputStream.bufferedReader().readText()
                    val tag = org.json.JSONObject(body).optString("tag_name")
                    if (tag.isBlank()) {
                        "Could not read the latest release."
                    } else {
                        "Latest release: $tag \u00b7 You are on " +
                            "v${BuildConfig.VERSION_NAME}."
                    }
                }
            }.getOrElse { "Update check failed: ${it.message}" }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                updateMessage = message
                checking = false
            }
        }
    }

    fun exportLogs() {
        if (exporting) return
        exporting = true
        supportMessage = null
        scope.launch {
            val result = runCatching {
                val text = kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.IO,
                ) { onExportLogs() }
                if (text == null) {
                    null
                } else {
                    val file = kotlinx.coroutines.withContext(
                        kotlinx.coroutines.Dispatchers.IO,
                    ) {
                        File(context.cacheDir, "logs").apply { mkdirs() }
                            .resolve("kagiri-logs.txt")
                            .also { it.writeText(text) }
                    }
                    androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                }
            }
            exporting = false
            result.onSuccess { uri ->
                if (uri == null) {
                    supportMessage = strings.noLogsYet
                } else {
                    runCatching {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "Kagiri logs")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(send, strings.exportLogs),
                        )
                    }.onFailure {
                        supportMessage = "${strings.exportLogsFailed}: ${it.message}"
                    }
                }
            }.onFailure {
                supportMessage = "${strings.exportLogsFailed}: ${it.message}"
            }
        }
    }

    @Composable
    fun AboutRow(
        title: String,
        subtitle: String?,
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        onClick: () -> Unit,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 76.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primary.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.cyan,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    title,
                    color = colors.onSurface,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                KagiriIcons.ArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header(strings.about, strings.aboutSubtitle, onBack)
        LazyColumn(
            contentPadding = PaddingValues(
                start = KagiriDimens.PageMargin,
                end = KagiriDimens.PageMargin,
                top = 8.dp,
                bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            item {
                SectionTitle(strings.about, "Kagiri")
                Spacer(Modifier.height(12.dp))
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Column {
                        AboutRow(
                            title = strings.version,
                            subtitle = versionValue,
                            icon = KagiriIcons.Info,
                            onClick = ::checkUpdates,
                        )
                        AboutRow(
                            title = strings.githubRepository,
                            subtitle = null,
                            icon = KagiriIcons.Globe,
                            onClick = {
                                openLink("https://github.com/ranarth/Kagiri")
                            },
                        )
                        AboutRow(
                            title = strings.reportIssue,
                            subtitle = strings.reportIssueHint,
                            icon = KagiriIcons.Bug,
                            onClick = {
                                openLink(
                                    "https://github.com/ranarth/Kagiri/issues/new",
                                )
                            },
                        )
                    }
                }
                if (updateMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        updateMessage.orEmpty(),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
            item {
                SectionTitle(strings.support, strings.supportHint)
                Spacer(Modifier.height(12.dp))
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    AboutRow(
                        title = strings.exportLogs,
                        subtitle = strings.exportLogsHint,
                        icon = KagiriIcons.FileText,
                        onClick = ::exportLogs,
                    )
                }
                if (supportMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        supportMessage.orEmpty(),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}
