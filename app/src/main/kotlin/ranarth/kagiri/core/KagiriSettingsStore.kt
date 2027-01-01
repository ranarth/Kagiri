package ranarth.kagiri.core

import android.content.Context
import ranarth.kagiri.network.DohProvider
import ranarth.kagiri.ui.theme.GlassBlurMode
import ranarth.kagiri.ui.theme.KagiriBackgroundMode
import ranarth.kagiri.ui.theme.KagiriThemeMode

class KagiriSettingsStore(context: Context) {
    val appContext: Context = context.applicationContext
    private val prefs = context.getSharedPreferences("kagiri_settings", Context.MODE_PRIVATE)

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
        get() = prefs.getInt(KEY_TIMEOUT, 30)
        set(value) = prefs.edit().putInt(KEY_TIMEOUT, value).apply()

    var autoRetry: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RETRY, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RETRY, value).apply()

    var downloadDelayMs: Int
        get() = prefs.getInt(KEY_DOWNLOAD_DELAY, 2000)
        set(value) = prefs.edit().putInt(KEY_DOWNLOAD_DELAY, value).apply()

    var translationProvider: String
        get() = prefs.getString(KEY_TRANSLATION_PROVIDER, "google") ?: "google"
        set(value) = prefs.edit().putString(KEY_TRANSLATION_PROVIDER, value).apply()

    var translationSourceLang: String
        get() = prefs.getString(KEY_TRANSLATION_SOURCE_LANG, "auto") ?: "auto"
        set(value) = prefs.edit().putString(KEY_TRANSLATION_SOURCE_LANG, value).apply()

    var translationTargetLang: String
        get() = prefs.getString(KEY_TRANSLATION_TARGET_LANG, "id") ?: "id"
        set(value) = prefs.edit().putString(KEY_TRANSLATION_TARGET_LANG, value).apply()

    var translationApiKeys: String
        get() = prefs.getString(KEY_TRANSLATION_API_KEYS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TRANSLATION_API_KEYS, value).apply()

    var deepThinking: Boolean
        get() = prefs.getBoolean(KEY_DEEP_THINKING, false)
        set(value) = prefs.edit().putBoolean(KEY_DEEP_THINKING, value).apply()

    var translationTuning: Boolean
        get() = prefs.getBoolean(KEY_TRANSLATION_TUNING, false)
        set(value) = prefs.edit().putBoolean(KEY_TRANSLATION_TUNING, value).apply()

    var readingGoalMinutes: Int
        get() = prefs.getInt(KEY_READING_GOAL_MINUTES, 45)
        set(value) = prefs.edit().putInt(KEY_READING_GOAL_MINUTES, value).apply()

    var installedSources: Set<String>
        get() = prefs.getStringSet(KEY_INSTALLED_SOURCES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_INSTALLED_SOURCES, value).apply()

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
        get() = prefs.getInt(KEY_LIBRARY_COLUMNS, 3)
        set(value) = prefs.edit().putInt(KEY_LIBRARY_COLUMNS, value.coerceIn(2, 4)).apply()

    var libraryViewMode: String
        get() = prefs.getString(KEY_LIBRARY_VIEW, "grid") ?: "grid"
        set(value) = prefs.edit().putString(KEY_LIBRARY_VIEW, value).apply()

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

    var pinnedSources: Set<String>
        get() = prefs.getStringSet(KEY_PINNED_SOURCES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_PINNED_SOURCES, value).apply()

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
        const val KEY_UPDATES_INTERVAL = "updates_interval_hours"
        const val KEY_UPDATES_AUTO = "updates_auto_check"
        const val KEY_READER_FONT_SIZE = "reader_font_size_sp"
        const val KEY_READER_LINE_HEIGHT = "reader_line_height_percent"
        const val KEY_GOAL_REMINDER = "reading_goal_reminder"
        const val KEY_GOAL_REMINDER_HOUR = "reading_goal_reminder_hour"
        const val KEY_GOAL_REMINDER_MINUTE = "reading_goal_reminder_minute"
        const val KEY_PINNED_SOURCES = "pinned_sources"
    }
}
