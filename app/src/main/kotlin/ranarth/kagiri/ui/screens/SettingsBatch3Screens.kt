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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import ranarth.kagiri.data.AutoBackupScheduler
import ranarth.kagiri.data.BackupCategories
import ranarth.kagiri.data.BackupSettingsStore
import ranarth.kagiri.data.StorageBucket
import ranarth.kagiri.data.StorageSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

fun formatStorageSize(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> "%.1f GB".format(bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000L -> "%.1f KB".format(bytes / 1_000.0)
    else -> "$bytes B"
}

@Composable
private fun Batch3Divider() {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.75.dp)
            .background(colors.glassBorder.copy(alpha = 0.6f)),
    )
}

@Composable
private fun ConfirmClearDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = colors.onSurface, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = colors.onSurfaceVariant, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = colors.danger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.onSurfaceVariant)
            }
        },
        containerColor = colors.glassFallback,
    )
}

@Composable
fun DataStorageSettingsScreen(
    onLoadStorage: suspend () -> Result<StorageSnapshot>,
    onClearBucket: suspend (StorageBucket) -> Result<Long>,
    onClearOutOfLibrary: suspend () -> Result<Long>,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<StorageSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var clearing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingBucket by remember { mutableStateOf<StorageBucket?>(null) }
    var pendingOutOfLibrary by remember { mutableStateOf(false) }

    suspend fun refresh() {
        loading = true
        onLoadStorage()
            .onSuccess { snapshot = it }
            .onFailure { message = "Could not measure storage: ${it.message}" }
        loading = false
    }

    LaunchedEffect(Unit) { refresh() }

    fun bucketTitle(bucket: StorageBucket): String = when (bucket) {
        StorageBucket.DATABASE -> "Database"
        StorageBucket.IMAGE_CACHE -> "Image cache"
        StorageBucket.OFFLINE_TEXTS -> "Offline texts"
        StorageBucket.OFFLINE_MANGA -> "Offline manga"
        StorageBucket.MANGA_TRANSLATIONS -> "Manga translations"
    }

    fun bucketWarning(bucket: StorageBucket): String = when (bucket) {
        StorageBucket.IMAGE_CACHE ->
            "Covers and page images are removed and downloaded again when needed."
        StorageBucket.OFFLINE_MANGA ->
            "Downloaded manga pages are removed. Translations and library books stay."
        StorageBucket.MANGA_TRANSLATIONS ->
            "Translated manga pages and manga translation cache are removed. " +
                "Downloaded chapters stay and can be translated again. " +
                "Light-novel translations are not touched."
        else -> ""
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Data and storage", "What the app keeps on this device", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle("Storage", "Total: ${formatStorageSize(snapshot?.totalBytes ?: 0L)}")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        if (loading && snapshot == null) {
                            Text(
                                "Loading…",
                                color = colors.onSurfaceVariant,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            )
                        } else {
                            val buckets = listOf(
                                StorageBucket.DATABASE to false,
                                StorageBucket.IMAGE_CACHE to true,
                                StorageBucket.OFFLINE_TEXTS to false,
                                StorageBucket.OFFLINE_MANGA to true,
                                StorageBucket.MANGA_TRANSLATIONS to true,
                            )
                            buckets.forEachIndexed { index, (bucket, clearable) ->
                                val bytes = snapshot?.bytesFor(bucket) ?: 0L
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            bucketTitle(bucket),
                                            color = colors.onSurface,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            "Size: ${formatStorageSize(bytes)}",
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                        )
                                    }
                                    if (clearable) {
                                        Text(
                                            "Clear",
                                            color = if (bytes > 0L && !clearing) {
                                                colors.danger
                                            } else {
                                                colors.onSurfaceVariant.copy(alpha = 0.45f)
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(enabled = bytes > 0L && !clearing) {
                                                    pendingBucket = bucket
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    } else {
                                        Text(
                                            "Not supported",
                                            color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                                if (index < buckets.lastIndex) Batch3Divider()
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Library entries and reading progress are not touched by the cache buckets.",
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message.orEmpty(), color = colors.onSurfaceVariant, fontSize = 11.sp)
                }
            }
            item {
                val out = snapshot?.outOfLibrary
                SectionTitle(
                    "Out-of-library data",
                    "Books removed from the library still keep downloads, " +
                        "translations, covers and history",
                )
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (out == null) {
                                "Loading…"
                            } else {
                                "${out.bookCount} books · ${out.orphanFolderCount} orphan " +
                                    "folders · ${formatStorageSize(out.bytes)}"
                            },
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        val enabled = out != null &&
                            (out.bookCount > 0 || out.orphanFolderCount > 0) && !clearing
                        Text(
                            "Clear",
                            color = if (enabled) {
                                colors.danger
                            } else {
                                colors.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = enabled) { pendingOutOfLibrary = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    pendingBucket?.let { bucket ->
        ConfirmClearDialog(
            title = "Clear ${bucketTitle(bucket).lowercase()}?",
            message = "This cannot be undone. ${bucketWarning(bucket)} " +
                "${formatStorageSize(snapshot?.bytesFor(bucket) ?: 0L)} will be freed.",
            confirmLabel = "Clear",
            onDismiss = { pendingBucket = null },
            onConfirm = {
                pendingBucket = null
                clearing = true
                scope.launch {
                    onClearBucket(bucket)
                        .onSuccess { freed ->
                            message = "Freed ${formatStorageSize(freed)}."
                        }
                        .onFailure { message = "Could not remove data: ${it.message}" }
                    clearing = false
                    refresh()
                }
            },
        )
    }
    if (pendingOutOfLibrary) {
        ConfirmClearDialog(
            title = "Remove residual data?",
            message = "This deletes out-of-library books together with their downloads, " +
                "translations, covers, history and cached chapters. Library books are " +
                "not touched. This cannot be undone.",
            confirmLabel = "Clear",
            onDismiss = { pendingOutOfLibrary = false },
            onConfirm = {
                pendingOutOfLibrary = false
                clearing = true
                scope.launch {
                    onClearOutOfLibrary()
                        .onSuccess { freed ->
                            message = "Freed ${formatStorageSize(freed)}."
                        }
                        .onFailure { message = "Could not remove data: ${it.message}" }
                    clearing = false
                    refresh()
                }
            },
        )
    }
}

@Composable
private fun BackupToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun BackupValueRow(title: String, subtitle: String, value: String, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Text(value, color = colors.cyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatBackupTime(epochMs: Long): String =
    if (epochMs <= 0L) {
        "Never"
    } else {
        SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault()).format(Date(epochMs))
    }

private fun backupIntervalLabel(minutes: Int): String = when {
    minutes < 24 * 60 -> "Every ${minutes / 60} h"
    minutes == 24 * 60 -> "Every day"
    else -> "Every ${minutes / (24 * 60)} days"
}

@Composable
fun BackupSettingsScreen(
    onExportBackupData: suspend () -> Result<String>,
    onImportBackupData: suspend (String) -> Result<String>,
    onBack: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { BackupSettingsStore(context) }
    var categories by remember { mutableStateOf(store.categories) }
    var autoEnabled by remember { mutableStateOf(store.autoBackupEnabled) }
    var folderName by remember { mutableStateOf(store.folderName) }
    var folderAccess by remember { mutableStateOf(store.hasFolderAccess()) }
    var intervalMinutes by remember { mutableIntStateOf(store.intervalMinutes) }
    var maxFiles by remember { mutableIntStateOf(store.maxBackupFiles) }
    var lastManual by remember { mutableStateOf(store.lastManualBackupAt) }
    var lastAuto by remember { mutableStateOf(store.lastAutoBackupAt) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showIntervals by remember { mutableStateOf(false) }
    var showMaxFiles by remember { mutableStateOf(false) }
    var pendingRestoreText by remember { mutableStateOf<String?>(null) }

    fun updateCategories(next: BackupCategories) {
        categories = next
        store.categories = next
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            scope.launch {
                message = runCatching {
                    val json = onExportBackupData().getOrThrow()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not write backup")
                    store.lastManualBackupAt = System.currentTimeMillis()
                    lastManual = store.lastManualBackupAt
                    "Backup saved."
                }.getOrElse { "Backup failed: ${it.message}" }
                busy = false
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText()
                        ?: error("Could not read backup")
                }.onSuccess { pendingRestoreText = it }
                    .onFailure { message = "Merge failed: ${it.message}" }
            }
        }
    }
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            val kept = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.isSuccess
            if (kept) {
                store.folderUri = uri.toString()
                store.folderName = uri.lastPathSegment
                    ?.substringAfterLast(':')
                    ?.ifBlank { "Selected folder" }
                    ?: "Selected folder"
                folderName = store.folderName
                folderAccess = store.hasFolderAccess()
                AutoBackupScheduler.apply(context)
                message = null
            } else {
                message = "Could not keep access to that folder. Choose another one."
            }
        }
    }

    val status = when {
        !autoEnabled -> "Off"
        store.folderUri.isBlank() -> "Folder not selected"
        !folderAccess -> "Folder access lost"
        else -> "Scheduled"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Backup", "Backup and merge", onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle(
                    "Manual backup",
                    "Save a copy now or merge one you made earlier.",
                )
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupValueRow(
                            "Backup data",
                            "Opens the file explorer to choose where to save",
                            if (busy) "In progress…" else "",
                        ) { if (!busy) exportLauncher.launch("kagiri-backup.json") }
                        Batch3Divider()
                        BackupValueRow(
                            "Merge backup",
                            "Opens the file explorer to merge a backup into this library",
                            "",
                        ) { if (!busy) importLauncher.launch(arrayOf("application/json", "*/*")) }
                    }
                }
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(message.orEmpty(), color = colors.onSurfaceVariant, fontSize = 11.sp)
                }
            }
            item {
                SectionTitle(
                    "What to include",
                    "Used by every manual and automatic backup. Settings include " +
                        "appearance, reader and translation preferences plus prompt presets.",
                )
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupToggleRow(
                            "Include covers",
                            "Save downloaded covers so the library does not fetch them again. " +
                                "Manga pages are never included.",
                            categories.includeCovers,
                        ) { updateCategories(categories.copy(includeCovers = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            "Include settings",
                            "Include preferences. API keys are excluded unless enabled below.",
                            categories.includeSettings,
                        ) { updateCategories(categories.copy(includeSettings = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            "Include API keys",
                            "Off by default. When on, translation API keys are stored as " +
                                "plain text in the backup file — anyone with the file can use them.",
                            categories.includeApiKeys,
                        ) { updateCategories(categories.copy(includeApiKeys = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            "Include plugins",
                            "Include Lua scraper plugins",
                            categories.includePlugins,
                        ) { updateCategories(categories.copy(includePlugins = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            "History-only books",
                            "Include books that are not in the library",
                            categories.includeHistoryOnlyBooks,
                        ) { updateCategories(categories.copy(includeHistoryOnlyBooks = it)) }
                    }
                }
            }
            item {
                SectionTitle("Auto backup", "Runs in the background on a schedule")
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupToggleRow(
                            "Enable auto backup",
                            "Turning this off cancels scheduled backups",
                            autoEnabled,
                        ) { enabled ->
                            autoEnabled = enabled
                            store.autoBackupEnabled = enabled
                            folderAccess = store.hasFolderAccess()
                            AutoBackupScheduler.apply(context)
                        }
                        Batch3Divider()
                        BackupValueRow(
                            "Backup folder",
                            if (folderAccess) {
                                folderName.ifBlank { "Selected folder" }
                            } else {
                                "Not selected"
                            },
                            "Choose",
                        ) { folderLauncher.launch(null) }
                        Batch3Divider()
                        BackupValueRow(
                            "Backup interval",
                            "How often a backup is made.",
                            backupIntervalLabel(intervalMinutes),
                        ) { showIntervals = true }
                        Batch3Divider()
                        BackupValueRow(
                            "Max backup files",
                            "Only Kagiri files beyond the limit are deleted.",
                            "$maxFiles files",
                        ) { showMaxFiles = true }
                        Batch3Divider()
                        BackupValueRow(
                            "Run now",
                            if (autoEnabled && folderAccess) {
                                "Starts a backup in the background"
                            } else {
                                "Turn on auto backup first"
                            },
                            "",
                        ) {
                            if (autoEnabled && folderAccess) {
                                AutoBackupScheduler.runNow(context)
                                message = "Backup queued."
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        autoEnabled && store.folderUri.isBlank() ->
                            "Choose a folder to enable automatic backups."
                        autoEnabled && !folderAccess ->
                            "Choose the folder again to turn auto backup back on."
                        else ->
                            "The shortest interval is 1 hour. Only Kagiri files beyond " +
                                "the limit are deleted."
                    },
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
            item {
                SectionTitle("Status", status)
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupValueRow(
                            "Last manual backup",
                            "",
                            formatBackupTime(lastManual),
                        ) {}
                        Batch3Divider()
                        BackupValueRow(
                            "Last automatic backup",
                            store.lastAutoError,
                            formatBackupTime(lastAuto),
                        ) {
                            lastAuto = store.lastAutoBackupAt
                            folderAccess = store.hasFolderAccess()
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    pendingRestoreText?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingRestoreText = null },
            title = {
                Text("Merge this backup?", color = colors.onSurface, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Existing books stay; matching books are updated. Books, chapters, " +
                        "progress, tracker links and reading stats are merged. Settings " +
                        "and local book files from the backup replace the current ones " +
                        "for the categories enabled above. API keys are only replaced " +
                        "when the backup contains them and that category is on; otherwise " +
                        "your current keys are kept. Books added after the backup stay.",
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestoreText = null
                        busy = true
                        scope.launch {
                            message = onImportBackupData(text)
                                .getOrElse { "Merge failed: ${it.message}" }
                            busy = false
                        }
                    },
                ) {
                    Text("Merge", color = colors.cyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreText = null }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
            containerColor = colors.glassFallback,
        )
    }
    if (showIntervals) {
        AlertDialog(
            onDismissRequest = { showIntervals = false },
            title = {
                Text("Backup interval", color = colors.onSurface, fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    BackupSettingsStore.INTERVAL_OPTIONS_MINUTES.forEach { option ->
                        Text(
                            backupIntervalLabel(option),
                            color = if (option == intervalMinutes) {
                                colors.cyan
                            } else {
                                colors.onSurface
                            },
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    intervalMinutes = option
                                    store.intervalMinutes = option
                                    showIntervals = false
                                    AutoBackupScheduler.apply(context)
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showIntervals = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
            containerColor = colors.glassFallback,
        )
    }
    if (showMaxFiles) {
        AlertDialog(
            onDismissRequest = { showMaxFiles = false },
            title = {
                Text("Max backup files", color = colors.onSurface, fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    BackupSettingsStore.MAX_FILES_OPTIONS.forEach { option ->
                        Text(
                            "$option files",
                            color = if (option == maxFiles) colors.cyan else colors.onSurface,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    maxFiles = option
                                    store.maxBackupFiles = option
                                    showMaxFiles = false
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMaxFiles = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
            containerColor = colors.glassFallback,
        )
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
