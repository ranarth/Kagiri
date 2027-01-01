package ranarth.kagiri.data

import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import ranarth.kagiri.data.db.BookEntity
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.GlossaryEntryEntity
import ranarth.kagiri.data.db.HistoryEntity
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.data.db.LibraryEntryEntity
import ranarth.kagiri.data.db.ReadingActivityEntity
import java.io.IOException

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

data class KagiriBackupData(
    val format: String = FORMAT,
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long = 0L,
    val books: List<BackupBook> = emptyList(),
    val library: List<BackupLibraryEntry> = emptyList(),
    val history: List<BackupHistoryEntry> = emptyList(),
    val glossary: List<BackupGlossaryEntry> = emptyList(),
    val readingActivity: List<BackupReadingActivity> = emptyList(),
) {
    companion object {
        const val FORMAT = "kagiri-backup"
        const val CURRENT_VERSION = 1
    }
}

data class BackupImportReport(
    val booksImported: Int = 0,
    val chaptersImported: Int = 0,
    val libraryEntriesImported: Int = 0,
    val historyImported: Int = 0,
    val glossaryImported: Int = 0,
    val glossarySkipped: Int = 0,
    val readingActivityImported: Int = 0,
)

object KagiriBackupCodec {
    fun encode(data: KagiriBackupData): String {
        val root = JSONObject()
        root.put("format", data.format)
        root.put("version", data.version)
        root.put("exportedAt", data.exportedAt)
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
                            .put("updatedAt", book.updatedAt),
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
                            .put(
                                "chapters",
                                JSONArray().apply {
                                    entry.chapters.forEach { chapter ->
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
                                                .put("lastPageRead", chapter.lastPageRead)
                                                .put("totalPages", chapter.totalPages)
                                                .put("updatedAt", chapter.updatedAt),
                                        )
                                    }
                                },
                            ),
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
        return root.toString(2)
    }

    fun decode(text: String): KagiriBackupData {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IOException("Backup file is not valid JSON", e)
        }
        val format = root.optString("format")
        if (format != KagiriBackupData.FORMAT) {
            throw IOException("Not a Kagiri backup file")
        }
        val version = root.optInt("version", 0)
        if (version < 1 || version > KagiriBackupData.CURRENT_VERSION) {
            throw IOException("Unsupported backup version $version")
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
                    chapters = obj.optJSONArray("chapters").mapObjects { chapter ->
                        BackupChapter(
                            externalId = chapter.optString("externalId"),
                            title = chapter.optString("title"),
                            chapterNumber = chapter.optNullableDouble("chapterNumber"),
                            volume = chapter.optNullableString("volume"),
                            releaseDate = chapter.optNullableLong("releaseDate"),
                            author = chapter.optNullableString("author"),
                            url = chapter.optString("url"),
                            isRead = chapter.optBoolean("isRead", false),
                            lastPageRead = chapter.optInt("lastPageRead", 0),
                            totalPages = chapter.optInt("totalPages", 0),
                            updatedAt = chapter.optLong("updatedAt", 0L),
                        )
                    }.filter { it.externalId.isNotBlank() },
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
        )
    }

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

class KagiriBackupManager(private val database: KagiriDatabase) {
    suspend fun exportData(): KagiriBackupData {
        val books = database.bookDao().observeAll().first()
        val libraryEntries = database.libraryDao().observeAll().first()
        val chapters = database.chapterDao().observeAll().first()
        val history = database.historyDao().observeAll().first()
        val glossary = database.glossaryDao().observeAll().first()
        val activity = database.readingActivityDao().observeAll().first()

        val booksById = books.associateBy { it.id }
        val chaptersByBook = chapters.groupBy { it.bookId }
        val chaptersById = chapters.associateBy { it.id }
        val libraryBookIds = libraryEntries.map { it.bookId }.toSet()
        val glossaryBookIds = glossary.mapNotNull { it.bookId }.toSet()
        val exportedBooks = books.filter { it.id in libraryBookIds || it.id in glossaryBookIds }

        return KagiriBackupData(
            exportedAt = System.currentTimeMillis(),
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
                    chapters = (chaptersByBook[entry.bookId] ?: emptyList()).map { chapter ->
                        BackupChapter(
                            externalId = chapter.externalId,
                            title = chapter.title,
                            chapterNumber = chapter.chapterNumber,
                            volume = chapter.volume,
                            releaseDate = chapter.releaseDate,
                            author = chapter.author,
                            url = chapter.url,
                            isRead = chapter.isRead,
                            lastPageRead = chapter.lastPageRead,
                            totalPages = chapter.totalPages,
                            updatedAt = chapter.updatedAt,
                        )
                    },
                )
            },
            history = history.mapNotNull { entry ->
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
        )
    }

    suspend fun exportJson(): String = KagiriBackupCodec.encode(exportData())

    suspend fun importJson(text: String): BackupImportReport =
        importData(KagiriBackupCodec.decode(text))

    suspend fun importData(data: KagiriBackupData): BackupImportReport {
        if (data.format != KagiriBackupData.FORMAT) {
            throw IOException("Not a Kagiri backup file")
        }
        if (data.version > KagiriBackupData.CURRENT_VERSION) {
            throw IOException("Unsupported backup version ${data.version}")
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

            val existingChapters = database.chapterDao().getByBookId(bookId)
                .associateBy { it.externalId }
            val merged = entry.chapters.map { chapter ->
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
                    lastPageRead = maxOf(old?.lastPageRead ?: 0, chapter.lastPageRead),
                    totalPages = maxOf(old?.totalPages ?: 0, chapter.totalPages),
                    isDownloaded = old?.isDownloaded ?: false,
                    updatedAt = maxOf(old?.updatedAt ?: 0L, chapter.updatedAt, now),
                )
            }
            if (merged.isNotEmpty()) {
                database.chapterDao().upsertAll(merged)
                chaptersImported += merged.size
            }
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

        return BackupImportReport(
            booksImported = booksImported,
            chaptersImported = chaptersImported,
            libraryEntriesImported = libraryImported,
            historyImported = historyImported,
            glossaryImported = glossaryImported,
            glossarySkipped = glossarySkipped,
            readingActivityImported = activityImported,
        )
    }
}
