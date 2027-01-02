package ranarth.kagiri.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import java.util.Locale
import ranarth.kagiri.core.MAX_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.MIN_AUTOSCROLL_SPEED_DP_PER_SEC
import ranarth.kagiri.core.NovelMoreSettings
import ranarth.kagiri.core.normalizeAutoscrollSpeedDpPerSec
import ranarth.kagiri.core.NovelStyleSettings
import ranarth.kagiri.core.NovelTtsSettings
import ranarth.kagiri.core.TranslationLanguages
import ranarth.kagiri.core.TranslationProviderOptions
import ranarth.kagiri.core.TtsVoicePreset
import ranarth.kagiri.core.translationLanguageName
import ranarth.kagiri.core.translationProviderLabel
import ranarth.kagiri.ui.tr
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.kagiriSliderColors
import ranarth.kagiri.ui.components.kagiriSwitchColors
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.LocalKagiriColors

data class TtsVoiceUi(
    val id: String,
    val name: String,
    val enginePackage: String,
    val engineLabel: String,
    val locale: Locale,
    val quality: Int,
    val networkRequired: Boolean,
)

data class TtsEngineUi(val packageName: String, val label: String)

@Composable
internal fun NovelSheetShell(
    title: String,
    subtitle: String,
    hazeState: HazeState,
    onClose: () -> Unit,
    headerAction: String? = null,
    onHeaderAction: () -> Unit = {},
    footer: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.38f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            hazeState = hazeState,
            blurRadius = 36.dp,
            tintAlpha = 0.66f,
            frostingAlphaFactor = 0.95f,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            title,
                            color = colors.onSurface,
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                subtitle,
                                color = colors.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                    if (headerAction != null) {
                        Text(
                            headerAction,
                            color = colors.cyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onHeaderAction)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    content()
                }
                Spacer(Modifier.height(14.dp))
                footer()
            }
        }
    }
}

@Composable
internal fun NovelSheetFooter(
    closeLabel: String,
    saveLabel: String,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        KagiriSecondaryButton(closeLabel, onClose, Modifier.weight(1f))
        KagiriPrimaryButton(saveLabel, onSave, Modifier.weight(1f))
    }
}

@Composable
private fun SectionHeader(
    label: String,
    expanded: Boolean,
    value: String? = null,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (expanded) colors.onSurface.copy(alpha = 0.07f) else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            label,
            color = colors.onSurfaceVariant,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.05f),
        )
        if (!value.isNullOrBlank()) {
            Text(
                tr(value),
                color = colors.cyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.weight(1.45f),
            )
        }
        Icon(
            if (expanded) KagiriIcons.ChevronDown else KagiriIcons.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun ChoicePills(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (active) colors.primary else colors.onSurface.copy(alpha = 0.05f),
                    )
                    .border(
                        0.75.dp,
                        if (active) colors.activeBorder else colors.glassBorder,
                        RoundedCornerShape(50),
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    tr(option),
                    color = if (active) Color.White else colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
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
                Text(subtitle, color = colors.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = kagiriSwitchColors(),
        )
    }
}

@Composable
private fun SliderRow(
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
            Text(title, color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(valueLabel, color = colors.cyan, fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = kagiriSliderColors(),
        )
    }
}

@Composable
private fun ValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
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
            tr(value),
            color = colors.cyan,
            fontSize = 13.sp,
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
internal fun NovelMoreSheet(
    draft: NovelMoreSettings,
    hazeState: HazeState,
    onDraftChange: (NovelMoreSettings) -> Unit,
    onOpenGlossary: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var expanded by remember { mutableStateOf<String?>(null) }
    fun toggle(name: String) {
        expanded = if (expanded == name) null else name
    }
    NovelSheetShell(
        title = tr("More"),
        subtitle = tr("Highlighting and extra reading options"),
        hazeState = hazeState,
        onClose = onClose,
        footer = { NovelSheetFooter(tr("Close"), tr("Save"), onClose, onSave) },
    ) {
        SectionHeader(tr("TOOLS"), expanded == "tools") { toggle("tools") }
        if (expanded == "tools") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenGlossary)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (colors.isDark) colors.contentSurfaceElevated else colors.primary.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        KagiriIcons.Translate,
                        contentDescription = null,
                        tint = colors.cyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Glossary",
                        color = colors.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        tr("Rename terms across this book with rules"),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.5.sp,
                    )
                }
                Icon(
                    KagiriIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        SectionHeader(tr("READING MODE"), expanded == "mode") { toggle("mode") }
        if (expanded == "mode") {
            ChoicePills(
                options = listOf("Feed", "Pages"),
                selected = if (draft.readingMode == "pages") "Pages" else "Feed",
            ) { choice ->
                onDraftChange(
                    draft.copy(readingMode = if (choice == "Pages") "pages" else "feed"),
                )
            }
        }
        SectionHeader(
            tr("AUTO SCROLL FLOATING"),
            expanded == "autoscroll",
            if (draft.autoscrollFloatingEnabled) "On" else "Off",
        ) { toggle("autoscroll") }
        if (expanded == "autoscroll") {
            ToggleRow(
                tr("Auto scroll floating"),
                tr("Show the floating auto scroll button while reading"),
                draft.autoscrollFloatingEnabled,
            ) { onDraftChange(draft.copy(autoscrollFloatingEnabled = it)) }
            SliderRow(
                title = tr("Autoscroll speed"),
                valueLabel = "${draft.autoscrollSpeedDpPerSec} dp/s",
                value = draft.autoscrollSpeedDpPerSec.toFloat(),
                range = MIN_AUTOSCROLL_SPEED_DP_PER_SEC.toFloat()..
                    MAX_AUTOSCROLL_SPEED_DP_PER_SEC.toFloat(),
                steps = 37,
            ) {
                onDraftChange(
                    draft.copy(
                        autoscrollSpeedDpPerSec =
                            normalizeAutoscrollSpeedDpPerSec(it.toInt()),
                    ),
                )
            }
        }
        SectionHeader(tr("READING"), expanded == "reading") { toggle("reading") }
        if (expanded == "reading") {
            ToggleRow(tr("Keep screen on"), checked = draft.keepScreenOn) {
                onDraftChange(draft.copy(keepScreenOn = it))
            }
            ToggleRow(
                tr("Fullscreen"),
                tr("Hides the system bars while the menu is closed"),
                draft.fullscreen,
            ) { onDraftChange(draft.copy(fullscreen = it)) }
            ToggleRow(
                tr("Selectable text"),
                tr("Long-press to select and copy text"),
                draft.selectableText,
            ) { onDraftChange(draft.copy(selectableText = it)) }
            Text(
                tr("Menu opens with"),
                color = colors.onSurfaceVariant,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
            ChoicePills(
                options = listOf("1 tap", "2 taps"),
                selected = if (draft.menuTapCount == 2) "2 taps" else "1 tap",
            ) { choice ->
                onDraftChange(draft.copy(menuTapCount = if (choice == "2 taps") 2 else 1))
            }
        }
        SectionHeader(tr("MENU OPENS WITH"), expanded == "menu") { toggle("menu") }
        if (expanded == "menu") {
            ChoicePills(
                options = listOf("1 tap", "2 taps"),
                selected = if (draft.menuTapCount == 2) "2 taps" else "1 tap",
            ) { choice ->
                onDraftChange(draft.copy(menuTapCount = if (choice == "2 taps") 2 else 1))
            }
        }
        SectionHeader(tr("HIGHLIGHTING"), expanded == "highlight") { toggle("highlight") }
        if (expanded == "highlight") {
            ToggleRow(tr("Manual highlight"), checked = draft.manualHighlight) {
                onDraftChange(draft.copy(manualHighlight = it))
            }
            if (draft.manualHighlight) {
                Text(
                    tr("Long-press a paragraph to highlight or remove its highlight."),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.5.sp,
                )
            }
        }
    }
}

internal val NovelTextColors = listOf(
    "theme" to null,
    "#000000" to Color(0xFF000000),
    "#333333" to Color(0xFF333333),
    "#666666" to Color(0xFF666666),
    "#FFFFFF" to Color(0xFFFFFFFF),
    "#FFF3D6" to Color(0xFFFFF3D6),
    "#E53935" to Color(0xFFE53935),
    "#FB8C00" to Color(0xFFFB8C00),
    "#FDD835" to Color(0xFFFDD835),
    "#43A047" to Color(0xFF43A047),
    "#00897B" to Color(0xFF00897B),
    "#1E88E5" to Color(0xFF1E88E5),
    "#8E24AA" to Color(0xFF8E24AA),
)

internal val NovelBackgroundColors = listOf(
    "theme" to null,
    "#FFFFFF" to Color(0xFFFFFFFF),
    "#FFF8E7" to Color(0xFFFFF8E7),
    "#F5EAD6" to Color(0xFFF5EAD6),
    "#E8DCC3" to Color(0xFFE8DCC3),
    "#EDEDED" to Color(0xFFEDEDED),
    "#3A4547" to Color(0xFF3A4547),
    "#262626" to Color(0xFF262626),
    "#000000" to Color(0xFF000000),
    "#141A2E" to Color(0xFF141A2E),
    "#1E2E1E" to Color(0xFF1E2E1E),
    "#0F2E2E" to Color(0xFF0F2E2E),
    "#2E1618" to Color(0xFF2E1618),
    "#241A33" to Color(0xFF241A33),
)

@Composable
internal fun ColorPalette(
    title: String,
    colorsList: List<Pair<String, Color?>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Text(tr(title), color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        colorsList.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (value, color) ->
                    val active = value == selected
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(color ?: colors.glassSurface)
                            .border(
                                if (active) 2.dp else 0.75.dp,
                                if (active) colors.cyan else colors.glassBorder,
                                CircleShape,
                            )
                            .clickable { onSelect(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (value == "theme") {
                            Text("A", color = colors.onSurface, fontSize = 13.sp)
                        } else if (title == "Background") {
                            Text(
                                "A",
                                color = if ((color?.red ?: 0f) + (color?.green ?: 0f) > 1.2f) {
                                    Color(0xFF333333)
                                } else {
                                    Color.White
                                },
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
internal fun NovelStyleSheet(
    draft: NovelStyleSettings,
    hazeState: HazeState,
    onDraftChange: (NovelStyleSettings) -> Unit,
    onPickCustomFont: () -> Unit,
    onPickCustomBackground: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    var expanded by remember { mutableStateOf<String?>(null) }
    fun toggle(name: String) {
        expanded = if (expanded == name) null else name
    }
    NovelSheetShell(
        title = tr("Style"),
        subtitle = tr("Font, spacing, margins and text colors"),
        hazeState = hazeState,
        onClose = onClose,
        headerAction = tr("Reset style"),
        onHeaderAction = onReset,
        footer = { NovelSheetFooter(tr("Cancel"), tr("Save"), onClose, onSave) },
    ) {
        SectionHeader(tr("TYPOGRAPHY"), expanded == "type") { toggle("type") }
        if (expanded == "type") {
            ValueRow(
                tr("Font"),
                when (draft.fontFamily) {
                    "serif" -> "Serif"
                    "sans" -> "Sans"
                    "mono" -> "Mono"
                    "custom" -> "Custom"
                    else -> "Default"
                },
            ) { toggle("font") }
            if (expanded == "font") {
                ChoicePills(
                    listOf("Default", "Serif", "Sans", "Mono"),
                    when (draft.fontFamily) {
                        "serif" -> "Serif"
                        "sans" -> "Sans"
                        "mono" -> "Mono"
                        else -> "Default"
                    },
                ) { choice ->
                    onDraftChange(
                        draft.copy(
                            fontFamily = when (choice) {
                                "Serif" -> "serif"
                                "Sans" -> "sans"
                                "Mono" -> "mono"
                                else -> "default"
                            },
                        ),
                    )
                }
            }
            ValueRow(
                tr("Custom font"),
                draft.customFontName.ifBlank { tr("Not selected") },
                onPickCustomFont,
            )
            SliderRow(
                tr("Font size"),
                "${draft.fontSizeSp} sp",
                draft.fontSizeSp.toFloat(),
                12f..30f,
                17,
            ) { onDraftChange(draft.copy(fontSizeSp = it.toInt())) }
            SliderRow(
                tr("Line spacing"),
                String.format(Locale.US, "%.2fx", draft.lineHeightPercent / 100f),
                draft.lineHeightPercent.toFloat(),
                100f..220f,
                23,
            ) { onDraftChange(draft.copy(lineHeightPercent = it.toInt())) }
            SliderRow(
                tr("Paragraph spacing"),
                "${draft.paragraphSpacingDp} dp",
                draft.paragraphSpacingDp.toFloat(),
                0f..48f,
                23,
            ) { onDraftChange(draft.copy(paragraphSpacingDp = it.toInt())) }
            SliderRow(
                tr("Letter spacing"),
                String.format(Locale.US, "%.2f em", draft.letterSpacingEm100 / 100f),
                draft.letterSpacingEm100.toFloat(),
                0f..30f,
                29,
            ) { onDraftChange(draft.copy(letterSpacingEm100 = it.toInt())) }
            ToggleRow(tr("Bold"), checked = draft.bold) {
                onDraftChange(draft.copy(bold = it))
            }
            ToggleRow(tr("Italic"), checked = draft.italic) {
                onDraftChange(draft.copy(italic = it))
            }
            ToggleRow(tr("Underline"), checked = draft.underline) {
                onDraftChange(draft.copy(underline = it))
            }
            ToggleRow(tr("Shadow"), checked = draft.shadow) {
                onDraftChange(draft.copy(shadow = it))
            }
        }
        SectionHeader(tr("LAYOUT"), expanded == "layout") { toggle("layout") }
        if (expanded == "layout") {
            SliderRow(
                tr("Left margin"),
                "${draft.leftMarginDp} dp",
                draft.leftMarginDp.toFloat(),
                0f..64f,
                31,
            ) { onDraftChange(draft.copy(leftMarginDp = it.toInt())) }
            SliderRow(
                tr("Right margin"),
                "${draft.rightMarginDp} dp",
                draft.rightMarginDp.toFloat(),
                0f..64f,
                31,
            ) { onDraftChange(draft.copy(rightMarginDp = it.toInt())) }
            SliderRow(
                tr("Top margin"),
                "${draft.topMarginDp} dp",
                draft.topMarginDp.toFloat(),
                0f..64f,
                31,
            ) { onDraftChange(draft.copy(topMarginDp = it.toInt())) }
            SliderRow(
                tr("Bottom margin"),
                "${draft.bottomMarginDp} dp",
                draft.bottomMarginDp.toFloat(),
                0f..64f,
                31,
            ) { onDraftChange(draft.copy(bottomMarginDp = it.toInt())) }
            ToggleRow(tr("Justify"), checked = draft.justify) {
                onDraftChange(draft.copy(justify = it))
            }
            ToggleRow(tr("Hyphenation"), checked = draft.hyphenation) {
                onDraftChange(draft.copy(hyphenation = it))
            }
            ToggleRow(tr("Paragraph indent"), checked = draft.paragraphIndent) {
                onDraftChange(draft.copy(paragraphIndent = it))
            }
            ToggleRow(tr("First-letter bold"), checked = draft.firstLetterBold) {
                onDraftChange(draft.copy(firstLetterBold = it))
            }
            ToggleRow(tr("Split sentences"), checked = draft.splitSentences) {
                onDraftChange(draft.copy(splitSentences = it))
            }
        }
        SectionHeader(tr("COLORS"), expanded == "colors") { toggle("colors") }
        if (expanded == "colors") {
            ColorPalette("Text color", NovelTextColors, draft.textColor) {
                onDraftChange(draft.copy(textColor = it))
            }
            ColorPalette("Background", NovelBackgroundColors, draft.backgroundColor) {
                onDraftChange(
                    draft.copy(
                        backgroundColor = it,
                        customBackgroundPath = "",
                        customBackgroundName = "",
                    ),
                )
            }
            ValueRow(
                tr("Custom background"),
                draft.customBackgroundName.ifBlank { tr("Not selected") },
                onPickCustomBackground,
            )
        }
    }
}

@Composable
private fun RadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) (if (colors.isDark) colors.primaryAction else colors.primary).copy(alpha = 0.24f) else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(
                    1.5.dp,
                    if (selected) colors.cyan else colors.onSurfaceVariant,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colors.cyan),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(label, color = colors.onSurface, fontSize = 14.5.sp)
    }
}

@Composable
private fun SearchField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
) {
    val colors = LocalKagiriColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(colors.onSurface.copy(alpha = 0.06f))
            .border(0.75.dp, colors.glassBorder, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            KagiriIcons.Search,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(9.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, color = colors.onSurfaceVariant, fontSize = 13.5.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = colors.onSurface,
                    fontSize = 13.5.sp,
                ),
                cursorBrush = SolidColor(colors.cyan),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun NovelTranslationSheet(
    enabled: Boolean,
    mode: String,
    providerOverride: String,
    globalProvider: String,
    sourceOverride: String,
    targetOverride: String,
    globalSource: String,
    globalTarget: String,
    recentPairs: List<Pair<String, String>>,
    favoriteLanguages: Set<String>,
    translating: Boolean,
    translatedCount: Int,
    paragraphCount: Int,
    error: String?,
    hazeState: HazeState,
    onEnabledChange: (Boolean) -> Unit,
    onModeChange: (String) -> Unit,
    onProviderChange: (String) -> Unit,
    onLanguagePairChange: (String, String) -> Unit,
    onRecentPairsChange: (List<Pair<String, String>>) -> Unit,
    onFavoriteLanguagesChange: (Set<String>) -> Unit,
    onTranslateChapter: () -> Unit,
    onCancelTranslation: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var expanded by remember { mutableStateOf<String?>(null) }
    var languagePicker by remember { mutableStateOf<String?>(null) }
    var languageSearch by remember { mutableStateOf("") }
    val effectiveSource = sourceOverride.ifBlank { globalSource }
    val effectiveTarget = targetOverride.ifBlank { globalTarget }
    val level = when {
        !enabled -> tr("Off")
        mode == "translation_first" -> tr("Bilingual · Translation first")
        mode == "original_first" -> tr("Bilingual · Original first")
        else -> tr("Replace")
    }

    if (languagePicker != null) {
        val pickingSource = languagePicker == "source"
        NovelSheetShell(
            title = if (pickingSource) tr("Source language") else tr("Target language"),
            subtitle = "",
            hazeState = hazeState,
            onClose = { languagePicker = null },
            footer = {
                KagiriSecondaryButton(
                    tr("Close"),
                    { languagePicker = null },
                    Modifier.fillMaxWidth(),
                )
            },
        ) {
            SearchField(languageSearch, tr("Search languages")) { languageSearch = it }
            Spacer(Modifier.height(12.dp))
            if (recentPairs.isNotEmpty()) {
                Text(
                    tr("RECENT PAIRS"),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
                recentPairs.forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${translationLanguageName(pair.first)} → " +
                                translationLanguageName(pair.second),
                            color = colors.onSurface,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            tr("Apply"),
                            color = colors.cyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    onLanguagePairChange(pair.first, pair.second)
                                    languagePicker = null
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                        Icon(
                            KagiriIcons.Trash,
                            contentDescription = tr("Remove recent pair"),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    onRecentPairsChange(recentPairs - pair)
                                },
                        )
                    }
                }
            }
            Text(
                tr("ALL LANGUAGES"),
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
            )
            val visible = TranslationLanguages
                .filter { pickingSource || it.code != "auto" }
                .filter {
                    languageSearch.isBlank() ||
                        it.name.contains(languageSearch, ignoreCase = true) ||
                        it.code.contains(languageSearch, ignoreCase = true)
                }
                .sortedWith(
                    compareByDescending<ranarth.kagiri.core.TranslationLanguage> {
                        it.code in favoriteLanguages
                    }.thenBy { TranslationLanguages.indexOf(it) },
                )
            visible.forEach { language ->
                val selected = language.code ==
                    if (pickingSource) effectiveSource else effectiveTarget
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) {
                                colors.primary.copy(alpha = 0.22f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .clickable {
                            if (pickingSource) {
                                onLanguagePairChange(language.code, effectiveTarget)
                            } else {
                                onLanguagePairChange(effectiveSource, language.code)
                            }
                            languagePicker = null
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${language.name} (${language.code})",
                        color = colors.onSurface,
                        fontSize = 14.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        KagiriIcons.Star,
                        contentDescription = if (language.code in favoriteLanguages) {
                            tr("Remove favorite")
                        } else {
                            tr("Add favorite")
                        },
                        tint = if (language.code in favoriteLanguages) {
                            colors.warning
                        } else {
                            colors.onSurfaceVariant
                        },
                        modifier = Modifier
                            .size(19.dp)
                            .clickable {
                                onFavoriteLanguagesChange(
                                    if (language.code in favoriteLanguages) {
                                        favoriteLanguages - language.code
                                    } else {
                                        favoriteLanguages + language.code
                                    },
                                )
                            },
                    )
                }
            }
        }
        return
    }

    NovelSheetShell(
        title = "Translation",
        subtitle = tr("Translation for this novel"),
        hazeState = hazeState,
        onClose = onClose,
        footer = { NovelSheetFooter(tr("Close"), tr("Save"), onClose, onSave) },
    ) {
        Text(
            tr("Translation level: %s").format(level),
            color = colors.onSurfaceVariant,
            fontSize = 12.5.sp,
        )
        ToggleRow(tr("Enable translation"), checked = enabled) { value ->
            onEnabledChange(value)
        }
        SectionHeader(
            "TRANSLATION SERVICE",
            expanded == "provider",
            value = if (providerOverride.isBlank()) {
                "Global \u2014 ${translationProviderLabel(globalProvider)}"
            } else {
                translationProviderLabel(providerOverride)
            },
        ) {
            expanded = if (expanded == "provider") null else "provider"
        }
        if (expanded == "provider") {
            RadioRow(
                "Global — ${translationProviderLabel(globalProvider)}",
                providerOverride.isBlank(),
            ) { onProviderChange("") }
            TranslationProviderOptions.forEach { option ->
                RadioRow(option.label, providerOverride == option.id) {
                    onProviderChange(option.id)
                }
            }
        }
        SectionHeader(
            tr("LANGUAGE PAIR"),
            expanded == "language",
            value = "${translationLanguageName(effectiveSource)} \u2192 " +
                translationLanguageName(effectiveTarget),
        ) {
            expanded = if (expanded == "language") null else "language"
        }
        if (expanded == "language") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(16.dp))
                        .clickable { languagePicker = "source" }
                        .padding(12.dp),
                ) {
                    Text(
                        tr("Source language"),
                        color = colors.onSurfaceVariant,
                        fontSize = 11.5.sp,
                    )
                    Text(
                        (if (sourceOverride.isBlank()) "Global — " else "") +
                            translationLanguageName(effectiveSource),
                        color = colors.onSurface,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text("→", color = colors.onSurfaceVariant)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(16.dp))
                        .clickable { languagePicker = "target" }
                        .padding(12.dp),
                ) {
                    Text(
                        tr("Target language"),
                        color = colors.onSurfaceVariant,
                        fontSize = 11.5.sp,
                    )
                    Text(
                        (if (targetOverride.isBlank()) "Global — " else "") +
                            translationLanguageName(effectiveTarget),
                        color = colors.onSurface,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        SectionHeader(
            tr("PARALLEL TRANSLATION"),
            expanded == "parallel",
            value = when (mode) {
                "translation_first" -> "Translation first"
                "original_first" -> "Original first"
                else -> "Off"
            },
        ) {
            expanded = if (expanded == "parallel") null else "parallel"
        }
        if (expanded == "parallel") {
            Text(
                tr(
                    "Off replaces the original. Translation first and Original first " +
                        "show each paragraph twice, one under the other",
                ),
                color = colors.onSurfaceVariant,
                fontSize = 12.5.sp,
            )
            ChoicePills(
                listOf("Off", "Translation first", "Original first"),
                when (mode) {
                    "translation_first" -> "Translation first"
                    "original_first" -> "Original first"
                    else -> "Off"
                },
            ) { choice ->
                onModeChange(
                    when (choice) {
                        "Translation first" -> "translation_first"
                        "Original first" -> "original_first"
                        else -> "off"
                    },
                )
            }
            Text(
                tr("Global for all books · applies immediately"),
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        if (translating) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(color = colors.cyan, modifier = Modifier.size(18.dp))
                Text(
                    tr("Translating %s / %s").format(translatedCount, paragraphCount),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
            KagiriSecondaryButton(
                tr("Cancel translation"),
                onCancelTranslation,
                Modifier.fillMaxWidth(),
            )
        } else {
            if (translatedCount > 0) {
                Text(
                    tr("Translated %s / %s paragraphs.").format(translatedCount, paragraphCount),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
            KagiriPrimaryButton(
                if (translatedCount == 0) tr("Translate chapter") else tr("Translate remaining"),
                onTranslateChapter,
                Modifier.fillMaxWidth(),
            )
        }
        error?.let {
            Text(it, color = colors.danger, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun NovelTtsSheet(
    settings: NovelTtsSettings,
    voices: List<TtsVoiceUi>,
    engines: List<TtsEngineUi>,
    ready: Boolean,
    speaking: Boolean,
    paused: Boolean,
    status: String,
    error: String?,
    hazeState: HazeState,
    onSettingsChange: (NovelTtsSettings) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onPreviewVoice: (TtsVoiceUi?) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var subview by remember { mutableStateOf<String?>(null) }
    var voiceSearch by remember { mutableStateOf("") }
    var presetName by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf<String?>(null) }

    fun voiceLabel(id: String): String =
        voices.firstOrNull { it.id == id }?.name ?: tr("System default")

    if (subview == "saved") {
        NovelSheetShell(
            title = tr("Saved voices"),
            subtitle = voiceLabel(settings.originalVoiceId),
            hazeState = hazeState,
            onClose = { subview = null },
            footer = {
                KagiriSecondaryButton(tr("Close"), { subview = null }, Modifier.fillMaxWidth())
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    if (presetName.isEmpty()) {
                        Text(
                            tr("Preset name"),
                            color = colors.onSurfaceVariant,
                            fontSize = 13.5.sp,
                        )
                    }
                    BasicTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = colors.onSurface,
                            fontSize = 13.5.sp,
                        ),
                        cursorBrush = SolidColor(colors.cyan),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                KagiriPrimaryButton(
                    tr("Save"),
                    {
                        val name = presetName.trim()
                        if (name.isNotEmpty()) {
                            val preset = TtsVoicePreset(
                                name = name,
                                voiceId = settings.originalVoiceId,
                                enginePackage = settings.enginePackage,
                                speedPercent = settings.speedPercent,
                                pitchPercent = settings.pitchPercent,
                            )
                            onSettingsChange(
                                settings.copy(
                                    presets = settings.presets.filterNot {
                                        it.name.equals(name, ignoreCase = true)
                                    } + preset,
                                ),
                            )
                            presetName = ""
                        }
                    },
                    Modifier.width(96.dp),
                )
            }
            if (settings.presets.isEmpty()) {
                Text(
                    tr("No saved voices yet. Set a voice, speed and pitch, then save it here."),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            } else {
                settings.presets.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSettingsChange(
                                    settings.copy(
                                        originalVoiceId = preset.voiceId,
                                        enginePackage = preset.enginePackage,
                                        speedPercent = preset.speedPercent,
                                        pitchPercent = preset.pitchPercent,
                                    ),
                                )
                                subview = null
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                preset.name,
                                color = colors.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${voiceLabel(preset.voiceId)} · " +
                                    String.format(
                                        Locale.US,
                                        "%.2fx",
                                        preset.speedPercent / 100f,
                                    ) +
                                    " · pitch " +
                                    String.format(
                                        Locale.US,
                                        "%.2f",
                                        preset.pitchPercent / 100f,
                                    ),
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                            )
                        }
                        Icon(
                            KagiriIcons.Trash,
                            contentDescription = tr("Delete preset"),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier
                                .size(19.dp)
                                .clickable {
                                    onSettingsChange(
                                        settings.copy(presets = settings.presets - preset),
                                    )
                                },
                        )
                    }
                }
            }
        }
        return
    }

    if (subview == "original" || subview == "translation") {
        val translationVoice = subview == "translation"
        val currentId = if (translationVoice) {
            settings.translationVoiceId
        } else {
            settings.originalVoiceId
        }
        NovelSheetShell(
            title = tr("Voices"),
            subtitle = tr("Pick a voice. Saved favorites also apply their speed and pitch."),
            hazeState = hazeState,
            onClose = { subview = null },
            footer = {
                KagiriSecondaryButton(tr("Close"), { subview = null }, Modifier.fillMaxWidth())
            },
        ) {
            SearchField(voiceSearch, tr("Search voices")) { voiceSearch = it }
            Spacer(Modifier.height(12.dp))
            Text(
                tr("CURRENT"),
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (currentId.isBlank()) {
                            colors.primary.copy(alpha = 0.20f)
                        } else {
                            Color.Transparent
                        },
                    )
                    .clickable {
                        onSettingsChange(
                            if (translationVoice) {
                                settings.copy(translationVoiceId = "")
                            } else {
                                settings.copy(originalVoiceId = "")
                            },
                        )
                        subview = null
                    }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("System default"), color = colors.cyan, fontSize = 14.5.sp)
                    Text(
                        tr("Reads with the default voice of this engine."),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                Icon(
                    KagiriIcons.Play,
                    contentDescription = tr("Preview system default voice"),
                    tint = colors.onSurface,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onPreviewVoice(null) },
                )
            }
            Text(
                tr("ALL VOICES"),
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (!ready) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 14.dp),
                ) {
                    CircularProgressIndicator(
                        color = colors.cyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        tr("Loading voices..."),
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
            } else if (voices.isEmpty()) {
                Text(
                    tr("This TTS engine does not expose selectable voices."),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            val visibleVoices = voices.filter {
                voiceSearch.isBlank() ||
                    it.name.contains(voiceSearch, ignoreCase = true) ||
                    it.id.contains(voiceSearch, ignoreCase = true) ||
                    it.locale.displayName.contains(voiceSearch, ignoreCase = true)
            }.sortedWith(
                compareByDescending<TtsVoiceUi> { it.id in settings.favoriteVoiceIds }
                    .thenBy { it.locale.displayName }
                    .thenBy { it.name },
            )
            visibleVoices.groupBy { it.engineLabel }.forEach { (engineLabel, engineVoices) ->
                Text(
                    engineLabel,
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                )
                engineVoices.forEach { voice ->
                    val selected = voice.id == currentId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) {
                                    colors.primary.copy(alpha = 0.20f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable {
                                onSettingsChange(
                                    if (translationVoice) {
                                        settings.copy(
                                            translationVoiceId = voice.id,
                                            enginePackage = voice.enginePackage,
                                        )
                                    } else {
                                        settings.copy(
                                            originalVoiceId = voice.id,
                                            enginePackage = voice.enginePackage,
                                        )
                                    },
                                )
                                subview = null
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                voice.name,
                                color = colors.onSurface,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                tr("%s · %s").format(
                                    if (voice.quality >= 400) tr("High quality") else tr("Basic quality"),
                                    if (voice.networkRequired) tr("Online only") else tr("On-device"),
                                ),
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                            )
                            Text(
                                "ID: ${voice.id}",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            KagiriIcons.Play,
                            contentDescription = tr("Preview voice"),
                            tint = colors.onSurface,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onPreviewVoice(voice) },
                        )
                        Spacer(Modifier.width(14.dp))
                        Icon(
                            KagiriIcons.Star,
                            contentDescription = if (voice.id in settings.favoriteVoiceIds) {
                                tr("Remove favorite")
                            } else {
                                tr("Add favorite")
                            },
                            tint = if (voice.id in settings.favoriteVoiceIds) {
                                colors.warning
                            } else {
                                colors.onSurfaceVariant
                            },
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    onSettingsChange(
                                        settings.copy(
                                            favoriteVoiceIds =
                                                if (voice.id in settings.favoriteVoiceIds) {
                                                    settings.favoriteVoiceIds - voice.id
                                                } else {
                                                    settings.favoriteVoiceIds + voice.id
                                                },
                                        ),
                                    )
                                },
                        )
                    }
                }
            }
            if (engines.size > 1) {
                Text(
                    tr("ENGINE"),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = 14.dp),
                )
                engines.forEach { engine ->
                    RadioRow(
                        engine.label,
                        settings.enginePackage == engine.packageName ||
                            (settings.enginePackage.isBlank() &&
                                voices.firstOrNull()?.enginePackage == engine.packageName),
                    ) {
                        onSettingsChange(
                            settings.copy(
                                enginePackage = engine.packageName,
                                originalVoiceId = "",
                                translationVoiceId = "",
                            ),
                        )
                    }
                }
            }
        }
        return
    }

    NovelSheetShell(
        title = tr("Text-to-speech"),
        subtitle = tr("Voice, speed and playback controls."),
        hazeState = hazeState,
        onClose = onClose,
        headerAction = tr("Reset"),
        onHeaderAction = {
            onSettingsChange(
                settings.copy(
                    speedPercent = 100,
                    pitchPercent = 100,
                    originalVoiceId = "",
                    translationVoiceId = "",
                    miniPlayer = false,
                    floatingPlayer = false,
                    autoNextChapter = true,
                    sleepTimerMinutes = 0,
                ),
            )
        },
        footer = {
            KagiriSecondaryButton(tr("Close"), onClose, Modifier.fillMaxWidth())
        },
    ) {
        if (error != null) {
            Text(error, color = colors.danger, fontSize = 13.sp)
        } else if (status.isNotBlank()) {
            Text(status, color = colors.onSurfaceVariant, fontSize = 12.5.sp)
        }
        SliderRow(
            tr("Speed"),
            String.format(Locale.US, "%.2fx", settings.speedPercent / 100f),
            settings.speedPercent.toFloat(),
            50f..200f,
            29,
        ) { onSettingsChange(settings.copy(speedPercent = it.toInt())) }
        SliderRow(
            tr("Pitch"),
            String.format(Locale.US, "%.2f", settings.pitchPercent / 100f),
            settings.pitchPercent.toFloat(),
            50f..200f,
            29,
        ) { onSettingsChange(settings.copy(pitchPercent = it.toInt())) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "Original voice" to "original",
                "Translation voice" to "translation",
                "Saved voices" to "saved",
            ).forEach { (label, target) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(50))
                        .clickable { subview = target }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Text(tr(label), color = colors.onSurface, fontSize = 13.sp)
                }
            }
        }
        Text(
            tr("Original: %s · Translation: %s").format(
                voiceLabel(settings.originalVoiceId),
                voiceLabel(settings.translationVoiceId),
            ),
            color = colors.onSurfaceVariant,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(8.dp))
        if (speaking) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KagiriPrimaryButton(tr("Pause"), onPause, Modifier.weight(1f))
                KagiriSecondaryButton(tr("Stop"), onStop, Modifier.weight(1f))
            }
        } else {
            KagiriPrimaryButton(
                if (paused) tr("Resume TTS") else tr("▶  Start TTS"),
                onStart,
                Modifier.fillMaxWidth(),
            )
            if (paused) {
                Spacer(Modifier.height(8.dp))
                KagiriSecondaryButton(tr("Stop"), onStop, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(8.dp))
        ToggleRow(
            tr("Mini player"),
            tr("Keep the mini player in the reader menu even when TTS is stopped."),
            settings.miniPlayer,
        ) { onSettingsChange(settings.copy(miniPlayer = it)) }
        ToggleRow(
            tr("Floating player"),
            tr("Show reading status and controls over the page."),
            settings.floatingPlayer,
        ) { onSettingsChange(settings.copy(floatingPlayer = it)) }
        SectionHeader("AUTO-NEXT CHAPTER", expanded == "auto") {
            expanded = if (expanded == "auto") null else "auto"
        }
        if (expanded == "auto") {
            ChoicePills(
                listOf("On", "Off"),
                if (settings.autoNextChapter) "On" else "Off",
            ) { onSettingsChange(settings.copy(autoNextChapter = it == "On")) }
        } else {
            Text(
                tr(if (settings.autoNextChapter) "On" else "Off"),
                color = colors.cyan,
                fontSize = 13.sp,
            )
        }
        SectionHeader(tr("SLEEP TIMER"), expanded == "sleep") {
            expanded = if (expanded == "sleep") null else "sleep"
        }
        if (expanded == "sleep") {
            ChoicePills(
                listOf("Off", "5 min", "10 min", "15 min", "30 min", "60 min"),
                if (settings.sleepTimerMinutes == 0) {
                    "Off"
                } else {
                    "${settings.sleepTimerMinutes} min"
                },
            ) { choice ->
                onSettingsChange(
                    settings.copy(
                        sleepTimerMinutes = choice.removeSuffix(" min").toIntOrNull() ?: 0,
                    ),
                )
            }
        } else {
            Text(
                tr(
                    if (settings.sleepTimerMinutes == 0) {
                        "Off"
                    } else {
                        "${settings.sleepTimerMinutes} min"
                    },
                ),
                color = colors.cyan,
                fontSize = 13.sp,
            )
        }
    }
}
