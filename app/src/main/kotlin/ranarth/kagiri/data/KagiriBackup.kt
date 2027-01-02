package ranarth.kagiri.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ranarth.kagiri.core.TranslationPromptPreset
import ranarth.kagiri.core.decodePromptPresets
import ranarth.kagiri.core.encodePromptPresets
import ranarth.kagiri.data.db.BookEntity
import ranarth.kagiri.data.db.BookReadingStatsEntity
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.GlossaryEntryEntity
import ranarth.kagiri.data.db.HistoryEntity
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.data.db.LibraryEntryEntity
import ranarth.kagiri.data.db.ReadingActivityEntity
import ranarth.kagiri.data.db.TrackerLinkEntity
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import ranarth.kagiri.ui.KagiriLocale

data class BackupBook(
    val sourceId: String,
    val externalId: String,
    val title: String,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    val status: String = "UNKNOWN",
    val genres: String = "",
    val mediaType: String = "MANGA",
    val url: String,
    val updatedAt: Long = 0L,
    /** Chapters for history-only books; library books carry theirs in the library entry. */
    val chapters: List<BackupChapter> = emptyList(),
)

data class BackupChapter(
    val externalId: String,
    val title: String,
    val chapterNumber: Double? = null,
    val volume: String? = null,
    val releaseDate: Long? = null,
    val author: String? = null,
    val url: String,
    val isRead: Boolean = false,
    val isReadManually: Boolean = false,
    val lastPageRead: Int = 0,
    val totalPages: Int = 0,
    val updatedAt: Long = 0L,
)

data class BackupLibraryEntry(
    val sourceId: String,
    val externalId: String,
    val category: String = "Default",
    val isFavorite: Boolean = true,
    val addedAt: Long = 0L,
    val lastOpenedAt: Long = 0L,
    val chapters: List<BackupChapter> = emptyList(),
)

data class BackupHistoryEntry(
    val sourceId: String,
    val externalId: String,
    val chapterExternalId: String,
    val lastReadAt: Long = 0L,
    val pageIndex: Int = 0,
    val scrollPosition: Int = 0,
)

data class BackupGlossaryEntry(
    val sourceId: String? = null,
    val externalId: String? = null,
    val sourceTerm: String,
    val targetTerm: String,
    val sourceLang: String,
    val targetLang: String,
    val type: String = "TERM",
    val note: String? = null,
    val caseSensitive: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class BackupReadingActivity(
    val dayEpochDay: Long,
    val minutes: Int = 0,
    val chaptersRead: Int = 0,
)

data class BackupTrackerLink(
    val sourceId: String,
    val externalId: String,
    val tracker: String,
    val remoteId: Long = 0L,
    val remoteTitle: String = "",
    val remoteIdText: String = "",
    val status: String? = null,
    val score: Double? = null,
    val chaptersRead: Int? = null,
    val lastSyncedAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class BackupBookReadingStats(
    val sourceId: String,
    val externalId: String,
    val totalMinutes: Int = 0,
    val sessions: Int = 0,
    val lastReadAt: Long = 0L,
)

data class BackupPromptPreset(
    val id: String,
    val name: String,
    val prompt: String,
    val englishNames: Boolean = true,
)

/** One typed SharedPreferences entry from the settings snapshot. */
data class BackupSettingEntry(
    val key: String,
    val type: String,
    val value: String,
)

/**
 * What a backup includes. Used by every manual and automatic backup, and
 * honored again on restore: a category switched off is neither written nor
 * applied. API keys are excluded unless explicitly enabled, in which case
 * they are plain text in the file.
 */
data class BackupCategories(
    val includeCovers: Boolean = true,
    val includeSettings: Boolean = true,
    val includeApiKeys: Boolean = false,
    val includePlugins: Boolean = true,
    val includeHistoryOnlyBooks: Boolean = false,
)

data class KagiriBackupData(
    val format: String = FORMAT,
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long = 0L,
    val categories: BackupCategories = BackupCategories(),
    val books: List<BackupBook> = emptyList(),
    val library: List<BackupLibraryEntry> = emptyList(),
    val history: List<BackupHistoryEntry> = emptyList(),
    val glossary: List<BackupGlossaryEntry> = emptyList(),
    val readingActivity: List<BackupReadingActivity> = emptyList(),
    val trackerLinks: List<BackupTrackerLink> = emptyList(),
    val bookReadingStats: List<BackupBookReadingStats> = emptyList(),
    val promptPresets: List<BackupPromptPreset> = emptyList(),
    val selectedPromptPresetId: String = "",
    val settings: List<BackupSettingEntry> = emptyList(),
    val apiKeys: List<BackupSettingEntry> = emptyList(),
    /** File name to Base64 contents, for covers/ and sources/ respectively. */
    val coverFiles: Map<String, String> = emptyMap(),
    val pluginFiles: Map<String, String> = emptyMap(),
) {
    companion object {
        const val FORMAT = "kagiri-backup"
        const val CURRENT_VERSION = 2
    }
}

private val PLUGIN_SETTING_KEYS = setOf(
    "installed_sources",
    "disabled_sources",
    "installed_source_versions",
    "sideloaded_source_entries",
)

/** Drops every category the user has switched off. Pure; used on export and restore. */
fun filterBackupCategories(
    data: KagiriBackupData,
    categories: BackupCategories,
): KagiriBackupData = data.copy(
    categories = categories,
    settings = when {
        categories.includeSettings && categories.includePlugins -> data.settings
        categories.includeSettings ->
            data.settings.filterNot { it.key in PLUGIN_SETTING_KEYS }
        categories.includePlugins ->
            data.settings.filter { it.key in PLUGIN_SETTING_KEYS }
        else -> emptyList()
    },
    promptPresets = if (categories.includeSettings) data.promptPresets else emptyList(),
    selectedPromptPresetId = if (categories.includeSettings) data.selectedPromptPresetId else "",
    apiKeys = if (categories.includeApiKeys) data.apiKeys else emptyList(),
    coverFiles = if (categories.includeCovers) data.coverFiles else emptyMap(),
    pluginFiles = if (categories.includePlugins) data.pluginFiles else emptyMap(),
)

data class BackupImportReport(
    val booksImported: Int = 0,
    val chaptersImported: Int = 0,
    val libraryEntriesImported: Int = 0,
    val historyImported: Int = 0,
    val glossaryImported: Int = 0,
    val glossarySkipped: Int = 0,
    val readingActivityImported: Int = 0,
    val trackerLinksImported: Int = 0,
    val bookReadingStatsImported: Int = 0,
    val promptPresetsImported: Int = 0,
    val settingsImported: Int = 0,
    val apiKeysImported: Int = 0,
    val coverFilesImported: Int = 0,
    val pluginFilesImported: Int = 0,
)

object KagiriBackupCodec {
    fun encode(data: KagiriBackupData): String {
        val root = JSONObject()
        root.put("format", data.format)
        root.put("version", data.version)
        root.put("exportedAt", data.exportedAt)
        root.put(
            "categories",
            JSONObject()
                .put("includeCovers", data.categories.includeCovers)
                .put("includeSettings", data.categories.includeSettings)
                .put("includeApiKeys", data.categories.includeApiKeys)
                .put("includePlugins", data.categories.includePlugins)
                .put("includeHistoryOnlyBooks", data.categories.includeHistoryOnlyBooks),
        )
        root.put(
            "books",
            JSONArray().apply {
                data.books.forEach { book ->
                    put(
                        JSONObject()
                            .put("sourceId", book.sourceId)
                            .put("externalId", book.externalId)
                            .put("title", book.title)
                            .putOpt("author", book.author)
                            .putOpt("artist", book.artist)
                            .putOpt("description", book.description)
                            .putOpt("coverUrl", book.coverUrl)
                            .put("status", book.status)
                            .put("genres", book.genres)
                            .put("mediaType", book.mediaType)
                            .put("url", book.url)
                            .put("updatedAt", book.updatedAt)
                            .apply {
                                if (book.chapters.isNotEmpty()) {
                                    put("chapters", encodeChapters(book.chapters))
                                }
                            },
                    )
                }
            },
        )
        root.put(
            "library",
            JSONArray().apply {
                data.library.forEach { entry ->
                    put(
                        JSONObject()
                            .put("sourceId", entry.sourceId)
                            .put("externalId", entry.externalId)
                            .put("category", entry.category)
                            .put("isFavorite", entry.isFavorite)
                            .put("addedAt", entry.addedAt)
                            .put("lastOpenedAt", entry.lastOpenedAt)
                            .put("chapters", encodeChapters(entry.chapters)),
                    )
                }
            },
        )
        root.put(
            "history",
            JSONArray().apply {
                data.history.forEach { entry ->
                    put(
                        JSONObject()
                            .put("sourceId", entry.sourceId)
                            .put("externalId", entry.externalId)
                            .put("chapterExternalId", entry.chapterExternalId)
                            .put("lastReadAt", entry.lastReadAt)
                            .put("pageIndex", entry.pageIndex)
                            .put("scrollPosition", entry.scrollPosition),
                    )
                }
            },
        )
        root.put(
            "glossary",
            JSONArray().apply {
                data.glossary.forEach { entry ->
                    put(
                        JSONObject()
                            .putOpt("sourceId", entry.sourceId)
                            .putOpt("externalId", entry.externalId)
                            .put("sourceTerm", entry.sourceTerm)
                            .put("targetTerm", entry.targetTerm)
                            .put("sourceLang", entry.sourceLang)
                            .put("targetLang", entry.targetLang)
                            .put("type", entry.type)
                            .putOpt("note", entry.note)
                            .put("caseSensitive", entry.caseSensitive)
                            .put("createdAt", entry.createdAt)
                            .put("updatedAt", entry.updatedAt),
                    )
                }
            },
        )
        root.put(
            "readingActivity",
            JSONArray().apply {
                data.readingActivity.forEach { entry ->
                    put(
                        JSONObject()
                            .put("dayEpochDay", entry.dayEpochDay)
                            .put("minutes", entry.minutes)
                            .put("chaptersRead", entry.chaptersRead),
                    )
                }
            },
        )
        root.put(
            "trackerLinks",
            JSONArray().apply {
                data.trackerLinks.forEach { link ->
                    put(
                        JSONObject()
                            .put("sourceId", link.sourceId)
                            .put("externalId", link.externalId)
                            .put("tracker", link.tracker)
                            .put("remoteId", link.remoteId)
                            .put("remoteTitle", link.remoteTitle)
                            .put("remoteIdText", link.remoteIdText)
                            .putOpt("status", link.status)
                            .putOpt("score", link.score)
                            .putOpt("chaptersRead", link.chaptersRead)
                            .put("lastSyncedAt", link.lastSyncedAt)
                            .put("updatedAt", link.updatedAt),
                    )
                }
            },
        )
        root.put(
            "bookReadingStats",
            JSONArray().apply {
                data.bookReadingStats.forEach { stats ->
                    put(
                        JSONObject()
                            .put("sourceId", stats.sourceId)
                            .put("externalId", stats.externalId)
                            .put("totalMinutes", stats.totalMinutes)
                            .put("sessions", stats.sessions)
                            .put("lastReadAt", stats.lastReadAt),
                    )
                }
            },
        )
        root.put(
            "promptPresets",
            JSONArray().apply {
                data.promptPresets.forEach { preset ->
                    put(
                        JSONObject()
                            .put("id", preset.id)
                            .put("name", preset.name)
                            .put("prompt", preset.prompt)
                            .put("englishNames", preset.englishNames),
                    )
                }
            },
        )
        root.put("selectedPromptPresetId", data.selectedPromptPresetId)
        fun settingEntries(entries: List<BackupSettingEntry>) = JSONArray().apply {
            entries.forEach { entry ->
                put(
                    JSONObject()
                        .put("key", entry.key)
                        .put("type", entry.type)
                        .put("value", entry.value),
                )
            }
        }
        root.put("settings", settingEntries(data.settings))
        if (data.apiKeys.isNotEmpty()) root.put("apiKeys", settingEntries(data.apiKeys))
        fun fileMap(files: Map<String, String>) = JSONObject().apply {
            files.forEach { (name, base64) -> put(name, base64) }
        }
        root.put("coverFiles", fileMap(data.coverFiles))
        root.put("pluginFiles", fileMap(data.pluginFiles))
        return root.toString(2)
    }

    fun decode(text: String): KagiriBackupData {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IOException(KagiriLocale.tr("Backup file is not valid JSON"), e)
        }
        val format = root.optString("format")
        if (format != KagiriBackupData.FORMAT) {
            throw IOException(KagiriLocale.tr("Not a Kagiri backup file"))
        }
        val version = root.optInt("version", 0)
        if (version < 1 || version > KagiriBackupData.CURRENT_VERSION) {
            throw IOException(KagiriLocale.tr("Unsupported backup version %s").format(version))
        }
        return KagiriBackupData(
            format = format,
            version = version,
            exportedAt = root.optLong("exportedAt", 0L),
            books = root.optJSONArray("books").mapObjects { obj ->
                BackupBook(
                    sourceId = obj.optString("sourceId"),
                    externalId = obj.optString("externalId"),
                    title = obj.optString("title"),
                    author = obj.optNullableString("author"),
                    artist = obj.optNullableString("artist"),
                    description = obj.optNullableString("description"),
                    coverUrl = obj.optNullableString("coverUrl"),
                    status = obj.optString("status", "UNKNOWN"),
                    genres = obj.optString("genres"),
                    mediaType = obj.optString("mediaType", "MANGA"),
                    url = obj.optString("url"),
                    updatedAt = obj.optLong("updatedAt", 0L),
                    chapters = decodeChapters(obj.optJSONArray("chapters")),
                )
            }.filter { it.sourceId.isNotBlank() && it.externalId.isNotBlank() },
            library = root.optJSONArray("library").mapObjects { obj ->
                BackupLibraryEntry(
                    sourceId = obj.optString("sourceId"),
                    externalId = obj.optString("externalId"),
                    category = obj.optString("category", "Default").ifBlank { "Default" },
                    isFavorite = obj.optBoolean("isFavorite", true),
                    addedAt = obj.optLong("addedAt", 0L),
                    lastOpenedAt = obj.optLong("lastOpenedAt", 0L),
                    chapters = decodeChapters(obj.optJSONArray("chapters")),
                )
            }.filter { it.sourceId.isNotBlank() && it.externalId.isNotBlank() },
            history = root.optJSONArray("history").mapObjects { obj ->
                BackupHistoryEntry(
                    sourceId = obj.optString("sourceId"),
                    externalId = obj.optString("externalId"),
                    chapterExternalId = obj.optString("chapterExternalId"),
                    lastReadAt = obj.optLong("lastReadAt", 0L),
                    pageIndex = obj.optInt("pageIndex", 0),
                    scrollPosition = obj.optInt("scrollPosition", 0),
                )
            }.filter {
                it.sourceId.isNotBlank() && it.externalId.isNotBlank() &&
                    it.chapterExternalId.isNotBlank()
            },
            glossary = root.optJSONArray("glossary").mapObjects { obj ->
                BackupGlossaryEntry(
                    sourceId = obj.optNullableString("sourceId"),
                    externalId = obj.optNullableString("externalId"),
                    sourceTerm = obj.optString("sourceTerm"),
                    targetTerm = obj.optString("targetTerm"),
                    sourceLang = obj.optString("sourceLang"),
                    targetLang = obj.optString("targetLang"),
                    type = obj.optString("type", "TERM"),
                    note = obj.optNullableString("note"),
                    caseSensitive = obj.optBoolean("caseSensitive", false),
                    createdAt = obj.optLong("createdAt", 0L),
                    updatedAt = obj.optLong("updatedAt", 0L),
                )
            }.filter { it.sourceTerm.isNotBlank() },
            readingActivity = root.optJSONArray("readingActivity").mapObjects { obj ->
                BackupReadingActivity(
                    dayEpochDay = obj.optLong("dayEpochDay", 0L),
                    minutes = obj.optInt("minutes", 0),
                    chaptersRead = obj.optInt("chaptersRead", 0),
                )
            }.filter { it.dayEpochDay > 0L },
            categories = root.optJSONObject("categories")?.let { obj ->
                BackupCategories(
                    includeCovers = obj.optBoolean("includeCovers", true),
                    includeSettings = obj.optBoolean("includeSettings", true),
                    includeApiKeys = obj.optBoolean("includeApiKeys", false),
                    includePlugins = obj.optBoolean("includePlugins", true),
                    includeHistoryOnlyBooks = obj.optBoolean("includeHistoryOnlyBooks", false),
                )
            } ?: BackupCategories(),
            trackerLinks = root.optJSONArray("trackerLinks").mapObjects { obj ->
                BackupTrackerLink(
                    sourceId = obj.optString("sourceId"),
                    externalId = obj.optString("externalId"),
                    tracker = obj.optString("tracker"),
                    remoteId = obj.optLong("remoteId", 0L),
                    remoteTitle = obj.optString("remoteTitle"),
                    remoteIdText = obj.optString("remoteIdText"),
                    status = obj.optNullableString("status"),
                    score = obj.optNullableDouble("score"),
                    chaptersRead = if (obj.has("chaptersRead") && !obj.isNull("chaptersRead")) {
                        obj.optInt("chaptersRead")
                    } else {
                        null
                    },
                    lastSyncedAt = obj.optLong("lastSyncedAt", 0L),
                    updatedAt = obj.optLong("updatedAt", 0L),
                )
            }.filter {
                it.sourceId.isNotBlank() && it.externalId.isNotBlank() && it.tracker.isNotBlank()
            },
            bookReadingStats = root.optJSONArray("bookReadingStats").mapObjects { obj ->
                BackupBookReadingStats(
                    sourceId = obj.optString("sourceId"),
                    externalId = obj.optString("externalId"),
                    totalMinutes = obj.optInt("totalMinutes", 0),
                    sessions = obj.optInt("sessions", 0),
                    lastReadAt = obj.optLong("lastReadAt", 0L),
                )
            }.filter { it.sourceId.isNotBlank() && it.externalId.isNotBlank() },
            promptPresets = root.optJSONArray("promptPresets").mapObjects { obj ->
                BackupPromptPreset(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    prompt = obj.optString("prompt"),
                    englishNames = obj.optBoolean("englishNames", true),
                )
            }.filter { it.id.isNotBlank() && it.name.isNotBlank() },
            selectedPromptPresetId = root.optString("selectedPromptPresetId"),
            settings = decodeSettingEntries(root.optJSONArray("settings"))
                .ifEmpty { decodeLegacySettings(root.optJSONObject("settings")) },
            apiKeys = decodeSettingEntries(root.optJSONArray("apiKeys")),
            coverFiles = decodeFileMap(root.optJSONObject("coverFiles")),
            pluginFiles = decodeFileMap(root.optJSONObject("pluginFiles")),
        )
    }

    private fun decodeSettingEntries(array: JSONArray?): List<BackupSettingEntry> =
        array.mapObjects { obj ->
            BackupSettingEntry(
                key = obj.optString("key"),
                type = obj.optString("type", "string"),
                value = obj.optString("value"),
            )
        }.filter { it.key.isNotBlank() }

    /** Settings object written by the pre-v2 export, mapped to preference keys. */
    private fun decodeLegacySettings(obj: JSONObject?): List<BackupSettingEntry> {
        if (obj == null) return emptyList()
        val stringKeys = mapOf(
            "theme" to "theme_mode",
            "background" to "background_mode",
            "glassBlur" to "glass_blur_mode",
            "language" to "app_language",
            "libraryView" to "library_view_mode",
            "librarySort" to "library_sort",
            "dohProvider" to "doh_provider",
            "customDohUrl" to "custom_doh_url",
            "translationProvider" to "translation_provider",
            "translationSource" to "translation_source_lang",
            "translationTarget" to "translation_target_lang",
        )
        val intKeys = mapOf(
            "textScale" to "text_scale_percent",
            "uiScale" to "ui_scale_percent",
            "libraryColumns" to "library_columns",
            "readingGoal" to "reading_goal_minutes",
        )
        val result = mutableListOf<BackupSettingEntry>()
        for ((legacy, key) in stringKeys) {
            obj.optString(legacy).takeIf { it.isNotBlank() }?.let {
                result += BackupSettingEntry(key, "string", it)
            }
        }
        for ((legacy, key) in intKeys) {
            if (obj.has(legacy)) {
                result += BackupSettingEntry(key, "int", obj.optInt(legacy).toString())
            }
        }
        return result
    }

    private fun decodeFileMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val base64 = obj.optString(name)
            if (name.isNotBlank() && base64.isNotEmpty()) result[name] = base64
        }
        return result
    }

    private fun encodeChapters(chapters: List<BackupChapter>): JSONArray =
        JSONArray().apply {
            chapters.forEach { chapter ->
                put(
                    JSONObject()
                        .put("externalId", chapter.externalId)
                        .put("title", chapter.title)
                        .putOpt("chapterNumber", chapter.chapterNumber)
                        .putOpt("volume", chapter.volume)
                        .putOpt("releaseDate", chapter.releaseDate)
                        .putOpt("author", chapter.author)
                        .put("url", chapter.url)
                        .put("isRead", chapter.isRead)
                        .put("isReadManually", chapter.isReadManually)
                        .put("lastPageRead", chapter.lastPageRead)
                        .put("totalPages", chapter.totalPages)
                        .put("updatedAt", chapter.updatedAt),
                )
            }
        }

    private fun decodeChapters(array: JSONArray?): List<BackupChapter> =
        array.mapObjects { chapter ->
            BackupChapter(
                externalId = chapter.optString("externalId"),
                title = chapter.optString("title"),
                chapterNumber = chapter.optNullableDouble("chapterNumber"),
                volume = chapter.optNullableString("volume"),
                releaseDate = chapter.optNullableLong("releaseDate"),
                author = chapter.optNullableString("author"),
                url = chapter.optString("url"),
                isRead = chapter.optBoolean("isRead", false),
                isReadManually = chapter.optBoolean("isReadManually", false),
                lastPageRead = chapter.optInt("lastPageRead", 0),
                totalPages = chapter.optInt("totalPages", 0),
                updatedAt = chapter.optLong("updatedAt", 0L),
            )
        }.filter { it.externalId.isNotBlank() }

    private fun JSONObject.putOpt(name: String, value: Any?): JSONObject =
        if (value == null) this else put(name, value)

    private fun JSONObject.optNullableString(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf { it.isNotEmpty() }

    private fun JSONObject.optNullableLong(name: String): Long? =
        if (isNull(name) || !has(name)) null else optLong(name)

    private fun JSONObject.optNullableDouble(name: String): Double? =
        if (isNull(name) || !has(name)) null else optDouble(name)

    private fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val result = mutableListOf<T>()
        for (i in 0 until length()) {
            optJSONObject(i)?.let { result += transform(it) }
        }
        return result
    }
}

class KagiriBackupManager(
    private val database: KagiriDatabase,
    context: Context? = null,
) {
    private val appContext: Context? = context?.applicationContext

    private fun backupSettingsStore(): BackupSettingsStore? =
        appContext?.let { BackupSettingsStore(it) }

    suspend fun exportData(
        categories: BackupCategories = backupSettingsStore()?.categories ?: BackupCategories(),
    ): KagiriBackupData {
        val books = database.bookDao().observeAll().first()
        val libraryEntries = database.libraryDao().observeAll().first()
        val chapters = database.chapterDao().observeAll().first()
        val history = database.historyDao().observeAll().first()
        val glossary = database.glossaryDao().observeAll().first()
        val activity = database.readingActivityDao().observeAll().first()
        val trackerLinks = database.trackerLinkDao().observeAll().first()
        val readingStats = database.bookReadingStatsDao().observeAll().first()

        val booksById = books.associateBy { it.id }
        val chaptersByBook = chapters.groupBy { it.bookId }
        val chaptersById = chapters.associateBy { it.id }
        val libraryBookIds = libraryEntries.map { it.bookId }.toSet()
        val glossaryBookIds = glossary.mapNotNull { it.bookId }.toSet()
        val historyBookIds = history.map { it.bookId }.toSet()
        val includedBookIds = libraryBookIds + glossaryBookIds +
            if (categories.includeHistoryOnlyBooks) historyBookIds else emptySet()
        val exportedBooks = books.filter { it.id in includedBookIds }

        fun backupChapters(bookId: Long): List<BackupChapter> =
            (chaptersByBook[bookId] ?: emptyList()).map { chapter ->
                BackupChapter(
                    externalId = chapter.externalId,
                    title = chapter.title,
                    chapterNumber = chapter.chapterNumber,
                    volume = chapter.volume,
                    releaseDate = chapter.releaseDate,
                    author = chapter.author,
                    url = chapter.url,
                    isRead = chapter.isRead,
                    isReadManually = chapter.isReadManually,
                    lastPageRead = chapter.lastPageRead,
                    totalPages = chapter.totalPages,
                    updatedAt = chapter.updatedAt,
                )
            }

        val settingsSnapshot = readSettingsSnapshot()
        val data = KagiriBackupData(
            exportedAt = System.currentTimeMillis(),
            categories = categories,
            books = exportedBooks.map { book ->
                BackupBook(
                    sourceId = book.sourceId,
                    externalId = book.externalId,
                    title = book.title,
                    author = book.author,
                    artist = book.artist,
                    description = book.description,
                    coverUrl = book.coverUrl,
                    status = book.status,
                    genres = book.genres,
                    mediaType = book.mediaType,
                    url = book.url,
                    updatedAt = book.updatedAt,
                    chapters = if (book.id in libraryBookIds) {
                        emptyList()
                    } else {
                        backupChapters(book.id)
                    },
                )
            },
            library = libraryEntries.mapNotNull { entry ->
                val book = booksById[entry.bookId] ?: return@mapNotNull null
                BackupLibraryEntry(
                    sourceId = book.sourceId,
                    externalId = book.externalId,
                    category = entry.category,
                    isFavorite = entry.isFavorite,
                    addedAt = entry.addedAt,
                    lastOpenedAt = entry.lastOpenedAt,
                    chapters = backupChapters(entry.bookId),
                )
            },
            history = history
                .filter { it.bookId in includedBookIds }
                .mapNotNull { entry ->
                    val book = booksById[entry.bookId] ?: return@mapNotNull null
                    val chapter = chaptersById[entry.chapterId] ?: return@mapNotNull null
                    BackupHistoryEntry(
                        sourceId = book.sourceId,
                        externalId = book.externalId,
                        chapterExternalId = chapter.externalId,
                        lastReadAt = entry.lastReadAt,
                        pageIndex = entry.pageIndex,
                        scrollPosition = entry.scrollPosition,
                    )
                },
            glossary = glossary.map { entry ->
                val book = entry.bookId?.let { booksById[it] }
                BackupGlossaryEntry(
                    sourceId = book?.sourceId,
                    externalId = book?.externalId,
                    sourceTerm = entry.sourceTerm,
                    targetTerm = entry.targetTerm,
                    sourceLang = entry.sourceLang,
                    targetLang = entry.targetLang,
                    type = entry.type,
                    note = entry.note,
                    caseSensitive = entry.caseSensitive,
                    createdAt = entry.createdAt,
                    updatedAt = entry.updatedAt,
                )
            },
            readingActivity = activity.map { entry ->
                BackupReadingActivity(
                    dayEpochDay = entry.dayEpochDay,
                    minutes = entry.minutes,
                    chaptersRead = entry.chaptersRead,
                )
            },
            trackerLinks = trackerLinks
                .filter { it.bookId in includedBookIds }
                .mapNotNull { link ->
                    val book = booksById[link.bookId] ?: return@mapNotNull null
                    BackupTrackerLink(
                        sourceId = book.sourceId,
                        externalId = book.externalId,
                        tracker = link.tracker,
                        remoteId = link.remoteId,
                        remoteTitle = link.remoteTitle,
                        remoteIdText = link.remoteIdText,
                        status = link.status,
                        score = link.score,
                        chaptersRead = link.chaptersRead,
                        lastSyncedAt = link.lastSyncedAt,
                        updatedAt = link.updatedAt,
                    )
                },
            bookReadingStats = readingStats
                .filter { it.bookId in includedBookIds }
                .mapNotNull { stats ->
                    val book = booksById[stats.bookId] ?: return@mapNotNull null
                    BackupBookReadingStats(
                        sourceId = book.sourceId,
                        externalId = book.externalId,
                        totalMinutes = stats.totalMinutes,
                        sessions = stats.sessions,
                        lastReadAt = stats.lastReadAt,
                    )
                },
            promptPresets = settingsSnapshot.presets,
            selectedPromptPresetId = settingsSnapshot.selectedPresetId,
            settings = settingsSnapshot.entries,
            apiKeys = settingsSnapshot.apiKeyEntries,
            coverFiles = readBackupFiles("covers"),
            pluginFiles = readBackupFiles("sources"),
        )
        return filterBackupCategories(data, categories)
    }

    private data class SettingsSnapshot(
        val entries: List<BackupSettingEntry> = emptyList(),
        val apiKeyEntries: List<BackupSettingEntry> = emptyList(),
        val presets: List<BackupPromptPreset> = emptyList(),
        val selectedPresetId: String = "",
    )

    /**
     * Snapshot of the kagiri_settings preferences. API-key entries are kept
     * apart from ordinary settings so they are only written when the user
     * explicitly enables that category; the device-local custom background
     * path is never exported.
     */
    private fun readSettingsSnapshot(): SettingsSnapshot {
        val context = appContext ?: return SettingsSnapshot()
        val prefs = context.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)
        val entries = mutableListOf<BackupSettingEntry>()
        val apiKeys = mutableListOf<BackupSettingEntry>()
        for ((key, value) in prefs.all) {
            if (key == "custom_background_path") continue
            val entry = when (value) {
                is String -> BackupSettingEntry(key, "string", value)
                is Boolean -> BackupSettingEntry(key, "boolean", value.toString())
                is Int -> BackupSettingEntry(key, "int", value.toString())
                is Long -> BackupSettingEntry(key, "long", value.toString())
                is Float -> BackupSettingEntry(key, "float", value.toString())
                is Set<*> -> BackupSettingEntry(
                    key,
                    "stringSet",
                    JSONArray(value.filterIsInstance<String>()).toString(),
                )
                else -> continue
            }
            if (isApiKeySetting(key)) apiKeys += entry else entries += entry
        }
        val presets = decodePromptPresets(
            prefs.getString("translation_prompt_presets", "") ?: "",
        ).map { BackupPromptPreset(it.id, it.name, it.prompt, it.englishNames) }
        return SettingsSnapshot(
            entries = entries.sortedBy { it.key },
            apiKeyEntries = apiKeys.sortedBy { it.key },
            presets = presets,
            selectedPresetId = prefs.getString("selected_translation_prompt_preset", "") ?: "",
        )
    }

    private fun readBackupFiles(dirName: String): Map<String, String> {
        val context = appContext ?: return emptyMap()
        val dir = File(context.filesDir, dirName)
        return dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L }
            ?.associate { it.name to Base64.getEncoder().encodeToString(it.readBytes()) }
            .orEmpty()
    }

    suspend fun exportJson(
        categories: BackupCategories = backupSettingsStore()?.categories ?: BackupCategories(),
    ): String = withContext(Dispatchers.IO) {
        KagiriBackupCodec.encode(exportData(categories))
    }

    suspend fun importJson(
        text: String,
        categories: BackupCategories = backupSettingsStore()?.categories ?: BackupCategories(),
    ): BackupImportReport = withContext(Dispatchers.IO) {
        importData(filterBackupCategories(KagiriBackupCodec.decode(text), categories))
    }

    suspend fun importData(data: KagiriBackupData): BackupImportReport {
        if (data.format != KagiriBackupData.FORMAT) {
            throw IOException(KagiriLocale.tr("Not a Kagiri backup file"))
        }
        if (data.version > KagiriBackupData.CURRENT_VERSION) {
            throw IOException(KagiriLocale.tr("Unsupported backup version %s").format(data.version))
        }
        val now = System.currentTimeMillis()
        val bookIds = mutableMapOf<Pair<String, String>, Long>()
        var booksImported = 0

        suspend fun resolveBookId(sourceId: String, externalId: String): Long? {
            val key = sourceId to externalId
            bookIds[key]?.let { return it }
            val existing = database.bookDao().getBySourceKey(sourceId, externalId)
            if (existing != null) bookIds[key] = existing.id
            return existing?.id
        }

        suspend fun mergeChapters(
            bookId: Long,
            chapters: List<BackupChapter>,
            now: Long,
        ): Int {
            if (chapters.isEmpty()) return 0
            val existingChapters = database.chapterDao().getByBookId(bookId)
                .associateBy { it.externalId }
            val merged = chapters.map { chapter ->
                val old = existingChapters[chapter.externalId]
                ChapterEntity(
                    id = old?.id ?: 0L,
                    bookId = bookId,
                    externalId = chapter.externalId,
                    title = chapter.title.ifBlank { old?.title ?: chapter.externalId },
                    chapterNumber = chapter.chapterNumber ?: old?.chapterNumber,
                    volume = chapter.volume ?: old?.volume,
                    releaseDate = chapter.releaseDate ?: old?.releaseDate,
                    author = chapter.author ?: old?.author,
                    url = chapter.url.ifBlank { old?.url ?: chapter.externalId },
                    isRead = (old?.isRead ?: false) || chapter.isRead,
                    isReadManually = ((old?.isRead == true) && old.isReadManually) ||
                        (chapter.isRead && chapter.isReadManually),
                    lastPageRead = maxOf(old?.lastPageRead ?: 0, chapter.lastPageRead),
                    totalPages = maxOf(old?.totalPages ?: 0, chapter.totalPages),
                    isDownloaded = old?.isDownloaded ?: false,
                    sizeBytes = old?.sizeBytes,
                    updatedAt = maxOf(old?.updatedAt ?: 0L, chapter.updatedAt, now),
                )
            }
            database.chapterDao().upsertAll(merged)
            return merged.size
        }

        for (book in data.books) {
            val existing = database.bookDao().getBySourceKey(book.sourceId, book.externalId)
            val id = database.bookDao().upsert(
                BookEntity(
                    id = existing?.id ?: 0L,
                    sourceId = book.sourceId,
                    externalId = book.externalId,
                    title = book.title.ifBlank { existing?.title ?: book.externalId },
                    author = book.author ?: existing?.author,
                    artist = book.artist ?: existing?.artist,
                    description = book.description ?: existing?.description,
                    coverUrl = book.coverUrl ?: existing?.coverUrl,
                    status = book.status,
                    genres = book.genres.ifBlank { existing?.genres.orEmpty() },
                    mediaType = book.mediaType,
                    url = book.url.ifBlank { existing?.url ?: book.externalId },
                    updatedAt = maxOf(book.updatedAt, existing?.updatedAt ?: 0L, now),
                ),
            )
            bookIds[book.sourceId to book.externalId] =
                if (id > 0L) id else existing?.id ?: continue
            booksImported++
        }

        var chaptersImported = 0
        var libraryImported = 0
        for (entry in data.library) {
            val bookId = resolveBookId(entry.sourceId, entry.externalId) ?: continue
            val existingEntry = database.libraryDao().getByBookId(bookId)
            database.libraryDao().upsert(
                LibraryEntryEntity(
                    bookId = bookId,
                    category = entry.category,
                    isFavorite = entry.isFavorite,
                    addedAt = when {
                        existingEntry == null -> entry.addedAt.takeIf { it > 0L } ?: now
                        existingEntry.addedAt > 0L && entry.addedAt > 0L ->
                            minOf(existingEntry.addedAt, entry.addedAt)
                        else -> maxOf(existingEntry.addedAt, entry.addedAt)
                    },
                    lastOpenedAt = maxOf(existingEntry?.lastOpenedAt ?: 0L, entry.lastOpenedAt),
                ),
            )
            libraryImported++
            chaptersImported += mergeChapters(bookId, entry.chapters, now)
        }

        for (book in data.books) {
            if (book.chapters.isEmpty()) continue
            val bookId = resolveBookId(book.sourceId, book.externalId) ?: continue
            chaptersImported += mergeChapters(bookId, book.chapters, now)
        }

        var historyImported = 0
        val existingHistory = database.historyDao().observeAll().first()
            .associateBy { it.chapterId }.toMutableMap()
        for (entry in data.history) {
            val bookId = resolveBookId(entry.sourceId, entry.externalId) ?: continue
            val chapter = database.chapterDao().getByBookId(bookId)
                .firstOrNull { it.externalId == entry.chapterExternalId } ?: continue
            val existing = existingHistory[chapter.id]
            if (existing != null && existing.lastReadAt >= entry.lastReadAt) continue
            val historyId = database.historyDao().upsert(
                HistoryEntity(
                    id = existing?.id ?: 0L,
                    bookId = bookId,
                    chapterId = chapter.id,
                    lastReadAt = entry.lastReadAt,
                    pageIndex = entry.pageIndex,
                    scrollPosition = entry.scrollPosition,
                ),
            )
            existingHistory[chapter.id] = HistoryEntity(
                id = if (historyId > 0L) historyId else existing?.id ?: 0L,
                bookId = bookId,
                chapterId = chapter.id,
                lastReadAt = entry.lastReadAt,
                pageIndex = entry.pageIndex,
                scrollPosition = entry.scrollPosition,
            )
            historyImported++
        }

        var glossaryImported = 0
        var glossarySkipped = 0
        val existingGlossary = database.glossaryDao().observeAll().first()
        val glossaryKeys = existingGlossary.map { entry ->
            listOf(
                entry.bookId?.toString().orEmpty(),
                entry.sourceTerm.lowercase(),
                entry.sourceLang.lowercase(),
                entry.targetLang.lowercase(),
                entry.caseSensitive.toString(),
            ).joinToString("\u0000")
        }.toMutableSet()
        for (entry in data.glossary) {
            val bookId = if (entry.sourceId != null && entry.externalId != null) {
                resolveBookId(entry.sourceId, entry.externalId)
            } else {
                null
            }
            if (entry.sourceId != null && bookId == null) {
                glossarySkipped++
                continue
            }
            val key = listOf(
                bookId?.toString().orEmpty(),
                entry.sourceTerm.lowercase(),
                entry.sourceLang.lowercase(),
                entry.targetLang.lowercase(),
                entry.caseSensitive.toString(),
            ).joinToString("\u0000")
            if (key in glossaryKeys) {
                glossarySkipped++
                continue
            }
            database.glossaryDao().upsert(
                GlossaryEntryEntity(
                    bookId = bookId,
                    sourceTerm = entry.sourceTerm,
                    targetTerm = entry.targetTerm,
                    sourceLang = entry.sourceLang,
                    targetLang = entry.targetLang,
                    type = entry.type,
                    note = entry.note,
                    caseSensitive = entry.caseSensitive,
                    createdAt = entry.createdAt.takeIf { it > 0L } ?: now,
                    updatedAt = entry.updatedAt.takeIf { it > 0L } ?: now,
                ),
            )
            glossaryKeys += key
            glossaryImported++
        }

        var activityImported = 0
        for (entry in data.readingActivity) {
            val existing = database.readingActivityDao().get(entry.dayEpochDay)
            database.readingActivityDao().upsert(
                ReadingActivityEntity(
                    dayEpochDay = entry.dayEpochDay,
                    minutes = maxOf(existing?.minutes ?: 0, entry.minutes),
                    chaptersRead = maxOf(existing?.chaptersRead ?: 0, entry.chaptersRead),
                ),
            )
            activityImported++
        }

        var trackerLinksImported = 0
        for (link in data.trackerLinks) {
            val bookId = resolveBookId(link.sourceId, link.externalId) ?: continue
            val existing = database.trackerLinkDao().get(bookId, link.tracker)
            if (existing != null && existing.updatedAt > link.updatedAt) continue
            database.trackerLinkDao().upsert(
                TrackerLinkEntity(
                    bookId = bookId,
                    tracker = link.tracker,
                    remoteId = link.remoteId,
                    remoteTitle = link.remoteTitle.ifBlank { existing?.remoteTitle.orEmpty() },
                    remoteIdText = link.remoteIdText.ifBlank { existing?.remoteIdText.orEmpty() },
                    status = link.status ?: existing?.status,
                    score = link.score ?: existing?.score,
                    chaptersRead = link.chaptersRead ?: existing?.chaptersRead,
                    lastSyncedAt = maxOf(existing?.lastSyncedAt ?: 0L, link.lastSyncedAt),
                    updatedAt = maxOf(existing?.updatedAt ?: 0L, link.updatedAt, now),
                ),
            )
            trackerLinksImported++
        }

        var bookReadingStatsImported = 0
        for (stats in data.bookReadingStats) {
            val bookId = resolveBookId(stats.sourceId, stats.externalId) ?: continue
            val existing = database.bookReadingStatsDao().get(bookId)
            database.bookReadingStatsDao().upsert(
                BookReadingStatsEntity(
                    bookId = bookId,
                    totalMinutes = maxOf(existing?.totalMinutes ?: 0, stats.totalMinutes),
                    sessions = maxOf(existing?.sessions ?: 0, stats.sessions),
                    lastReadAt = maxOf(existing?.lastReadAt ?: 0L, stats.lastReadAt),
                ),
            )
            bookReadingStatsImported++
        }

        val settingsImported = applySettingsEntries(data.settings)
        val apiKeysImported = applySettingsEntries(data.apiKeys)
        var promptPresetsImported = 0
        if (data.promptPresets.isNotEmpty() && appContext != null) {
            val prefs = appContext.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)
            val existing = decodePromptPresets(
                prefs.getString("translation_prompt_presets", "") ?: "",
            )
            val merged = (existing + data.promptPresets.map {
                TranslationPromptPreset(it.id, it.name, it.prompt, it.englishNames)
            }).distinctBy { it.id }
            val editor = prefs.edit()
                .putString("translation_prompt_presets", encodePromptPresets(merged))
            if (data.selectedPromptPresetId.isNotBlank()) {
                editor.putString(
                    "selected_translation_prompt_preset",
                    data.selectedPromptPresetId,
                )
            }
            editor.apply()
            promptPresetsImported = data.promptPresets.size
        }
        val coverFilesImported = writeBackupFiles("covers", data.coverFiles)
        val pluginFilesImported = writeBackupFiles("sources", data.pluginFiles)

        return BackupImportReport(
            booksImported = booksImported,
            chaptersImported = chaptersImported,
            libraryEntriesImported = libraryImported,
            historyImported = historyImported,
            glossaryImported = glossaryImported,
            glossarySkipped = glossarySkipped,
            readingActivityImported = activityImported,
            trackerLinksImported = trackerLinksImported,
            bookReadingStatsImported = bookReadingStatsImported,
            promptPresetsImported = promptPresetsImported,
            settingsImported = settingsImported,
            apiKeysImported = apiKeysImported,
            coverFilesImported = coverFilesImported,
            pluginFilesImported = pluginFilesImported,
        )
    }

    private fun applySettingsEntries(entries: List<BackupSettingEntry>): Int {
        val context = appContext ?: return 0
        if (entries.isEmpty()) return 0
        val prefs = context.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var applied = 0
        for (entry in entries) {
            if (entry.key == "custom_background_path") continue
            when (entry.type) {
                "string" -> editor.putString(entry.key, entry.value)
                "boolean" -> editor.putBoolean(entry.key, entry.value.toBooleanStrictOrNull() ?: continue)
                "int" -> editor.putInt(entry.key, entry.value.toIntOrNull() ?: continue)
                "long" -> editor.putLong(entry.key, entry.value.toLongOrNull() ?: continue)
                "float" -> editor.putFloat(entry.key, entry.value.toFloatOrNull() ?: continue)
                "stringSet" -> {
                    val array = runCatching { JSONArray(entry.value) }.getOrNull() ?: continue
                    val values = buildSet {
                        for (i in 0 until array.length()) {
                            array.optString(i).takeIf { it.isNotEmpty() }?.let { add(it) }
                        }
                    }
                    editor.putStringSet(entry.key, values)
                }
                else -> continue
            }
            applied++
        }
        editor.apply()
        return applied
    }

    private fun writeBackupFiles(dirName: String, files: Map<String, String>): Int {
        val context = appContext ?: return 0
        if (files.isEmpty()) return 0
        val dir = File(context.filesDir, dirName).apply { mkdirs() }
        var written = 0
        for ((name, base64) in files) {
            val safeName = File(name).name
            if (safeName.isBlank() || safeName != name) continue
            val bytes = runCatching { Base64.getDecoder().decode(base64) }.getOrNull()
                ?: continue
            if (bytes.isEmpty()) continue
            File(dir, safeName).writeBytes(bytes)
            written++
        }
        return written
    }

    companion object {
        // Mirrors the preferences file owned by KagiriSettingsStore.
        const val SETTINGS_PREFS_NAME = "kagiri_settings"
    }
}

/** Translation API keys live under translation_api_keys and per-provider variants. */
fun isApiKeySetting(key: String): Boolean =
    key == "translation_api_keys" || key.startsWith("translation_api_keys_")

/** Backup preferences, kept apart from KagiriSettingsStore. */
class BackupSettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var categories: BackupCategories
        get() = BackupCategories(
            includeCovers = prefs.getBoolean(KEY_COVERS, true),
            includeSettings = prefs.getBoolean(KEY_SETTINGS, true),
            includeApiKeys = prefs.getBoolean(KEY_API_KEYS, false),
            includePlugins = prefs.getBoolean(KEY_PLUGINS, true),
            includeHistoryOnlyBooks = prefs.getBoolean(KEY_HISTORY_ONLY, false),
        )
        set(value) = prefs.edit()
            .putBoolean(KEY_COVERS, value.includeCovers)
            .putBoolean(KEY_SETTINGS, value.includeSettings)
            .putBoolean(KEY_API_KEYS, value.includeApiKeys)
            .putBoolean(KEY_PLUGINS, value.includePlugins)
            .putBoolean(KEY_HISTORY_ONLY, value.includeHistoryOnlyBooks)
            .apply()

    var autoBackupEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_ENABLED, value).apply()

    var folderUri: String
        get() = prefs.getString(KEY_FOLDER_URI, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FOLDER_URI, value).apply()

    var folderName: String
        get() = prefs.getString(KEY_FOLDER_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_FOLDER_NAME, value).apply()

    var intervalDays: Int
        get() = if (prefs.contains(KEY_INTERVAL_DAYS)) {
            prefs.getInt(KEY_INTERVAL_DAYS, DEFAULT_INTERVAL_DAYS)
                .coerceIn(MIN_INTERVAL_DAYS, MAX_INTERVAL_DAYS)
        } else {
            migrateBackupIntervalDays(
                prefs.getInt(KEY_INTERVAL_MINUTES, DEFAULT_INTERVAL_DAYS * MINUTES_PER_DAY),
            )
        }
        set(value) {
            val days = value.coerceIn(MIN_INTERVAL_DAYS, MAX_INTERVAL_DAYS)
            prefs.edit()
                .putInt(KEY_INTERVAL_DAYS, days)
                .putInt(KEY_INTERVAL_MINUTES, days * MINUTES_PER_DAY)
                .apply()
        }

    var maxBackupFiles: Int
        get() = prefs.getInt(KEY_MAX_FILES, DEFAULT_MAX_FILES).coerceIn(1, MAX_BACKUP_FILES)
        set(value) = prefs.edit()
            .putInt(KEY_MAX_FILES, value.coerceIn(1, MAX_BACKUP_FILES))
            .apply()

    var lastManualBackupAt: Long
        get() = prefs.getLong(KEY_LAST_MANUAL, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_MANUAL, value).apply()

    var lastAutoBackupAt: Long
        get() = prefs.getLong(KEY_LAST_AUTO, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_AUTO, value).apply()

    var lastAutoError: String
        get() = prefs.getString(KEY_LAST_AUTO_ERROR, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_AUTO_ERROR, value).apply()

    /** True when a folder is chosen and its persisted permission is still held. */
    fun hasFolderAccess(): Boolean {
        val uri = folderUri
        if (uri.isBlank()) return false
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return false
        return appContext.contentResolver.persistedUriPermissions.any {
            it.uri == parsed && it.isWritePermission
        }
    }

    companion object {
        const val PREFS_NAME = "kagiri_backup"
        const val MIN_INTERVAL_DAYS = 1
        const val MAX_INTERVAL_DAYS = 30
        const val DEFAULT_INTERVAL_DAYS = 1
        const val MAX_BACKUP_FILES = 30
        const val DEFAULT_MAX_FILES = 5
        private const val MINUTES_PER_DAY = 24 * 60
        private const val KEY_COVERS = "include_covers"
        private const val KEY_SETTINGS = "include_settings"
        private const val KEY_API_KEYS = "include_api_keys"
        private const val KEY_PLUGINS = "include_plugins"
        private const val KEY_HISTORY_ONLY = "include_history_only"
        private const val KEY_AUTO_ENABLED = "auto_enabled"
        private const val KEY_FOLDER_URI = "folder_uri"
        private const val KEY_FOLDER_NAME = "folder_name"
        private const val KEY_INTERVAL_DAYS = "interval_days"
        private const val KEY_INTERVAL_MINUTES = "interval_minutes"
        private const val KEY_MAX_FILES = "max_files"
        private const val KEY_LAST_MANUAL = "last_manual_at"
        private const val KEY_LAST_AUTO = "last_auto_at"
        private const val KEY_LAST_AUTO_ERROR = "last_auto_error"
    }
}

/** Old sub-day intervals become 1 day; longer ones round up to whole days. Pure. */
fun migrateBackupIntervalDays(intervalMinutes: Int): Int =
    ((intervalMinutes + 24 * 60 - 1) / (24 * 60))
        .coerceIn(BackupSettingsStore.MIN_INTERVAL_DAYS, BackupSettingsStore.MAX_INTERVAL_DAYS)

const val AUTO_BACKUP_FILE_PREFIX = "kagiri-backup-"

/** Names of Kagiri auto-backup files beyond the retention limit, oldest first. Pure. */
fun autoBackupFilesToDelete(fileNames: List<String>, maxFiles: Int): List<String> {
    val ours = fileNames
        .filter { it.startsWith(AUTO_BACKUP_FILE_PREFIX) && it.endsWith(".json") }
        .sorted()
    val excess = ours.size - maxFiles.coerceAtLeast(1)
    return if (excess <= 0) emptyList() else ours.take(excess)
}

fun autoBackupFileName(now: Long): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
    return "$AUTO_BACKUP_FILE_PREFIX$stamp.json"
}

object AutoBackupScheduler {
    private const val UNIQUE_PERIODIC = "kagiri-auto-backup"

    fun apply(context: Context) {
        val store = BackupSettingsStore(context)
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!store.autoBackupEnabled || !store.hasFolderAccess()) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            store.intervalDays.toLong(),
            TimeUnit.DAYS,
        ).build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

}

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val store = BackupSettingsStore(applicationContext)
        if (!store.autoBackupEnabled) return@withContext Result.success()
        if (!store.hasFolderAccess()) {
            store.autoBackupEnabled = false
            store.lastAutoError = KagiriLocale.tr("Folder access was lost")
            return@withContext Result.failure()
        }
        try {
            val database = KagiriDatabase.create(applicationContext)
            val json = KagiriBackupManager(database, applicationContext)
                .exportJson(store.categories)
            val treeUri = Uri.parse(store.folderUri)
            val fileName = autoBackupFileName(System.currentTimeMillis())
            writeToTree(applicationContext, treeUri, fileName, json)
            rotateBackups(applicationContext, treeUri, store.maxBackupFiles)
            store.lastAutoBackupAt = System.currentTimeMillis()
            store.lastAutoError = ""
            Result.success()
        } catch (e: Exception) {
            store.lastAutoError = e.message ?: KagiriLocale.tr("Auto backup failed")
            Result.retry()
        }
    }

    private fun writeToTree(context: Context, treeUri: Uri, fileName: String, text: String) {
        val resolver = context.contentResolver
        val parentDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocumentId)
        val documentUri = DocumentsContract.createDocument(
            resolver,
            parentUri,
            "application/json",
            fileName,
        ) ?: throw IOException(KagiriLocale.tr("Could not create backup file in the chosen folder"))
        resolver.openOutputStream(documentUri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        } ?: throw IOException(KagiriLocale.tr("Could not write backup file"))
    }

    private fun rotateBackups(context: Context, treeUri: Uri, maxFiles: Int) {
        val resolver = context.contentResolver
        val parentDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            parentDocumentId,
        )
        val documents = mutableMapOf<String, String>()
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                documents[name] = id
            }
        }
        for (name in autoBackupFilesToDelete(documents.keys.toList(), maxFiles)) {
            val id = documents[name] ?: continue
            runCatching {
                DocumentsContract.deleteDocument(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                )
            }
        }
    }
}
