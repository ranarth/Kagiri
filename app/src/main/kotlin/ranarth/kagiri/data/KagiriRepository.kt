package ranarth.kagiri.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import ranarth.kagiri.core.DownloadNotifier
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.data.db.BookEntity
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.DownloadQueueEntity
import ranarth.kagiri.data.db.GlossaryEntryEntity
import ranarth.kagiri.data.db.HistoryEntity
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.data.db.LibraryEntryEntity
import ranarth.kagiri.data.db.ReadingActivityEntity
import ranarth.kagiri.network.KagiriHttpClient
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class LibraryBook(
    val book: BookEntity,
    val chapters: List<ChapterEntity>,
    val lastReadAt: Long,
    val lastChapterId: Long?,
)

data class ReadingStats(
    val todayMinutes: Int,
    val goalMinutes: Int,
    val yesterdayMinutes: Int,
    val weekMinutes: List<Int>,
    val chaptersReadToday: Int,
)

data class SourceCatalogEntry(
    val id: String,
    val name: String,
    val language: String,
    val version: String,
    val url: String,
    val icon: String,
    val contentType: String,
)

class KagiriRepository(
    context: Context,
    private val settingsStore: KagiriSettingsStore,
    private val database: KagiriDatabase,
) {
    private val appContext = context.applicationContext

    val library: Flow<List<LibraryBook>> = combine(
        database.libraryDao().observeAll(),
        database.bookDao().observeAll(),
        database.chapterDao().observeAll(),
        database.historyDao().observeAll(),
    ) { entries, books, chapters, history ->
        val booksById = books.associateBy { it.id }
        val chaptersByBook = chapters.groupBy { it.bookId }
        val historyByBook = history.groupBy { it.bookId }
        entries.mapNotNull { entry ->
            val book = booksById[entry.bookId] ?: return@mapNotNull null
            val latest = historyByBook[entry.bookId]?.maxByOrNull { it.lastReadAt }
            LibraryBook(
                book = book,
                chapters = (chaptersByBook[entry.bookId] ?: emptyList())
                    .sortedWith(compareBy({ it.chapterNumber ?: Double.MAX_VALUE }, { it.id })),
                lastReadAt = maxOf(entry.lastOpenedAt, latest?.lastReadAt ?: 0L),
                lastChapterId = latest?.chapterId,
            )
        }.sortedWith(
            compareByDescending<LibraryBook> { it.lastReadAt }
                .thenByDescending { it.book.updatedAt },
        )
    }

    val glossaryGlobal: Flow<List<GlossaryEntryEntity>> =
        database.glossaryDao().observeGlobal()

    val downloads: Flow<List<DownloadQueueEntity>> =
        database.downloadQueueDao().observeQueue()

    private val _installedSourceIds =
        MutableStateFlow(settingsStore.installedSources.toSet())
    val installedSourceIds: StateFlow<Set<String>> = _installedSourceIds.asStateFlow()

    val readingStats: Flow<ReadingStats> =
        database.readingActivityDao().observeAll().map { rows ->
            val byDay = rows.associateBy { it.dayEpochDay }
            val today = LocalDate.now()
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            ReadingStats(
                todayMinutes = byDay[today.toEpochDay()]?.minutes ?: 0,
                goalMinutes = settingsStore.readingGoalMinutes,
                yesterdayMinutes = byDay[today.minusDays(1).toEpochDay()]?.minutes ?: 0,
                weekMinutes = (0L..6L).map { offset ->
                    byDay[monday.plusDays(offset).toEpochDay()]?.minutes ?: 0
                },
                chaptersReadToday = byDay[today.toEpochDay()]?.chaptersRead ?: 0,
            )
        }

    suspend fun importLocalBook(uri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val externalId = sha256Hex(uri.toString())
            val existing = database.bookDao().getBySourceKey("local", externalId)
            if (existing != null) {
                ensureLocalChapterAndEntry(existing)
                return@withContext Result.success(existing.id)
            }
            val displayName = queryDisplayName(uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "Imported book"
            val extension = displayName.substringAfterLast('.', "").lowercase()
            val title = displayName.substringBeforeLast('.').ifBlank { displayName }
            val importsDir = File(appContext.filesDir, "imports").apply { mkdirs() }
            val target = uniqueFile(importsDir, displayName)
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Could not open the selected file")
            input.use { stream ->
                target.outputStream().use { output -> stream.copyTo(output) }
            }
            val now = System.currentTimeMillis()
            val bookId = database.bookDao().upsert(
                BookEntity(
                    sourceId = "local",
                    externalId = externalId,
                    title = title,
                    status = "LOCAL",
                    mediaType = if (extension == "epub" || extension == "txt") "NOVEL" else "MANGA",
                    url = target.absolutePath,
                    updatedAt = now,
                ),
            )
            val book = database.bookDao().getById(bookId)
                ?: throw IOException("Imported book could not be saved")
            ensureLocalChapterAndEntry(book)
            Result.success(bookId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordChapterOpened(bookId: Long, chapterId: Long) {
        val now = System.currentTimeMillis()
        database.historyDao().upsert(
            HistoryEntity(bookId = bookId, chapterId = chapterId, lastReadAt = now),
        )
        val entry = database.libraryDao().getByBookId(bookId)
        database.libraryDao().upsert(
            entry?.copy(lastOpenedAt = now)
                ?: LibraryEntryEntity(bookId = bookId, addedAt = now, lastOpenedAt = now),
        )
        val today = LocalDate.now().toEpochDay()
        val activity = database.readingActivityDao().get(today)
        database.readingActivityDao().upsert(
            ReadingActivityEntity(
                dayEpochDay = today,
                minutes = activity?.minutes ?: 0,
                chaptersRead = (activity?.chaptersRead ?: 0) + 1,
            ),
        )
    }

    suspend fun addReadingMinutes(minutes: Int) {
        if (minutes <= 0) return
        val today = LocalDate.now().toEpochDay()
        val activity = database.readingActivityDao().get(today)
        database.readingActivityDao().upsert(
            ReadingActivityEntity(
                dayEpochDay = today,
                minutes = (activity?.minutes ?: 0) + minutes,
                chaptersRead = activity?.chaptersRead ?: 0,
            ),
        )
    }

    suspend fun upsertGlossary(entry: GlossaryEntryEntity): Long {
        val now = System.currentTimeMillis()
        return database.glossaryDao().upsert(
            entry.copy(
                createdAt = if (entry.createdAt == 0L) now else entry.createdAt,
                updatedAt = now,
            ),
        )
    }

    suspend fun deleteGlossary(entry: GlossaryEntryEntity) {
        database.glossaryDao().delete(entry)
    }

    suspend fun enqueueDownload(bookId: Long, chapterId: Long) {
        val now = System.currentTimeMillis()
        database.downloadQueueDao().enqueue(
            DownloadQueueEntity(
                bookId = bookId,
                chapterId = chapterId,
                status = DownloadQueueEntity.DownloadStatus.PENDING,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val title = database.chapterDao().getById(chapterId)?.title
            ?: database.bookDao().getById(bookId)?.title
            ?: "Chapter"
        DownloadNotifier.notifyQueued(appContext, title)
    }

    suspend fun removeDownload(id: Long) {
        database.downloadQueueDao().remove(id)
    }

    suspend fun clearCompletedDownloads() {
        database.downloadQueueDao()
            .clearByStatus(DownloadQueueEntity.DownloadStatus.COMPLETED)
    }

    suspend fun fetchSourceCatalog(): Result<List<SourceCatalogEntry>> {
        return try {
            applyDownloadDelay()
            val entries = mutableListOf<SourceCatalogEntry>()
            var firstError: Exception? = null
            var anySuccess = false
            for (language in listOf("id", "en")) {
                try {
                    val indexUrl =
                        "https://raw.githubusercontent.com/ranarth/kagiri-sources/main/sources/$language/index.yaml"
                    val yaml = httpGetText(indexUrl)
                    entries += parseSourceIndex(yaml, language, indexUrl)
                    anySuccess = true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (firstError == null) firstError = e
                }
            }
            if (!anySuccess) {
                Result.failure(firstError ?: IOException("Source catalog could not be loaded"))
            } else {
                Result.success(entries.distinctBy { it.id })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun installSource(entry: SourceCatalogEntry): Result<Unit> {
        return try {
            if (entry.url.isBlank()) throw IOException("Source ${entry.id} has no download URL")
            applyDownloadDelay()
            val bytes = httpGetBytes(entry.url)
            if (bytes.isEmpty()) throw IOException("Downloaded source ${entry.id} is empty")
            withContext(Dispatchers.IO) {
                val dir = File(appContext.filesDir, "sources").apply { mkdirs() }
                val target = File(dir, "${safeSourceFileName(entry.id)}.lua")
                val temp = File(dir, "${safeSourceFileName(entry.id)}.lua.tmp")
                temp.writeBytes(bytes)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
            }
            updateInstalledSources(_installedSourceIds.value + entry.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeSource(id: String) {
        withContext(Dispatchers.IO) {
            File(appContext.filesDir, "sources/${safeSourceFileName(id)}.lua").delete()
        }
        updateInstalledSources(_installedSourceIds.value - id)
    }

    suspend fun translate(text: String): Result<String> {
        if (text.isBlank()) return Result.success(text)
        val provider = settingsStore.translationProvider.trim().lowercase()
        return try {
            when (provider) {
                "google", "google_translate", "gtx", "" -> Result.success(translateWithGtx(text))
                else -> {
                    val hasKey = settingsStore.translationApiKeys
                        .lineSequence().any { it.isNotBlank() }
                    Result.failure(
                        IllegalStateException(
                            if (hasKey) {
                                "Translation provider '$provider' is not supported yet"
                            } else {
                                "Translation provider '$provider' needs an API key in Settings"
                            },
                        ),
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun translateWithGtx(text: String): String {
        val sourceLang = settingsStore.translationSourceLang.trim().ifBlank { "auto" }
        val targetLang = settingsStore.translationTargetLang.trim().ifBlank { "id" }
        val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl()
            .newBuilder()
            .addQueryParameter("client", "gtx")
            .addQueryParameter("sl", sourceLang)
            .addQueryParameter("tl", targetLang)
            .addQueryParameter("dt", "t")
            .addQueryParameter("q", text)
            .build()
        val body = httpGetText(url.toString())
        val segments = JSONArray(body).optJSONArray(0)
            ?: throw IOException("Unexpected translation response")
        val translated = buildString {
            for (i in 0 until segments.length()) {
                val segment = segments.optJSONArray(i) ?: continue
                if (!segment.isNull(0)) append(segment.optString(0))
            }
        }
        if (translated.isEmpty()) throw IOException("Translation returned no text")
        return translated
    }

    private suspend fun ensureLocalChapterAndEntry(book: BookEntity) {
        val now = System.currentTimeMillis()
        if (database.libraryDao().getByBookId(book.id) == null) {
            database.libraryDao().upsert(
                LibraryEntryEntity(bookId = book.id, addedAt = now, lastOpenedAt = now),
            )
        }
        val hasLocalChapter = database.chapterDao().getByBookId(book.id)
            .any { it.externalId == "local-1" }
        if (!hasLocalChapter) {
            database.chapterDao().upsertAll(
                listOf(
                    ChapterEntity(
                        bookId = book.id,
                        externalId = "local-1",
                        title = book.title,
                        url = book.url,
                        updatedAt = now,
                    ),
                ),
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun uniqueFile(dir: File, displayName: String): File {
        val safeName = displayName.replace(Regex("[/\\\\]"), "_").ifBlank { "imported" }
        var candidate = File(dir, safeName)
        if (!candidate.exists()) return candidate
        val stem = safeName.substringBeforeLast('.')
        val extension = safeName.substringAfterLast('.', "")
        var counter = 1
        while (candidate.exists()) {
            val name = if (extension.isEmpty()) {
                "$stem ($counter)"
            } else {
                "$stem ($counter).$extension"
            }
            candidate = File(dir, name)
            counter++
        }
        return candidate
    }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private suspend fun applyDownloadDelay() {
        val delayMs = settingsStore.downloadDelayMs
        if (delayMs > 0) delay(delayMs.toLong())
    }

    private suspend fun httpGetText(url: String): String =
        httpGetBytes(url).toString(Charsets.UTF_8)

    private suspend fun httpGetBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        val client = KagiriHttpClient.fromSettings(settingsStore)
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} for $url")
            }
            response.body?.bytes() ?: throw IOException("Empty response for $url")
        }
    }

    private fun updateInstalledSources(ids: Set<String>) {
        val copy = ids.toSet()
        settingsStore.installedSources = copy
        _installedSourceIds.value = copy
    }

    private fun safeSourceFileName(id: String): String =
        id.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun parseSourceIndex(
        yaml: String,
        fetchLanguage: String,
        indexUrl: String,
    ): List<SourceCatalogEntry> {
        var topLanguage: String? = null
        val rawEntries = mutableListOf<MutableMap<String, String>>()
        var current: MutableMap<String, String>? = null
        var nestedListKey: String? = null

        for (rawLine in yaml.lineSequence()) {
            val line = rawLine.trimEnd()
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val indent = line.length - line.trimStart().length
            val trimmed = line.trim()

            val entryStart = Regex("""^-\s+([A-Za-z_][A-Za-z0-9_]*):\s*(.*)$""")
                .matchEntire(trimmed)
            if (indent <= 2 && entryStart != null) {
                current = mutableMapOf()
                rawEntries += current
                nestedListKey = null
                putYamlValue(current, entryStart.groupValues[1], entryStart.groupValues[2])
                continue
            }
            if (trimmed.startsWith("- ")) {
                val item = unquote(trimmed.removePrefix("- ").trim())
                val key = nestedListKey
                if (current != null && key != null) {
                    val previous = current[key]
                    current[key] = if (previous.isNullOrBlank()) item else "$previous,$item"
                }
                continue
            }
            val keyValue = Regex("""^([A-Za-z_][A-Za-z0-9_]*):\s*(.*)$""")
                .matchEntire(trimmed) ?: continue
            val key = keyValue.groupValues[1]
            val value = keyValue.groupValues[2]
            if (current == null) {
                if (key == "lang" || key == "language") topLanguage = unquote(value)
                continue
            }
            if (value.isBlank()) {
                nestedListKey = key
                if (!current.containsKey(key)) current[key] = ""
            } else {
                nestedListKey = null
                putYamlValue(current, key, value)
            }
        }

        return rawEntries.mapNotNull { fields ->
            if (isAdultEntry(fields)) return@mapNotNull null
            val id = fields["id"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val script = fields["script"]?.takeIf { it.isNotBlank() }
            val downloadUrl = listOf("url", "script_url", "download_url")
                .firstNotNullOfOrNull { fields[it]?.takeIf { value -> value.isNotBlank() } }
                ?: script?.let { resolveRelativeUrl(indexUrl, it) }
                ?: return@mapNotNull null
            SourceCatalogEntry(
                id = id,
                name = fields["name"]?.takeIf { it.isNotBlank() } ?: id,
                language = fields["language"]?.takeIf { it.isNotBlank() }
                    ?: fields["lang"]?.takeIf { it.isNotBlank() }
                    ?: topLanguage
                    ?: fetchLanguage,
                version = fields["version"] ?: "",
                url = downloadUrl,
                icon = fields["icon"]?.takeIf { it.isNotBlank() }
                    ?: fields["icon_url"] ?: "",
                contentType = fields["content_type"]?.takeIf { it.isNotBlank() }
                    ?: fields["type"] ?: "",
            )
        }
    }

    private fun putYamlValue(fields: MutableMap<String, String>, key: String, rawValue: String) {
        var value = rawValue.trim()
        if (value.startsWith("[") && value.endsWith("]")) {
            value = value.removeSurrounding("[", "]")
                .split(',')
                .joinToString(",") { unquote(it.trim()) }
        } else {
            value = unquote(value)
        }
        fields[key] = value
    }

    private fun unquote(value: String): String {
        val trimmed = value.trim()
        return if (trimmed.length >= 2 &&
            ((trimmed.first() == '"' && trimmed.last() == '"') ||
                (trimmed.first() == '\'' && trimmed.last() == '\''))
        ) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            trimmed
        }
    }

    private fun isAdultEntry(fields: Map<String, String>): Boolean {
        if (fields["adult"]?.equals("true", ignoreCase = true) == true) return true
        val markers = listOf("adult", "hentai", "porn", "erotic", "nsfw", "18+")
        return listOf("genre", "genres", "tag", "tags").any { key ->
            val value = fields[key]?.lowercase() ?: return@any false
            markers.any { marker -> value.contains(marker) }
        }
    }

    private fun resolveRelativeUrl(indexUrl: String, relative: String): String {
        if (relative.startsWith("http://") || relative.startsWith("https://")) return relative
        val base = indexUrl.substringBeforeLast('/') + "/"
        return base + relative.removePrefix("./").removePrefix("/")
    }
}
