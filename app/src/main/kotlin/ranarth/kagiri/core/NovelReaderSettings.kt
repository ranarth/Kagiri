package ranarth.kagiri.core

import java.net.URLDecoder
import java.net.URLEncoder

data class NovelStyleSettings(
    val fontFamily: String = "serif",
    val customFontPath: String = "",
    val customFontName: String = "",
    val fontSizeSp: Int = 17,
    val lineHeightPercent: Int = 155,
    val paragraphSpacingDp: Int = 16,
    val letterSpacingEm100: Int = 0,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val shadow: Boolean = false,
    val leftMarginDp: Int = 20,
    val rightMarginDp: Int = 20,
    val topMarginDp: Int = 0,
    val bottomMarginDp: Int = 0,
    val justify: Boolean = false,
    val hyphenation: Boolean = false,
    val paragraphIndent: Boolean = false,
    val firstLetterBold: Boolean = false,
    val splitSentences: Boolean = false,
    val textColor: String = "theme",
    val backgroundColor: String = "theme",
    val customBackgroundPath: String = "",
    val customBackgroundName: String = "",
) {
    fun normalized() = copy(
        fontSizeSp = fontSizeSp.coerceIn(12, 30),
        lineHeightPercent = lineHeightPercent.coerceIn(100, 220),
        paragraphSpacingDp = paragraphSpacingDp.coerceIn(0, 48),
        letterSpacingEm100 = letterSpacingEm100.coerceIn(0, 30),
        leftMarginDp = leftMarginDp.coerceIn(0, 64),
        rightMarginDp = rightMarginDp.coerceIn(0, 64),
        topMarginDp = topMarginDp.coerceIn(0, 64),
        bottomMarginDp = bottomMarginDp.coerceIn(0, 64),
    )
}

data class NovelMoreSettings(
    val readingMode: String = "feed",
    val keepScreenOn: Boolean = false,
    val fullscreen: Boolean = true,
    val selectableText: Boolean = true,
    val menuTapCount: Int = 1,
    val manualHighlight: Boolean = false,
    val autoscrollFloatingEnabled: Boolean = false,
    val autoscrollSpeedDpPerSec: Int = DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC,
) {
    fun normalized() = copy(
        readingMode = if (readingMode == "pages") "pages" else "feed",
        menuTapCount = if (menuTapCount == 2) 2 else 1,
        autoscrollSpeedDpPerSec = normalizeAutoscrollSpeedDpPerSec(autoscrollSpeedDpPerSec),
    )
}

data class NovelTranslationOverride(
    val provider: String = "",
    val sourceLang: String = "",
    val targetLang: String = "",
)

data class TtsVoicePreset(
    val name: String,
    val voiceId: String,
    val enginePackage: String,
    val speedPercent: Int,
    val pitchPercent: Int,
)

data class NovelTtsSettings(
    val speedPercent: Int = 100,
    val pitchPercent: Int = 100,
    val enginePackage: String = "",
    val originalVoiceId: String = "",
    val translationVoiceId: String = "",
    val miniPlayer: Boolean = false,
    val floatingPlayer: Boolean = false,
    val autoNextChapter: Boolean = true,
    val sleepTimerMinutes: Int = 0,
    val favoriteVoiceIds: Set<String> = emptySet(),
    val presets: List<TtsVoicePreset> = emptyList(),
) {
    fun normalized() = copy(
        speedPercent = speedPercent.coerceIn(50, 200),
        pitchPercent = pitchPercent.coerceIn(50, 200),
        sleepTimerMinutes = sleepTimerMinutes.coerceIn(0, 120),
    )
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
private fun dec(value: String): String = runCatching {
    URLDecoder.decode(value, "UTF-8")
}.getOrDefault("")

private fun encodeFields(fields: List<Pair<String, String>>): String =
    fields.joinToString("&") { "${it.first}=${enc(it.second)}" }

private fun decodeFields(raw: String): Map<String, String> =
    raw.split('&').mapNotNull { part ->
        val split = part.indexOf('=')
        if (split <= 0) null else part.substring(0, split) to dec(part.substring(split + 1))
    }.toMap()

private fun Map<String, String>.int(key: String, fallback: Int): Int =
    this[key]?.toIntOrNull() ?: fallback

private fun Map<String, String>.bool(key: String, fallback: Boolean): Boolean =
    this[key]?.toBooleanStrictOrNull() ?: fallback

fun encodeNovelStyle(value: NovelStyleSettings): String = encodeFields(
    listOf(
        "font" to value.fontFamily,
        "fontPath" to value.customFontPath,
        "fontName" to value.customFontName,
        "size" to value.fontSizeSp.toString(),
        "line" to value.lineHeightPercent.toString(),
        "paragraph" to value.paragraphSpacingDp.toString(),
        "letter" to value.letterSpacingEm100.toString(),
        "bold" to value.bold.toString(),
        "italic" to value.italic.toString(),
        "underline" to value.underline.toString(),
        "shadow" to value.shadow.toString(),
        "left" to value.leftMarginDp.toString(),
        "right" to value.rightMarginDp.toString(),
        "top" to value.topMarginDp.toString(),
        "bottom" to value.bottomMarginDp.toString(),
        "justify" to value.justify.toString(),
        "hyphen" to value.hyphenation.toString(),
        "indent" to value.paragraphIndent.toString(),
        "firstBold" to value.firstLetterBold.toString(),
        "split" to value.splitSentences.toString(),
        "textColor" to value.textColor,
        "background" to value.backgroundColor,
        "backgroundPath" to value.customBackgroundPath,
        "backgroundName" to value.customBackgroundName,
    ),
)

fun decodeNovelStyle(raw: String, fallback: NovelStyleSettings): NovelStyleSettings {
    if (raw.isBlank()) return fallback.normalized()
    val fields = decodeFields(raw)
    return NovelStyleSettings(
        fontFamily = fields["font"] ?: fallback.fontFamily,
        customFontPath = fields["fontPath"].orEmpty(),
        customFontName = fields["fontName"].orEmpty(),
        fontSizeSp = fields.int("size", fallback.fontSizeSp),
        lineHeightPercent = fields.int("line", fallback.lineHeightPercent),
        paragraphSpacingDp = fields.int("paragraph", fallback.paragraphSpacingDp),
        letterSpacingEm100 = fields.int("letter", 0),
        bold = fields.bool("bold", false),
        italic = fields.bool("italic", false),
        underline = fields.bool("underline", false),
        shadow = fields.bool("shadow", false),
        leftMarginDp = fields.int("left", 20),
        rightMarginDp = fields.int("right", 20),
        topMarginDp = fields.int("top", 0),
        bottomMarginDp = fields.int("bottom", 0),
        justify = fields.bool("justify", false),
        hyphenation = fields.bool("hyphen", false),
        paragraphIndent = fields.bool("indent", false),
        firstLetterBold = fields.bool("firstBold", false),
        splitSentences = fields.bool("split", false),
        textColor = fields["textColor"] ?: "theme",
        backgroundColor = fields["background"] ?: "theme",
        customBackgroundPath = fields["backgroundPath"].orEmpty(),
        customBackgroundName = fields["backgroundName"].orEmpty(),
    ).normalized()
}

fun encodeNovelMore(value: NovelMoreSettings): String = encodeFields(
    listOf(
        "mode" to value.readingMode,
        "keep" to value.keepScreenOn.toString(),
        "fullscreen" to value.fullscreen.toString(),
        "selectable" to value.selectableText.toString(),
        "taps" to value.menuTapCount.toString(),
        "highlight" to value.manualHighlight.toString(),
        "autoscrollFloating" to value.autoscrollFloatingEnabled.toString(),
        "autoscrollSpeed" to value.autoscrollSpeedDpPerSec.toString(),
    ),
)

fun decodeNovelMore(raw: String): NovelMoreSettings {
    val fields = decodeFields(raw)
    return NovelMoreSettings(
        readingMode = fields["mode"] ?: "feed",
        keepScreenOn = fields.bool("keep", false),
        fullscreen = fields.bool("fullscreen", true),
        selectableText = fields.bool("selectable", true),
        menuTapCount = fields.int("taps", 1),
        manualHighlight = fields.bool("highlight", false),
        autoscrollFloatingEnabled = fields.bool("autoscrollFloating", false),
        autoscrollSpeedDpPerSec = fields.int(
            "autoscrollSpeed",
            DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC,
        ),
    ).normalized()
}

fun encodeNovelTranslationOverride(value: NovelTranslationOverride): String = encodeFields(
    listOf(
        "provider" to value.provider,
        "source" to value.sourceLang,
        "target" to value.targetLang,
    ),
)

fun decodeNovelTranslationOverride(raw: String): NovelTranslationOverride {
    val fields = decodeFields(raw)
    return NovelTranslationOverride(
        provider = fields["provider"].orEmpty(),
        sourceLang = fields["source"].orEmpty(),
        targetLang = fields["target"].orEmpty(),
    )
}

fun encodeNovelTts(value: NovelTtsSettings): String = encodeFields(
    listOf(
        "speed" to value.speedPercent.toString(),
        "pitch" to value.pitchPercent.toString(),
        "engine" to value.enginePackage,
        "originalVoice" to value.originalVoiceId,
        "translationVoice" to value.translationVoiceId,
        "mini" to value.miniPlayer.toString(),
        "floating" to value.floatingPlayer.toString(),
        "autoNext" to value.autoNextChapter.toString(),
        "sleep" to value.sleepTimerMinutes.toString(),
        "favorites" to value.favoriteVoiceIds.joinToString("\n"),
        "presets" to value.presets.joinToString("\n") { preset ->
            listOf(
                enc(preset.name),
                enc(preset.voiceId),
                enc(preset.enginePackage),
                preset.speedPercent.toString(),
                preset.pitchPercent.toString(),
            ).joinToString("|")
        },
    ),
)

fun decodeNovelTts(raw: String, fallbackSpeed: Int): NovelTtsSettings {
    val fields = decodeFields(raw)
    val presets = fields["presets"].orEmpty().lineSequence().mapNotNull { line ->
        val parts = line.split('|')
        if (parts.size != 5) {
            null
        } else {
            TtsVoicePreset(
                name = dec(parts[0]),
                voiceId = dec(parts[1]),
                enginePackage = dec(parts[2]),
                speedPercent = parts[3].toIntOrNull() ?: 100,
                pitchPercent = parts[4].toIntOrNull() ?: 100,
            )
        }
    }.toList()
    return NovelTtsSettings(
        speedPercent = fields.int("speed", fallbackSpeed),
        pitchPercent = fields.int("pitch", 100),
        enginePackage = fields["engine"].orEmpty(),
        originalVoiceId = fields["originalVoice"].orEmpty(),
        translationVoiceId = fields["translationVoice"].orEmpty(),
        miniPlayer = fields.bool("mini", false),
        floatingPlayer = fields.bool("floating", false),
        autoNextChapter = fields.bool("autoNext", true),
        sleepTimerMinutes = fields.int("sleep", 0),
        favoriteVoiceIds = fields["favorites"].orEmpty().lineSequence()
            .map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
        presets = presets,
    ).normalized()
}

data class TranslationLanguage(val code: String, val name: String)

val TranslationLanguages = listOf(
    TranslationLanguage("auto", "Auto detect"),
    TranslationLanguage("en", "English"),
    TranslationLanguage("id", "Indonesian"),
    TranslationLanguage("zh", "Chinese"),
    TranslationLanguage("ja", "Japanese"),
    TranslationLanguage("ko", "Korean"),
    TranslationLanguage("ru", "Russian"),
    TranslationLanguage("uk", "Ukrainian"),
    TranslationLanguage("es", "Spanish"),
    TranslationLanguage("fr", "French"),
    TranslationLanguage("de", "German"),
    TranslationLanguage("pt", "Portuguese"),
    TranslationLanguage("it", "Italian"),
    TranslationLanguage("nl", "Dutch"),
    TranslationLanguage("ar", "Arabic"),
    TranslationLanguage("hi", "Hindi"),
    TranslationLanguage("th", "Thai"),
    TranslationLanguage("vi", "Vietnamese"),
    TranslationLanguage("tr", "Turkish"),
    TranslationLanguage("pl", "Polish"),
    TranslationLanguage("sv", "Swedish"),
    TranslationLanguage("no", "Norwegian"),
    TranslationLanguage("da", "Danish"),
    TranslationLanguage("fi", "Finnish"),
    TranslationLanguage("cs", "Czech"),
    TranslationLanguage("el", "Greek"),
    TranslationLanguage("he", "Hebrew"),
    TranslationLanguage("fa", "Persian"),
    TranslationLanguage("ur", "Urdu"),
    TranslationLanguage("bn", "Bengali"),
    TranslationLanguage("ms", "Malay"),
    TranslationLanguage("tl", "Filipino"),
)

fun normalizeTranslationLanguageCode(code: String, fallback: String = "auto"): String =
    when (val normalized = code.trim().lowercase().replace('_', '-')) {
        "" -> fallback
        "jp" -> "ja"
        "kr" -> "ko"
        "cn", "tw", "hk", "zh-cn", "zh-tw", "zh-hk", "zh-hans", "zh-hant" -> "zh"
        "in" -> "id"
        "iw" -> "he"
        "fil" -> "tl"
        "nb", "nn" -> "no"
        else -> normalized.substringBefore('-')
    }

fun translationLanguageName(code: String): String =
    TranslationLanguages.firstOrNull {
        it.code == normalizeTranslationLanguageCode(code, "")
    }?.name ?: code.trim().uppercase()

fun updatedRecentLanguagePairs(
    existing: List<Pair<String, String>>,
    pair: Pair<String, String>,
): List<Pair<String, String>> =
    (listOf(pair) + existing.filterNot { it == pair }).take(6)

fun encodeLanguagePairs(pairs: List<Pair<String, String>>): String =
    pairs.joinToString(",") { "${it.first}>${it.second}" }

fun decodeLanguagePairs(raw: String): List<Pair<String, String>> =
    raw.split(',').mapNotNull { item ->
        val parts = item.split('>')
        if (parts.size == 2 && parts.all { it.isNotBlank() }) parts[0] to parts[1] else null
    }
