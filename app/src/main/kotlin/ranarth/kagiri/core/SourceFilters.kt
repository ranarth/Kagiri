package ranarth.kagiri.core

import ranarth.kagiri.sourceapi.SourceFilterGroup
import ranarth.kagiri.sourceapi.SourceFilterKind
import ranarth.kagiri.sourceapi.SourceFilterSelection
import java.net.URLDecoder
import java.net.URLEncoder

data class SourceFilterPreset(
    val name: String,
    val query: String,
    val selection: SourceFilterSelection,
)

fun defaultFilterSelection(groups: List<SourceFilterGroup>): SourceFilterSelection =
    groups.mapNotNull { group ->
        val value = group.defaultValue?.takeIf { default ->
            group.options.any { it.value == default }
        } ?: return@mapNotNull null
        group.id to listOf(value)
    }.toMap()

fun normalizeFilterSelection(
    groups: List<SourceFilterGroup>,
    selection: SourceFilterSelection,
): SourceFilterSelection {
    val normalized = linkedMapOf<String, List<String>>()
    for (group in groups) {
        val allowed = group.options.map { it.value }.toSet()
        val values = selection[group.id].orEmpty().filter { it in allowed }.distinct()
        val kept = if (group.kind == SourceFilterKind.SINGLE) values.take(1) else values
        if (kept.isNotEmpty()) {
            normalized[group.id] = kept
        } else {
            group.defaultValue?.takeIf { it in allowed }?.let {
                normalized[group.id] = listOf(it)
            }
        }
    }
    return normalized
}

fun activeFilterCount(
    groups: List<SourceFilterGroup>,
    selection: SourceFilterSelection,
): Int {
    val defaults = defaultFilterSelection(groups)
    return groups.count { group ->
        selection[group.id].orEmpty() != defaults[group.id].orEmpty()
    }
}

private fun enc(value: String): String =
    URLEncoder.encode(value, Charsets.UTF_8.name())

private fun dec(value: String): String =
    runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)

fun encodeFilterSelection(selection: SourceFilterSelection): String =
    selection.entries
        .filter { it.value.isNotEmpty() }
        .joinToString(";") { (group, values) ->
            enc(group) + "=" + values.joinToString(",") { enc(it) }
        }

fun decodeFilterSelection(raw: String): SourceFilterSelection {
    if (raw.isBlank()) return emptyMap()
    return raw.split(";").mapNotNull { part ->
        val eq = part.indexOf('=')
        if (eq <= 0) return@mapNotNull null
        val group = dec(part.substring(0, eq))
        val values = part.substring(eq + 1).split(",")
            .map { dec(it) }.filter { it.isNotBlank() }
        if (values.isEmpty()) null else group to values
    }.toMap()
}

fun encodeFilterPresets(presets: List<SourceFilterPreset>): String =
    presets.joinToString("\n") { preset ->
        listOf(enc(preset.name), enc(preset.query), encodeFilterSelection(preset.selection))
            .joinToString("\t")
    }

fun decodeFilterPresets(raw: String): List<SourceFilterPreset> =
    raw.lines().mapNotNull { line ->
        val parts = line.split("\t")
        if (parts.size < 3) return@mapNotNull null
        val name = dec(parts[0]).trim()
        if (name.isBlank()) return@mapNotNull null
        SourceFilterPreset(name, dec(parts[1]), decodeFilterSelection(parts[2]))
    }
