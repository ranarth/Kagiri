package ranarth.kagiri.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ranarth.kagiri.core.SourceFilterPreset
import ranarth.kagiri.core.defaultFilterSelection
import ranarth.kagiri.sourceapi.SourceFilterGroup
import ranarth.kagiri.sourceapi.SourceFilterKind
import ranarth.kagiri.sourceapi.SourceFilterSelection
import ranarth.kagiri.ui.components.KagiriGlassBottomSheetOverlay
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.ui.tr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceFilterSheet(
    groups: List<SourceFilterGroup>,
    initialQuery: String,
    initialSelection: SourceFilterSelection,
    presets: List<SourceFilterPreset>,
    onSavePreset: (SourceFilterPreset) -> Unit,
    onDeletePreset: (SourceFilterPreset) -> Unit,
    onDismiss: () -> Unit,
    onApply: (String, SourceFilterSelection) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val accentText = if (colors.isDark) colors.cyan else colors.primaryAction
    var draftQuery by remember { mutableStateOf(initialQuery) }
    var draft by remember { mutableStateOf(initialSelection) }
    var presetName by remember { mutableStateOf("") }
    var savingPreset by remember { mutableStateOf(false) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    val genreQueries = remember { mutableStateMapOf<String, String>() }

    KagiriGlassBottomSheetOverlay(onDismiss = onDismiss, cornerRadius = 26.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    tr("Search and filters"),
                    color = colors.onSurface,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.glassSurface)
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(999.dp))
                        .clickable {
                            draftQuery = ""
                            draft = defaultFilterSelection(groups)
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(tr("Reset"), color = colors.onSurfaceVariant, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                tr("Filters declared by this source. Choose filters, then Apply."),
                color = colors.onSurfaceVariant,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(12.dp))
            FilterTextField(
                value = draftQuery,
                onValueChange = { draftQuery = it },
                placeholder = tr("Title or keyword"),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr("Some filters may not apply to search on this source."),
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            tr("PRESETS"),
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp,
                        )
                        Text(
                            tr("Save current filters"),
                            color = accentText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { savingPreset = !savingPreset }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    if (savingPreset) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) {
                                FilterTextField(
                                    value = presetName,
                                    onValueChange = { presetName = it },
                                    placeholder = tr("Preset name"),
                                )
                            }
                            KagiriPrimaryButton(
                                text = tr("Save"),
                                enabled = presetName.isNotBlank(),
                                onClick = {
                                    onSavePreset(
                                        SourceFilterPreset(
                                            presetName.trim(),
                                            draftQuery.trim(),
                                            draft,
                                        ),
                                    )
                                    presetName = ""
                                    savingPreset = false
                                },
                            )
                        }
                    }
                    if (presets.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            presets.forEach { preset ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.secondaryContainer.copy(alpha = 0.55f))
                                        .border(
                                            0.75.dp,
                                            colors.activeBorder,
                                            RoundedCornerShape(999.dp),
                                        )
                                        .clickable {
                                            draftQuery = preset.query
                                            draft = preset.selection
                                        }
                                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(preset.name, color = colors.onSurface, fontSize = 13.sp)
                                    Text(
                                        "×",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 15.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { onDeletePreset(preset) }
                                            .padding(horizontal = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                groups.forEach { group ->
                    val isExpanded = expandedId == group.id
                    val selected = draft[group.id].orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { expandedId = if (isExpanded) null else group.id }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tr(group.title),
                                color = colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            if (!isExpanded) {
                                val labels = selected.mapNotNull { value ->
                                    group.options.firstOrNull { it.value == value }?.label
                                }.map { tr(it) }
                                val summary = when {
                                    labels.isEmpty() -> ""
                                    labels.size <= 2 -> labels.joinToString(", ")
                                    else -> labels.take(2).joinToString(", ") +
                                        " +${labels.size - 2}"
                                }
                                Text(
                                    summary,
                                    color = accentText,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 12.dp, end = 8.dp),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Icon(
                                KagiriIcons.ChevronRight,
                                contentDescription = if (isExpanded) {
                                    tr("Collapse")
                                } else {
                                    tr("Expand")
                                },
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(if (isExpanded) 180f else 0f),
                            )
                        }
                        AnimatedVisibility(visible = isExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (group.searchable) {
                                    FilterTextField(
                                        value = genreQueries[group.id].orEmpty(),
                                        onValueChange = { genreQueries[group.id] = it },
                                        placeholder = tr("Search options"),
                                    )
                                }
                                val needle = genreQueries[group.id].orEmpty().trim()
                                val options = group.options.filter {
                                    needle.isBlank() ||
                                        it.label.contains(needle, ignoreCase = true)
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    options.forEach { option ->
                                        val isSelected = option.value in selected
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    when {
                                                        isSelected -> colors.primaryAction
                                                        colors.isDark -> Color.Transparent
                                                        else -> Color.White.copy(alpha = 0.55f)
                                                    },
                                                )
                                                .border(
                                                    0.75.dp,
                                                    if (isSelected) {
                                                        colors.primaryAction
                                                    } else {
                                                        colors.glassBorder
                                                    },
                                                    RoundedCornerShape(999.dp),
                                                )
                                                .clickable {
                                                    draft = draft.toMutableMap().apply {
                                                        when {
                                                            group.kind == SourceFilterKind.SINGLE ->
                                                                put(group.id, listOf(option.value))
                                                            isSelected -> {
                                                                val next = selected - option.value
                                                                if (next.isEmpty()) {
                                                                    remove(group.id)
                                                                } else {
                                                                    put(group.id, next)
                                                                }
                                                            }
                                                            else ->
                                                                put(group.id, selected + option.value)
                                                        }
                                                    }
                                                }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                tr(option.label),
                                                color = if (isSelected) {
                                                    colors.onPrimaryAction
                                                } else {
                                                    colors.onSurface
                                                },
                                                fontSize = 13.sp,
                                            )
                                        }
                                    }
                                }
                                if (options.isEmpty()) {
                                    Text(
                                        tr("No options match your search."),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }
                if (groups.isEmpty()) {
                    Text(
                        tr("This source does not declare filters."),
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KagiriSecondaryButton(
                    text = tr("Close"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                KagiriPrimaryButton(
                    text = tr("Apply"),
                    onClick = { onApply(draftQuery.trim(), draft) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FilterTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val colors = LocalKagiriColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = colors.onSurfaceVariant) },
        leadingIcon = {
            Icon(
                KagiriIcons.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(999.dp),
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
}
