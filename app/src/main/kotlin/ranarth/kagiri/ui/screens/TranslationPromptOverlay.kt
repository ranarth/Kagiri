package ranarth.kagiri.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.util.UUID
import ranarth.kagiri.core.DEFAULT_TRANSLATION_PROMPT
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.SOURCE_LANGUAGE_PLACEHOLDER
import ranarth.kagiri.core.TARGET_LANGUAGE_PLACEHOLDER
import ranarth.kagiri.core.TranslationPromptPreset
import ranarth.kagiri.core.createPromptPreset
import ranarth.kagiri.core.deletePromptPreset
import ranarth.kagiri.core.duplicatePromptPreset
import ranarth.kagiri.core.renamePromptPreset
import ranarth.kagiri.core.selectedPresetIdForDraft
import ranarth.kagiri.core.updatePromptPreset
import ranarth.kagiri.ui.components.KagiriBlurSource
import ranarth.kagiri.ui.components.KagiriSwitch
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriInWindowOverlay
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.ui.theme.KagiriDisplayFontFamily
import ranarth.kagiri.ui.tr

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TranslationPromptOverlay(
    settingsStore: KagiriSettingsStore,
    onClose: () -> Unit,
    onApplied: () -> Unit,
    onPresetsChanged: () -> Unit = {},
) {
    val colors = LocalKagiriColors.current
    var draft by remember {
        val stored = settingsStore.translationPrompt
        mutableStateOf(
            TextFieldValue(
                text = stored,
                selection = TextRange(stored.length),
            ),
        )
    }
    var englishNames by remember { mutableStateOf(settingsStore.promptEnglishNames) }
    var presets by remember { mutableStateOf(settingsStore.translationPromptPresets) }
    var draftSelectedPresetId by remember {
        mutableStateOf<String?>(
            settingsStore.selectedTranslationPromptPresetId.takeIf { it.isNotBlank() },
        )
    }
    var presetsExpanded by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var editingPreset by remember { mutableStateOf<TranslationPromptPreset?>(null) }
    var editingName by remember { mutableStateOf("") }
    var deletingPreset by remember { mutableStateOf<TranslationPromptPreset?>(null) }

    fun persistPresets(updated: List<TranslationPromptPreset>) {
        presets = updated
        settingsStore.translationPromptPresets = updated
        onPresetsChanged()
    }

    fun loadPreset(preset: TranslationPromptPreset) {
        draft = TextFieldValue(
            text = preset.prompt,
            selection = TextRange(preset.prompt.length),
        )
        englishNames = preset.englishNames
        draftSelectedPresetId = preset.id
    }

    BackHandler(onBack = onClose)

    KagiriInWindowOverlay {
        Box(
            modifier = Modifier
                .zIndex(10f)
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            KagiriGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp),
                borderWidth = 1.dp,
                blurSource = KagiriBlurSource.CONTENT,
                blurRadius = 32.dp,
                tintAlpha = 0.62f,
                frostingAlphaFactor = 0.85f,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("Translation Prompt"),
                                color = colors.onSurface,
                                fontSize = 19.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                tr("The instruction sent with every batch of paragraphs."),
                                color = colors.onSurfaceVariant,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.cyan.copy(alpha = 0.12f))
                                .border(
                                    1.dp,
                                    colors.cyan.copy(alpha = 0.35f),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable {
                                    draft = TextFieldValue("")
                                    englishNames = true
                                    draftSelectedPresetId = null
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                tr("Reset"),
                                color = colors.cyan,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            tr("Translation prompt"),
                            color = colors.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.backgroundDeep.copy(alpha = 0.45f))
                                .border(
                                    1.dp,
                                    colors.onSurface.copy(alpha = 0.12f),
                                    RoundedCornerShape(16.dp),
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            if (draft.text.isEmpty()) {
                                Text(
                                    DEFAULT_TRANSLATION_PROMPT,
                                    color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                textStyle = TextStyle(
                                    color = colors.onSurface,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                ),
                                cursorBrush = SolidColor(colors.cyan),
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp, max = 180.dp)
                                    .semantics {
                                        contentDescription = tr("Translation prompt")
                                    },
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            tr("Placeholders"),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                SOURCE_LANGUAGE_PLACEHOLDER,
                                TARGET_LANGUAGE_PLACEHOLDER,
                            ).forEach { placeholder ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.cyan.copy(alpha = 0.12f))
                                        .border(
                                            1.dp,
                                            colors.cyan.copy(alpha = 0.35f),
                                            RoundedCornerShape(999.dp),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        placeholder,
                                        color = colors.cyan,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.onSurface.copy(alpha = 0.04f))
                            .border(
                                1.dp,
                                colors.onSurface.copy(alpha = 0.08f),
                                RoundedCornerShape(16.dp),
                            )
                            .clickable { presetsExpanded = !presetsExpanded }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                KagiriIcons.Bookmark,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                tr("Saved presets"),
                                color = colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.backgroundDeep.copy(alpha = 0.55f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    presets.size.toString(),
                                    color = colors.onSurface,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Icon(
                                if (presetsExpanded) {
                                    KagiriIcons.ChevronDown
                                } else {
                                    KagiriIcons.ChevronRight
                                },
                                contentDescription = if (presetsExpanded) {
                                    tr("Collapse saved presets")
                                } else {
                                    tr("Expand saved presets")
                                },
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    if (presetsExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PromptNameField(
                                    value = newPresetName,
                                    onValueChange = { newPresetName = it },
                                    placeholder = tr("Preset name"),
                                    modifier = Modifier.weight(1f),
                                )
                                PromptPillButton(
                                    text = tr("Save preset"),
                                    onClick = {
                                        val updated = createPromptPreset(
                                            presets = presets,
                                            id = UUID.randomUUID().toString(),
                                            name = newPresetName,
                                            prompt = draft.text,
                                            englishNames = englishNames,
                                        )
                                        persistPresets(updated)
                                        draftSelectedPresetId = updated.last().id
                                        newPresetName = ""
                                    },
                                )
                            }
                            Text(
                                tr("Saves the current draft as a preset. Tap a preset to load it; Apply makes it active."),
                                color = colors.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                            if (presets.isEmpty()) {
                                Text(
                                    tr("No saved presets yet"),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 220.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    presets.forEach { preset ->
                                        PromptPresetRow(
                                            preset = preset,
                                            selected = preset.id == draftSelectedPresetId,
                                            onLoad = { loadPreset(preset) },
                                            onEdit = {
                                                editingPreset = preset
                                                editingName = preset.name
                                            },
                                            onDuplicate = {
                                                persistPresets(
                                                    duplicatePromptPreset(
                                                        presets = presets,
                                                        presetId = preset.id,
                                                        newId = UUID.randomUUID().toString(),
                                                    ),
                                                )
                                            },
                                            onDelete = { deletingPreset = preset },
                                        )
                                    }
                                }
                            }
                            val editing = editingPreset
                            if (editing != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.onSurface.copy(alpha = 0.04f))
                                        .border(
                                            1.dp,
                                            colors.onSurface.copy(alpha = 0.08f),
                                            RoundedCornerShape(16.dp),
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "Edit preset",
                                        color = colors.onSurface,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    PromptNameField(
                                        value = editingName,
                                        onValueChange = { editingName = it },
                                        placeholder = tr("Preset name"),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PromptPillButton(
                                            text = tr("Rename"),
                                            enabled = editingName.isNotBlank(),
                                            onClick = {
                                                persistPresets(
                                                    renamePromptPreset(
                                                        presets,
                                                        editing.id,
                                                        editingName,
                                                    ),
                                                )
                                                editingPreset = null
                                            },
                                        )
                                        PromptPillButton(
                                            text = tr("Save draft to preset"),
                                            enabled = editingName.isNotBlank(),
                                            onClick = {
                                                persistPresets(
                                                    updatePromptPreset(
                                                        presets = presets,
                                                        presetId = editing.id,
                                                        name = editingName,
                                                        prompt = draft.text,
                                                        englishNames = englishNames,
                                                    ),
                                                )
                                                draftSelectedPresetId = editing.id
                                                editingPreset = null
                                            },
                                        )
                                        PromptPillButton(
                                            text = tr("Cancel"),
                                            onClick = { editingPreset = null },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("English language names in prompt"),
                                color = colors.onSurface,
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                tr("Use \"Chinese\" or \"Japanese\" instead of localized names"),
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        PromptSwitch(
                            checked = englishNames,
                            onCheckedChange = { englishNames = it },
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.onSurface.copy(alpha = 0.06f))
                                .border(
                                    1.dp,
                                    colors.onSurface.copy(alpha = 0.14f),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable(onClick = onClose),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                tr("Close"),
                                color = colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    colors.primaryActionBrush(),
                                )
                                .border(
                                    1.dp,
                                    colors.cyan.copy(alpha = 0.3f),
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable {
                                    settingsStore.applyTranslationPrompt(
                                        prompt = draft.text,
                                        englishNames = englishNames,
                                        selectedPresetId = selectedPresetIdForDraft(
                                            draftPrompt = draft.text,
                                            draftEnglishNames = englishNames,
                                            draftSelectedPresetId = draftSelectedPresetId,
                                            presets = presets,
                                        ),
                                    )
                                    onApplied()
                                    onClose()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                tr("Apply"),
                                color = Color(0xFFF5F7FF),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }

    val deleting = deletingPreset
    if (deleting != null) {
        KagiriGlassBottomSheetOverlay(
            onDismiss = { deletingPreset = null },
            bottomPadding = 16.dp,
            cornerRadius = 26.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tr("Delete preset?"), color = colors.onSurface, fontFamily = KagiriDisplayFontFamily, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                    Text(tr("\"%s\" will be removed from saved presets.").format(deleting.name), color = colors.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KagiriSecondaryButton(tr("Cancel"), { deletingPreset = null }, Modifier.weight(1f))
                    Box(
                        modifier = Modifier.weight(1f).height(40.dp).clip(CircleShape)
                            .background(colors.danger.copy(alpha = 0.18f))
                            .border(0.75.dp, colors.danger.copy(alpha = 0.55f), CircleShape)
                            .clickable {
                        persistPresets(deletePromptPreset(presets, deleting.id))
                        if (draftSelectedPresetId == deleting.id) {
                            draftSelectedPresetId = null
                        }
                        if (settingsStore.selectedTranslationPromptPresetId == deleting.id) {
                            settingsStore.selectedTranslationPromptPresetId = ""
                            onPresetsChanged()
                        }
                        if (editingPreset?.id == deleting.id) editingPreset = null
                        deletingPreset = null
                                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(tr("Delete"), color = colors.danger, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptPresetRow(
    preset: TranslationPromptPreset,
    selected: Boolean,
    onLoad: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    var menuExpanded by remember(preset.id) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) {
                    colors.secondaryContainer.copy(alpha = 0.65f)
                } else {
                    colors.onSurface.copy(alpha = 0.04f)
                },
            )
            .border(
                1.dp,
                if (selected) colors.activeBorder else colors.onSurface.copy(alpha = 0.08f),
                RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onLoad)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                preset.name,
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                preset.prompt.ifBlank { DEFAULT_TRANSLATION_PROMPT },
                color = colors.onSurfaceVariant,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (selected) {
            Icon(
                KagiriIcons.Check,
                contentDescription = tr("Selected preset"),
                tint = colors.cyan,
                modifier = Modifier.size(18.dp),
            )
        }
        Box {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { menuExpanded = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    KagiriIcons.MoreVertical,
                    contentDescription = tr("Preset actions for %s").format(preset.name),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(tr("Load")) },
                    onClick = {
                        menuExpanded = false
                        onLoad()
                    },
                )
                DropdownMenuItem(
                    text = { Text(tr("Rename / edit")) },
                    onClick = {
                        menuExpanded = false
                        onEdit()
                    },
                )
                DropdownMenuItem(
                    text = { Text(tr("Duplicate")) },
                    onClick = {
                        menuExpanded = false
                        onDuplicate()
                    },
                )
                DropdownMenuItem(
                    text = { Text(tr("Delete")) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun PromptNameField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.backgroundDeep.copy(alpha = 0.45f))
            .border(
                1.dp,
                colors.onSurface.copy(alpha = 0.12f),
                RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                placeholder,
                color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                fontSize = 13.sp,
                maxLines = 1,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.onSurface, fontSize = 13.sp),
            cursorBrush = SolidColor(colors.cyan),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = placeholder },
        )
    }
}

@Composable
private fun PromptPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.cyan.copy(alpha = if (enabled) 0.12f else 0.05f))
            .border(
                1.dp,
                colors.cyan.copy(alpha = if (enabled) 0.35f else 0.15f),
                RoundedCornerShape(999.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = colors.cyan.copy(alpha = if (enabled) 1f else 0.45f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun PromptSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    KagiriSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        contentDescription = tr("English language names in prompt"),
    )
}
