package ranarth.kagiri.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import coil3.compose.AsyncImage
import java.io.File
import ranarth.kagiri.BuildConfig
import ranarth.kagiri.core.AppUpdateAvailable
import ranarth.kagiri.core.AppUpdateNotifier
import ranarth.kagiri.core.AppUpdateStore
import ranarth.kagiri.core.AppUpdateResult
import ranarth.kagiri.core.checkAppUpdate
import ranarth.kagiri.core.DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.MAX_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.MIN_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.NovelMoreSettings
import ranarth.kagiri.core.NovelStyleSettings
import ranarth.kagiri.core.normalizeAutoscrollSpeedDpPerSec
import ranarth.kagiri.core.LibraryCardStyle
import ranarth.kagiri.core.normalizeLibraryColumns
import ranarth.kagiri.core.scheduleUpdatesCheck
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.KagiriSwitch
import ranarth.kagiri.ui.components.kagiriSwitchColors
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import kotlinx.coroutines.launch
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.KagiriThemeMode
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.tr
import ranarth.kagiri.data.AutoBackupScheduler
import ranarth.kagiri.data.BackupCategories
import ranarth.kagiri.data.BackupSettingsStore
import ranarth.kagiri.data.StorageBucket
import ranarth.kagiri.data.StorageSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ranarth.kagiri.ui.theme.KagiriDisplayFontFamily
import ranarth.kagiri.ui.theme.LocalKagiriColors
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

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
            Icon(KagiriIcons.ArrowBack, contentDescription = tr("Back"), tint = colors.onSurface, modifier = Modifier.size(20.dp))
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
                } ?: error(tr("Could not read image"))
                settingsStore.customBackgroundPath = target.absolutePath
                customPath = target.absolutePath
                onCustomBackgroundChange(target.absolutePath)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header("Appearance", tr("Language, scale and theme"), onBack)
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
                SectionTitle(tr("Language"), tr("The language of the app interface"))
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
                            Text(tr("App language"), color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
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
                                        Icon(KagiriIcons.Check, contentDescription = tr("Selected"), tint = colors.cyan, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(
                                tr("Interface language applies immediately."),
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle(tr("Scale"), tr("Text and interface size from 50% to 150%, in 5% steps."))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ScaleSlider(tr("Text scale"), textScale) { value ->
                            textScale = value
                            settingsStore.textScalePercent = value
                            onScaleChange()
                        }
                        ScaleSlider(tr("UI scale"), uiScale) { value ->
                            uiScale = value
                            settingsStore.uiScalePercent = value
                            onScaleChange()
                        }
                    }
                }
            }

            item {
                SectionTitle(tr("Theme"), tr("How the app looks while you read"))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(tr("Classic"), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(KagiriThemeMode.entries) { mode ->
                                ThemePreviewCard(
                                    label = when (mode) { KagiriThemeMode.FROSTED_DARK -> "iOS Liquid Glass Dark"; KagiriThemeMode.FROSTED_LIGHT -> "iOS Frosted Glass"; KagiriThemeMode.SYSTEM -> tr("System") },
                                    dark = mode != KagiriThemeMode.FROSTED_LIGHT,
                                    selected = themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Glass blur"), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassBlurMode.entries.forEach { mode ->
                                    FilterPill(
                                        label = tr(mode.label),
                                        selected = glassBlurMode == mode,
                                        onClick = { onGlassBlurModeChange(mode) },
                                    )
                                }
                            }
                            Text(
                                tr("Auto turns blur off while battery saver is on."),
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle(tr("My backgrounds"), tr("Choose a custom background from your device"))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KagiriBackgroundMode.entries.forEach { mode ->
                                FilterPill(
                                    label = tr(mode.label),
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
                                    Icon(KagiriIcons.Plus, contentDescription = tr("Add background"), tint = colors.cyan, modifier = Modifier.size(22.dp))
                                    Text(tr("Add"), color = colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                                        contentDescription = tr("Custom background"),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        tr("No custom\nbackground added yet"),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                        if (customPath.isNotBlank()) {
                            Text(
                                tr("Remove custom background"),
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
    val cardBg = if (dark) Color(0xFF1C1C1E) else Color(0xFFE8E2F4)
    val barColor = if (dark) Color(0xFF2C2C2E) else Color(0xFFFFFFFF)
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
                            .background(if (dark) Color(0xFF3A3A3C) else Color(0xFFC9D2E4)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (dark) Color(0xFF3A3A3C) else Color(0xFFC9D2E4)),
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
                    Icon(KagiriIcons.Check, contentDescription = tr("Selected"), tint = if (colors.isDark) Color(0xFF000000) else colors.onPrimaryAction, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

@Composable
private fun LibrarySettingsValueRow(
    title: String,
    subtitle: String? = null,
    value: String,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Text(value, color = colors.cyan, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
        Icon(KagiriIcons.ArrowRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun LibrarySettingsDivider() {
    val colors = LocalKagiriColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.75.dp)
            .background(colors.onSurface.copy(alpha = 0.10f)),
    )
}

@Composable
private fun LibraryChoiceSheet(
    title: String,
    subtitle: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    KagiriGlassBottomSheetOverlay(onDismiss = onClose, bottomPadding = 16.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            options.forEach { (label, selected) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) colors.primary.copy(alpha = 0.18f) else colors.glassSurface.copy(alpha = 0.28f))
                        .border(0.75.dp, if (selected) colors.cyan.copy(alpha = 0.55f) else colors.glassBorder, RoundedCornerShape(14.dp))
                        .clickable { onSelect(label) }
                        .semantics { this.selected = selected }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, if (selected) colors.cyan else colors.onSurfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(colors.cyan))
                        }
                    }
                    Text(tr(label), color = colors.onSurface, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(colors.backgroundDeep.copy(alpha = 0.35f))
                    .border(0.75.dp, colors.onSurface.copy(alpha = 0.18f), CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Text(tr("Close"), color = colors.onSurface, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CardStylePreview(style: LibraryCardStyle, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    Column(
        modifier = Modifier.width(104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.backgroundDeep.copy(alpha = 0.55f))
                .border(if (selected) 2.dp else 0.75.dp, if (selected) colors.cyan else colors.glassBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .semantics { this.selected = selected }
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (style == LibraryCardStyle.STATUS_ABOVE || style == LibraryCardStyle.ON_COVER_ABOVE) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Source"), color = colors.onSurfaceVariant, fontSize = 9.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    ChapterCountBadge(readCount = 24, chapterCount = 120)
                }
            }
            if (style == LibraryCardStyle.PROGRESS_ABOVE) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(5.dp)).background(colors.onSurface.copy(alpha = 0.14f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(0.2f).background(colors.primaryAction).padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("24", color = Color(0xFFF5F7FF), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(modifier = Modifier.weight(0.8f).padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
                        Text("120", color = colors.onSurface, fontSize = 9.sp)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(colors.secondaryContainer, colors.indigo))),
                contentAlignment = Alignment.Center,
            ) {
                Text("B", color = Color(0xFFF5F7FF), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp).size(18.dp)
                        .clip(RoundedCornerShape(5.dp)).background(Color(0xBF000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(KagiriIcons.BookOpen, contentDescription = null, tint = Color(0xFFF5F7FF), modifier = Modifier.size(11.dp))
                }
                if (selected) {
                    Box(
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(20.dp)
                            .clip(CircleShape).background(if (colors.isDark) colors.cyan else colors.primaryAction),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(KagiriIcons.Check, contentDescription = tr("Selected"), tint = if (colors.isDark) Color(0xFF000000) else colors.onPrimaryAction, modifier = Modifier.size(12.dp))
                    }
                } else if (style != LibraryCardStyle.MAT) {
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                            .clip(RoundedCornerShape(5.dp)).background(Color(0xBF000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(KagiriIcons.Star, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(9.dp))
                        Text("4.5", color = Color(0xFFF5F7FF), fontSize = 9.sp)
                    }
                }
                if (style == LibraryCardStyle.ON_COVER || style == LibraryCardStyle.ON_COVER_ABOVE) {
                    Box(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                            .padding(top = 18.dp, bottom = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(tr("Book title"), color = Color(0xFFF5F7FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (style == LibraryCardStyle.PROGRESS_ABOVE) {
                    Text(
                        tr("Source"),
                        color = Color(0xFFF5F7FF),
                        fontSize = 9.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                            .clip(RoundedCornerShape(5.dp)).background(Color(0x66000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
            if (style != LibraryCardStyle.ON_COVER && style != LibraryCardStyle.ON_COVER_ABOVE) {
                Text(tr("Book title"), color = colors.onSurface, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            if (style == LibraryCardStyle.MAT || style == LibraryCardStyle.ON_COVER) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Source"), color = colors.onSurfaceVariant, fontSize = 9.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    ChapterCountBadge(readCount = 24, chapterCount = 120)
                }
            }
        }
        Text(tr(style.label), color = colors.onSurface, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

@Composable
fun LibrarySettingsScreen(settingsStore: KagiriSettingsStore, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    var columns by remember { mutableIntStateOf(settingsStore.libraryColumns) }
    var viewMode by remember { mutableStateOf(settingsStore.libraryViewMode) }
    var cardStyle by remember { mutableStateOf(settingsStore.libraryCardStyle) }
    var newestFirst by remember { mutableStateOf(settingsStore.chapterOrderNewestFirst) }
    var sheet by remember { mutableStateOf<String?>(null) }
    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header(tr("Library"), tr("Grid, covers and chapter order"), onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle(tr("Covers"), tr("Shared by the library and the catalogues"))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Column {
                        LibrarySettingsValueRow(
                            title = tr("Layout"),
                            value = if (viewMode == "list") tr("List") else tr("Grid"),
                        ) { sheet = "layout" }
                        LibrarySettingsDivider()
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tr("Columns"), color = colors.onSurface, fontSize = 14.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                                    Text(tr("From 2 to 6"), color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                                }
                                Text(columns.toString(), color = colors.cyan, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Slider(
                                value = columns.toFloat(),
                                onValueChange = {
                                    columns = normalizeLibraryColumns(kotlin.math.round(it).toInt())
                                    settingsStore.libraryColumns = columns
                                },
                                valueRange = 2f..6f,
                                steps = 3,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.cyan,
                                    activeTrackColor = colors.cyan,
                                    inactiveTrackColor = colors.glassBorder,
                                ),
                            )
                        }
                        LibrarySettingsDivider()
                        LibrarySettingsValueRow(
                            title = tr("Card style"),
                            subtitle = tr("How books look in the library, catalogues and dashboard."),
                            value = tr(cardStyle.label),
                        ) { sheet = "cardStyle" }
                    }
                }
            }
            item {
                SectionTitle(tr("Chapters"), tr("Default order of the chapter list"))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    LibrarySettingsValueRow(
                        title = tr("Chapter order"),
                        value = if (newestFirst) tr("Newest first") else tr("Oldest first"),
                    ) { sheet = "chapterOrder" }
                }
            }
        }
    }
    when (sheet) {
        "layout" -> LibraryChoiceSheet(
            title = tr("Layout"),
            subtitle = tr("Books as a grid of covers or as a list."),
            options = listOf("Grid" to (viewMode == "grid"), "List" to (viewMode == "list")),
            onSelect = { label ->
                viewMode = if (label == "List") "list" else "grid"
                settingsStore.libraryViewMode = viewMode
            },
            onClose = { sheet = null },
        )
        "chapterOrder" -> LibraryChoiceSheet(
            title = tr("Chapter order"),
            subtitle = tr("Which chapters come first in the list."),
            options = listOf("Newest first" to newestFirst, "Oldest first" to !newestFirst),
            onSelect = { label ->
                newestFirst = label == "Newest first"
                settingsStore.chapterOrderNewestFirst = newestFirst
            },
            onClose = { sheet = null },
        )
        "cardStyle" -> KagiriGlassBottomSheetOverlay(onDismiss = { sheet = null }, bottomPadding = 16.dp) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr("Card style"), color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
                    Text(tr("How books look in the library, catalogues and dashboard."), color = colors.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LibraryCardStyle.entries) { style ->
                        CardStylePreview(style = style, selected = cardStyle == style) {
                            cardStyle = style
                            settingsStore.libraryCardStyle = style
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(colors.backgroundDeep.copy(alpha = 0.35f))
                        .border(0.75.dp, colors.onSurface.copy(alpha = 0.18f), CircleShape)
                        .clickable { sheet = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tr("Close"), color = colors.onSurface, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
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
    var appUpdateNotification by remember {
        mutableStateOf(settingsStore.appUpdateNotificationEnabled)
    }
    var appUpdateInformation by remember {
        mutableStateOf(settingsStore.appUpdateInformationEnabled)
    }
    val strings = LocalKagiriStrings.current
    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header(tr("Updates"), tr("Library chapter checks"), onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle(tr("Check for updates"), tr("New chapters from sources in your library"))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tr("Automatic checks"), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(tr("Check in the background on this schedule"), color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(
                                colors = kagiriSwitchColors(),
                                checked = autoCheck,
                                onCheckedChange = {
                                    autoCheck = it
                                    settingsStore.updatesAutoCheck = it
                                    scheduleUpdatesCheck(context)
                                },
                            )
                        }
                        Text(tr("Interval"), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(6, 12, 24).forEach { hours ->
                                FilterPill(tr("Every %sh").format(hours), interval == hours) {
                                    interval = hours
                                    settingsStore.updatesIntervalHours = hours
                                    scheduleUpdatesCheck(context)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tr("Notify on new chapters"), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(tr("Send a notification when updates are found"), color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Switch(checked = notify, onCheckedChange = { notify = it; settingsStore.updatesNotify = it }, colors = kagiriSwitchColors())
                        }
                        Text(
                            tr("Checks run in the background for installed sources in your library."),
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
            item {
                SectionTitle(
                    strings.kagiriUpdateNotification,
                    strings.kagiriUpdateNotificationSubtitle,
                )
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.updateNotification, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(strings.updateNotificationHint, color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            KagiriSwitch(
                                checked = appUpdateNotification,
                                onCheckedChange = {
                                    appUpdateNotification = it
                                    settingsStore.appUpdateNotificationEnabled = it
                                    if (!it) {
                                        AppUpdateNotifier.cancel(context)
                                        AppUpdateStore(context).notifiedVersion = null
                                    }
                                },
                                contentDescription = strings.updateNotification,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.updateInformation, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(strings.updateInformationHint, color = colors.onSurfaceVariant, fontSize = 11.sp)
                            }
                            KagiriSwitch(
                                checked = appUpdateInformation,
                                onCheckedChange = {
                                    appUpdateInformation = it
                                    settingsStore.appUpdateInformationEnabled = it
                                },
                                contentDescription = strings.updateInformation,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderSettingsValueRow(title: String, value: String, onClick: () -> Unit) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = colors.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(
            value,
            color = colors.cyan,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            KagiriIcons.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ReaderSettingsSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Row {
            Text(title, color = colors.onSurface, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
            Text(valueLabel, color = colors.cyan, fontSize = 13.5.sp)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFF5F7FF),
                activeTrackColor = colors.indigo,
                inactiveTrackColor = colors.glassBorder,
            ),
        )
    }
}

@Composable
private fun ReaderSettingsToggleRow(
    title: String,
    subtitle: String = "",
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        KagiriSwitch(checked = checked, onCheckedChange = onCheckedChange, contentDescription = title)
    }
}

@Composable
private fun ReaderSettingsSectionTitle(title: String) {
    val colors = LocalKagiriColors.current
    Text(title, color = colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun ReaderSettingsScreen(settingsStore: KagiriSettingsStore, onBack: () -> Unit) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    var style by remember(settingsStore) { mutableStateOf(settingsStore.novelStyle) }
    var more by remember(settingsStore) { mutableStateOf(settingsStore.novelMore) }
    var tab by remember { mutableStateOf("Typography") }
    var showFontChoices by remember { mutableStateOf(false) }
    var novelAutoscrollSpeed by remember(settingsStore) {
        mutableIntStateOf(settingsStore.novelAutoscrollSpeedDpPerSec)
    }
    var mangaAutoscrollSpeed by remember(settingsStore) {
        mutableIntStateOf(settingsStore.mangaAutoscrollSpeedDpPerSec)
    }
    var mangaMode by remember(settingsStore) {
        mutableStateOf(
            if (settingsStore.mangaReadingMode.startsWith("paged")) "paged" else "webtoon",
        )
    }
    var margins by remember(settingsStore) { mutableStateOf(settingsStore.mangaMargins) }
    var pageCounter by remember(settingsStore) { mutableStateOf(settingsStore.mangaPageCounter) }
    var floatingNav by remember(settingsStore) { mutableStateOf(settingsStore.mangaFloatingNav) }
    var doubleTap by remember(settingsStore) { mutableStateOf(settingsStore.mangaDoubleTap) }
    var brightness by remember(settingsStore) {
        mutableIntStateOf(settingsStore.mangaImageBrightness)
    }
    var colorFilter by remember(settingsStore) { mutableStateOf(settingsStore.mangaColorFilter) }
    var mangaFullscreen by remember(settingsStore) {
        mutableStateOf(settingsStore.mangaFullscreen)
    }

    fun updateStyle(next: NovelStyleSettings) {
        val normalized = next.normalized()
        style = normalized
        settingsStore.novelStyle = normalized
    }

    fun updateMore(next: NovelMoreSettings) {
        val normalized = next.normalized()
        more = normalized
        settingsStore.novelMore = normalized
    }

    fun copyPickedFile(uri: Uri, prefix: String): Pair<String, String>? {
        val name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { prefix } ?: prefix
        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(context.filesDir, "novel-reader/$prefix-$safeName")
        return runCatching {
            target.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            target.absolutePath to name
        }.getOrNull()
    }

    val customFontLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            copyPickedFile(uri, "font")?.let { (path, name) ->
                updateStyle(
                    style.copy(
                        fontFamily = "custom",
                        customFontPath = path,
                        customFontName = name,
                    ),
                )
            }
        }
    }
    val customBackgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            copyPickedFile(uri, "background")?.let { (path, name) ->
                updateStyle(
                    style.copy(
                        customBackgroundPath = path,
                        customBackgroundName = name,
                    ),
                )
            }
        }
    }

    val previewFontFamily = remember(style.customFontPath, style.fontFamily) {
        val custom = if (style.fontFamily == "custom" && style.customFontPath.isNotBlank()) {
            runCatching { FontFamily(Font(File(style.customFontPath))) }.getOrNull()
        } else {
            null
        }
        custom ?: when (style.fontFamily) {
            "serif" -> FontFamily.Serif
            "sans" -> FontFamily.SansSerif
            "mono" -> FontFamily.Monospace
            else -> FontFamily.Default
        }
    }
    val previewBackgroundColor = if (style.backgroundColor == "theme") {
        null
    } else {
        novelColor(style.backgroundColor, colors.backgroundDeep)
    }
    val previewHeaderColor = previewBackgroundColor?.let { background ->
        val luminance = 0.299f * background.red + 0.587f * background.green +
            0.114f * background.blue
        if (luminance > 0.55f) Color(0xFF18202C) else Color(0xFFF5F7FF)
    } ?: colors.onSurface
    val fontLabel = when (style.fontFamily) {
        "serif" -> tr("Serif")
        "sans" -> tr("Sans")
        "mono" -> tr("Mono")
        "custom" -> tr("Custom")
        else -> tr("Default")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header(tr("Reader"), tr("Typography, layout and theme"), onBack)
        LazyColumn(
            contentPadding = PaddingValues(
                start = KagiriDimens.PageMargin,
                end = KagiriDimens.PageMargin,
                top = 4.dp,
                bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                KagiriGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (previewBackgroundColor != null) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(previewBackgroundColor),
                            )
                        }
                        if (style.customBackgroundPath.isNotBlank()) {
                            AsyncImage(
                                model = File(style.customBackgroundPath),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(colors.backgroundDeep.copy(alpha = 0.42f)),
                            )
                        }
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                tr("Live preview"),
                                color = previewHeaderColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${fontLabel.lowercase(Locale.US)} · ${style.fontSizeSp} sp · " +
                                    String.format(
                                        Locale.US,
                                        "%.2f×",
                                        style.lineHeightPercent / 100f,
                                    ),
                                color = previewHeaderColor.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                tr(
                                    "The rain had stopped by the time she reached the old " +
                                        "library, and the smell of wet paper rose to meet her " +
                                        "at the door.",
                                ),
                                style = TextStyle(
                                    color = novelColor(style.textColor, colors.onSurface),
                                    fontSize = style.fontSizeSp.sp,
                                    lineHeight = (
                                        style.fontSizeSp * style.lineHeightPercent / 100f
                                        ).sp,
                                    fontFamily = previewFontFamily,
                                    fontWeight = if (style.bold) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    fontStyle = if (style.italic) {
                                        FontStyle.Italic
                                    } else {
                                        FontStyle.Normal
                                    },
                                    letterSpacing = (style.letterSpacingEm100 / 100f).sp,
                                    textDecoration = if (style.underline) {
                                        TextDecoration.Underline
                                    } else {
                                        TextDecoration.None
                                    },
                                    textAlign = if (style.justify) {
                                        TextAlign.Justify
                                    } else {
                                        TextAlign.Start
                                    },
                                    hyphens = if (style.hyphenation) {
                                        Hyphens.Auto
                                    } else {
                                        Hyphens.None
                                    },
                                    lineBreak = if (style.hyphenation) {
                                        LineBreak.Paragraph
                                    } else {
                                        LineBreak.Simple
                                    },
                                    shadow = if (style.shadow) {
                                        Shadow(
                                            color = Color.Black.copy(alpha = 0.55f),
                                            offset = Offset(1f, 2f),
                                            blurRadius = 3f,
                                        )
                                    } else {
                                        null
                                    },
                                ),
                            )
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("Typography", "Layout", "Colors", "Reading")) { label ->
                        FilterPill(
                            label = tr(label),
                            selected = tab == label,
                            filledWhenSelected = true,
                            height = 38.dp,
                            fontSize = 13.5.sp,
                        ) { tab = label }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReaderSettingsSectionTitle(tr(tab))
                    KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            when (tab) {
                                "Typography" -> {
                                    ReaderSettingsValueRow(tr("Font"), fontLabel) {
                                        showFontChoices = !showFontChoices
                                    }
                                    AnimatedVisibility(visible = showFontChoices) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            listOf(
                                                "default" to "Default",
                                                "serif" to "Serif",
                                                "sans" to "Sans",
                                                "mono" to "Mono",
                                            ).forEach { (value, label) ->
                                                FilterPill(
                                                    label = tr(label),
                                                    selected = style.fontFamily == value,
                                                    filledWhenSelected = true,
                                                    height = 36.dp,
                                                    fontSize = 13.sp,
                                                ) {
                                                    updateStyle(style.copy(fontFamily = value))
                                                }
                                            }
                                        }
                                    }
                                    ReaderSettingsValueRow(
                                        tr("Custom font"),
                                        style.customFontName.ifBlank { tr("Not selected") },
                                    ) {
                                        customFontLauncher.launch(
                                            arrayOf(
                                                "font/*",
                                                "application/x-font-ttf",
                                                "application/x-font-otf",
                                                "application/octet-stream",
                                            ),
                                        )
                                    }
                                    ReaderSettingsSliderRow(
                                        tr("Font size"),
                                        "${style.fontSizeSp} sp",
                                        style.fontSizeSp.toFloat(),
                                        12f..30f,
                                        17,
                                    ) { updateStyle(style.copy(fontSizeSp = it.toInt())) }
                                    ReaderSettingsSliderRow(
                                        tr("Line spacing"),
                                        String.format(
                                            Locale.US,
                                            "%.2f×",
                                            style.lineHeightPercent / 100f,
                                        ),
                                        style.lineHeightPercent.toFloat(),
                                        100f..220f,
                                        23,
                                    ) {
                                        updateStyle(
                                            style.copy(lineHeightPercent = it.toInt()),
                                        )
                                    }
                                    ReaderSettingsSliderRow(
                                        tr("Paragraph spacing"),
                                        "${style.paragraphSpacingDp} dp",
                                        style.paragraphSpacingDp.toFloat(),
                                        0f..48f,
                                        23,
                                    ) {
                                        updateStyle(
                                            style.copy(paragraphSpacingDp = it.toInt()),
                                        )
                                    }
                                    ReaderSettingsSliderRow(
                                        tr("Letter spacing"),
                                        String.format(
                                            Locale.US,
                                            "%.2f em",
                                            style.letterSpacingEm100 / 100f,
                                        ),
                                        style.letterSpacingEm100.toFloat(),
                                        0f..30f,
                                        29,
                                    ) {
                                        updateStyle(
                                            style.copy(letterSpacingEm100 = it.toInt()),
                                        )
                                    }
                                    ReaderSettingsToggleRow(tr("Bold"), checked = style.bold) {
                                        updateStyle(style.copy(bold = it))
                                    }
                                    ReaderSettingsToggleRow(tr("Italic"), checked = style.italic) {
                                        updateStyle(style.copy(italic = it))
                                    }
                                    ReaderSettingsToggleRow(
                                        tr("Underline"),
                                        checked = style.underline,
                                    ) { updateStyle(style.copy(underline = it)) }
                                    ReaderSettingsToggleRow(tr("Shadow"), checked = style.shadow) {
                                        updateStyle(style.copy(shadow = it))
                                    }
                                }

                                "Layout" -> {
                                    ReaderSettingsSliderRow(
                                        tr("Left margin"),
                                        "${style.leftMarginDp} dp",
                                        style.leftMarginDp.toFloat(),
                                        0f..64f,
                                        31,
                                    ) { updateStyle(style.copy(leftMarginDp = it.toInt())) }
                                    ReaderSettingsSliderRow(
                                        tr("Right margin"),
                                        "${style.rightMarginDp} dp",
                                        style.rightMarginDp.toFloat(),
                                        0f..64f,
                                        31,
                                    ) { updateStyle(style.copy(rightMarginDp = it.toInt())) }
                                    ReaderSettingsSliderRow(
                                        tr("Top margin"),
                                        "${style.topMarginDp} dp",
                                        style.topMarginDp.toFloat(),
                                        0f..64f,
                                        31,
                                    ) { updateStyle(style.copy(topMarginDp = it.toInt())) }
                                    ReaderSettingsSliderRow(
                                        tr("Bottom margin"),
                                        "${style.bottomMarginDp} dp",
                                        style.bottomMarginDp.toFloat(),
                                        0f..64f,
                                        31,
                                    ) { updateStyle(style.copy(bottomMarginDp = it.toInt())) }
                                    ReaderSettingsToggleRow(
                                        tr("Justify"),
                                        checked = style.justify,
                                    ) { updateStyle(style.copy(justify = it)) }
                                    ReaderSettingsToggleRow(
                                        tr("Hyphenation"),
                                        checked = style.hyphenation,
                                    ) { updateStyle(style.copy(hyphenation = it)) }
                                    ReaderSettingsToggleRow(
                                        tr("Paragraph indent"),
                                        checked = style.paragraphIndent,
                                    ) { updateStyle(style.copy(paragraphIndent = it)) }
                                    ReaderSettingsToggleRow(
                                        tr("First-letter bold"),
                                        checked = style.firstLetterBold,
                                    ) { updateStyle(style.copy(firstLetterBold = it)) }
                                    ReaderSettingsToggleRow(
                                        tr("Split sentences"),
                                        checked = style.splitSentences,
                                    ) { updateStyle(style.copy(splitSentences = it)) }
                                }

                                "Colors" -> {
                                    ColorPalette(tr("Text color"), NovelTextColors, style.textColor) {
                                        updateStyle(style.copy(textColor = it))
                                    }
                                    ColorPalette(
                                        tr("Background"),
                                        NovelBackgroundColors,
                                        style.backgroundColor,
                                    ) {
                                        updateStyle(
                                            style.copy(
                                                backgroundColor = it,
                                                customBackgroundPath = "",
                                                customBackgroundName = "",
                                            ),
                                        )
                                    }
                                    ReaderSettingsValueRow(
                                        tr("Custom background"),
                                        style.customBackgroundName.ifBlank { tr("Not selected") },
                                    ) {
                                        customBackgroundLauncher.launch(arrayOf("image/*"))
                                    }
                                }

                                else -> {
                                    ReaderSettingsToggleRow(
                                        tr("Keep screen on"),
                                        checked = more.keepScreenOn,
                                    ) { updateMore(more.copy(keepScreenOn = it)) }
                                    ReaderSettingsToggleRow(
                                        tr("Fullscreen"),
                                        tr("Hides the system bars while the menu is closed"),
                                        more.fullscreen,
                                    ) { updateMore(more.copy(fullscreen = it)) }
                                    ReaderSettingsToggleRow(
                                        tr("Selectable text"),
                                        tr("Long-press to select and copy text"),
                                        more.selectableText,
                                    ) { updateMore(more.copy(selectableText = it)) }
                                    Text(
                                        tr("Menu opens with"),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.5.sp,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                    Row(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf(1 to tr("1 tap"), 2 to tr("2 taps")).forEach { (value, label) ->
                                            FilterPill(
                                                label = label,
                                                selected = more.menuTapCount == value,
                                                filledWhenSelected = true,
                                                height = 38.dp,
                                                fontSize = 13.5.sp,
                                            ) { updateMore(more.copy(menuTapCount = value)) }
                                        }
                                    }
                                    ReaderSettingsSliderRow(
                                        tr("Autoscroll speed"),
                                        "$novelAutoscrollSpeed dp/s",
                                        novelAutoscrollSpeed.toFloat(),
                                        MIN_AUTOSCROLL_SPEED_DP_PER_SEC.toFloat()..
                                            MAX_AUTOSCROLL_SPEED_DP_PER_SEC.toFloat(),
                                        37,
                                    ) {
                                        novelAutoscrollSpeed =
                                            normalizeAutoscrollSpeedDpPerSec(it.toInt())
                                        settingsStore.novelAutoscrollSpeedDpPerSec =
                                            novelAutoscrollSpeed
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (tab == "Colors") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReaderSettingsSectionTitle(tr("Reset"))
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            ReaderSettingsValueRow(tr("Reset style"), "") {
                                updateStyle(NovelStyleSettings())
                                updateMore(
                                    NovelMoreSettings(
                                        readingMode = more.readingMode,
                                        manualHighlight = more.manualHighlight,
                                    ),
                                )
                                novelAutoscrollSpeed = DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC
                                settingsStore.novelAutoscrollSpeedDpPerSec =
                                    novelAutoscrollSpeed
                                showFontChoices = false
                            }
                        }
                    }
                }
            }

            if (tab == "Reading") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReaderSettingsSectionTitle(tr("Manga settings"))
                        KagiriGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReaderSettingsSliderRow(
                                    tr("Autoscroll speed"),
                                    "$mangaAutoscrollSpeed dp/s",
                                    mangaAutoscrollSpeed.toFloat(),
                                    MIN_AUTOSCROLL_SPEED_DP_PER_SEC.toFloat()..
                                        MAX_AUTOSCROLL_SPEED_DP_PER_SEC.toFloat(),
                                    37,
                                ) {
                                    mangaAutoscrollSpeed =
                                        normalizeAutoscrollSpeedDpPerSec(it.toInt())
                                    settingsStore.mangaAutoscrollSpeedDpPerSec =
                                        mangaAutoscrollSpeed
                                }
                                Text(
                                    tr("Reading mode"),
                                    color = colors.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("webtoon" to "Webtoon", "paged" to "Paged")
                                        .forEach { (value, label) ->
                                            FilterPill(tr(label), mangaMode == value) {
                                                mangaMode = value
                                                settingsStore.mangaReadingMode = value
                                            }
                                        }
                                }
                                Text(
                                    tr("Double tap"),
                                    color = colors.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("zoom" to "Zoom", "nothing" to "Nothing")
                                        .forEach { (value, label) ->
                                            FilterPill(tr(label), doubleTap == value) {
                                                doubleTap = value
                                                settingsStore.mangaDoubleTap = value
                                            }
                                        }
                                }
                                Text(
                                    tr("Margins"),
                                    color = colors.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "none" to "None",
                                        "small" to "Small",
                                        "medium" to "Medium",
                                        "large" to "Large",
                                    ).forEach { (value, label) ->
                                        FilterPill(tr(label), margins == value) {
                                            margins = value
                                            settingsStore.mangaMargins = value
                                        }
                                    }
                                }
                                ReaderSettingsToggleRow(
                                    tr("Page counter"),
                                    checked = pageCounter,
                                ) {
                                    pageCounter = it
                                    settingsStore.mangaPageCounter = it
                                }
                                ReaderSettingsToggleRow(
                                    tr("Floating Navigation"),
                                    checked = floatingNav,
                                ) {
                                    floatingNav = it
                                    settingsStore.mangaFloatingNav = it
                                }
                                ReaderSettingsSliderRow(
                                    tr("Image brightness"),
                                    "$brightness%",
                                    brightness.toFloat(),
                                    20f..100f,
                                    15,
                                ) {
                                    brightness = ((it / 5f).toInt() * 5).coerceIn(20, 100)
                                    settingsStore.mangaImageBrightness = brightness
                                }
                                Text(
                                    tr("Color filter"),
                                    color = colors.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        "none" to "None",
                                        "grayscale" to "Grayscale",
                                        "sepia" to "Sepia",
                                        "invert" to "Invert",
                                    ).forEach { (value, label) ->
                                        FilterPill(tr(label), colorFilter == value) {
                                            colorFilter = value
                                            settingsStore.mangaColorFilter = value
                                        }
                                    }
                                }
                                ReaderSettingsToggleRow(
                                    tr("Fullscreen"),
                                    tr("Hide system bars while the menu is closed"),
                                    mangaFullscreen,
                                ) {
                                    mangaFullscreen = it
                                    settingsStore.mangaFullscreen = it
                                }
                            }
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
private fun GlassSheetDialog(
    title: String,
    message: String? = null,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit = {},
) {
    val colors = LocalKagiriColors.current
    KagiriGlassBottomSheetOverlay(onDismiss = onDismiss, bottomPadding = 16.dp, cornerRadius = 26.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                if (message != null) {
                    Text(message, color = colors.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
            }
            content()
        }
    }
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
    GlassSheetDialog(title = title, message = message, onDismiss = onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.weight(1f).height(40.dp).clip(CircleShape)
                    .background(colors.onSurface.copy(alpha = 0.07f))
                    .border(0.75.dp, colors.onSurface.copy(alpha = 0.20f), CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(tr("Cancel"), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier.weight(1f).height(40.dp).clip(CircleShape)
                    .background(colors.danger.copy(alpha = 0.18f))
                    .border(0.75.dp, colors.danger.copy(alpha = 0.55f), CircleShape)
                    .clickable(onClick = onConfirm),
                contentAlignment = Alignment.Center,
            ) {
                Text(confirmLabel, color = colors.danger, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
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
            .onFailure { message = tr("Could not measure storage: %s").format(it.message) }
        loading = false
    }

    LaunchedEffect(Unit) { refresh() }

    fun bucketTitle(bucket: StorageBucket): String = when (bucket) {
        StorageBucket.DATABASE -> tr("Database")
        StorageBucket.IMAGE_CACHE -> tr("Image cache")
        StorageBucket.OFFLINE_TEXTS -> tr("Offline texts")
        StorageBucket.OFFLINE_MANGA -> tr("Offline manga")
        StorageBucket.MANGA_TRANSLATIONS -> tr("Manga translations")
    }

    fun bucketWarning(bucket: StorageBucket): String = when (bucket) {
        StorageBucket.IMAGE_CACHE ->
            tr("Covers and page images are removed and downloaded again when needed.")
        StorageBucket.OFFLINE_MANGA ->
            tr("Downloaded manga pages are removed. Translations and library books stay.")
        StorageBucket.MANGA_TRANSLATIONS ->
            tr(
                "Translated manga pages and manga translation cache are removed. " +
                    "Downloaded chapters stay and can be translated again. " +
                    "Light-novel translations are not touched.",
            )
        else -> ""
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header(tr("Data and storage"), tr("What the app keeps on this device"), onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle(tr("Storage"), tr("Total: %s").format(formatStorageSize(snapshot?.totalBytes ?: 0L)))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        if (loading && snapshot == null) {
                            Text(
                                tr("Loading…"),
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
                                            tr("Size: %s").format(formatStorageSize(bytes)),
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                        )
                                    }
                                    if (clearable) {
                                        Text(
                                            tr("Clear"),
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
                                            tr("Not supported"),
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
                    tr("Library entries and reading progress are not touched by the cache buckets."),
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
                    tr("Out-of-library data"),
                    tr(
                        "Books removed from the library still keep downloads, " +
                            "translations, covers and history",
                    ),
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
                                tr("Loading…")
                            } else {
                                tr("%s books · %s orphan folders · %s").format(
                                    out.bookCount,
                                    out.orphanFolderCount,
                                    formatStorageSize(out.bytes),
                                )
                            },
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        val enabled = out != null &&
                            (out.bookCount > 0 || out.orphanFolderCount > 0) && !clearing
                        Text(
                            tr("Clear"),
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
            title = tr("Clear %s?").format(bucketTitle(bucket).lowercase()),
            message = tr("This cannot be undone. %s %s will be freed.").format(
                bucketWarning(bucket),
                formatStorageSize(snapshot?.bytesFor(bucket) ?: 0L),
            ),
            confirmLabel = tr("Clear"),
            onDismiss = { pendingBucket = null },
            onConfirm = {
                pendingBucket = null
                clearing = true
                scope.launch {
                    onClearBucket(bucket)
                        .onSuccess { freed ->
                            message = tr("Freed %s.").format(formatStorageSize(freed))
                        }
                        .onFailure { message = tr("Could not remove data: %s").format(it.message) }
                    clearing = false
                    refresh()
                }
            },
        )
    }
    if (pendingOutOfLibrary) {
        ConfirmClearDialog(
            title = tr("Remove residual data?"),
            message = tr(
                "This deletes out-of-library books together with their downloads, " +
                    "translations, covers, history and cached chapters. Library books are " +
                    "not touched. This cannot be undone.",
            ),
            confirmLabel = tr("Clear"),
            onDismiss = { pendingOutOfLibrary = false },
            onConfirm = {
                pendingOutOfLibrary = false
                clearing = true
                scope.launch {
                    onClearOutOfLibrary()
                        .onSuccess { freed ->
                            message = tr("Freed %s.").format(formatStorageSize(freed))
                        }
                        .onFailure { message = tr("Could not remove data: %s").format(it.message) }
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
    enabled: Boolean = true,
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
            Text(
                title,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled, colors = kagiriSwitchColors())
    }
}

/** Row that expands inline to a slider; no overlay dialog. */
@Composable
private fun BackupSliderRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Int,
    valueRange: IntRange,
    minLabel: String,
    maxLabel: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit = {},
) {
    val colors = LocalKagiriColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
            }
            Text(valueLabel, color = colors.cyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            Icon(
                KagiriIcons.ChevronDown,
                contentDescription = if (expanded) tr("Collapse %s").format(title) else tr("Expand %s").format(title),
                tint = colors.cyan,
                modifier = Modifier.size(18.dp)
                    .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Slider(
                    value = value.toFloat(),
                    onValueChange = { onValueChange(it.toInt().coerceIn(valueRange)) },
                    onValueChangeFinished = onValueChangeFinished,
                    valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
                    steps = valueRange.last - valueRange.first - 1,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFFF5F7FF),
                        activeTrackColor = colors.indigo,
                        inactiveTrackColor = colors.glassBorder,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(minLabel, color = colors.onSurfaceVariant, fontSize = 11.sp)
                    Text(maxLabel, color = colors.onSurfaceVariant, fontSize = 11.sp)
                }
            }
        }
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
        tr("Never")
    } else {
        SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault()).format(Date(epochMs))
    }

private fun backupIntervalLabel(days: Int): String =
    if (days <= 1) tr("Every day") else tr("Every %s days").format(days)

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
    var intervalDays by remember { mutableIntStateOf(store.intervalDays) }
    var maxFiles by remember { mutableIntStateOf(store.maxBackupFiles) }
    var lastManual by remember { mutableStateOf(store.lastManualBackupAt) }
    var lastAuto by remember { mutableStateOf(store.lastAutoBackupAt) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var intervalExpanded by remember { mutableStateOf(false) }
    var maxFilesExpanded by remember { mutableStateOf(false) }
    var pendingRestoreText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (autoEnabled && !store.hasFolderAccess()) {
            autoEnabled = false
            store.autoBackupEnabled = false
            folderAccess = false
            AutoBackupScheduler.apply(context)
        }
    }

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
                    } ?: error(tr("Could not write backup"))
                    store.lastManualBackupAt = System.currentTimeMillis()
                    lastManual = store.lastManualBackupAt
                    tr("Backup saved.")
                }.getOrElse { tr("Backup failed: %s").format(it.message) }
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
                        ?: error(tr("Could not read backup"))
                }.onSuccess { pendingRestoreText = it }
                    .onFailure { message = tr("Merge failed: %s").format(it.message) }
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
                    ?.ifBlank { tr("Selected folder") }
                    ?: tr("Selected folder")
                folderName = store.folderName
                folderAccess = store.hasFolderAccess()
                AutoBackupScheduler.apply(context)
                message = null
            } else {
                message = tr("Could not keep access to that folder. Choose another one.")
            }
        }
    }

    val status = when {
        !autoEnabled -> tr("Off")
        store.folderUri.isBlank() -> tr("Folder not selected")
        !folderAccess -> tr("Folder access lost")
        else -> tr("Scheduled")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Batch3Header(tr("Backup"), tr("Backup and merge"), onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = KagiriDimens.PageMargin, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionTitle(
                    tr("Manual backup"),
                    tr("Save a copy now or merge one you made earlier."),
                )
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupValueRow(
                            tr("Backup data"),
                            tr("Opens the file explorer to choose where to save"),
                            if (busy) tr("In progress…") else "",
                        ) { if (!busy) exportLauncher.launch("kagiri-backup.json") }
                        Batch3Divider()
                        BackupValueRow(
                            tr("Merge backup"),
                            tr("Opens the file explorer to merge a backup into this library"),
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
                    tr("What to include"),
                    tr(
                        "Used by every manual and automatic backup. Settings include " +
                            "appearance, reader and translation preferences plus prompt presets.",
                    ),
                )
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupToggleRow(
                            tr("Include covers"),
                            tr(
                                "Save downloaded covers so the library does not fetch them again. " +
                                    "Manga pages are never included.",
                            ),
                            categories.includeCovers,
                        ) { updateCategories(categories.copy(includeCovers = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            tr("Include settings"),
                            tr("Include preferences. API keys are excluded unless enabled below."),
                            categories.includeSettings,
                        ) { updateCategories(categories.copy(includeSettings = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            tr("Include API keys"),
                            tr(
                                "Off by default. When on, translation API keys are stored as " +
                                    "plain text in the backup file — anyone with the file can use them.",
                            ),
                            categories.includeApiKeys,
                        ) { updateCategories(categories.copy(includeApiKeys = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            tr("Include plugins"),
                            tr("Include Lua scraper plugins"),
                            categories.includePlugins,
                        ) { updateCategories(categories.copy(includePlugins = it)) }
                        Batch3Divider()
                        BackupToggleRow(
                            tr("History-only books"),
                            tr("Include books that are not in the library"),
                            categories.includeHistoryOnlyBooks,
                        ) { updateCategories(categories.copy(includeHistoryOnlyBooks = it)) }
                    }
                }
            }
            item {
                SectionTitle(tr("Auto backup"), tr("Runs in the background on a schedule"))
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupToggleRow(
                            tr("Enable auto backup"),
                            if (folderAccess) {
                                tr("Turning this off cancels scheduled backups")
                            } else {
                                tr("Choose a backup folder first")
                            },
                            autoEnabled,
                            enabled = folderAccess,
                        ) { enabled ->
                            if (enabled && !store.hasFolderAccess()) return@BackupToggleRow
                            autoEnabled = enabled
                            store.autoBackupEnabled = enabled
                            folderAccess = store.hasFolderAccess()
                            AutoBackupScheduler.apply(context)
                        }
                        Batch3Divider()
                        BackupValueRow(
                            tr("Backup folder"),
                            if (folderAccess) {
                                folderName.ifBlank { tr("Selected folder") }
                            } else {
                                tr("Not selected")
                            },
                            tr("Choose"),
                        ) { folderLauncher.launch(null) }
                        Batch3Divider()
                        BackupSliderRow(
                            title = tr("Backup interval"),
                            subtitle = tr("How often a backup is made."),
                            valueLabel = backupIntervalLabel(intervalDays),
                            value = intervalDays,
                            valueRange = BackupSettingsStore.MIN_INTERVAL_DAYS..
                                BackupSettingsStore.MAX_INTERVAL_DAYS,
                            minLabel = tr("1 day"),
                            maxLabel = tr("30 days"),
                            expanded = intervalExpanded,
                            onToggleExpanded = { intervalExpanded = !intervalExpanded },
                            onValueChange = { days ->
                                intervalDays = days
                                store.intervalDays = days
                            },
                            onValueChangeFinished = { AutoBackupScheduler.apply(context) },
                        )
                        Batch3Divider()
                        BackupSliderRow(
                            title = tr("Max backup files"),
                            subtitle = tr("Only Kagiri files beyond the limit are deleted."),
                            valueLabel = if (maxFiles == 1) tr("1 file") else tr("%s files").format(maxFiles),
                            value = maxFiles,
                            valueRange = 1..BackupSettingsStore.MAX_BACKUP_FILES,
                            minLabel = tr("1 file"),
                            maxLabel = tr("30 files"),
                            expanded = maxFilesExpanded,
                            onToggleExpanded = { maxFilesExpanded = !maxFilesExpanded },
                            onValueChange = { files ->
                                maxFiles = files
                                store.maxBackupFiles = files
                            },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (!folderAccess) {
                        tr(
                            "Choose a backup folder to enable automatic backups. " +
                                "The shortest interval is 1 day.",
                        )
                    } else {
                        tr(
                            "The shortest interval is 1 day. Only Kagiri files beyond " +
                                "the limit are deleted.",
                        )
                    },
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
            item {
                SectionTitle(tr("Status"), status)
                Spacer(Modifier.height(10.dp))
                KagiriGlassSurface(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    Column {
                        BackupValueRow(
                            tr("Last manual backup"),
                            "",
                            formatBackupTime(lastManual),
                        ) {}
                        Batch3Divider()
                        BackupValueRow(
                            tr("Last automatic backup"),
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
        GlassSheetDialog(
            title = tr("Merge this backup?"),
            message = tr(
                "Existing books stay; matching books are updated. Books, chapters, " +
                    "progress, tracker links and reading stats are merged. Settings " +
                    "and local book files from the backup replace the current ones " +
                    "for the categories enabled above. API keys are only replaced " +
                    "when the backup contains them and that category is on; otherwise " +
                    "your current keys are kept. Books added after the backup stay.",
            ),
            onDismiss = { pendingRestoreText = null },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1f).height(40.dp).clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.07f))
                        .border(0.75.dp, colors.onSurface.copy(alpha = 0.20f), CircleShape)
                        .clickable { pendingRestoreText = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(tr("Cancel"), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                KagiriPrimaryButton(
                    text = tr("Merge"),
                    onClick = {
                        pendingRestoreText = null
                        busy = true
                        scope.launch {
                            message = onImportBackupData(text)
                                .getOrElse { tr("Merge failed: %s").format(it.message) }
                            busy = false
                        }
                    },
                    modifier = Modifier.weight(1f).height(40.dp),
                )
            }
        }
    }

}

@Composable
fun AboutSettingsScreen(
    onExportLogs: suspend () -> String?,
    onBack: () -> Unit,
    appUpdateAvailable: Boolean = false,
    onAppUpdateClick: () -> Unit = {},
    onAppUpdateFound: (AppUpdateAvailable) -> Unit = {},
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
        scope.launch {
            val result = checkAppUpdate(BuildConfig.VERSION_NAME)
            checking = false
            when (result) {
                is AppUpdateResult.Available -> {
                    updateMessage = null
                    onAppUpdateFound(result.update)
                }
                is AppUpdateResult.UpToDate -> updateMessage =
                    strings.upToDate.format(
                        BuildConfig.VERSION_NAME.removeSuffix("-lite"),
                    )
                AppUpdateResult.NoReleases -> updateMessage =
                    strings.noReleaseYet.format(
                        BuildConfig.VERSION_NAME.removeSuffix("-lite"),
                    )
                is AppUpdateResult.Error -> updateMessage =
                    strings.updateCheckFailed.format(result.message)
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
                            putExtra(Intent.EXTRA_SUBJECT, tr("Kagiri logs"))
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
        badge: String? = null,
        onBadgeClick: () -> Unit = {},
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
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.primaryActionBrush())
                        .border(0.75.dp, colors.activeBorder, CircleShape)
                        .clickable(onClick = onBadgeClick)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        badge,
                        color = colors.onPrimaryAction,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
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
                            badge = if (appUpdateAvailable) {
                                strings.updateAction
                            } else {
                                null
                            },
                            onBadgeClick = onAppUpdateClick,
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
