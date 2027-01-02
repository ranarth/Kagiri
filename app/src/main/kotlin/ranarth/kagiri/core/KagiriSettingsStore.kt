package ranarth.kagiri.core

import android.content.Context
import ranarth.kagiri.network.DohProvider
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriThemeMode

val REQUEST_TIMEOUT_OPTIONS_SECONDS: List<Int> = listOf(15, 30, 45, 60)

const val DEFAULT_REQUEST_TIMEOUT_SECONDS: Int = 60

fun snapRequestTimeoutSeconds(value: Int): Int =
    if (value <= 0) {
        DEFAULT_REQUEST_TIMEOUT_SECONDS
    } else {
        REQUEST_TIMEOUT_OPTIONS_SECONDS.minBy { kotlin.math.abs(it - value) }
    }

const val DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC: Int = 40
const val MIN_AUTOSCROLL_SPEED_DP_PER_SEC: Int = 10
const val MAX_AUTOSCROLL_SPEED_DP_PER_SEC: Int = 200

fun normalizeAutoscrollSpeedDpPerSec(value: Int): Int =
    value.coerceIn(MIN_AUTOSCROLL_SPEED_DP_PER_SEC, MAX_AUTOSCROLL_SPEED_DP_PER_SEC)

fun autoscrollDeltaPx(
    speedDpPerSec: Int,
    density: Float,
    elapsedNanos: Long,
): Float {
    if (density <= 0f || elapsedNanos <= 0L) return 0f
    val speedPxPerSec = normalizeAutoscrollSpeedDpPerSec(speedDpPerSec) * density
    return speedPxPerSec * (elapsedNanos / 1_000_000_000f)
}

class KagiriSettingsStore(context: Context) {
    val appContext: Context = context.applicationContext
    private val prefs = context.getSharedPreferences("kagiri_settings", Context.MODE_PRIVATE)

    init {
        if (!prefs.getBoolean(KEY_DEFAULT_PROMPT_PRESET_SEEDED, false)) {
            val existing = decodePromptPresets(
                prefs.getString(KEY_TRANSLATION_PROMPT_PRESETS, "") ?: "",
            )
            val seeded = seedDefaultPromptPreset(existing)
            val editor = prefs.edit()
                .putBoolean(KEY_DEFAULT_PROMPT_PRESET_SEEDED, true)
            if (seeded != existing) {
                editor.putString(
                    KEY_TRANSLATION_PROMPT_PRESETS,
                    encodePromptPresets(seeded),
                )
            }
            editor.apply()
        }
    }

    var themeMode: KagiriThemeMode
        get() = enumOrDefault(prefs.getString(KEY_THEME, null), KagiriThemeMode.FROSTED_DARK)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    var backgroundMode: KagiriBackgroundMode
        get() = enumOrDefault(prefs.getString(KEY_BACKGROUND, null), KagiriBackgroundMode.AURORA)
        set(value) = prefs.edit().putString(KEY_BACKGROUND, value.name).apply()

    var glassBlurMode: GlassBlurMode
        get() = enumOrDefault(prefs.getString(KEY_GLASS_BLUR, null), GlassBlurMode.AUTO)
        set(value) = prefs.edit().putString(KEY_GLASS_BLUR, value.name).apply()

    var dohProvider: DohProvider
        get() = enumOrDefault(prefs.getString(KEY_DOH_PROVIDER, null), DohProvider.SYSTEM)
        set(value) = prefs.edit().putString(KEY_DOH_PROVIDER, value.name).apply()

    var customDohUrl: String
        get() = prefs.getString(KEY_CUSTOM_DOH, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_DOH, value).apply()

    var scraperUserAgent: String
        get() = prefs.getString(KEY_USER_AGENT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_AGENT, value).apply()

    var requestTimeoutSeconds: Int
        get() = snapRequestTimeoutSeconds(
            prefs.getInt(KEY_TIMEOUT, DEFAULT_REQUEST_TIMEOUT_SECONDS),
        )
        set(value) = prefs.edit()
            .putInt(KEY_TIMEOUT, snapRequestTimeoutSeconds(value))
            .apply()

    var autoRetry: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RETRY, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RETRY, value).apply()

    var downloadDelayMs: Int
        get() = prefs.getInt(KEY_DOWNLOAD_DELAY, 2000)
        set(value) = prefs.edit().putInt(KEY_DOWNLOAD_DELAY, value).apply()

    var translationProvider: String
        get() {
            val raw = prefs.getString(KEY_TRANSLATION_PROVIDER, "google") ?: "google"
            val normalized = normalizeTranslationProvider(raw)
            if (raw != normalized) {
                prefs.edit().putString(KEY_TRANSLATION_PROVIDER, normalized).apply()
            }
            return normalized
        }
        set(value) = prefs.edit()
            .putString(KEY_TRANSLATION_PROVIDER, normalizeTranslationProvider(value))
            .apply()

    var translationSourceLang: String
        get() = prefs.getString(KEY_TRANSLATION_SOURCE_LANG, "auto") ?: "auto"
        set(value) = prefs.edit().putString(KEY_TRANSLATION_SOURCE_LANG, value).apply()

    var translationTargetLang: String
        get() = prefs.getString(KEY_TRANSLATION_TARGET_LANG, "id") ?: "id"
        set(value) = prefs.edit().putString(KEY_TRANSLATION_TARGET_LANG, value).apply()

    var translationApiKeys: String
        get() = prefs.getString(KEY_TRANSLATION_API_KEYS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_API_KEYS, value).apply()

    fun translationApiKeysFor(provider: String): String {
        val normalized = normalizeTranslationProvider(provider)
        prefs.getString(KEY_TRANSLATION_API_KEYS + "_" + normalized, null)
            ?.let { return it }
        if (normalized == TranslationProviderIds.GOOGLE_ADVANCED) {
            prefs.getString(KEY_TRANSLATION_API_KEYS + "_google_advance", null)
                ?.let { return it }
        }
        return if (
            normalized == TranslationProviderIds.OPENAI_COMPATIBLE ||
            normalized == TranslationProviderIds.GOOGLE_ADVANCED
        ) {
            translationApiKeys
        } else {
            ""
        }
    }

    fun setTranslationApiKeysFor(provider: String, value: String) {
        val normalized = normalizeTranslationProvider(provider)
        prefs.edit()
            .putString(KEY_TRANSLATION_API_KEYS + "_" + normalized, value)
            .apply()
    }

    fun translationProviderField(provider: String, field: String): String {
        val normalized = normalizeTranslationProvider(provider)
        val key = "translation_${normalized}_$field"
        prefs.getString(key, null)?.let { return it }
        if (normalized == TranslationProviderIds.OPENAI_COMPATIBLE) {
            return when (field) {
                "endpoint" -> translationEndpoint
                "model" -> translationModel
                "fallback_models" -> translationFallbackModels
                "response_path" -> translationResponsePath
                else -> ""
            }
        }
        return when (field) {
            "deep_thinking" -> deepThinkingLevel
            "tuning_json" -> translationTuningJson
            else -> ""
        }
    }

    fun setTranslationProviderField(provider: String, field: String, value: String) {
        val normalized = normalizeTranslationProvider(provider)
        prefs.edit().putString("translation_${normalized}_$field", value).apply()
        if (normalized == TranslationProviderIds.OPENAI_COMPATIBLE) {
            when (field) {
                "endpoint" -> translationEndpoint = value
                "model" -> translationModel = value
                "fallback_models" -> translationFallbackModels = value
                "response_path" -> translationResponsePath = value
            }
        }
    }

    var deepThinking: Boolean
        get() = prefs.getBoolean(KEY_DEEP_THINKING, false)
        set(value) = prefs.edit().putBoolean(KEY_DEEP_THINKING, value).apply()

    var translationTuning: Boolean
        get() = prefs.getBoolean(KEY_TRANSLATION_TUNING, false)
        set(value) = prefs.edit().putBoolean(KEY_TRANSLATION_TUNING, value).apply()

    var readingGoalMinutes: Int
        get() = prefs.getInt(KEY_READING_GOAL_MINUTES, 0)
        set(value) = prefs.edit().putInt(KEY_READING_GOAL_MINUTES, value).apply()

    var installedSources: Set<String>
        get() = prefs.getStringSet(KEY_INSTALLED_SOURCES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_INSTALLED_SOURCES, value).apply()

    var disabledSources: Set<String>
        get() = prefs.getStringSet(KEY_DISABLED_SOURCES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_DISABLED_SOURCES, value).apply()

    fun sourceFilterSelection(sourceId: String): String =
        prefs.getString("source_filters_$sourceId", "") ?: ""

    fun setSourceFilterSelection(sourceId: String, value: String) {
        prefs.edit().putString("source_filters_$sourceId", value).apply()
    }

    fun sourceFilterPresets(sourceId: String): String =
        prefs.getString("source_filter_presets_$sourceId", "") ?: ""

    fun setSourceFilterPresets(sourceId: String, value: String) {
        prefs.edit().putString("source_filter_presets_$sourceId", value).apply()
    }

    var appLanguage: String
        get() = prefs.getString(KEY_APP_LANGUAGE, "en") ?: "en"
        set(value) = prefs.edit().putString(KEY_APP_LANGUAGE, value).apply()

    var textScalePercent: Int
        get() = prefs.getInt(KEY_TEXT_SCALE, 100)
        set(value) = prefs.edit().putInt(KEY_TEXT_SCALE, value.coerceIn(50, 150)).apply()

    var uiScalePercent: Int
        get() = prefs.getInt(KEY_UI_SCALE, 100)
        set(value) = prefs.edit().putInt(KEY_UI_SCALE, value.coerceIn(50, 150)).apply()

    var customBackgroundPath: String
        get() = prefs.getString(KEY_CUSTOM_BACKGROUND, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CUSTOM_BACKGROUND, value).apply()

    var libraryColumns: Int
        get() = normalizeLibraryColumns(prefs.getInt(KEY_LIBRARY_COLUMNS, 3))
        set(value) = prefs.edit()
            .putInt(KEY_LIBRARY_COLUMNS, normalizeLibraryColumns(value))
            .apply()

    var libraryCardStyle: LibraryCardStyle
        get() = normalizeLibraryCardStyle(prefs.getString(KEY_LIBRARY_CARD_STYLE, null))
        set(value) = prefs.edit()
            .putString(KEY_LIBRARY_CARD_STYLE, value.storageValue)
            .apply()

    var chapterOrderNewestFirst: Boolean
        get() = prefs.getBoolean(KEY_CHAPTER_ORDER_NEWEST_FIRST, true)
        set(value) = prefs.edit()
            .putBoolean(KEY_CHAPTER_ORDER_NEWEST_FIRST, value)
            .apply()

    var libraryViewMode: String
        get() = if (prefs.getString(KEY_LIBRARY_VIEW, "grid") == "list") "list" else "grid"
        set(value) = prefs.edit()
            .putString(KEY_LIBRARY_VIEW, if (value == "list") "list" else "grid")
            .apply()

    var updatesIntervalHours: Int
        get() = prefs.getInt(KEY_UPDATES_INTERVAL, 24)
        set(value) = prefs.edit().putInt(KEY_UPDATES_INTERVAL, value).apply()

    var updatesAutoCheck: Boolean
        get() = prefs.getBoolean(KEY_UPDATES_AUTO, true)
        set(value) = prefs.edit().putBoolean(KEY_UPDATES_AUTO, value).apply()

    var readerFontSizeSp: Int
        get() = prefs.getInt(KEY_READER_FONT_SIZE, 17)
        set(value) = prefs.edit().putInt(KEY_READER_FONT_SIZE, value.coerceIn(13, 24)).apply()

    var readerLineHeightPercent: Int
        get() = prefs.getInt(KEY_READER_LINE_HEIGHT, 155)
        set(value) = prefs.edit().putInt(KEY_READER_LINE_HEIGHT, value.coerceIn(120, 200)).apply()

    var readingGoalReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_GOAL_REMINDER, true)
        set(value) = prefs.edit().putBoolean(KEY_GOAL_REMINDER, value).apply()

    var readingGoalReminderHour: Int
        get() = prefs.getInt(KEY_GOAL_REMINDER_HOUR, 20)
        set(value) = prefs.edit().putInt(KEY_GOAL_REMINDER_HOUR, value.coerceIn(0, 23)).apply()

    var readingGoalReminderMinute: Int
        get() = prefs.getInt(KEY_GOAL_REMINDER_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_GOAL_REMINDER_MINUTE, value.coerceIn(0, 59)).apply()

    var cloudflareBypass: Boolean
        get() = prefs.getBoolean(KEY_CLOUDFLARE_BYPASS, true)
        set(value) = prefs.edit().putBoolean(KEY_CLOUDFLARE_BYPASS, value).apply()

    var coverBackfill: Boolean
        get() = prefs.getBoolean(KEY_COVER_BACKFILL, true)
        set(value) = prefs.edit().putBoolean(KEY_COVER_BACKFILL, value).apply()

    var trackerSyncMode: String
        get() = prefs.getString(KEY_TRACKER_SYNC, "after_reading") ?: ""
        set(value) = prefs.edit().putString(KEY_TRACKER_SYNC, value).apply()

    var translationEnabled: Boolean
        get() = prefs.getBoolean(KEY_TRANSLATION_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_TRANSLATION_ENABLED, value).apply()

    var translationFallbackProvider: String
        get() {
            val raw = prefs.getString(KEY_TRANSLATION_FALLBACK, "off") ?: "off"
            val normalized = normalizeTranslationFallbackProvider(raw)
            if (raw != normalized) {
                prefs.edit().putString(KEY_TRANSLATION_FALLBACK, normalized).apply()
            }
            return normalized
        }
        set(value) = prefs.edit()
            .putString(
                KEY_TRANSLATION_FALLBACK,
                normalizeTranslationFallbackProvider(value),
            )
            .apply()

    var translationEndpoint: String
        get() = prefs.getString(KEY_TRANSLATION_ENDPOINT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_ENDPOINT, value).apply()

    var translationModel: String
        get() = prefs.getString(KEY_TRANSLATION_MODEL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_MODEL, value).apply()

    var translationFallbackModels: String
        get() = prefs.getString(KEY_TRANSLATION_FALLBACK_MODELS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_FALLBACK_MODELS, value).apply()

    var translationResponsePath: String
        get() = prefs.getString(KEY_TRANSLATION_RESPONSE_PATH, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_RESPONSE_PATH, value).apply()

    var deepThinkingLevel: String
        get() = prefs.getString(KEY_DEEP_THINKING_LEVEL, "off") ?: ""
        set(value) = prefs.edit().putString(KEY_DEEP_THINKING_LEVEL, value).apply()

    var translationTuningJson: String
        get() = prefs.getString(KEY_TRANSLATION_TUNING_JSON, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_TUNING_JSON, value).apply()

    var translationPrompt: String
        get() = prefs.getString(KEY_TRANSLATION_PROMPT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_PROMPT, value).apply()

    var promptEnglishNames: Boolean
        get() = prefs.getBoolean(KEY_PROMPT_ENGLISH_NAMES, true)
        set(value) = prefs.edit().putBoolean(KEY_PROMPT_ENGLISH_NAMES, value).apply()

    var translationPromptPresets: List<TranslationPromptPreset>
        get() = decodePromptPresets(prefs.getString(KEY_TRANSLATION_PROMPT_PRESETS, "") ?: "")
        set(value) = prefs.edit()
            .putString(KEY_TRANSLATION_PROMPT_PRESETS, encodePromptPresets(value))
            .putBoolean(KEY_DEFAULT_PROMPT_PRESET_SEEDED, true)
            .apply()

    var selectedTranslationPromptPresetId: String
        get() = prefs.getString(KEY_SELECTED_PROMPT_PRESET, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SELECTED_PROMPT_PRESET, value).apply()

    fun applyTranslationPrompt(
        prompt: String,
        englishNames: Boolean,
        selectedPresetId: String,
    ) {
        prefs.edit()
            .putString(KEY_TRANSLATION_PROMPT, prompt)
            .putBoolean(KEY_PROMPT_ENGLISH_NAMES, englishNames)
            .putString(KEY_SELECTED_PROMPT_PRESET, selectedPresetId)
            .apply()
    }

    var translationTimeoutSeconds: Int
        get() = prefs.getInt(KEY_TRANSLATION_TIMEOUT, 180)
        set(value) = prefs.edit().putInt(KEY_TRANSLATION_TIMEOUT, value).apply()

    var translationRetryAttempts: Int
        get() = prefs.getInt(KEY_TRANSLATION_RETRIES, 6)
        set(value) = prefs.edit().putInt(KEY_TRANSLATION_RETRIES, value).apply()

    var translationCharsPerRequest: Int
        get() = prefs.getInt(KEY_TRANSLATION_CHARS, 0)
        set(value) = prefs.edit().putInt(KEY_TRANSLATION_CHARS, value).apply()

    var translationParallelRequests: Int
        get() = prefs.getInt(KEY_TRANSLATION_PARALLEL, 2)
        set(value) = prefs.edit().putInt(KEY_TRANSLATION_PARALLEL, value).apply()

    var translationMaxOutputTokens: Int
        get() = prefs.getInt(KEY_TRANSLATION_MAX_OUTPUT_TOKENS, 4_096)
        set(value) = prefs.edit()
            .putInt(KEY_TRANSLATION_MAX_OUTPUT_TOKENS, value).apply()

    var limitTemplate: String
        get() = prefs.getString(KEY_LIMIT_TEMPLATE, "Default") ?: ""
        set(value) = prefs.edit().putString(KEY_LIMIT_TEMPLATE, value).apply()

    var readingTranslationMode: String
        get() {
            val raw = prefs.getString(
                KEY_READING_TRANSLATION_MODE,
                ParallelTranslationModes.OFF,
            )
            val normalized = normalizeParallelTranslationMode(raw)
            if (raw != normalized) {
                prefs.edit()
                    .putString(KEY_READING_TRANSLATION_MODE, normalized)
                    .apply()
            }
            return normalized
        }
        set(value) = prefs.edit()
            .putString(
                KEY_READING_TRANSLATION_MODE,
                normalizeParallelTranslationMode(value),
            )
            .apply()

    var mangaTranslationMode: String
        get() = prefs.getString(KEY_MANGA_TRANSLATION_MODE, "per_page") ?: ""
        set(value) = prefs.edit().putString(KEY_MANGA_TRANSLATION_MODE, value).apply()

    var pagesAhead: Int
        get() = prefs.getInt(KEY_PAGES_AHEAD, 4).coerceIn(0, 10)
        set(value) = prefs.edit().putInt(KEY_PAGES_AHEAD, value.coerceIn(0, 10)).apply()

    var mangaOcrLanguages: Set<String>
        get() = normalizeMangaOcrLanguages(
            prefs.getStringSet(KEY_MANGA_OCR_LANGUAGES, null),
        )
        set(value) = prefs.edit()
            .putStringSet(KEY_MANGA_OCR_LANGUAGES, normalizeMangaOcrLanguages(value))
            .apply()

    var updatesNotify: Boolean
        get() = prefs.getBoolean(KEY_UPDATES_NOTIFY, true)
        set(value) = prefs.edit().putBoolean(KEY_UPDATES_NOTIFY, value).apply()

    var appUpdateNotificationEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_UPDATE_NOTIFICATION, true)
        set(value) = prefs.edit()
            .putBoolean(KEY_APP_UPDATE_NOTIFICATION, value).apply()

    var appUpdateInformationEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_UPDATE_INFORMATION, true)
        set(value) = prefs.edit()
            .putBoolean(KEY_APP_UPDATE_INFORMATION, value).apply()

    var librarySort: String
        get() = prefs.getString(KEY_LIBRARY_SORT, "recent")
            ?.takeIf { it in setOf("recent", "title", "source", "unread") }
            ?: "recent"
        set(value) = prefs.edit()
            .putString(
                KEY_LIBRARY_SORT,
                value.takeIf { it in setOf("recent", "title", "source", "unread") }
                    ?: "recent",
            )
            .apply()

    var mangaReadingMode: String
        get() = prefs.getString(KEY_MANGA_READING_MODE, "webtoon") ?: ""
        set(value) = prefs.edit().putString(KEY_MANGA_READING_MODE, value).apply()

    var mangaMargins: String
        get() = prefs.getString(KEY_MANGA_MARGINS, "none") ?: ""
        set(value) = prefs.edit().putString(KEY_MANGA_MARGINS, value).apply()

    var mangaPageCounter: Boolean
        get() = prefs.getBoolean(KEY_MANGA_PAGE_COUNTER, true)
        set(value) = prefs.edit().putBoolean(KEY_MANGA_PAGE_COUNTER, value).apply()

    var mangaFloatingNav: Boolean
        get() = prefs.getBoolean(KEY_MANGA_FLOATING_NAV, true)
        set(value) = prefs.edit().putBoolean(KEY_MANGA_FLOATING_NAV, value).apply()

    var mangaAutoscrollFloatingEnabled: Boolean
        get() = prefs.getBoolean(KEY_MANGA_AUTOSCROLL_FLOATING, false)
        set(value) = prefs.edit().putBoolean(KEY_MANGA_AUTOSCROLL_FLOATING, value).apply()

    var novelAutoscrollFloatingEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOVEL_AUTOSCROLL_FLOATING, false)
        set(value) = prefs.edit().putBoolean(KEY_NOVEL_AUTOSCROLL_FLOATING, value).apply()

    var mangaDoubleTap: String
        get() = if (prefs.getString(KEY_MANGA_DOUBLE_TAP, null) == "zoom") {
            "zoom"
        } else {
            "nothing"
        }
        set(value) = prefs.edit()
            .putString(KEY_MANGA_DOUBLE_TAP, if (value == "zoom") "zoom" else "nothing")
            .apply()

    var mangaImageBrightness: Int
        get() = prefs.getInt(KEY_MANGA_BRIGHTNESS, 100).coerceIn(20, 100)
        set(value) = prefs.edit()
            .putInt(KEY_MANGA_BRIGHTNESS, value.coerceIn(20, 100))
            .apply()

    var mangaColorFilter: String
        get() = prefs.getString(KEY_MANGA_COLOR_FILTER, "none") ?: ""
        set(value) = prefs.edit().putString(KEY_MANGA_COLOR_FILTER, value).apply()

    var mangaFullscreen: Boolean
        get() = prefs.getBoolean(KEY_MANGA_FULLSCREEN, false)
        set(value) = prefs.edit().putBoolean(KEY_MANGA_FULLSCREEN, value).apply()

    var novelProgressBarEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOVEL_PROGRESS_BAR, false)
        set(value) = prefs.edit().putBoolean(KEY_NOVEL_PROGRESS_BAR, value).apply()

    var novelTtsSpeechRatePercent: Int
        get() = prefs.getInt(KEY_NOVEL_TTS_RATE, 100)
        set(value) = prefs.edit().putInt(KEY_NOVEL_TTS_RATE, value.coerceIn(50, 200)).apply()

    var readerFontFamily: String
        get() = prefs.getString(KEY_READER_FONT_FAMILY, "default") ?: "default"
        set(value) = prefs.edit().putString(KEY_READER_FONT_FAMILY, value).apply()

    var readerParagraphSpacingDp: Int
        get() = prefs.getInt(KEY_READER_PARAGRAPH_SPACING, 16)
        set(value) = prefs.edit().putInt(KEY_READER_PARAGRAPH_SPACING, value.coerceIn(4, 40)).apply()

    var novelStyle: NovelStyleSettings
        get() = decodeNovelStyle(
            prefs.getString(KEY_NOVEL_STYLE, "") ?: "",
            NovelStyleSettings(
                fontFamily = readerFontFamily.takeUnless { it == "default" } ?: "serif",
                fontSizeSp = readerFontSizeSp,
                lineHeightPercent = readerLineHeightPercent,
                paragraphSpacingDp = readerParagraphSpacingDp,
            ),
        )
        set(value) {
            val normalized = value.normalized()
            prefs.edit().putString(KEY_NOVEL_STYLE, encodeNovelStyle(normalized)).apply()
            readerFontFamily = normalized.fontFamily
            readerFontSizeSp = normalized.fontSizeSp
            readerLineHeightPercent = normalized.lineHeightPercent
            readerParagraphSpacingDp = normalized.paragraphSpacingDp
        }

    var novelMore: NovelMoreSettings
        get() = decodeNovelMore(prefs.getString(KEY_NOVEL_MORE, "") ?: "")
        set(value) = prefs.edit()
            .putString(KEY_NOVEL_MORE, encodeNovelMore(value.normalized()))
            .apply()

    var novelAutoscrollSpeedDpPerSec: Int
        get() = normalizeAutoscrollSpeedDpPerSec(
            prefs.getInt(
                KEY_NOVEL_AUTOSCROLL_SPEED,
                DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC,
            ),
        )
        set(value) = prefs.edit()
            .putInt(KEY_NOVEL_AUTOSCROLL_SPEED, normalizeAutoscrollSpeedDpPerSec(value))
            .apply()

    var mangaAutoscrollSpeedDpPerSec: Int
        get() = normalizeAutoscrollSpeedDpPerSec(
            prefs.getInt(
                KEY_MANGA_AUTOSCROLL_SPEED,
                DEFAULT_AUTOSCROLL_SPEED_DP_PER_SEC,
            ),
        )
        set(value) = prefs.edit()
            .putInt(KEY_MANGA_AUTOSCROLL_SPEED, normalizeAutoscrollSpeedDpPerSec(value))
            .apply()

    var novelTts: NovelTtsSettings
        get() = decodeNovelTts(
            prefs.getString(KEY_NOVEL_TTS, "") ?: "",
            novelTtsSpeechRatePercent,
        )
        set(value) {
            val normalized = value.normalized()
            prefs.edit().putString(KEY_NOVEL_TTS, encodeNovelTts(normalized)).apply()
            novelTtsSpeechRatePercent = normalized.speedPercent
        }

    fun novelTranslationOverride(bookId: Long?): NovelTranslationOverride =
        decodeNovelTranslationOverride(
            prefs.getString(KEY_NOVEL_TRANSLATION_PREFIX + (bookId ?: 0L), "") ?: "",
        )

    fun setNovelTranslationOverride(bookId: Long?, value: NovelTranslationOverride) {
        prefs.edit().putString(
            KEY_NOVEL_TRANSLATION_PREFIX + (bookId ?: 0L),
            encodeNovelTranslationOverride(value),
        ).apply()
    }

    var recentLanguagePairs: List<Pair<String, String>>
        get() = decodeLanguagePairs(prefs.getString(KEY_RECENT_LANGUAGE_PAIRS, "") ?: "")
        set(value) = prefs.edit()
            .putString(KEY_RECENT_LANGUAGE_PAIRS, encodeLanguagePairs(value.take(6)))
            .apply()

    var favoriteLanguages: Set<String>
        get() = prefs.getStringSet(KEY_FAVORITE_LANGUAGES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_FAVORITE_LANGUAGES, value).apply()

    fun novelHighlights(bookId: Long?, chapterId: Long?): Set<Int> =
        (prefs.getStringSet(highlightKey(bookId, chapterId), emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }.toSet()

    fun setNovelHighlights(bookId: Long?, chapterId: Long?, values: Set<Int>) {
        prefs.edit().putStringSet(
            highlightKey(bookId, chapterId),
            values.map { it.toString() }.toSet(),
        ).apply()
    }

    private fun highlightKey(bookId: Long?, chapterId: Long?): String =
        KEY_NOVEL_HIGHLIGHTS_PREFIX + (bookId ?: 0L) + "_" + (chapterId ?: 0L)

    var pinnedSources: Set<String>
        get() = prefs.getStringSet(KEY_PINNED_SOURCES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_PINNED_SOURCES, value).apply()

    var extensionRepositories: Set<String>
        get() = prefs.getStringSet(KEY_EXTENSION_REPOSITORIES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_EXTENSION_REPOSITORIES, value).apply()

    var installedSourceVersions: Set<String>
        get() = prefs.getStringSet(KEY_INSTALLED_SOURCE_VERSIONS, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_INSTALLED_SOURCE_VERSIONS, value).apply()

    var sideloadedSourceEntries: Set<String>
        get() = prefs.getStringSet(KEY_SIDELOADED_SOURCE_ENTRIES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_SIDELOADED_SOURCE_ENTRIES, value).apply()

    /** Edited link address per source id; survives plugin updates. */
    fun sourceLinkOverride(sourceId: String): String? =
        (prefs.getStringSet(KEY_SOURCE_LINK_OVERRIDES, emptySet()) ?: emptySet())
            .firstOrNull { it.substringBefore('\t') == sourceId }
            ?.substringAfter('\t', "")
            ?.takeIf { it.isNotBlank() }

    fun setSourceLinkOverride(sourceId: String, address: String?) {
        val kept = (prefs.getStringSet(KEY_SOURCE_LINK_OVERRIDES, emptySet()) ?: emptySet())
            .filterNot { it.substringBefore('\t') == sourceId }
            .toMutableSet()
        if (!address.isNullOrBlank()) kept += "$sourceId\t$address"
        prefs.edit().putStringSet(KEY_SOURCE_LINK_OVERRIDES, kept).apply()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_BACKGROUND = "background_mode"
        const val KEY_GLASS_BLUR = "glass_blur_mode"
        const val KEY_DOH_PROVIDER = "doh_provider"
        const val KEY_CUSTOM_DOH = "custom_doh_url"
        const val KEY_USER_AGENT = "scraper_user_agent"
        const val KEY_TIMEOUT = "request_timeout_seconds"
        const val KEY_AUTO_RETRY = "auto_retry"
        const val KEY_DOWNLOAD_DELAY = "download_delay_ms"
        const val KEY_INSTALLED_SOURCES = "installed_sources"
        const val KEY_DISABLED_SOURCES = "disabled_sources"
        const val KEY_TRANSLATION_PROVIDER = "translation_provider"
        const val KEY_TRANSLATION_SOURCE_LANG = "translation_source_lang"
        const val KEY_TRANSLATION_TARGET_LANG = "translation_target_lang"
        const val KEY_TRANSLATION_API_KEYS = "translation_api_keys"
        const val KEY_DEEP_THINKING = "deep_thinking"
        const val KEY_TRANSLATION_TUNING = "translation_tuning"
        const val KEY_READING_GOAL_MINUTES = "reading_goal_minutes"
        const val KEY_APP_LANGUAGE = "app_language"
        const val KEY_TEXT_SCALE = "text_scale_percent"
        const val KEY_UI_SCALE = "ui_scale_percent"
        const val KEY_CUSTOM_BACKGROUND = "custom_background_path"
        const val KEY_LIBRARY_COLUMNS = "library_columns"
        const val KEY_LIBRARY_VIEW = "library_view_mode"
        const val KEY_LIBRARY_CARD_STYLE = "library_card_style"
        const val KEY_CHAPTER_ORDER_NEWEST_FIRST = "chapter_order_newest_first"
        const val KEY_UPDATES_INTERVAL = "updates_interval_hours"
        const val KEY_UPDATES_AUTO = "updates_auto_check"
        const val KEY_READER_FONT_SIZE = "reader_font_size_sp"
        const val KEY_READER_LINE_HEIGHT = "reader_line_height_percent"
        const val KEY_GOAL_REMINDER = "reading_goal_reminder"
        const val KEY_GOAL_REMINDER_HOUR = "reading_goal_reminder_hour"
        const val KEY_GOAL_REMINDER_MINUTE = "reading_goal_reminder_minute"
        const val KEY_CLOUDFLARE_BYPASS = "cloudflare_bypass"
        const val KEY_COVER_BACKFILL = "cover_backfill"
        const val KEY_TRACKER_SYNC = "tracker_sync_mode"
        const val KEY_TRANSLATION_ENABLED = "translation_enabled"
        const val KEY_TRANSLATION_FALLBACK = "translation_fallback_provider"
        const val KEY_TRANSLATION_ENDPOINT = "translation_endpoint"
        const val KEY_TRANSLATION_MODEL = "translation_model"
        const val KEY_TRANSLATION_FALLBACK_MODELS = "translation_fallback_models"
        const val KEY_TRANSLATION_RESPONSE_PATH = "translation_response_path"
        const val KEY_DEEP_THINKING_LEVEL = "deep_thinking_level"
        const val KEY_TRANSLATION_TUNING_JSON = "translation_tuning_json"
        const val KEY_TRANSLATION_PROMPT = "translation_prompt"
        const val KEY_PROMPT_ENGLISH_NAMES = "prompt_english_names"
        const val KEY_TRANSLATION_PROMPT_PRESETS = "translation_prompt_presets"
        const val KEY_SELECTED_PROMPT_PRESET = "selected_translation_prompt_preset"
        const val KEY_DEFAULT_PROMPT_PRESET_SEEDED =
            "default_translation_prompt_preset_seeded"
        const val KEY_TRANSLATION_TIMEOUT = "translation_timeout_seconds"
        const val KEY_TRANSLATION_RETRIES = "translation_retry_attempts"
        const val KEY_TRANSLATION_CHARS = "translation_chars_per_request"
        const val KEY_TRANSLATION_PARALLEL = "translation_parallel_requests"
        const val KEY_TRANSLATION_MAX_OUTPUT_TOKENS =
            "translation_max_output_tokens"
        const val KEY_LIMIT_TEMPLATE = "limit_template"
        const val KEY_READING_TRANSLATION_MODE = "reading_translation_mode"
        const val KEY_MANGA_TRANSLATION_MODE = "manga_translation_mode"
        const val KEY_PAGES_AHEAD = "pages_ahead"
        const val KEY_MANGA_OCR_LANGUAGES = "manga_ocr_languages"
        const val KEY_UPDATES_NOTIFY = "updates_notify"
        const val KEY_APP_UPDATE_NOTIFICATION = "app_update_notification"
        const val KEY_APP_UPDATE_INFORMATION = "app_update_information"
        const val KEY_LIBRARY_SORT = "library_sort"
        const val KEY_MANGA_READING_MODE = "manga_reading_mode"
        const val KEY_MANGA_MARGINS = "manga_margins"
        const val KEY_MANGA_PAGE_COUNTER = "manga_page_counter"
        const val KEY_MANGA_FLOATING_NAV = "manga_floating_nav"
        const val KEY_MANGA_DOUBLE_TAP = "manga_double_tap"
        const val KEY_MANGA_BRIGHTNESS = "manga_image_brightness"
        const val KEY_MANGA_COLOR_FILTER = "manga_color_filter"
        const val KEY_MANGA_FULLSCREEN = "manga_fullscreen"
        const val KEY_PINNED_SOURCES = "pinned_sources"
        const val KEY_EXTENSION_REPOSITORIES = "extension_repositories"
        const val KEY_INSTALLED_SOURCE_VERSIONS = "installed_source_versions"
        const val KEY_SIDELOADED_SOURCE_ENTRIES = "sideloaded_source_entries"
        const val KEY_SOURCE_LINK_OVERRIDES = "source_link_overrides"
        const val KEY_NOVEL_PROGRESS_BAR = "novel_progress_bar_enabled"
        const val KEY_NOVEL_TTS_RATE = "novel_tts_speech_rate_percent"
        const val KEY_READER_FONT_FAMILY = "reader_font_family"
        const val KEY_READER_PARAGRAPH_SPACING = "reader_paragraph_spacing_dp"
        const val KEY_NOVEL_STYLE = "novel_reader_style"
        const val KEY_NOVEL_MORE = "novel_reader_more"
        const val KEY_NOVEL_AUTOSCROLL_SPEED = "novel_autoscroll_speed_dp_per_sec"
        const val KEY_MANGA_AUTOSCROLL_SPEED = "manga_autoscroll_speed_dp_per_sec"
        const val KEY_MANGA_AUTOSCROLL_FLOATING = "manga_autoscroll_floating_enabled"
        const val KEY_NOVEL_AUTOSCROLL_FLOATING = "novel_autoscroll_floating_enabled"
        const val KEY_NOVEL_TTS = "novel_reader_tts"
        const val KEY_NOVEL_TRANSLATION_PREFIX = "novel_translation_book_"
        const val KEY_RECENT_LANGUAGE_PAIRS = "translation_recent_language_pairs"
        const val KEY_FAVORITE_LANGUAGES = "translation_favorite_languages"
        const val KEY_NOVEL_HIGHLIGHTS_PREFIX = "novel_highlights_"
    }
}

val MangaOcrLanguageCodes = listOf("ja", "en", "zh", "ko")

fun normalizeMangaOcrLanguage(code: String): String =
    when (code.trim().lowercase().substringBefore('-').substringBefore('_')) {
        "jp" -> "ja"
        "cn", "tw", "hk" -> "zh"
        "kr" -> "ko"
        else -> code.trim().lowercase().substringBefore('-').substringBefore('_')
    }

fun normalizeMangaOcrLanguages(values: Collection<String>?): Set<String> {
    if (values == null) return MangaOcrLanguageCodes.toSet()
    return values.map(::normalizeMangaOcrLanguage)
        .filter { it in MangaOcrLanguageCodes }
        .toSet()
}

sealed interface MangaVisionSource {
    data class Ready(val languageCode: String) : MangaVisionSource
    data class OcrLanguageDisabled(val languageCode: String) : MangaVisionSource
    data object NoOcrLanguageEnabled : MangaVisionSource
}

fun mangaVisionSourceLanguage(
    configuredSource: String,
    enabledOcrLanguages: Set<String>,
    readyOcrLanguages: Set<String>,
): MangaVisionSource {
    val enabled = normalizeMangaOcrLanguages(enabledOcrLanguages)
    if (enabled.isEmpty()) return MangaVisionSource.NoOcrLanguageEnabled
    val configured = normalizeMangaOcrLanguage(configuredSource)
    if (configured.isNotBlank() && configured != "auto") {
        return if (configured in MangaOcrLanguageCodes && configured !in enabled) {
            MangaVisionSource.OcrLanguageDisabled(configured)
        } else {
            MangaVisionSource.Ready(configured)
        }
    }
    val ready = readyOcrLanguages.map(::normalizeMangaOcrLanguage).toSet()
    val autoOrder = listOf("ja", "ko", "zh", "en")
    val picked = autoOrder.firstOrNull { it in enabled && it in ready }
        ?: autoOrder.firstOrNull { it in enabled }
        ?: enabled.first()
    return MangaVisionSource.Ready(picked)
}
