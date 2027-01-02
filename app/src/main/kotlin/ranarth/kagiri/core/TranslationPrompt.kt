package ranarth.kagiri.core

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

const val SOURCE_LANGUAGE_PLACEHOLDER = "{source_language}"
const val TARGET_LANGUAGE_PLACEHOLDER = "{target_language}"

const val DEFAULT_TRANSLATION_PROMPT =
    "Translate the following text from $SOURCE_LANGUAGE_PLACEHOLDER to " +
        "$TARGET_LANGUAGE_PLACEHOLDER. Reply with the translation only, " +
        "preserving placeholders, line breaks, and formatting."

const val DEFAULT_PROMPT_PRESET_ID = "default"
const val DEFAULT_PROMPT_PRESET_NAME = "Default"
const val DEFAULT_PROMPT_PRESET_PROMPT =
    "Translate the following $SOURCE_LANGUAGE_PLACEHOLDER story text into " +
        "$TARGET_LANGUAGE_PLACEHOLDER. Use natural, fluent " +
        "$TARGET_LANGUAGE_PLACEHOLDER, not literal or stiff, and match each " +
        "character's way of speaking. Keep the author's voice, honorifics, " +
        "and all names of characters, places, skills, items and story terms " +
        "unchanged."

data class TranslationPromptPreset(
    val id: String,
    val name: String,
    val prompt: String,
    val englishNames: Boolean = true,
)

private val promptPlaceholderRegex = Regex("""\{(source_language|target_language)\}""")

private val englishLanguageNames = mapOf(
    "en" to "English",
    "id" to "Indonesian",
    "ja" to "Japanese",
    "jp" to "Japanese",
    "ko" to "Korean",
    "zh" to "Chinese",
    "ar" to "Arabic",
    "es" to "Spanish",
    "fr" to "French",
    "ru" to "Russian",
    "de" to "German",
    "it" to "Italian",
    "pt" to "Portuguese",
    "th" to "Thai",
    "vi" to "Vietnamese",
    "ms" to "Malay",
    "hi" to "Hindi",
    "tr" to "Turkish",
    "nl" to "Dutch",
    "pl" to "Polish",
    "uk" to "Ukrainian",
)

private val nativeLanguageNames = mapOf(
    "en" to "English",
    "id" to "Bahasa Indonesia",
    "ja" to "日本語",
    "jp" to "日本語",
    "ko" to "한국어",
    "zh" to "中文",
    "ar" to "العربية",
    "es" to "español",
    "fr" to "français",
    "ru" to "русский",
    "de" to "Deutsch",
    "it" to "italiano",
    "pt" to "português",
    "th" to "ไทย",
    "vi" to "Tiếng Việt",
    "ms" to "Bahasa Melayu",
    "hi" to "हिन्दी",
    "tr" to "Türkçe",
    "nl" to "Nederlands",
    "pl" to "polski",
    "uk" to "українська",
)

fun promptLanguageName(code: String, englishNames: Boolean): String {
    val normalized = code.trim().lowercase(Locale.ROOT).replace('_', '-')
    if (normalized.isBlank() || normalized == "auto") return "the detected source language"
    val primary = normalized.substringBefore('-')
    val known = if (englishNames) englishLanguageNames[primary] else nativeLanguageNames[primary]
    if (known != null) return known
    if (!primary.matches(Regex("[a-z]{2,3}"))) return code.trim()
    val locale = Locale.forLanguageTag(normalized)
    val display = if (englishNames) {
        locale.getDisplayLanguage(Locale.ENGLISH)
    } else {
        locale.getDisplayLanguage(locale)
    }
    return display.takeIf { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }
        ?: primary.uppercase(Locale.ROOT)
}

fun resolveTranslationPrompt(
    template: String,
    sourceLanguageCode: String,
    targetLanguageCode: String,
    englishNames: Boolean,
): String {
    val effective = template.trim().ifBlank { DEFAULT_TRANSLATION_PROMPT }
    val sourceName = promptLanguageName(sourceLanguageCode, englishNames)
    val targetName = promptLanguageName(
        targetLanguageCode.ifBlank { "id" },
        englishNames,
    )
    return promptPlaceholderRegex.replace(effective) { match ->
        if (match.groupValues[1] == "source_language") sourceName else targetName
    }
}

fun insertPromptPlaceholder(
    text: String,
    selectionStart: Int,
    selectionEnd: Int,
    placeholder: String,
): Pair<String, Int> {
    val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val updated = text.substring(0, start) + placeholder + text.substring(end)
    return updated to start + placeholder.length
}

fun seedDefaultPromptPreset(
    presets: List<TranslationPromptPreset>,
): List<TranslationPromptPreset> {
    val alreadyThere = presets.any {
        it.id == DEFAULT_PROMPT_PRESET_ID ||
            it.name.trim().equals(DEFAULT_PROMPT_PRESET_NAME, ignoreCase = true)
    }
    if (alreadyThere) return presets
    return listOf(
        TranslationPromptPreset(
            id = DEFAULT_PROMPT_PRESET_ID,
            name = DEFAULT_PROMPT_PRESET_NAME,
            prompt = DEFAULT_PROMPT_PRESET_PROMPT,
            englishNames = true,
        ),
    ) + presets
}

fun uniquePresetName(baseName: String, existingNames: Collection<String>): String {
    val base = baseName.trim().ifBlank { "Preset" }
    val taken = existingNames.map { it.trim().lowercase(Locale.ROOT) }.toSet()
    if (base.lowercase(Locale.ROOT) !in taken) return base
    var suffix = 2
    while ("$base $suffix".lowercase(Locale.ROOT) in taken) suffix++
    return "$base $suffix"
}

fun createPromptPreset(
    presets: List<TranslationPromptPreset>,
    id: String,
    name: String,
    prompt: String,
    englishNames: Boolean,
): List<TranslationPromptPreset> {
    val fallback = "Preset ${presets.size + 1}"
    val uniqueName = uniquePresetName(
        name.ifBlank { fallback },
        presets.map { it.name },
    )
    return presets + TranslationPromptPreset(
        id = id,
        name = uniqueName,
        prompt = prompt,
        englishNames = englishNames,
    )
}

fun duplicatePromptPreset(
    presets: List<TranslationPromptPreset>,
    presetId: String,
    newId: String,
): List<TranslationPromptPreset> {
    val source = presets.firstOrNull { it.id == presetId } ?: return presets
    val copy = source.copy(
        id = newId,
        name = uniquePresetName("${source.name} copy", presets.map { it.name }),
    )
    val index = presets.indexOf(source)
    return presets.toMutableList().apply { add(index + 1, copy) }
}

fun renamePromptPreset(
    presets: List<TranslationPromptPreset>,
    presetId: String,
    name: String,
): List<TranslationPromptPreset> {
    if (name.isBlank()) return presets
    val others = presets.filter { it.id != presetId }.map { it.name }
    val uniqueName = uniquePresetName(name, others)
    return presets.map { if (it.id == presetId) it.copy(name = uniqueName) else it }
}

fun updatePromptPreset(
    presets: List<TranslationPromptPreset>,
    presetId: String,
    name: String,
    prompt: String,
    englishNames: Boolean,
): List<TranslationPromptPreset> {
    val renamed = renamePromptPreset(presets, presetId, name)
    return renamed.map {
        if (it.id == presetId) it.copy(prompt = prompt, englishNames = englishNames) else it
    }
}

fun deletePromptPreset(
    presets: List<TranslationPromptPreset>,
    presetId: String,
): List<TranslationPromptPreset> = presets.filterNot { it.id == presetId }

fun encodePromptPresets(presets: List<TranslationPromptPreset>): String {
    val array = JSONArray()
    presets.forEach { preset ->
        array.put(
            JSONObject()
                .put("id", preset.id)
                .put("name", preset.name)
                .put("prompt", preset.prompt)
                .put("englishNames", preset.englishNames),
        )
    }
    return array.toString()
}

fun decodePromptPresets(json: String): List<TranslationPromptPreset> {
    if (json.isBlank()) return emptyList()
    val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
    val seenIds = mutableSetOf<String>()
    return buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id").trim()
            val name = item.optString("name").trim()
            if (id.isBlank() || name.isBlank() || !seenIds.add(id)) continue
            add(
                TranslationPromptPreset(
                    id = id,
                    name = name,
                    prompt = item.optString("prompt"),
                    englishNames = item.optBoolean("englishNames", true),
                ),
            )
        }
    }
}

fun translationPromptRowLabel(
    prompt: String,
    englishNames: Boolean,
    selectedPresetId: String,
    presets: List<TranslationPromptPreset>,
): String {
    if (prompt.isBlank()) return "Default"
    val selected = presets.firstOrNull { it.id == selectedPresetId }
    return if (
        selected != null &&
        selected.prompt == prompt &&
        selected.englishNames == englishNames
    ) {
        selected.name
    } else {
        "Custom"
    }
}

fun selectedPresetIdForDraft(
    draftPrompt: String,
    draftEnglishNames: Boolean,
    draftSelectedPresetId: String?,
    presets: List<TranslationPromptPreset>,
): String {
    val selected = presets.firstOrNull { it.id == draftSelectedPresetId } ?: return ""
    return if (
        selected.prompt == draftPrompt &&
        selected.englishNames == draftEnglishNames
    ) {
        selected.id
    } else {
        ""
    }
}
