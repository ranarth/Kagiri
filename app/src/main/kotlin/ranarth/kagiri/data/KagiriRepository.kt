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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.FormBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import ranarth.kagiri.auth.TrackerAuthStore
import ranarth.kagiri.auth.TrackerId
import ranarth.kagiri.auth.TrackerListStatus
import ranarth.kagiri.auth.TrackerProgressUpdate
import ranarth.kagiri.auth.TrackerSearchResult
import ranarth.kagiri.auth.TrackerSyncClient
import ranarth.kagiri.auth.TrackerSyncModes
import ranarth.kagiri.auth.supportsLinking
import ranarth.kagiri.core.addByLinkHostScore
import ranarth.kagiri.core.normalizeAddByLinkUrl
import ranarth.kagiri.core.parseAddByLinkInput
import ranarth.kagiri.core.pluginHostsFromScript
import ranarth.kagiri.core.SourceLinkAddress
import ranarth.kagiri.core.normalizeSourceLinkAddress
import ranarth.kagiri.core.pluginDefaultLinkAddress
import ranarth.kagiri.core.resolveSourceBookWebUrl
import ranarth.kagiri.core.rewriteUrlToLinkAddress
import ranarth.kagiri.core.BookExportFormat
import ranarth.kagiri.core.BookExporter
import ranarth.kagiri.core.DownloadController
import ranarth.kagiri.core.ExportBook
import ranarth.kagiri.core.ExportChapter
import ranarth.kagiri.core.ExportImage
import ranarth.kagiri.core.ExportSummary
import ranarth.kagiri.core.EpubParser
import ranarth.kagiri.core.Fb2Parser
import ranarth.kagiri.core.DownloadNotifier
import ranarth.kagiri.core.ImportMetadata
import ranarth.kagiri.core.ImportMetadataParser
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.TranslationHttpException
import ranarth.kagiri.ui.KagiriLocale
import ranarth.kagiri.core.UpdatesCheckReport
import ranarth.kagiri.core.UpdatesChecker
import ranarth.kagiri.core.TranslationLimits
import ranarth.kagiri.core.TranslationLimitsStore
import ranarth.kagiri.core.TranslationProviderIds
import ranarth.kagiri.core.googleAdvancedKeys
import ranarth.kagiri.core.effectiveCharsPerRequest
import ranarth.kagiri.core.isRetryableTranslationError
import ranarth.kagiri.core.mapWithParallelLimit
import ranarth.kagiri.core.splitTranslationText
import ranarth.kagiri.core.translationRetryBackoffMs
import ranarth.kagiri.core.deepLLanguageCode
import ranarth.kagiri.core.deepLTranslateUrl
import ranarth.kagiri.core.normalizeTranslationFallbackProvider
import ranarth.kagiri.core.normalizeTranslationProvider
import ranarth.kagiri.core.resolveTranslationPrompt
import ranarth.kagiri.core.translationProviderLabel
import ranarth.kagiri.core.yandexLanguageCode
import ranarth.kagiri.core.glossaryTermsFingerprint
import ranarth.kagiri.core.normalizeGlossaryLanguageCode
import ranarth.kagiri.core.selectEffectiveGlossaryTerms
import ranarth.kagiri.data.db.BookEntity
import ranarth.kagiri.data.db.BookReadingStatsEntity
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.DownloadQueueEntity
import ranarth.kagiri.data.db.GlossaryEntryEntity
import ranarth.kagiri.data.db.HistoryEntity
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.data.db.LibraryEntryEntity
import ranarth.kagiri.data.db.ReadingActivityEntity
import ranarth.kagiri.data.db.TrackerLinkEntity
import ranarth.kagiri.images.KagiriImageLane
import ranarth.kagiri.network.KagiriHttpClient
import ranarth.kagiri.sourceapi.SourceCatalogFilters
import ranarth.kagiri.sourceapi.SourceFilterSelection
import ranarth.kagiri.sourceapi.ChapterContent
import ranarth.kagiri.sourceapi.MediaType
import ranarth.kagiri.sourceapi.PagedResult
import ranarth.kagiri.sourceapi.SourceBook
import ranarth.kagiri.sourceapi.SourceChapter
import ranarth.kagiri.sourceapi.SourceInfo
import ranarth.kagiri.sourceapi.SourcePage
import ranarth.kagiri.sources.LuaSourceRuntime
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.floor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class ChapterDownloadState(
    val status: String,
    val progressPercent: Int,
)

data class LibraryBook(
    val book: BookEntity,
    val chapters: List<ChapterEntity>,
    val lastReadAt: Long,
    val lastChapterId: Long?,
    val lastOpenedAt: Long = 0L,
    val isInLibrary: Boolean = false,
    val historyChapterIds: Set<Long> = emptySet(),
    val translatedChapterIds: Set<Long> = emptySet(),
    val downloadStates: Map<Long, ChapterDownloadState> = emptyMap(),
)

internal fun chapterProgressPercent(position: Int, total: Int): Int =
    if (total <= 0) 0 else (position.coerceIn(0, total) * 100 / total).coerceIn(0, 100)

internal fun isChapterComplete(position: Int, total: Int, atEnd: Boolean = false): Boolean =
    total > 0 && (atEnd || position >= total)

internal fun mergeSourceBookEntity(
    existing: BookEntity?,
    entry: SourceCatalogEntry,
    book: SourceBook,
    detail: SourceBook?,
    now: Long,
): BookEntity {
    fun pick(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }
    val genres = detail?.genres?.takeIf { it.isNotEmpty() }
        ?: book.genres.takeIf { it.isNotEmpty() }
    val status = detail?.status?.takeIf { it.name != "UNKNOWN" }
        ?: book.status.takeIf { it.name != "UNKNOWN" }
    return BookEntity(
        id = existing?.id ?: 0L,
        sourceId = entry.id,
        externalId = book.url,
        title = pick(
            detail?.title?.takeIf { it != book.url },
            book.title.takeIf { it != book.url },
            existing?.title,
        ) ?: book.title,
        author = pick(detail?.author, book.author, existing?.author),
        artist = pick(detail?.artist, book.artist, existing?.artist),
        description = pick(detail?.description, book.description, existing?.description),
        coverUrl = pick(detail?.coverUrl, book.coverUrl, existing?.coverUrl),
        status = status?.name ?: existing?.status ?: "UNKNOWN",
        genres = genres?.joinToString(", ") ?: existing?.genres.orEmpty(),
        mediaType = if (book.mediaType == MediaType.LIGHT_NOVEL ||
            entry.contentType.contains("novel", ignoreCase = true)
        ) {
            "NOVEL"
        } else {
            existing?.mediaType ?: "MANGA"
        },
        rating = detail?.rating ?: book.rating ?: existing?.rating,
        ratingCount = detail?.ratingCount ?: book.ratingCount ?: existing?.ratingCount,
        url = book.url,
        updatedAt = now,
    )
}

data class ReadingStats(
    val todayMinutes: Int,
    val goalMinutes: Int,
    val yesterdayMinutes: Int,
    val weekMinutes: List<Int>,
    val chaptersReadToday: Int,
)

private data class LocalChapterSeed(
    val externalId: String,
    val title: String,
    val url: String,
    val sizeBytes: Long? = null,
    val chapterNumber: Double? = null,
    val hasChapterNumber: Boolean = false,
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

enum class AddByLinkStatus { READY, BLOCKING, TEMPORARY }

data class AddByLinkCheck(
    val url: String,
    val status: AddByLinkStatus,
    val entry: SourceCatalogEntry? = null,
    val book: SourceBook? = null,
    val message: String? = null,
) {
    val canAdd: Boolean get() = status != AddByLinkStatus.BLOCKING
}

data class MigrationCandidate(
    val entry: SourceCatalogEntry,
    val book: SourceBook,
)

data class MigrationSearchResult(
    val candidates: List<MigrationCandidate>,
    val warnings: List<String>,
)

data class MigrationPreview(
    val candidate: MigrationCandidate,
    val targetBookId: Long,
    val targetChapterCount: Int,
    val matchedChapters: Int,
    val readChapters: Int,
    val historyEntries: Int,
    val glossaryTerms: Int,
    val trackerLinks: Int,
    val downloadedChapters: Int,
    val category: String?,
    val isInLibrary: Boolean,
)

data class MigrationSummary(
    val targetBookId: Long,
    val matchedChapters: Int,
    val transferredHistory: Int,
    val transferredGlossary: Int,
    val transferredTrackers: Int,
    val copiedDownloads: Int,
    val retainedConflicts: Int,
)

internal fun normalizedMigrationTitle(value: String): String = value
    .lowercase()
    .replace(Regex("[^a-z0-9]+"), " ")
    .trim()
    .replace(Regex("\\s+"), " ")

internal fun matchMigrationChapters(
    oldChapters: List<ChapterEntity>,
    targetChapters: List<ChapterEntity>,
): Map<Long, ChapterEntity> {
    val remaining = targetChapters.toMutableList()
    val matches = linkedMapOf<Long, ChapterEntity>()
    oldChapters.sortedWith(compareBy({ it.chapterNumber ?: Double.MAX_VALUE }, { it.id }))
        .forEach { old ->
            val number = old.chapterNumber
            val byNumber = number?.let {
                remaining.firstOrNull { target ->
                    target.chapterNumber != null &&
                        kotlin.math.abs(target.chapterNumber - it) < 0.0001
                }
            }
            val oldTitle = normalizedMigrationTitle(old.title)
            val byTitle = if (byNumber == null && oldTitle.isNotBlank()) {
                remaining.filter { normalizedMigrationTitle(it.title) == oldTitle }
                    .singleOrNull()
            } else {
                null
            }
            val match = byNumber ?: byTitle
            if (match != null) {
                matches[old.id] = match
                remaining.remove(match)
            }
        }
    return matches
}

internal fun migrationTitleScore(query: String, title: String): Int {
    val normalizedQuery = normalizedMigrationTitle(query)
    val normalizedTitle = normalizedMigrationTitle(title)
    if (normalizedQuery.isBlank() || normalizedTitle.isBlank()) return 0
    if (normalizedQuery == normalizedTitle) return 100
    if (normalizedTitle.contains(normalizedQuery) ||
        normalizedQuery.contains(normalizedTitle)
    ) {
        return 80
    }
    val queryWords = normalizedQuery.split(' ').toSet()
    val titleWords = normalizedTitle.split(' ').toSet()
    val shared = queryWords.intersect(titleWords).size
    return if (shared == 0) 0 else shared * 60 / maxOf(queryWords.size, titleWords.size)
}

class KagiriRepository(
    context: Context,
    private val settingsStore: KagiriSettingsStore,
    private val database: KagiriDatabase,
) {
    private val appContext = context.applicationContext

    suspend fun checkLibraryUpdates(): Result<UpdatesCheckReport> =
        UpdatesChecker(appContext, settingsStore, database, this).checkNow(notify = false)

    val books: Flow<List<LibraryBook>> = combine(
        combine(
            database.libraryDao().observeAll(),
            database.bookDao().observeAll(),
            database.chapterDao().observeAll(),
            database.historyDao().observeAll(),
        ) { entries, books, chapters, history ->
            val entriesByBook = entries.associateBy { it.bookId }
            val chaptersByBook = chapters.groupBy { it.bookId }
            val historyByBook = history.groupBy { it.bookId }
            books.map { book ->
                val entry = entriesByBook[book.id]
                val bookHistory = historyByBook[book.id].orEmpty()
                val latest = bookHistory.maxByOrNull { it.lastReadAt }
                LibraryBook(
                    book = book,
                    chapters = (chaptersByBook[book.id] ?: emptyList())
                        .sortedWith(
                            compareBy(
                                { it.chapterNumber ?: Double.MAX_VALUE },
                                { it.id },
                            ),
                        ),
                    lastReadAt = latest?.lastReadAt ?: 0L,
                    lastChapterId = latest?.chapterId,
                    lastOpenedAt = entry?.lastOpenedAt ?: 0L,
                    isInLibrary = entry != null,
                    historyChapterIds = bookHistory.map { it.chapterId }.toSet(),
                )
            }.sortedWith(
                compareByDescending<LibraryBook> { maxOf(it.lastReadAt, it.lastOpenedAt) }
                    .thenByDescending { it.book.updatedAt },
            )
        },
        database.downloadQueueDao().observeQueue(),
        database.translationCacheDao().observeFinalChapterIds(),
    ) { books, downloads, translatedChapterIds ->
        val downloadsByBook = downloads.groupBy { it.bookId }
        val translatedIds = translatedChapterIds.toSet()
        books.map { libraryBook ->
            val chapterIds = libraryBook.chapters.map { it.id }.toSet()
            libraryBook.copy(
                translatedChapterIds = translatedIds.intersect(chapterIds),
                downloadStates = downloadsByBook[libraryBook.book.id].orEmpty()
                    .associate { item ->
                        item.chapterId to ChapterDownloadState(
                            status = item.status,
                            progressPercent = when {
                                item.status == DownloadQueueEntity.DownloadStatus.COMPLETED -> 100
                                item.totalItems > 0 ->
                                    (item.progress * 100 / item.totalItems).coerceIn(0, 100)
                                else -> item.progress.coerceIn(0, 100)
                            },
                        )
                    },
            )
        }
    }.distinctUntilChanged()

    val library: Flow<List<LibraryBook>> = books.map { all ->
        all.filter { it.isInLibrary }
    }

    val glossaryGlobal: Flow<List<GlossaryEntryEntity>> =
        database.glossaryDao().observeGlobal()

    val glossaryAll: Flow<List<GlossaryEntryEntity>> =
        database.glossaryDao().observeAll()

    val downloads: Flow<List<DownloadQueueEntity>> =
        database.downloadQueueDao().observeQueue()

    val trackerLinks: Flow<List<TrackerLinkEntity>> =
        database.trackerLinkDao().observeAll()

    val bookReadingStats: Flow<List<BookReadingStatsEntity>> =
        database.bookReadingStatsDao().observeAll()

    val translationCache = TranslationCacheStore(appContext, database)
    val translationLogs = TranslationLogStore(database)
    val backupManager = KagiriBackupManager(database, appContext)
    val downloadControl = DownloadController(appContext, database)
    val storageManager = KagiriStorageManager(appContext, database) { queueIds ->
        queueIds.forEach { id ->
            database.downloadControlDao().getById(id)?.let { item ->
                if (item.status != DownloadQueueEntity.DownloadStatus.COMPLETED &&
                    item.status != DownloadQueueEntity.DownloadStatus.CANCELLED
                ) {
                    downloadControl.cancel(id, deleteFiles = false)
                }
            }
        }
    }

    val chapterUpdates = database.chapterUpdateDao().observeAll()
    val unseenChapterUpdateCount = database.chapterUpdateDao().observeUnseenCount()

    private val _installedSourceIds =
        MutableStateFlow(settingsStore.installedSources.toSet())
    val installedSourceIds: StateFlow<Set<String>> = _installedSourceIds.asStateFlow()

    private val _disabledSourceIds =
        MutableStateFlow(settingsStore.disabledSources.toSet())
    val disabledSourceIds: StateFlow<Set<String>> = _disabledSourceIds.asStateFlow()

    fun setSourceEnabled(id: String, enabled: Boolean) {
        val updated = if (enabled) {
            _disabledSourceIds.value - id
        } else {
            _disabledSourceIds.value + id
        }
        settingsStore.disabledSources = updated
        _disabledSourceIds.value = updated
    }

    fun extensionRepositories(): List<String> =
        settingsStore.extensionRepositories.sorted()

    fun installedSourceVersions(): Map<String, String> =
        settingsStore.installedSourceVersions.mapNotNull { encoded ->
            val separator = encoded.indexOf('=')
            if (separator <= 0) {
                null
            } else {
                encoded.substring(0, separator) to encoded.substring(separator + 1)
            }
        }.toMap()

    fun sourceUpdatesAvailable(catalog: List<SourceCatalogEntry>): List<SourceCatalogEntry> {
        val installedVersions = installedSourceVersions()
        return catalog.filter { entry ->
            val installedVersion = installedVersions[entry.id]
            entry.id in _installedSourceIds.value &&
                !installedVersion.isNullOrBlank() &&
                entry.version.isNotBlank() &&
                entry.version != installedVersion
        }
    }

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
                refreshLocalBook(existing)
                return@withContext Result.success(existing.id)
            }
            val displayName = queryDisplayName(uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: KagiriLocale.tr("Imported book")
            val importsDir = File(appContext.filesDir, "imports").apply { mkdirs() }
            val target = uniqueFile(importsDir, displayName)
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException(KagiriLocale.tr("Could not open the selected file"))
            input.use { stream ->
                target.outputStream().use { output -> stream.copyTo(output) }
            }
            val metadata = runCatching { ImportMetadataParser.parse(target) }
                .getOrElse { ImportMetadataParser.parseFileName(displayName) }
            val now = System.currentTimeMillis()
            val bookId = database.bookDao().upsert(
                BookEntity(
                    sourceId = "local",
                    externalId = externalId,
                    title = metadata.title.ifBlank { displayName },
                    author = metadata.author,
                    status = "LOCAL",
                    mediaType = if (ImportMetadataParser.isNovelKind(metadata.kind)) {
                        "NOVEL"
                    } else {
                        "MANGA"
                    },
                    url = target.absolutePath,
                    updatedAt = now,
                ),
            )
            val book = database.bookDao().getById(bookId)
                ?: throw IOException(KagiriLocale.tr("Imported book could not be saved"))
            refreshLocalBook(book)
            Result.success(bookId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordChapterOpened(bookId: Long, chapterId: Long) {
        val now = System.currentTimeMillis()
        val existing = database.historyDao().getByChapter(chapterId)
        database.historyDao().upsert(
            HistoryEntity(
                id = existing?.id ?: 0L,
                bookId = bookId,
                chapterId = chapterId,
                lastReadAt = now,
                pageIndex = existing?.pageIndex ?: 0,
                scrollPosition = existing?.scrollPosition ?: 0,
            ),
        )
        database.libraryDao().getByBookId(bookId)?.let { entry ->
            database.libraryDao().upsert(entry.copy(lastOpenedAt = now))
        }
    }

    suspend fun recordChapterProgress(
        bookId: Long,
        chapterId: Long,
        position: Int,
        total: Int,
        completed: Boolean,
    ): Boolean {
        if (bookId == 0L || chapterId == 0L || total <= 0) return false
        val chapter = database.chapterDao().getById(chapterId) ?: return false
        if (chapter.bookId != bookId) return false
        val safeTotal = total.coerceAtLeast(1)
        val safePosition = position.coerceIn(0, safeTotal)
        val existing = database.historyDao().getByChapter(chapterId)
        val completedNow = completed || isChapterComplete(safePosition, safeTotal)
        val repairWrongAutoRead = chapter.isRead && !chapter.isReadManually &&
            !completedNow && safePosition < safeTotal &&
            (existing == null || existing.scrollPosition < 100)
        val nowRead = chapter.isReadManually || completedNow ||
            (chapter.isRead && !repairWrongAutoRead)
        val furthest = when {
            completedNow -> safeTotal
            repairWrongAutoRead && chapter.lastPageRead >= safeTotal -> safePosition
            chapter.totalPages == safeTotal ->
                maxOf(chapter.lastPageRead, safePosition)
            else -> safePosition
        }.coerceIn(0, if (nowRead) safeTotal else (safeTotal - 1).coerceAtLeast(0))
        val now = System.currentTimeMillis()
        database.chapterDao().updateReadingProgress(
            chapterId = chapterId,
            lastPageRead = furthest,
            totalPages = safeTotal,
            isRead = nowRead,
            isReadManually = chapter.isReadManually && nowRead,
            updatedAt = now,
        )
        database.historyDao().upsert(
            HistoryEntity(
                id = existing?.id ?: 0L,
                bookId = bookId,
                chapterId = chapterId,
                lastReadAt = now,
                pageIndex = (safePosition - 1).coerceAtLeast(0),
                scrollPosition = chapterProgressPercent(safePosition, safeTotal),
            ),
        )
        database.libraryDao().getByBookId(bookId)?.let { entry ->
            database.libraryDao().upsert(entry.copy(lastOpenedAt = now))
        }
        val newlyRead = nowRead && !chapter.isRead
        if (newlyRead) {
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
        return newlyRead
    }

    suspend fun addReadingMinutes(minutes: Int, bookId: Long? = null) {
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
        if (bookId != null && bookId != 0L) {
            val stats = database.bookReadingStatsDao().get(bookId)
            database.bookReadingStatsDao().upsert(
                BookReadingStatsEntity(
                    bookId = bookId,
                    totalMinutes = (stats?.totalMinutes ?: 0) + minutes,
                    sessions = (stats?.sessions ?: 0) + 1,
                    lastReadAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun trackerUsername(tracker: TrackerId): String? =
        TrackerAuthStore(appContext).session(tracker)
            ?.let { session -> session.username.ifBlank { tracker.displayName } }

    suspend fun searchTracker(
        tracker: TrackerId,
        query: String,
    ): Result<List<TrackerSearchResult>> = withContext(Dispatchers.IO) {
        TrackerSyncClient(TrackerAuthStore(appContext)).searchBlocking(tracker, query)
    }

    suspend fun linkTracker(
        bookId: Long,
        result: TrackerSearchResult,
        chaptersRead: Int?,
        status: TrackerListStatus?,
        score: Double?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val link = TrackerLinkEntity(
            bookId = bookId,
            tracker = result.tracker.slug,
            remoteId = result.remoteId,
            remoteTitle = result.title,
            remoteIdText = result.effectiveRemoteIdText,
            status = status?.name,
            score = score,
            chaptersRead = chaptersRead,
            lastSyncedAt = 0L,
            updatedAt = now,
        )
        database.trackerLinkDao().upsert(link)
        val pushed = TrackerSyncClient(TrackerAuthStore(appContext)).pushProgressBlocking(
            TrackerProgressUpdate(
                tracker = result.tracker,
                remoteId = result.remoteId,
                remoteIdText = result.effectiveRemoteIdText,
                chaptersRead = chaptersRead,
                status = status,
                score = score,
            ),
        )
        if (pushed.isSuccess) {
            database.trackerLinkDao().upsert(
                link.copy(lastSyncedAt = System.currentTimeMillis()),
            )
        }
        pushed.mapCatching { }
            .recoverCatching { error ->
                throw IOException(
                    KagiriLocale.tr("Linked to %s, but sync failed: %s").format(
                        result.tracker.displayName,
                        error.message ?: KagiriLocale.tr("unknown error"),
                    ),
                    error,
                )
            }
    }

    suspend fun syncTrackerLink(
        bookId: Long,
        tracker: TrackerId,
        chaptersRead: Int?,
        status: TrackerListStatus?,
        score: Double?,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val link = database.trackerLinkDao().get(bookId, tracker.slug)
            ?: return@withContext Result.failure(
                IOException(KagiriLocale.tr("This book is not linked to %s yet.").format(tracker.displayName)),
            )
        val pushed = TrackerSyncClient(TrackerAuthStore(appContext)).pushProgressBlocking(
            TrackerProgressUpdate(
                tracker = tracker,
                remoteId = link.remoteId,
                remoteIdText = link.remoteIdText.ifBlank { link.remoteId.toString() },
                chaptersRead = chaptersRead,
                status = status,
                score = score,
            ),
        )
        if (pushed.isSuccess) {
            val now = System.currentTimeMillis()
            database.trackerLinkDao().upsert(
                link.copy(
                    status = status?.name ?: link.status,
                    score = score ?: link.score,
                    chaptersRead = chaptersRead ?: link.chaptersRead,
                    lastSyncedAt = now,
                    updatedAt = now,
                ),
            )
        }
        pushed
    }

    suspend fun unlinkTracker(
        bookId: Long,
        tracker: TrackerId,
        removeRemote: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val link = database.trackerLinkDao().get(bookId, tracker.slug)
            ?: return@withContext Result.success(Unit)
        val remote = if (removeRemote && tracker.supportsLinking) {
            TrackerSyncClient(TrackerAuthStore(appContext))
                .removeRemoteBlocking(
                    tracker,
                    link.remoteId,
                    link.remoteIdText.ifBlank { link.remoteId.toString() },
                )
        } else {
            Result.success(Unit)
        }
        database.trackerLinkDao().delete(bookId, tracker.slug)
        remote.recoverCatching { error ->
            throw IOException(
                KagiriLocale.tr("Unlinked in Kagiri, but removing it from %s failed: %s").format(
                    tracker.displayName,
                    error.message ?: KagiriLocale.tr("unknown error"),
                ),
                error,
            )
        }
    }

    suspend fun autoSyncTrackers(
        bookId: Long,
        trigger: String,
        chaptersReadOverride: Int? = null,
    ) {
        val mode = settingsStore.trackerSyncMode
        if (!TrackerSyncModes.allows(mode, trigger)) return
        val links = database.trackerLinkDao().getForBook(bookId)
        if (links.isEmpty()) return
        val chapters = database.chapterDao().getByBookId(bookId)
        val readChapters = chapters.filter { it.isRead }
        val furthestRead = readChapters
            .mapNotNull { it.chapterNumber }
            .maxOrNull()
            ?.let { floor(it).toInt() }
            ?: readChapters.size.takeIf { it > 0 }
        val chaptersRead = maxOf(furthestRead ?: 0, chaptersReadOverride ?: 0)
            .takeIf { it > 0 } ?: return
        val allRead = chapters.isNotEmpty() && chapters.all { it.isRead }
        for (link in links) {
            val tracker = TrackerId.fromSlug(link.tracker) ?: continue
            if (!tracker.supportsLinking) continue
            if ((link.chaptersRead ?: 0) >= chaptersRead && !allRead) continue
            val status = when {
                allRead -> TrackerListStatus.COMPLETED
                else -> TrackerListStatus.fromName(link.status)
                    ?: TrackerListStatus.READING
            }
            if ((link.chaptersRead ?: 0) >= chaptersRead &&
                link.status == status.name
            ) {
                continue
            }
            syncTrackerLink(
                bookId = bookId,
                tracker = tracker,
                chaptersRead = chaptersRead,
                status = status,
                score = link.score,
            )
        }
    }

    suspend fun upsertGlossary(entry: GlossaryEntryEntity): Long {
        val now = System.currentTimeMillis()
        return database.glossaryDao().upsert(
            entry.copy(
                sourceLang = normalizeGlossaryLanguageCode(entry.sourceLang, "auto"),
                targetLang = normalizeGlossaryLanguageCode(entry.targetLang, "id")
                    .takeUnless { it == "auto" } ?: "id",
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
            ?: KagiriLocale.tr("Chapter")
        DownloadNotifier.notifyQueued(appContext, title)
    }

    suspend fun processDownloadQueue(catalog: List<SourceCatalogEntry>) {
        val pending = database.downloadQueueDao()
            .getByStatus(DownloadQueueEntity.DownloadStatus.PENDING)
        for (item in pending) {
            if (downloadControl.isPausedOrCancelled(item.id)) continue
            val book = database.bookDao().getById(item.bookId) ?: continue
            val chapter = database.chapterDao().getById(item.chapterId) ?: continue
            val entry = catalog.firstOrNull { it.id == book.sourceId }
            val title = "${book.title} - ${chapter.title}"
            if (entry == null) {
                markDownloadFailed(item, title, KagiriLocale.tr("Source is not installed"))
                continue
            }
            database.downloadControlDao().updateState(
                id = item.id,
                status = DownloadQueueEntity.DownloadStatus.DOWNLOADING,
                progress = item.progress,
                errorMessage = null,
                retryCount = item.retryCount,
                updatedAt = System.currentTimeMillis(),
            )
            try {
                val content = loadChapterContent(entry, chapter.url).getOrThrow()
                val dir = File(
                    appContext.filesDir,
                    "downloads/${book.id}/${chapter.id}",
                ).apply { mkdirs() }
                when (content) {
                    is ChapterContent.MangaPages -> {
                        content.pages.forEachIndexed { index, page ->
                            if (downloadControl.isPausedOrCancelled(item.id)) {
                                throw DownloadInterruptedException()
                            }
                            val extension = page.imageUrl
                                .substringBefore('?')
                                .substringAfterLast('.', "jpg")
                                .takeIf { it.length in 2..5 } ?: "jpg"
                            val target = File(
                                dir,
                                "page-%03d.%s".format(index + 1, extension),
                            )
                            if (!target.exists() || target.length() == 0L) {
                                applyDownloadDelay()
                                target.writeBytes(httpGetBytes(page.imageUrl, viaImageLane = true))
                            }
                            val percent = if (content.pages.isEmpty()) {
                                100
                            } else {
                                (index + 1) * 100 / content.pages.size
                            }
                            if (downloadControl.isPausedOrCancelled(item.id)) {
                                throw DownloadInterruptedException()
                            }
                            database.downloadControlDao().updateProgressIfDownloading(
                                item.id,
                                percent,
                                System.currentTimeMillis(),
                            )
                            DownloadNotifier.notifyProgress(appContext, title, percent)
                        }
                    }
                    is ChapterContent.NovelHtml -> {
                        if (downloadControl.isPausedOrCancelled(item.id)) {
                            throw DownloadInterruptedException()
                        }
                        File(dir, "chapter.html").writeText(content.html)
                    }
                }
                if (downloadControl.isPausedOrCancelled(item.id)) continue
                database.chapterDao().markDownloaded(
                    chapter.id,
                    true,
                    System.currentTimeMillis(),
                )
                database.downloadControlDao().updateState(
                    id = item.id,
                    status = DownloadQueueEntity.DownloadStatus.COMPLETED,
                    progress = 100,
                    errorMessage = null,
                    retryCount = item.retryCount,
                    updatedAt = System.currentTimeMillis(),
                )
                DownloadNotifier.notifyComplete(appContext, title)
            } catch (e: DownloadInterruptedException) {
                continue
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                markDownloadFailed(item, title, e.message ?: KagiriLocale.tr("Download failed"))
            }
        }
    }

    private suspend fun markDownloadFailed(
        item: DownloadQueueEntity,
        title: String,
        reason: String,
    ) {
        val attempts = item.retryCount + 1
        val requeue = settingsStore.autoRetry && attempts < MAX_DOWNLOAD_ATTEMPTS
        database.downloadControlDao().updateState(
            id = item.id,
            status = if (requeue) {
                DownloadQueueEntity.DownloadStatus.PENDING
            } else {
                DownloadQueueEntity.DownloadStatus.FAILED
            },
            progress = if (requeue) item.progress else 0,
            errorMessage = reason,
            retryCount = attempts,
            updatedAt = System.currentTimeMillis(),
        )
        if (!requeue) DownloadNotifier.notifyFailed(appContext, title, reason)
    }

    private class DownloadInterruptedException : Exception()


    suspend fun removeDownload(id: Long) {
        database.downloadQueueDao().remove(id)
    }

    suspend fun deleteChapterDownloads(bookId: Long, chapterIds: List<Long>): Int {
        val ids = chapterIds.filter { it != 0L }.distinct()
        if (bookId == 0L || ids.isEmpty()) return 0
        ids.forEach { chapterId ->
            database.downloadControlDao().getByChapterId(chapterId)?.let { item ->
                if (item.status != DownloadQueueEntity.DownloadStatus.COMPLETED &&
                    item.status != DownloadQueueEntity.DownloadStatus.CANCELLED
                ) {
                    downloadControl.cancel(item.id, deleteFiles = false)
                }
            }
            File(appContext.filesDir, "downloads/$bookId/$chapterId")
                .deleteRecursively()
            database.chapterDao().markDownloaded(
                chapterId,
                false,
                System.currentTimeMillis(),
            )
        }
        database.downloadControlDao().deleteByChapterIds(ids)
        return ids.size
    }

    suspend fun deleteChapterTranslations(bookId: Long, chapterIds: List<Long>): Int =
        translationCache.deleteForChapters(
            bookId,
            chapterIds.filter { it != 0L }.distinct(),
        )

    suspend fun clearCompletedDownloads() {
        database.downloadQueueDao()
            .clearByStatus(DownloadQueueEntity.DownloadStatus.COMPLETED)
    }

    suspend fun fetchSourceCatalog(): Result<List<SourceCatalogEntry>> {
        return try {
            applyDownloadDelay()
            val entries = mutableListOf<SourceCatalogEntry>()
            entries += sideloadedCatalogEntries()
            var firstError: Exception? = null
            var anySuccess = entries.isNotEmpty()
            val indexes = listOf("id", "en", "jp", "ar", "ko", "es", "fr", "zh", "ru").map { language ->
                "https://raw.githubusercontent.com/ranarth/kagiri-sources/main/sources/$language/index.yaml" to language
            } + extensionRepositories().map { repository -> repositoryIndexUrl(repository) to "" }
            for ((indexUrl, language) in indexes) {
                try {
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
                Result.failure(firstError ?: IOException(KagiriLocale.tr("Source catalog could not be loaded")))
            } else {
                val catalog = entries.distinctBy { it.id }
                // Icons of sources that are not installed yet still need a
                // lane, or hotlink/Cloudflare-protected icon hosts refuse
                // the bare request and the row keeps its letter fallback.
                catalog.forEach { entry ->
                    if (entry.icon.isNotBlank()) {
                        registerImageLane(entry, entry.icon, listOf(entry.icon))
                    }
                }
                Result.success(catalog)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun installSource(entry: SourceCatalogEntry): Result<Unit> {
        return try {
            if (entry.url.isBlank()) throw IOException(KagiriLocale.tr("Source %s has no download URL").format(entry.id))
            applyDownloadDelay()
            val bytes = httpGetBytes(entry.url)
            if (bytes.isEmpty()) throw IOException(KagiriLocale.tr("Downloaded source %s is empty").format(entry.id))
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
            synchronized(luaRuntimes) { luaRuntimes.remove(entry.id) }
            recordInstalledSourceVersion(entry.id, entry.version)
            setSourceEnabled(entry.id, true)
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
        synchronized(luaRuntimes) { luaRuntimes.remove(id) }
        settingsStore.installedSourceVersions = settingsStore.installedSourceVersions
            .filterNot { it.substringBefore('=') == id }
            .toSet()
        settingsStore.sideloadedSourceEntries = settingsStore.sideloadedSourceEntries
            .filterNot { decodeSideloadedEntry(it)?.id == id }
            .toSet()
        setSourceEnabled(id, true)
        updateInstalledSources(_installedSourceIds.value - id)
    }

    fun addExtensionRepository(url: String): Result<String> {
        val normalized = url.trim().trimEnd('/')
        if (!normalized.startsWith("https://") && !normalized.startsWith("http://")) {
            return Result.failure(IOException(KagiriLocale.tr("Repository URL must start with https://")))
        }
        settingsStore.extensionRepositories =
            settingsStore.extensionRepositories + normalized
        return Result.success(normalized)
    }

    fun removeExtensionRepository(url: String) {
        settingsStore.extensionRepositories =
            settingsStore.extensionRepositories - url.trim().trimEnd('/')
    }

    suspend fun sideloadSource(uri: Uri): Result<SourceCatalogEntry> =
        withContext(Dispatchers.IO) {
            try {
                val displayName = queryDisplayName(uri)
                    ?: uri.lastPathSegment?.substringAfterLast('/')
                    ?: throw IOException(KagiriLocale.tr("Could not read the selected file name"))
                if (!displayName.endsWith(".lua", ignoreCase = true)) {
                    throw IOException(KagiriLocale.tr("Select a .lua source plugin file"))
                }
                val bytes = appContext.contentResolver.openInputStream(uri)?.use {
                    it.readBytes()
                } ?: throw IOException(KagiriLocale.tr("Could not open the selected file"))
                if (bytes.isEmpty()) throw IOException(KagiriLocale.tr("The selected .lua file is empty"))
                if (bytes.size > MAX_SIDELOAD_BYTES) {
                    throw IOException(KagiriLocale.tr("The selected .lua file is too large"))
                }
                val script = bytes.toString(Charsets.UTF_8)
                val fallbackId = displayName.substringBeforeLast('.')
                val entry = parseLuaSourceInfo(script, fallbackId)
                val dir = File(appContext.filesDir, "sources").apply { mkdirs() }
                val target = File(dir, "${safeSourceFileName(entry.id)}.lua")
                val temp = File(dir, "${safeSourceFileName(entry.id)}.lua.tmp")
                temp.writeBytes(bytes)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                synchronized(luaRuntimes) { luaRuntimes.remove(entry.id) }
                settingsStore.sideloadedSourceEntries =
                    settingsStore.sideloadedSourceEntries
                        .filterNot { decodeSideloadedEntry(it)?.id == entry.id }
                        .toSet() + encodeSideloadedEntry(entry)
                recordInstalledSourceVersion(entry.id, entry.version)
                updateInstalledSources(_installedSourceIds.value + entry.id)
                Result.success(entry)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun repositoryIndexUrl(repository: String): String =
        if (repository.endsWith(".yaml", ignoreCase = true) ||
            repository.endsWith(".yml", ignoreCase = true)
        ) {
            repository
        } else {
            "$repository/index.yaml"
        }

    private fun recordInstalledSourceVersion(id: String, version: String) {
        val kept = settingsStore.installedSourceVersions
            .filterNot { it.substringBefore('=') == id }
        settingsStore.installedSourceVersions = if (version.isBlank()) {
            kept.toSet()
        } else {
            kept.toSet() + "$id=$version"
        }
    }

    private fun sideloadedCatalogEntries(): List<SourceCatalogEntry> =
        settingsStore.sideloadedSourceEntries
            .mapNotNull { decodeSideloadedEntry(it) }
            .filter { entry ->
                entry.id in _installedSourceIds.value &&
                    File(
                        appContext.filesDir,
                        "sources/${safeSourceFileName(entry.id)}.lua",
                    ).isFile
            }
            .sortedBy { it.name.lowercase() }

    private fun encodeSideloadedEntry(entry: SourceCatalogEntry): String =
        listOf(
            entry.id,
            entry.name,
            entry.language,
            entry.version,
            entry.contentType,
            entry.icon,
        ).joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') }

    private fun decodeSideloadedEntry(encoded: String): SourceCatalogEntry? {
        val fields = encoded.split('\t')
        if (fields.size < 5 || fields[0].isBlank()) return null
        return SourceCatalogEntry(
            id = fields[0],
            name = fields[1].ifBlank { fields[0] },
            language = fields[2],
            version = fields[3],
            url = "",
            icon = fields.getOrNull(5).orEmpty(),
            contentType = fields[4],
        )
    }

    private fun parseLuaSourceInfo(script: String, fallbackId: String): SourceCatalogEntry {
        fun field(name: String): String? =
            Regex("\\b" + name + "\\s*=\\s*[\"']([^\"']*)[\"']")
                .find(script)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
        val mediaTypes = Regex("media_types\\s*=\\s*\\{([^}]*)}")
            .find(script)?.groupValues?.get(1).orEmpty()
        val id = field("id") ?: fallbackId
        return SourceCatalogEntry(
            id = id,
            name = field("name") ?: id,
            language = field("lang") ?: field("language") ?: "",
            version = field("version") ?: "",
            url = "",
            icon = field("icon") ?: field("icon_url") ?: "",
            contentType = if (mediaTypes.contains("NOVEL", ignoreCase = true)) {
                "novel"
            } else {
                "manga"
            },
        )
    }

    private val luaRuntimes = mutableMapOf<String, LuaSourceRuntime>()

    private fun luaRuntime(entry: SourceCatalogEntry): LuaSourceRuntime {
        val file = File(appContext.filesDir, "sources/${safeSourceFileName(entry.id)}.lua")
        if (!file.exists()) {
            throw IllegalStateException(KagiriLocale.tr("Source %s is not installed").format(entry.name))
        }
        return synchronized(luaRuntimes) {
            luaRuntimes.getOrPut(entry.id) {
                LuaSourceRuntime(
                    scriptFile = file,
                    clientProvider = { KagiriHttpClient.fromSettings(settingsStore) },
                    cloudflareBypassProvider = { settingsStore.cloudflareBypass },
                    linkAddressProvider = { settingsStore.sourceLinkOverride(entry.id) },
                    fallbackInfo = SourceInfo(
                        id = entry.id,
                        name = entry.name,
                        lang = entry.language,
                        baseUrl = "",
                        version = entry.version,
                        mediaTypes = setOf(
                            if (entry.contentType.contains("novel", ignoreCase = true)) {
                                MediaType.LIGHT_NOVEL
                            } else {
                                MediaType.MANGA
                            },
                        ),
                    ),
                )
            }
        }
    }

    private fun registerImageLane(
        entry: SourceCatalogEntry,
        refererHint: String?,
        urls: Iterable<String?>,
    ) {
        KagiriImageLane.init(appContext)
        KagiriImageLane.register(entry.id, refererHint, urls)
    }

    private suspend fun backfillCovers(
        entry: SourceCatalogEntry,
        result: PagedResult<SourceBook>,
    ): PagedResult<SourceBook> {
        registerImageLane(
            entry,
            result.items.firstOrNull()?.url,
            result.items.flatMap { listOf(it.coverUrl, it.url) },
        )
        if (!settingsStore.coverBackfill) return result
        if (result.items.none { it.coverUrl.isNullOrBlank() }) return result
        val runtime = luaRuntime(entry)
        val items = mapWithParallelLimit(result.items, 4) { book ->
            if (!book.coverUrl.isNullOrBlank()) {
                book
            } else {
                val detail = runCatching { runtime.getBookDetail(book.url) }.getOrNull()
                val cover = detail?.coverUrl?.takeIf { it.isNotBlank() }
                if (cover == null) book else book.copy(coverUrl = cover)
            }
        }
        registerImageLane(
            entry,
            items.firstOrNull()?.url,
            items.flatMap { listOf(it.coverUrl, it.url) },
        )
        return result.copy(items = items)
    }

    private fun sourceScript(entry: SourceCatalogEntry): String =
        File(appContext.filesDir, "sources/${safeSourceFileName(entry.id)}.lua")
            .takeIf { it.isFile }?.readText(Charsets.UTF_8).orEmpty()

    /** Edited link address plus the plugin default, for Manage Extensions. */
    suspend fun sourceLinkAddress(entry: SourceCatalogEntry): SourceLinkAddress =
        withContext(Dispatchers.IO) {
            val default = pluginDefaultLinkAddress(sourceScript(entry))
            val override = settingsStore.sourceLinkOverride(entry.id)
            SourceLinkAddress(
                current = override ?: default,
                default = default,
                overridden = override != null,
            )
        }

    /**
     * Save an edited link address; blank or the plugin default clears the
     * override. The runtime is dropped so the next request uses it.
     */
    suspend fun setSourceLinkAddress(
        entry: SourceCatalogEntry,
        rawAddress: String?,
    ): Result<SourceLinkAddress> = withContext(Dispatchers.IO) {
        try {
            val default = pluginDefaultLinkAddress(sourceScript(entry))
            val normalized = rawAddress?.trim()?.takeIf { it.isNotEmpty() }?.let {
                normalizeSourceLinkAddress(it)
                    ?: throw IOException(
                        KagiriLocale.tr(
                            "That does not look like a valid link address. Use https://example.com",
                        ),
                    )
            }
            settingsStore.setSourceLinkOverride(
                entry.id,
                normalized?.takeIf { it != default },
            )
            synchronized(luaRuntimes) { luaRuntimes.remove(entry.id) }
            Result.success(sourceLinkAddress(entry))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Point a stored source address at the edited link address, if any. */
    fun rewriteSourceWebUrl(sourceId: String?, url: String): String {
        val id = sourceId?.takeIf { it.isNotBlank() && it != "local" } ?: return url
        val override = settingsStore.sourceLinkOverride(id) ?: return url
        val script = runCatching {
            File(appContext.filesDir, "sources/${safeSourceFileName(id)}.lua")
                .takeIf { it.isFile }?.readText(Charsets.UTF_8).orEmpty()
        }.getOrDefault("")
        return rewriteUrlToLinkAddress(url, pluginHostsFromScript(script), override)
    }

    suspend fun sourceFilters(
        entry: SourceCatalogEntry,
    ): Result<SourceCatalogFilters> = runCatching {
        luaRuntime(entry).catalogFilters()
    }.recoverCatching { error ->
        if (error is CancellationException) throw error
        throw IOException(error.message ?: KagiriLocale.tr("Could not load filters"), error)
    }

    suspend fun browseSource(
        entry: SourceCatalogEntry,
        page: Int = 1,
        filters: SourceFilterSelection = emptyMap(),
    ): Result<PagedResult<SourceBook>> = runCatching {
        applyDownloadDelay()
        backfillCovers(entry, luaRuntime(entry).popular(page, filters))
    }.recoverCatching { error ->
        if (error is CancellationException) throw error
        throw IOException(error.message ?: KagiriLocale.tr("Could not browse %s").format(entry.name), error)
    }

    suspend fun searchSource(
        entry: SourceCatalogEntry,
        query: String,
        page: Int = 1,
        filters: SourceFilterSelection = emptyMap(),
    ): Result<PagedResult<SourceBook>> = runCatching {
        applyDownloadDelay()
        backfillCovers(entry, luaRuntime(entry).search(query, page, filters))
    }.recoverCatching { error ->
        if (error is CancellationException) throw error
        throw IOException(error.message ?: KagiriLocale.tr("Search failed on %s").format(entry.name), error)
    }

    suspend fun seedSourceBook(
        entry: SourceCatalogEntry,
        book: SourceBook,
    ): Result<Long> = try {
        registerImageLane(entry, book.url, listOf(book.coverUrl, book.url))
        val now = System.currentTimeMillis()
        val existing = database.bookDao().getBySourceKey(entry.id, book.url)
        val mergedSeed = mergeSourceBookEntity(existing, entry, book, detail = null, now = now)
        val bookId = if (existing != null &&
            mergedSeed.copy(updatedAt = existing.updatedAt) == existing
        ) {
            existing.id
        } else {
            database.bookDao().upsert(mergedSeed)
        }
        val savedId = if (bookId > 0L) bookId else existing?.id
            ?: throw IOException(KagiriLocale.tr("Book could not be saved"))
        Result.success(savedId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IOException(e.message ?: KagiriLocale.tr("Could not open book"), e))
    }

    suspend fun refreshSourceBook(
        entry: SourceCatalogEntry,
        book: SourceBook,
        prefetchedDetail: SourceBook? = null,
        fetchChapters: Boolean = true,
    ): Result<Long> = try {
        applyDownloadDelay()
        val runtime = luaRuntime(entry)
        val detail = prefetchedDetail
            ?: runCatching { runtime.getBookDetail(book.url) }.getOrNull()
        registerImageLane(
            entry,
            book.url,
            listOf(book.coverUrl, detail?.coverUrl, book.url),
        )
        val chapters = if (fetchChapters) runtime.getChapters(book.url) else emptyList()
        val now = System.currentTimeMillis()
        val existing = database.bookDao().getBySourceKey(entry.id, book.url)
        val merged = mergeSourceBookEntity(existing, entry, book, detail, now)
        val bookId = if (existing != null &&
            merged.copy(updatedAt = existing.updatedAt) == existing
        ) {
            existing.id
        } else {
            database.bookDao().upsert(merged)
        }
        val savedId = if (bookId > 0L) bookId else existing?.id
            ?: throw IOException(KagiriLocale.tr("Book could not be saved"))
        val existingChapters = database.chapterDao().getByBookId(savedId)
            .associateBy { it.externalId }
        if (chapters.isNotEmpty()) {
            val chapterEntities = chapters.map { chapter ->
                    val old = existingChapters[chapter.url]
                    ChapterEntity(
                        id = old?.id ?: 0L,
                        bookId = savedId,
                        externalId = chapter.url,
                        title = chapter.title,
                        chapterNumber = chapter.number,
                        volume = chapter.volume,
                        releaseDate = chapter.releaseDate,
                        author = chapter.author,
                        url = chapter.url,
                        isRead = old?.isRead ?: false,
                        isReadManually = old?.isReadManually ?: false,
                        lastPageRead = old?.lastPageRead ?: 0,
                        totalPages = old?.totalPages ?: 0,
                        isDownloaded = old?.isDownloaded ?: false,
                        sizeBytes = old?.sizeBytes,
                        updatedAt = now,
                    )
            }
            val changedChapters = chapterEntities.filter { entity ->
                val old = existingChapters[entity.externalId]
                old == null || entity.copy(updatedAt = old.updatedAt) != old
            }
            if (changedChapters.isNotEmpty()) {
                database.chapterDao().upsertAll(changedChapters)
            }
        }
        Result.success(savedId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IOException(e.message ?: KagiriLocale.tr("Could not open book"), e))
    }

    suspend fun openSourceBook(
        entry: SourceCatalogEntry,
        book: SourceBook,
    ): Result<Long> = refreshSourceBook(entry, book)

    /**
     * Book Detail source pill: the book's own web page, resolved against
     * the plugin's declared hosts when the stored address is relative.
     * Null means there is no honest web page to open.
     */
    suspend fun sourceBookWebUrl(
        entry: SourceCatalogEntry?,
        rawUrl: String,
    ): String? {
        val script = if (entry == null) {
            ""
        } else {
            withContext(Dispatchers.IO) { sourceScript(entry) }
        }
        val resolved = resolveSourceBookWebUrl(rawUrl)
            ?: resolveSourceBookWebUrl(rawUrl, script)
            ?: return null
        return if (entry == null) {
            resolved
        } else {
            rewriteUrlToLinkAddress(
                resolved,
                pluginHostsFromScript(script),
                settingsStore.sourceLinkOverride(entry.id),
            )
        }
    }

    /**
     * Finder > Add by link preflight: the whole list is checked before any
     * write. Invalid links and hosts no installed source serves block every
     * add; a source/network failure is temporary and does not block.
     */
    suspend fun checkAddByLinks(
        input: String,
        installedCatalog: List<SourceCatalogEntry>,
    ): List<AddByLinkCheck> = parseAddByLinkInput(input).map { raw ->
        resolveAddByLink(raw, installedCatalog)
    }

    private suspend fun resolveAddByLink(
        rawUrl: String,
        installedCatalog: List<SourceCatalogEntry>,
    ): AddByLinkCheck {
        val address = normalizeAddByLinkUrl(rawUrl)
            ?: return AddByLinkCheck(
                url = rawUrl,
                status = AddByLinkStatus.BLOCKING,
                message = KagiriLocale.tr("That does not look like a valid book link."),
            )
        val entry = withContext(Dispatchers.IO) {
            installedCatalog
                .map { candidate ->
                    val script = File(
                        appContext.filesDir,
                        "sources/${safeSourceFileName(candidate.id)}.lua",
                    ).takeIf { it.isFile }?.readText(Charsets.UTF_8).orEmpty()
                    val hosts = pluginHostsFromScript(script) +
                        listOfNotNull(
                            settingsStore.sourceLinkOverride(candidate.id)
                                ?.let { runCatching { java.net.URI(it).host }.getOrNull() },
                        )
                    val score = hosts
                        .maxOfOrNull { host -> addByLinkHostScore(address.host, host) }
                        ?: 0
                    candidate to score
                }
                .filter { it.second > 0 }
                .maxByOrNull { it.second }
                ?.first
        } ?: return AddByLinkCheck(
            url = address.url,
            status = AddByLinkStatus.BLOCKING,
            message = KagiriLocale.tr(
                "No installed source matches %s. Install its source in Manage Extensions first.",
            ).format(address.host),
        )
        return try {
            applyDownloadDelay()
            val detail = luaRuntime(entry).getBookDetail(address.url)
            if (detail.title.isBlank()) {
                AddByLinkCheck(
                    url = address.url,
                    status = AddByLinkStatus.TEMPORARY,
                    entry = entry,
                    message = KagiriLocale.tr("%s did not return a book for that link.")
                        .format(entry.name),
                )
            } else {
                val book = detail.copy(url = detail.url.ifBlank { address.url })
                registerImageLane(entry, book.url, listOf(book.coverUrl, book.url))
                AddByLinkCheck(address.url, AddByLinkStatus.READY, entry, book)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AddByLinkCheck(
                url = address.url,
                status = AddByLinkStatus.TEMPORARY,
                entry = entry,
                message = e.message ?: KagiriLocale.tr("Could not add that link."),
            )
        }
    }

    /**
     * Best-effort sequential add of a preflighted list. Ready links reuse the
     * detail fetched during preflight (no second fetch); temporary links are
     * resolved once more. Membership is written before the chapter refresh,
     * and a chapter failure never undoes the add. Returns how many were added.
     */
    suspend fun addCheckedLinks(
        checks: List<AddByLinkCheck>,
        installedCatalog: List<SourceCatalogEntry>,
    ): Int {
        var added = 0
        for (check in checks) {
            if (!check.canAdd) continue
            val resolved = if (check.status == AddByLinkStatus.READY) {
                check
            } else {
                resolveAddByLink(check.url, installedCatalog)
            }
            val entry = resolved.entry ?: continue
            val book = resolved.book ?: continue
            val bookId = refreshSourceBook(
                entry,
                book,
                prefetchedDetail = book,
                fetchChapters = false,
            ).getOrNull() ?: continue
            addToLibrary(bookId)
            added++
            // Chapter list fills the Library card; best-effort like Yomika.
            refreshSourceBook(entry, book, prefetchedDetail = book)
        }
        return added
    }

    suspend fun loadChapterContent(
        entry: SourceCatalogEntry,
        chapterUrl: String,
    ): Result<ChapterContent> = runCatching {
        applyDownloadDelay()
        val content = luaRuntime(entry).getChapterContent(chapterUrl)
        when (content) {
            is ChapterContent.MangaPages -> {
                registerImageLane(
                    entry,
                    chapterUrl,
                    content.pages.map { it.imageUrl },
                )
                content.pages.forEach { page ->
                    KagiriImageLane.registerHeaders(page.imageUrl, page.headers)
                }
            }
            is ChapterContent.NovelHtml -> registerImageLane(
                entry,
                chapterUrl,
                Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .findAll(content.html).map { it.groupValues[1] }.toList(),
            )
        }
        content
    }.recoverCatching { error ->
        if (error is CancellationException) throw error
        throw IOException(error.message ?: KagiriLocale.tr("Could not load chapter"), error)
    }

    suspend fun fetchSourceChapters(
        entry: SourceCatalogEntry,
        bookUrl: String,
    ): Result<List<SourceChapter>> = runCatching {
        applyDownloadDelay()
        luaRuntime(entry).getChapters(bookUrl)
    }.recoverCatching { error ->
        if (error is CancellationException) throw error
        throw IOException(error.message ?: KagiriLocale.tr("Could not load chapters from %s").format(entry.name), error)
    }

    suspend fun addToLibrary(bookId: Long) {
        if (bookId == 0L) return
        val now = System.currentTimeMillis()
        val existing = database.libraryDao().getByBookId(bookId)
        if (existing == null) {
            database.libraryDao().upsert(
                LibraryEntryEntity(bookId = bookId, addedAt = now, lastOpenedAt = now),
            )
        }
    }

    suspend fun removeFromLibrary(bookId: Long) {
        val book = database.bookDao().getById(bookId)
        if (book?.sourceId == "local") {
            database.bookDao().delete(book)
        } else {
            database.libraryDao().remove(bookId)
        }
    }

    fun observeShelves() = database.libraryDao().observeShelves()

    suspend fun moveBooksToShelf(bookIds: List<Long>, shelf: String) {
        if (bookIds.isNotEmpty() && shelf.isNotBlank()) database.libraryDao().moveToShelf(bookIds, shelf.trim())
    }

    suspend fun markBooksRead(bookIds: List<Long>, isRead: Boolean) {
        if (bookIds.isNotEmpty()) database.chapterDao().markBooksRead(bookIds, isRead, System.currentTimeMillis())
    }

    suspend fun markChapterRead(
        chapterId: Long,
        isRead: Boolean,
        manually: Boolean = true,
    ) {
        database.chapterDao().markRead(
            chapterId,
            isRead,
            manually,
            System.currentTimeMillis(),
        )
    }


    suspend fun translate(
        text: String,
        bookId: Long? = null,
        chapterId: Long? = null,
        unitKey: String = "",
        forceRetranslate: Boolean = false,
        providerOverride: String = "",
        sourceLangOverride: String = "",
        targetLangOverride: String = "",
    ): Result<String> {
        if (text.isBlank()) return Result.success(text)
        if (!settingsStore.translationEnabled) {
            return Result.failure(IllegalStateException(KagiriLocale.tr("Translation is turned off in Settings")))
        }
        val startedAt = System.currentTimeMillis()
        val provider = normalizeTranslationProvider(
            providerOverride.ifBlank { settingsStore.translationProvider },
        )
        val sourceLang = sourceLangOverride.ifBlank {
            settingsStore.translationSourceLang
        }.trim().lowercase()
        val targetLang = targetLangOverride.ifBlank {
            settingsStore.translationTargetLang
        }.trim().lowercase().ifBlank { "id" }
        val terms = runCatching {
            if (bookId != null) {
                database.glossaryDao().getEffectiveForBook(bookId)
            } else {
                database.glossaryDao().getEffectiveForBook(0L)
                    .filter { it.bookId == null }
            }
        }.getOrDefault(emptyList())
        val effectiveTerms = selectEffectiveGlossaryTerms(terms, sourceLang, targetLang)
        val glossaryFingerprint = sha256Hex(glossaryTermsFingerprint(effectiveTerms))
        val unit = TranslationUnit(
            bookId = bookId,
            chapterId = chapterId,
            unitKey = unitKey,
            provider = provider,
            sourceLang = sourceLang,
            targetLang = targetLang,
            sourceText = text,
            glossaryFingerprint = glossaryFingerprint,
        )
        if (!forceRetranslate) {
            val cached = runCatching { translationCache.getFinal(unit) }.getOrNull()
            if (cached != null) {
                runCatching {
                    translationLogs.record(
                        provider = provider,
                        sourceLang = unit.sourceLang,
                        targetLang = unit.targetLang,
                        bookId = bookId,
                        chapterId = chapterId,
                        sourceText = text,
                        translatedText = cached,
                        durationMs = System.currentTimeMillis() - startedAt,
                        success = true,
                        fromCache = true,
                    )
                }
                return Result.success(cached)
            }
        }
        var masked = text
        val replacements = mutableListOf<Pair<String, String>>()
        effectiveTerms.forEachIndexed { index, term ->
            val token = "\uE000$index\uE001"
            val pattern = if (term.caseSensitive) {
                Regex(Regex.escape(term.sourceTerm))
            } else {
                Regex(Regex.escape(term.sourceTerm), RegexOption.IGNORE_CASE)
            }
            if (pattern.containsMatchIn(masked)) {
                masked = pattern.replace(masked, token)
                replacements += token to term.targetTerm.ifBlank { term.sourceTerm }
            }
        }
        val result = runCatching {
            translateMasked(provider, masked, sourceLang, targetLang)
        }
        val restored = result.map { translated ->
            var value = translated
            replacements.forEach { (token, replacement) ->
                value = value.replace(token, replacement)
            }
            value
        }
        restored.onSuccess { translated ->
            runCatching { translationCache.putFinal(unit, translated) }
            runCatching {
                translationLogs.record(
                    provider = provider,
                    sourceLang = unit.sourceLang,
                    targetLang = unit.targetLang,
                    bookId = bookId,
                    chapterId = chapterId,
                    sourceText = text,
                    translatedText = translated,
                    durationMs = System.currentTimeMillis() - startedAt,
                    success = true,
                )
            }
        }.onFailure { error ->
            if (error is CancellationException) throw error
            runCatching {
                translationLogs.record(
                    provider = provider,
                    sourceLang = unit.sourceLang,
                    targetLang = unit.targetLang,
                    bookId = bookId,
                    chapterId = chapterId,
                    sourceText = text,
                    translatedText = "",
                    durationMs = System.currentTimeMillis() - startedAt,
                    success = false,
                    errorMessage = error.message,
                )
            }
        }
        return restored
    }


    private fun translationLimits(): TranslationLimits =
        TranslationLimitsStore(settingsStore).load()

    /**
     * Translates [texts] with at most the configured parallel-requests
     * limit in flight, preserving order. Chapter translation can use this
     * instead of awaiting each paragraph one by one.
     */
    suspend fun translateAll(
        texts: List<String>,
        bookId: Long? = null,
        chapterId: Long? = null,
        forceRetranslate: Boolean = false,
        providerOverride: String = "",
        sourceLangOverride: String = "",
        targetLangOverride: String = "",
        onResult: (Int, Result<String>) -> Unit = { _, _ -> },
    ): List<Result<String>> {
        return mapWithParallelLimit(
            texts.withIndex().toList(),
            translationLimits().parallelRequests,
        ) { (index, text) ->
            translate(
                text,
                bookId = bookId,
                chapterId = chapterId,
                forceRetranslate = forceRetranslate,
                providerOverride = providerOverride,
                sourceLangOverride = sourceLangOverride,
                targetLangOverride = targetLangOverride,
            ).also { onResult(index, it) }
        }
    }

    /**
     * Splits [masked] by the characters-per-request budget (Auto derives it
     * from the provider/model), translates the chunks with at most the
     * parallel-requests limit in flight, and rejoins them with their
     * original separators. If the primary provider fails, the remaining
     * chunks continue on the fallback provider when one is set.
     */
    private suspend fun translateMasked(
        provider: String,
        masked: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val limits = translationLimits()
        val maxChars = effectiveCharsPerRequest(
            provider = provider,
            configured = limits.charsPerRequest,
            targetLang = targetLang,
            maxOutputTokens = limits.maxOutputTokens,
        )
        val chunks = splitTranslationText(masked, maxChars)
        if (chunks.size == 1) {
            return translateChunk(provider, chunks[0].text, sourceLang, targetLang)
        }
        val primaryFailed = java.util.concurrent.atomic.AtomicBoolean(false)
        val translated = mapWithParallelLimit(chunks, limits.parallelRequests) { chunk ->
            translateChunk(
                provider,
                chunk.text,
                sourceLang,
                targetLang,
                primaryFailed,
            )
        }
        return buildString {
            chunks.forEachIndexed { index, chunk ->
                append(translated[index])
                append(chunk.separatorAfter)
            }
        }
    }

    private suspend fun translateChunk(
        provider: String,
        text: String,
        sourceLang: String,
        targetLang: String,
        primaryFailed: java.util.concurrent.atomic.AtomicBoolean? = null,
    ): String {
        val fallback = normalizeTranslationFallbackProvider(
            settingsStore.translationFallbackProvider,
        ).takeUnless { it.isBlank() || it == "off" || it == provider }
        if (primaryFailed?.get() == true && fallback != null) {
            return translateWithFallback(fallback, text, sourceLang, targetLang)
        }
        return try {
            translateWithProvider(provider, text, sourceLang, targetLang)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (fallback == null) throw error
            primaryFailed?.set(true)
            translateWithFallback(fallback, text, sourceLang, targetLang)
        }
    }

    /**
     * Fallback chunks were sized for the primary provider, so re-split to
     * the fallback provider's own character budget before sending.
     */
    private suspend fun translateWithFallback(
        fallback: String,
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val maxChars = effectiveCharsPerRequest(
            provider = fallback,
            configured = translationLimits().charsPerRequest,
            targetLang = targetLang,
            maxOutputTokens = translationLimits().maxOutputTokens,
        )
        val chunks = splitTranslationText(text, maxChars)
        if (chunks.size == 1) {
            return translateWithProvider(fallback, text, sourceLang, targetLang)
        }
        return buildString {
            chunks.forEach { chunk ->
                append(translateWithProvider(fallback, chunk.text, sourceLang, targetLang))
                append(chunk.separatorAfter)
            }
        }
    }

    /**
     * HTTP client for translation provider calls: the advanced-limits
     * request timeout bounds the whole call, replacing the general network
     * timeout. The network auto-retry interceptor is removed so the
     * translation retry-attempts setting is the only retry layer.
     */
    private fun translationHttpClient(): okhttp3.OkHttpClient {
        val timeoutSeconds = translationLimits().timeoutSeconds.toLong()
        val builder = KagiriHttpClient.fromSettings(settingsStore).newBuilder()
            .callTimeout(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)
            .connectTimeout(
                minOf(30L, timeoutSeconds),
                java.util.concurrent.TimeUnit.SECONDS,
            )
        builder.interceptors().removeAll {
            it.javaClass.simpleName == "RetryInterceptor"
        }
        return builder.build()
    }

    /**
     * Runs one provider HTTP request with up to the configured retry
     * attempts (total attempts, including the first) on retryable errors,
     * backing off between attempts and honoring Retry-After up to 30 s.
     */
    private suspend fun <T> executeTranslationRequest(block: suspend () -> T): T {
        val maxAttempts = translationLimits().retryAttempts.coerceAtLeast(1)
        var attempt = 1
        while (true) {
            try {
                return block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (attempt >= maxAttempts || !isRetryableTranslationError(error)) {
                    throw error
                }
                val retryAfterMs = (error as? TranslationHttpException)
                    ?.retryAfterMs?.coerceAtMost(30_000L)
                delay(retryAfterMs ?: translationRetryBackoffMs(attempt))
                attempt++
            }
        }
    }

    private fun retryAfterMs(response: okhttp3.Response): Long? =
        response.header("Retry-After")?.trim()?.toLongOrNull()
            ?.takeIf { it >= 0 }?.times(1_000L)

    private suspend fun translateWithProvider(
        provider: String,
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String =
        when (normalizeTranslationProvider(provider)) {
            TranslationProviderIds.GOOGLE -> translateWithGtx(text, sourceLang, targetLang)
            TranslationProviderIds.GOOGLE_ADVANCED ->
                translateWithAdvanced(text, sourceLang, targetLang)
            TranslationProviderIds.GEMINI -> translateWithGemini(text, sourceLang, targetLang)
            TranslationProviderIds.OPENAI,
            TranslationProviderIds.OPENAI_COMPATIBLE ->
                translateWithLlm(
                    normalizeTranslationProvider(provider),
                    text,
                    sourceLang,
                    targetLang,
                )
            TranslationProviderIds.ANTHROPIC ->
                translateWithAnthropic(text, sourceLang, targetLang)
            TranslationProviderIds.DEEPL -> translateWithDeepL(text, sourceLang, targetLang)
            TranslationProviderIds.YANDEX_CLOUD ->
                translateWithYandexCloud(text, sourceLang, targetLang)
            TranslationProviderIds.YANDEX_FREE ->
                translateWithYandexFree(text, sourceLang, targetLang)
            else -> throw IllegalStateException(
                KagiriLocale.tr("Translation provider '%s' is not supported yet").format(provider),
            )
        }

    private fun providerKeys(provider: String): List<String> =
        settingsStore.translationApiKeysFor(provider).lineSequence()
            .map { it.trim() }.filter { it.isNotEmpty() }.toList()

    private fun deepThinkingLevel(provider: String): String =
        settingsStore.translationProviderField(provider, "deep_thinking")
            .trim().lowercase().ifBlank { "off" }

    private fun tuningJson(provider: String): String =
        settingsStore.translationProviderField(provider, "tuning_json")

    private fun translationPrompt(sourceLang: String, targetLang: String): String =
        resolveTranslationPrompt(
        template = settingsStore.translationPrompt,
        sourceLanguageCode = sourceLang,
        targetLanguageCode = targetLang.trim().ifBlank { "id" },
        englishNames = settingsStore.promptEnglishNames,
    )

    private suspend fun postProviderJson(
        provider: String,
        url: String,
        payload: JSONObject,
        headers: Map<String, String> = emptyMap(),
    ): JSONObject = executeTranslationRequest {
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
            headers.forEach { (name, value) -> builder.header(name, value) }
            translationHttpClient()
                .newCall(builder.build()).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val detail = runCatching {
                            val json = JSONObject(raw)
                            json.optJSONObject("error")?.optString("message")
                                ?.takeIf { it.isNotBlank() }
                                ?: json.optString("message").takeIf { it.isNotBlank() }
                                ?: json.optString("error").takeIf { it.isNotBlank() }
                        }.getOrNull()
                        throw TranslationHttpException(
                            code = response.code,
                            message = KagiriLocale.tr("HTTP %s from %s").format(
                                response.code,
                                translationProviderLabel(provider),
                            ) + (detail?.let { ": ${it.take(240)}" } ?: ""),
                            retryAfterMs = retryAfterMs(response),
                        )
                    }
                    runCatching { JSONObject(raw) }.getOrElse {
                        throw IOException(
                            KagiriLocale.tr("%s returned invalid JSON").format(translationProviderLabel(provider)),
                        )
                    }
                }
        }
    }

    private suspend fun translateWithLlm(
        provider: String,
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val endpoint = if (provider == TranslationProviderIds.OPENAI) {
            "https://api.openai.com/v1"
        } else {
            settingsStore.translationProviderField(provider, "endpoint").trim()
        }
        val model = settingsStore.translationProviderField(provider, "model").trim()
        if (endpoint.isBlank() || model.isBlank()) {
            throw IllegalStateException(
                KagiriLocale.tr("%s needs endpoint and model in Translation settings")
                    .format(translationProviderLabel(provider)),
            )
        }
        val keys = providerKeys(provider)
        if (provider == TranslationProviderIds.OPENAI && keys.isEmpty()) {
            throw IllegalStateException(
                KagiriLocale.tr("OpenAI needs your API key in Translation settings"),
            )
        }
        val url = openAiChatCompletionsUrl(endpoint)
        val prompt = translationPrompt(sourceLang, targetLang)
        val models = translationModelChain(
            model,
            settingsStore.translationProviderField(provider, "fallback_models"),
        )
        var lastError: Exception? = null
        for (candidate in models) {
            val messages = JSONArray()
                .put(org.json.JSONObject().put("role", "system").put("content", prompt))
                .put(org.json.JSONObject().put("role", "user").put("content", text))
            val payload = org.json.JSONObject()
                .put("model", candidate)
                .put("messages", messages)
            val thinking = deepThinkingLevel(provider)
            if (thinking != "off") {
                payload.put("reasoning_effort", thinking)
            }
            applyTranslationTuning(payload, tuningJson(provider))
            payload.put(
                openAiMaxTokensField(provider, candidate),
                translationLimits().maxOutputTokens,
            )
            for (key in keys.ifEmpty { listOf("") }) {
                try {
                    val body = executeTranslationRequest {
                        withContext(Dispatchers.IO) {
                            val builder = Request.Builder()
                                .url(url)
                                .post(
                                    payload.toString()
                                        .toRequestBody("application/json".toMediaType()),
                                )
                            if (key.isNotBlank()) {
                                builder.header("Authorization", "Bearer $key")
                            }
                            translationHttpClient()
                                .newCall(builder.build()).execute().use { response ->
                                    val raw = response.body?.string().orEmpty()
                                    if (!response.isSuccessful) {
                                        throw TranslationHttpException(
                                            code = response.code,
                                            message = KagiriLocale.tr("HTTP %s from %s").format(
                                                response.code,
                                                translationProviderLabel(provider),
                                            ),
                                            retryAfterMs = retryAfterMs(response),
                                        )
                                    }
                                    raw
                                }
                        }
                    }
                    val translated = extractResponsePath(
                        org.json.JSONObject(body),
                        settingsStore.translationProviderField(provider, "response_path")
                            .trim().ifBlank { "choices[0].message.content" },
                    )
                    if (translated.isBlank()) throw IOException(KagiriLocale.tr("LLM returned no text"))
                    return translated.trim()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }
        throw lastError ?: IOException(
            KagiriLocale.tr("%s translation failed").format(translationProviderLabel(provider)),
        )
    }

    private fun extractResponsePath(root: org.json.JSONObject, path: String): String {
        var current: Any = root
        val tokens = Regex("""([A-Za-z0-9_]+)|\[(\d+)]""").findAll(path)
        for (token in tokens) {
            val key = token.groupValues[1]
            val index = token.groupValues[2]
            current = when {
                key.isNotEmpty() && current is org.json.JSONObject ->
                    current.opt(key) ?: return ""
                index.isNotEmpty() && current is JSONArray ->
                    current.opt(index.toInt()) ?: return ""
                else -> return ""
            }
        }
        return current.toString()
    }



    private suspend fun translateWithGemini(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val provider = TranslationProviderIds.GEMINI
        val keys = providerKeys(provider)
        val model = settingsStore.translationProviderField(provider, "model").trim()
        if (keys.isEmpty() || model.isBlank()) {
            throw IllegalStateException(
                KagiriLocale.tr("Google Gemini API needs your API key and model in Translation settings"),
            )
        }
        val models = translationModelChain(
            model,
            settingsStore.translationProviderField(provider, "fallback_models"),
        )
        var lastError: Exception? = null
        for (candidate in models) {
            val modelPath = candidate.removePrefix("models/").trim()
            val generationConfig = JSONObject()
            val thinking = deepThinkingLevel(provider)
            if (thinking != "off") {
                generationConfig.put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", thinking.uppercase()),
                )
            }
            applyTranslationTuning(generationConfig, tuningJson(provider))
            generationConfig.put(
                "maxOutputTokens",
                translationLimits().maxOutputTokens,
            )
            val payload = JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", translationPrompt(sourceLang, targetLang))),
                    ),
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", text)),
                            ),
                    ),
                )
            if (generationConfig.length() > 0) {
                payload.put("generationConfig", generationConfig)
            }
            for (key in keys) {
                try {
                    val json = postProviderJson(
                        provider = provider,
                        url = "https://generativelanguage.googleapis.com/v1beta/models/" +
                            "$modelPath:generateContent",
                        payload = payload,
                        headers = mapOf("x-goog-api-key" to key),
                    )
                    val parts = json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                    val translated = buildString {
                        if (parts != null) {
                            for (index in 0 until parts.length()) {
                                append(parts.optJSONObject(index)?.optString("text").orEmpty())
                            }
                        }
                    }.trim()
                    if (translated.isBlank()) {
                        val reason = json.optJSONObject("promptFeedback")
                            ?.optString("blockReason")?.takeIf { it.isNotBlank() }
                        throw IOException(
                            KagiriLocale.tr("Google Gemini API returned no text") +
                                (reason?.let { " ($it)" } ?: ""),
                        )
                    }
                    return translated
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }
        throw lastError ?: IOException(KagiriLocale.tr("Google Gemini API translation failed"))
    }

    private suspend fun translateWithAnthropic(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val provider = TranslationProviderIds.ANTHROPIC
        val keys = providerKeys(provider)
        val model = settingsStore.translationProviderField(provider, "model").trim()
        if (keys.isEmpty() || model.isBlank()) {
            throw IllegalStateException(
                KagiriLocale.tr("Anthropic API needs your API key and model in Translation settings"),
            )
        }
        val thinkingBudget = when (deepThinkingLevel(provider)) {
            "low" -> 1_024
            "medium" -> 4_096
            "high" -> 16_384
            else -> 0
        }
        val models = translationModelChain(
            model,
            settingsStore.translationProviderField(provider, "fallback_models"),
        )
        var lastError: Exception? = null
        for (candidate in models) {
            val payload = JSONObject()
                .put("model", candidate)
                .put(
                    "max_tokens",
                    thinkingBudget + translationLimits().maxOutputTokens,
                )
                .put("system", translationPrompt(sourceLang, targetLang))
                .put(
                    "messages",
                    JSONArray().put(
                        JSONObject().put("role", "user").put("content", text),
                    ),
                )
            if (thinkingBudget > 0) {
                payload.put(
                    "thinking",
                    JSONObject()
                        .put("type", "enabled")
                        .put("budget_tokens", thinkingBudget),
                )
            }
            applyTranslationTuning(payload, tuningJson(provider))
            for (key in keys) {
                try {
                    val json = postProviderJson(
                        provider = provider,
                        url = "https://api.anthropic.com/v1/messages",
                        payload = payload,
                        headers = mapOf(
                            "x-api-key" to key,
                            "anthropic-version" to "2023-06-01",
                        ),
                    )
                    val content = json.optJSONArray("content")
                    val translated = buildString {
                        if (content != null) {
                            for (index in 0 until content.length()) {
                                val block = content.optJSONObject(index)
                                if (block?.optString("type") == "text") {
                                    append(block.optString("text"))
                                }
                            }
                        }
                    }.trim()
                    if (translated.isBlank()) {
                        throw IOException(KagiriLocale.tr("Anthropic API returned no text"))
                    }
                    return translated
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }
        throw lastError ?: IOException(KagiriLocale.tr("Anthropic API translation failed"))
    }

    private suspend fun translateWithDeepL(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val provider = TranslationProviderIds.DEEPL
        val keys = providerKeys(provider)
        if (keys.isEmpty()) {
            throw IllegalStateException(KagiriLocale.tr("DeepL API needs your API key in Translation settings"))
        }
        var lastError: Exception? = null
        for (key in keys) {
            try {
                val payload = JSONObject()
                    .put("text", JSONArray().put(text))
                    .put("target_lang", deepLLanguageCode(targetLang, target = true))
                if (sourceLang.isNotBlank() &&
                    !sourceLang.equals("auto", ignoreCase = true)
                ) {
                    payload.put(
                        "source_lang",
                        deepLLanguageCode(sourceLang, target = false),
                    )
                }
                val json = postProviderJson(
                    provider = provider,
                    url = deepLTranslateUrl(key),
                    payload = payload,
                    headers = mapOf("Authorization" to "DeepL-Auth-Key $key"),
                )
                val translated = json.optJSONArray("translations")
                    ?.optJSONObject(0)?.optString("text").orEmpty()
                if (translated.isBlank()) {
                    throw IOException(KagiriLocale.tr("DeepL API returned no text"))
                }
                return translated
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException(KagiriLocale.tr("DeepL API translation failed"))
    }

    private suspend fun translateWithYandexCloud(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val provider = TranslationProviderIds.YANDEX_CLOUD
        val keys = providerKeys(provider)
        val folderId = settingsStore.translationProviderField(provider, "folder_id").trim()
        if (keys.isEmpty()) {
            throw IllegalStateException(
                KagiriLocale.tr("Yandex Cloud Translate needs your API key in Translation settings"),
            )
        }
        var lastError: Exception? = null
        for (key in keys) {
            try {
                val payload = JSONObject()
                    .put("targetLanguageCode", yandexLanguageCode(targetLang))
                    .put("texts", JSONArray().put(text))
                    .put("format", "PLAIN_TEXT")
                if (sourceLang.isNotBlank() &&
                    !sourceLang.equals("auto", ignoreCase = true)
                ) {
                    payload.put("sourceLanguageCode", yandexLanguageCode(sourceLang))
                }
                if (folderId.isNotBlank()) payload.put("folderId", folderId)
                val authorization = if (
                    key.startsWith("Bearer ", ignoreCase = true) ||
                    key.startsWith("Api-Key ", ignoreCase = true)
                ) {
                    key
                } else {
                    "Api-Key $key"
                }
                val json = postProviderJson(
                    provider = provider,
                    url = "https://translate.api.cloud.yandex.net/translate/v2/translate",
                    payload = payload,
                    headers = mapOf("Authorization" to authorization),
                )
                val translated = json.optJSONArray("translations")
                    ?.optJSONObject(0)?.optString("text").orEmpty()
                if (translated.isBlank()) {
                    throw IOException(KagiriLocale.tr("Yandex Cloud Translate returned no text"))
                }
                return translated
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException(KagiriLocale.tr("Yandex Cloud Translate failed"))
    }

    private suspend fun translateWithYandexFree(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val chunks = splitYandexFreeText(text)
        return chunks.map { chunk -> translateYandexFreeChunk(chunk, sourceLang, targetLang) }
            .joinToString(separator = "")
    }

    private suspend fun translateYandexFreeChunk(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val sid = yandexFreeSid()
            ?: throw IOException(
                KagiriLocale.tr(
                    "Yandex Translate (unofficial) could not start a session; " +
                        "it may be blocked or unavailable",
                ),
            )
        val language = if (
            sourceLang.isBlank() || sourceLang.equals("auto", ignoreCase = true)
        ) {
            yandexLanguageCode(targetLang)
        } else {
            "${yandexLanguageCode(sourceLang)}-${yandexLanguageCode(targetLang)}"
        }
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val url = "https://translate.yandex.net/api/v1/tr.json/translate"
            .toHttpUrl().newBuilder()
            .addQueryParameter("srv", "tr-url-widget")
            .addQueryParameter("id", "$sid-0-0")
            .addQueryParameter("format", "html")
            .addQueryParameter("lang", language)
            .build()
        val body = executeTranslationRequest {
            withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(url)
                    .post(FormBody.Builder().add("text", escaped).build())
                    .build()
                translationHttpClient()
                    .newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw TranslationHttpException(
                                code = response.code,
                                message = KagiriLocale.tr("HTTP %s from %s").format(
                                    response.code,
                                    "Yandex Translate (unofficial)",
                                ),
                                retryAfterMs = retryAfterMs(response),
                            )
                        }
                        raw
                    }
            }
        }
        val json = runCatching { JSONObject(body) }.getOrElse {
            throw IOException(KagiriLocale.tr("Yandex Translate (unofficial) returned invalid JSON"))
        }
        val code = json.optInt("code", 200)
        if (code != 200) {
            throw IOException(
                KagiriLocale.tr("Yandex Translate (unofficial) failed with code %s")
                    .format(code) +
                    json.optString("message").takeIf { it.isNotBlank() }
                        ?.let { ": ${it.take(240)}" }.orEmpty(),
            )
        }
        val translated = json.optJSONArray("text")?.optString(0).orEmpty()
        if (translated.isBlank()) {
            throw IOException(KagiriLocale.tr("Yandex Translate (unofficial) returned no text"))
        }
        return unescapeHtmlEntities(translated)
    }

    private suspend fun yandexFreeSid(): String? {
        val now = System.currentTimeMillis()
        synchronized(yandexFreeSidLock) {
            val cached = yandexFreeSid
            if (cached != null && now - yandexFreeSidFetchedAt < 12L * 60L * 60L * 1000L) {
                return cached
            }
        }
        val widget = runCatching {
            httpGetTranslationText(
                "https://translate.yandex.net/website-widget/v1/widget.js" +
                    "?widgetId=ytWidget&pageLang=en&widgetTheme=light&autoMode=false",
            )
        }.getOrNull() ?: return null
        val sid = Regex("""sid:\s'([0-9a-f.]+)""").find(widget)?.groupValues?.getOrNull(1)
        if (!sid.isNullOrBlank()) {
            synchronized(yandexFreeSidLock) {
                yandexFreeSid = sid
                yandexFreeSidFetchedAt = now
            }
        }
        return sid
    }

    private suspend fun translateWithAdvanced(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val keys = googleAdvancedKeys(
            settingsStore.translationApiKeysFor(TranslationProviderIds.GOOGLE_ADVANCED)
                .lineSequence().toList(),
        )
        val effectiveSourceLang = sourceLang.trim()
            .takeIf { it.isNotBlank() && !it.equals("auto", ignoreCase = true) }
        var lastError: Exception? = null
        for (key in keys) {
            try {
                val payload = JSONArray()
                    .put(
                        JSONArray()
                            .put(text)
                            .put(effectiveSourceLang ?: "auto")
                            .put(targetLang),
                    )
                    .put("wt_lib")
                val url = "https://translate-pa.googleapis.com/v1/translateHtml"
                val body = executeTranslationRequest {
                    withContext(Dispatchers.IO) {
                        val request = Request.Builder()
                            .url(url)
                            .header("Content-Type", "application/json+protobuf")
                            .header("X-Goog-Api-Key", key)
                            .header("Origin", "https://translate.google.com")
                            .post(
                                payload.toString()
                                    .toRequestBody(
                                        "application/json+protobuf".toMediaType(),
                                    ),
                            )
                            .build()
                        translationHttpClient()
                            .newCall(request).execute().use { response ->
                                val raw = response.body?.string().orEmpty()
                                if (!response.isSuccessful) {
                                    throw TranslationHttpException(
                                        code = response.code,
                                        message = KagiriLocale.tr("HTTP %s from %s").format(
                                            response.code,
                                            "Google Translate Advanced",
                                        ),
                                        retryAfterMs = retryAfterMs(response),
                                    )
                                }
                                raw
                            }
                    }
                }
                val translated = JSONArray(body).optJSONArray(0)?.optString(0).orEmpty()
                if (translated.isEmpty()) throw IOException(KagiriLocale.tr("Google Translate Advanced returned no text"))
                return translated
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException(KagiriLocale.tr("Google Translate Advanced failed"))
    }

    private suspend fun translateWithGtx(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): String {
        val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl()
            .newBuilder()
            .addQueryParameter("client", "gtx")
            .addQueryParameter("sl", sourceLang)
            .addQueryParameter("tl", targetLang)
            .addQueryParameter("dt", "t")
            .addQueryParameter("q", text)
            .build()
        val body = httpGetTranslationText(url.toString())
        val segments = JSONArray(body).optJSONArray(0)
            ?: throw IOException(KagiriLocale.tr("Unexpected translation response"))
        val translated = buildString {
            for (i in 0 until segments.length()) {
                val segment = segments.optJSONArray(i) ?: continue
                if (!segment.isNull(0)) append(segment.optString(0))
            }
        }
        if (translated.isEmpty()) throw IOException(KagiriLocale.tr("Translation returned no text"))
        return translated
    }


    suspend fun exportBook(
        bookId: Long,
        format: BookExportFormat,
        output: java.io.OutputStream,
        catalog: List<SourceCatalogEntry>,
        onProgress: (completed: Int, total: Int, label: String) -> Unit = { _, _, _ -> },
    ): Result<ExportSummary> = withContext(Dispatchers.IO) {
        try {
            val book = database.bookDao().getById(bookId)
                ?: throw IOException(KagiriLocale.tr("Book not found"))
            val chapters = database.chapterDao().getByBookId(bookId)
                .sortedWith(compareBy({ it.chapterNumber ?: Double.MAX_VALUE }, { it.id }))
            if (chapters.isEmpty()) throw IOException(KagiriLocale.tr("This book has no chapters to export"))
            val exportChapters = chapters.mapNotNull { chapter ->
                exportChapterContent(book, chapter)
            }
            val cover = exportCover(book)
            val summary = BookExporter.write(
                format = format,
                book = ExportBook(
                    title = book.title,
                    author = book.author,
                    artist = book.artist,
                    description = book.description,
                    genres = book.genres.split(',').map { it.trim() }
                        .filter { it.isNotBlank() },
                    status = book.status,
                    sourceName = catalog.firstOrNull { it.id == book.sourceId }?.name
                        ?: book.sourceId,
                    sourceUrl = book.url.takeIf {
                        it.startsWith("http://") || it.startsWith("https://")
                    },
                    cover = cover,
                ),
                chapters = exportChapters,
                totalChapters = chapters.size,
                output = output,
                onProgress = onProgress,
            )
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportBookToCache(
        bookId: Long,
        format: BookExportFormat,
        catalog: List<SourceCatalogEntry>,
        onProgress: (completed: Int, total: Int, label: String) -> Unit = { _, _, _ -> },
    ): Result<Pair<File, ExportSummary>> = withContext(Dispatchers.IO) {
        try {
            val book = database.bookDao().getById(bookId)
                ?: throw IOException(KagiriLocale.tr("Book not found"))
            val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val target = File(dir, BookExporter.suggestedFileName(book.title, format))
            val temp = File(dir, target.name + ".tmp")
            val summary = temp.outputStream().use { output ->
                exportBook(bookId, format, output, catalog, onProgress).getOrThrow()
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            Result.success(target to summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun exportChapterContent(
        book: BookEntity,
        chapter: ChapterEntity,
    ): ExportChapter? {
        val downloadDir = File(
            appContext.filesDir,
            "downloads/${book.id}/${chapter.id}",
        )
        val downloadedImages = downloadDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("page-") }
            ?.sortedBy { it.name }
            .orEmpty()
        val downloadedHtml = File(downloadDir, "chapter.html")
            .takeIf { it.isFile }
            ?.readText()
        if (downloadedImages.isNotEmpty() || !downloadedHtml.isNullOrBlank()) {
            return ExportChapter(
                title = chapter.title,
                number = chapter.chapterNumber,
                html = downloadedHtml,
                images = downloadedImages.map { ExportImage(it.name, file = it) },
            )
        }
        if (book.sourceId != "local") return null
        val content = loadLocalChapterContent(book.id, chapter.id).getOrNull()
            ?: return null
        return when (content) {
            is ChapterContent.NovelHtml -> ExportChapter(
                title = chapter.title,
                number = chapter.chapterNumber,
                html = content.html,
            )
            is ChapterContent.MangaPages -> {
                val images = content.pages.mapNotNull { page ->
                    val path = runCatching { Uri.parse(page.imageUrl).path }.getOrNull()
                    val file = path?.let(::File)?.takeIf { it.isFile }
                    file?.let { ExportImage(it.name, file = it) }
                }
                if (images.isEmpty()) {
                    null
                } else {
                    ExportChapter(
                        title = chapter.title,
                        number = chapter.chapterNumber,
                        images = images,
                    )
                }
            }
        }
    }

    private suspend fun exportCover(book: BookEntity): ExportImage? {
        val coverUrl = book.coverUrl?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            when {
                coverUrl.startsWith("file://") -> {
                    val file = File(Uri.parse(coverUrl).path.orEmpty())
                    if (file.isFile) ExportImage(file.name, file = file) else null
                }
                coverUrl.startsWith("/") -> {
                    val file = File(coverUrl)
                    if (file.isFile) ExportImage(file.name, file = file) else null
                }
                coverUrl.startsWith("http://") || coverUrl.startsWith("https://") -> {
                    val name = coverUrl.substringBefore('?')
                        .substringAfterLast('/', "cover.jpg")
                    ExportImage(name, bytes = httpGetBytes(coverUrl, viaImageLane = true))
                }
                else -> null
            }
        }.getOrNull()
    }

    suspend fun searchMigrationCandidates(
        bookId: Long,
        installedCatalog: List<SourceCatalogEntry>,
    ): Result<MigrationSearchResult> = withContext(Dispatchers.IO) {
        try {
            val book = database.bookDao().getById(bookId)
                ?: throw IOException(KagiriLocale.tr("Book not found"))
            val sources = installedCatalog.filter { entry ->
                entry.id != book.sourceId &&
                    entry.id in _installedSourceIds.value &&
                    entry.id !in _disabledSourceIds.value &&
                    sourceMatchesBookType(entry, book)
            }
            if (sources.isEmpty()) {
                throw IOException(
                    KagiriLocale.tr(
                        "No other installed source is available for this book type. " +
                            "Install or enable another source in Manage extensions first.",
                    ),
                )
            }
            val candidates = mutableListOf<MigrationCandidate>()
            val warnings = mutableListOf<String>()
            for (entry in sources) {
                searchSource(entry, book.title)
                    .onSuccess { result ->
                        result.items
                            .filter { it.url.isNotBlank() }
                            .forEach { candidates += MigrationCandidate(entry, it) }
                    }
                    .onFailure { error ->
                        warnings += "${entry.name}: ${error.message ?: KagiriLocale.tr("search failed")}"
                    }
            }
            val ranked = candidates
                .distinctBy { it.entry.id to it.book.url }
                .sortedWith(
                    compareByDescending<MigrationCandidate> {
                        migrationTitleScore(book.title, it.book.title)
                    }.thenBy { it.entry.name.lowercase() }
                        .thenBy { it.book.title.lowercase() },
                )
                .take(60)
            Result.success(MigrationSearchResult(ranked, warnings))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sourceMatchesBookType(
        entry: SourceCatalogEntry,
        book: BookEntity,
    ): Boolean {
        val type = entry.contentType.lowercase()
        if (type.isBlank()) return true
        return if (book.mediaType == "NOVEL") {
            type.contains("novel") || type.contains("text")
        } else {
            !type.contains("novel")
        }
    }

    suspend fun previewMigration(
        bookId: Long,
        candidate: MigrationCandidate,
    ): Result<MigrationPreview> = withContext(Dispatchers.IO) {
        try {
            val oldBook = database.bookDao().getById(bookId)
                ?: throw IOException(KagiriLocale.tr("Book not found"))
            val targetId = refreshSourceBook(candidate.entry, candidate.book)
                .getOrThrow()
            if (targetId == bookId) {
                throw IOException(KagiriLocale.tr("That result is already the current source copy"))
            }
            val oldChapters = database.chapterDao().getByBookId(bookId)
            val targetChapters = database.chapterDao().getByBookId(targetId)
            if (targetChapters.isEmpty()) {
                throw IOException(
                    KagiriLocale.tr("%s returned no chapters for this result").format(candidate.entry.name),
                )
            }
            val matches = matchMigrationChapters(oldChapters, targetChapters)
            val libraryEntry = database.libraryDao().getByBookId(bookId)
            Result.success(
                MigrationPreview(
                    candidate = candidate,
                    targetBookId = targetId,
                    targetChapterCount = targetChapters.size,
                    matchedChapters = matches.size,
                    readChapters = oldChapters.count { it.isRead },
                    historyEntries = database.historyDao().getByBook(bookId).size,
                    glossaryTerms = database.glossaryDao()
                        .getEffectiveForBook(bookId)
                        .count { it.bookId == bookId },
                    trackerLinks = database.trackerLinkDao().getForBook(bookId).size,
                    downloadedChapters = oldChapters.count { chapter ->
                        chapter.isDownloaded && chapter.id in matches
                    },
                    category = libraryEntry?.category,
                    isInLibrary = libraryEntry != null,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun migrateBook(
        oldBookId: Long,
        preview: MigrationPreview,
    ): Result<MigrationSummary> = withContext(Dispatchers.IO) {
        try {
            val targetBookId = preview.targetBookId
            if (oldBookId == targetBookId) {
                throw IOException(KagiriLocale.tr("Source and target are the same book"))
            }
            val oldBook = database.bookDao().getById(oldBookId)
                ?: throw IOException(KagiriLocale.tr("Original book not found"))
            database.bookDao().getById(targetBookId)
                ?: throw IOException(KagiriLocale.tr("Target book not found"))
            val oldChapters = database.chapterDao().getByBookId(oldBookId)
            val targetChapters = database.chapterDao().getByBookId(targetBookId)
            if (targetChapters.isEmpty()) {
                throw IOException(KagiriLocale.tr("Target book has no chapters"))
            }
            val matches = matchMigrationChapters(oldChapters, targetChapters)
            val copiedDownloads = copyMigrationDownloads(
                oldBookId,
                targetBookId,
                matches,
            )
            var transferredHistory = 0
            var transferredGlossary = 0
            var transferredTrackers = 0
            var retainedConflicts = 0
            val now = System.currentTimeMillis()
            database.withTransaction {
                val oldLibrary = database.libraryDao().getByBookId(oldBookId)
                if (oldLibrary != null) {
                    val targetLibrary = database.libraryDao().getByBookId(targetBookId)
                    database.libraryDao().upsert(
                        LibraryEntryEntity(
                            bookId = targetBookId,
                            category = oldLibrary.category,
                            isFavorite = oldLibrary.isFavorite ||
                                (targetLibrary?.isFavorite ?: false),
                            addedAt = listOfNotNull(
                                oldLibrary.addedAt.takeIf { it > 0L },
                                targetLibrary?.addedAt?.takeIf { it > 0L },
                            ).minOrNull() ?: now,
                            lastOpenedAt = maxOf(
                                oldLibrary.lastOpenedAt,
                                targetLibrary?.lastOpenedAt ?: 0L,
                            ),
                        ),
                    )
                    database.libraryDao().remove(oldBookId)
                }

                oldChapters.forEach { old ->
                    val target = matches[old.id] ?: return@forEach
                    database.chapterDao().update(
                        target.copy(
                            isRead = target.isRead || old.isRead,
                            isReadManually = (target.isRead && target.isReadManually) ||
                                (old.isRead && old.isReadManually),
                            lastPageRead = maxOf(target.lastPageRead, old.lastPageRead),
                            totalPages = maxOf(target.totalPages, old.totalPages),
                            isDownloaded = target.isDownloaded ||
                                target.id in copiedDownloads,
                            sizeBytes = target.sizeBytes ?: old.sizeBytes,
                            updatedAt = now,
                        ),
                    )
                    if (target.id in copiedDownloads) {
                        database.downloadQueueDao().enqueue(
                            DownloadQueueEntity(
                                bookId = targetBookId,
                                chapterId = target.id,
                                status = DownloadQueueEntity.DownloadStatus.COMPLETED,
                                progress = 100,
                                createdAt = now,
                                updatedAt = now,
                            ),
                        )
                    }
                }

                database.historyDao().getByBook(oldBookId).forEach { history ->
                    val target = matches[history.chapterId]
                    if (target == null) {
                        retainedConflicts++
                    } else {
                        database.historyDao().deleteByChapter(target.id)
                        database.historyDao().upsert(
                            history.copy(
                                id = 0L,
                                bookId = targetBookId,
                                chapterId = target.id,
                            ),
                        )
                        database.historyDao().deleteByChapter(history.chapterId)
                        transferredHistory++
                    }
                }

                val targetGlossary = database.glossaryDao()
                    .getEffectiveForBook(targetBookId)
                    .filter { it.bookId == targetBookId }
                database.glossaryDao().getEffectiveForBook(oldBookId)
                    .filter { it.bookId == oldBookId }
                    .forEach { term ->
                        val duplicate = targetGlossary.any { existing ->
                            existing.sourceTerm == term.sourceTerm &&
                                existing.targetTerm == term.targetTerm &&
                                existing.sourceLang == term.sourceLang &&
                                existing.targetLang == term.targetLang &&
                                existing.caseSensitive == term.caseSensitive
                        }
                        if (duplicate) {
                            database.glossaryDao().delete(term)
                        } else {
                            database.glossaryDao().upsert(
                                term.copy(bookId = targetBookId, updatedAt = now),
                            )
                            transferredGlossary++
                        }
                    }

                val targetTrackers = database.trackerLinkDao()
                    .getForBook(targetBookId)
                    .associateBy { it.tracker }
                database.trackerLinkDao().getForBook(oldBookId).forEach { link ->
                    if (link.tracker in targetTrackers) {
                        retainedConflicts++
                    } else {
                        database.trackerLinkDao().upsert(
                            link.copy(bookId = targetBookId, updatedAt = now),
                        )
                        database.trackerLinkDao().delete(oldBookId, link.tracker)
                        transferredTrackers++
                    }
                }

                val oldStats = database.bookReadingStatsDao().get(oldBookId)
                if (oldStats != null) {
                    val targetStats = database.bookReadingStatsDao().get(targetBookId)
                    database.bookReadingStatsDao().upsert(
                        BookReadingStatsEntity(
                            bookId = targetBookId,
                            totalMinutes = (targetStats?.totalMinutes ?: 0) +
                                oldStats.totalMinutes,
                            sessions = (targetStats?.sessions ?: 0) + oldStats.sessions,
                            lastReadAt = maxOf(
                                targetStats?.lastReadAt ?: 0L,
                                oldStats.lastReadAt,
                            ),
                        ),
                    )
                    database.bookReadingStatsDao().delete(oldBookId)
                }

                transferMigrationChapterUpdates(oldBookId, targetBookId, matches)
                transferMigrationTranslationCache(oldBookId, targetBookId, matches)
            }
            Result.success(
                MigrationSummary(
                    targetBookId = targetBookId,
                    matchedChapters = matches.size,
                    transferredHistory = transferredHistory,
                    transferredGlossary = transferredGlossary,
                    transferredTrackers = transferredTrackers,
                    copiedDownloads = copiedDownloads.size,
                    retainedConflicts = retainedConflicts,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun copyMigrationDownloads(
        oldBookId: Long,
        targetBookId: Long,
        matches: Map<Long, ChapterEntity>,
    ): Set<Long> {
        val copied = mutableSetOf<Long>()
        matches.forEach { (oldChapterId, targetChapter) ->
            val source = File(
                appContext.filesDir,
                "downloads/$oldBookId/$oldChapterId",
            )
            if (!source.isDirectory) return@forEach
            val files = source.listFiles()?.filter { it.isFile }.orEmpty()
            if (files.isEmpty()) return@forEach
            val destination = File(
                appContext.filesDir,
                "downloads/$targetBookId/${targetChapter.id}",
            ).apply { mkdirs() }
            files.forEach { file ->
                val target = File(destination, file.name)
                if (!target.isFile || target.length() == 0L) {
                    file.copyTo(target, overwrite = true)
                }
            }
            copied += targetChapter.id
        }
        return copied
    }

    private suspend fun transferMigrationChapterUpdates(
        oldBookId: Long,
        targetBookId: Long,
        matches: Map<Long, ChapterEntity>,
    ) {
        val oldChaptersByExternal = database.chapterDao().getByBookId(oldBookId)
            .associateBy { it.externalId }
        database.chapterUpdateDao().getByBook(oldBookId).forEach { update ->
            val oldChapter = oldChaptersByExternal[update.chapterExternalId]
            val target = oldChapter?.let { matches[it.id] }
            if (target != null) {
                database.chapterUpdateDao().insertIgnore(
                    update.copy(
                        id = 0L,
                        bookId = targetBookId,
                        chapterExternalId = target.externalId,
                        chapterTitle = target.title,
                        chapterNumber = target.chapterNumber,
                    ),
                )
            }
        }
    }

    private suspend fun transferMigrationTranslationCache(
        oldBookId: Long,
        targetBookId: Long,
        matches: Map<Long, ChapterEntity>,
    ) {
        val dao = database.translationCacheDao()
        dao.getFinalsForBook(oldBookId).forEach { entry ->
            val targetChapterId = entry.chapterId?.let { matches[it]?.id }
            if (entry.chapterId == null || targetChapterId != null) {
                val unit = TranslationUnit(
                    bookId = targetBookId,
                    chapterId = targetChapterId,
                    unitKey = entry.unitKey,
                    provider = entry.provider,
                    sourceLang = entry.sourceLang,
                    targetLang = entry.targetLang,
                    sourceText = "",
                )
                val key = migratedTranslationCacheKey(
                    unit = unit,
                    chunkIndex = -1,
                    sourceHash = entry.sourceHash,
                )
                if (dao.getFinal(key) == null) {
                    dao.upsertFinal(
                        entry.copy(
                            id = 0L,
                            cacheKey = key,
                            bookId = targetBookId,
                            chapterId = targetChapterId,
                        ),
                    )
                }
            }
        }
        dao.getPartialsForBook(oldBookId).forEach { entry ->
            val targetChapterId = entry.chapterId?.let { matches[it]?.id }
            if (entry.chapterId == null || targetChapterId != null) {
                val unit = TranslationUnit(
                    bookId = targetBookId,
                    chapterId = targetChapterId,
                    unitKey = entry.unitKey,
                    provider = entry.provider,
                    sourceLang = entry.sourceLang,
                    targetLang = entry.targetLang,
                    sourceText = "",
                )
                val key = migratedTranslationCacheKey(
                    unit = unit,
                    chunkIndex = entry.chunkIndex,
                    sourceHash = entry.sourceHash,
                )
                dao.upsertPartial(
                    entry.copy(
                        id = 0L,
                        cacheKey = key,
                        bookId = targetBookId,
                        chapterId = targetChapterId,
                    ),
                )
            }
        }
    }

    private fun migratedTranslationCacheKey(
        unit: TranslationUnit,
        chunkIndex: Int,
        sourceHash: String,
    ): String = sha256Hex(
        listOf(
            unit.bookId?.toString().orEmpty(),
            unit.chapterId?.toString().orEmpty(),
            unit.unitKey,
            chunkIndex.toString(),
            unit.provider.trim().lowercase(),
            unit.sourceLang.trim().lowercase(),
            unit.targetLang.trim().lowercase(),
            unit.glossaryFingerprint,
            sourceHash,
        ).joinToString("\u0000"),
    )

    suspend fun repairLocalBooks() = withContext(Dispatchers.IO) {
        database.bookDao().getLocalBooks().forEach { book ->
            if (database.libraryDao().getByBookId(book.id) == null) {
                val now = System.currentTimeMillis()
                database.libraryDao().upsert(
                    LibraryEntryEntity(bookId = book.id, addedAt = now, lastOpenedAt = now),
                )
            }
            val chapters = database.chapterDao().getByBookId(book.id)
            val coverFile = book.coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
                when {
                    url.startsWith("file:") ->
                        runCatching { File(Uri.parse(url).path.orEmpty()) }.getOrNull()
                    url.startsWith("/") -> File(url)
                    else -> null
                }
            }
            val broken = book.coverUrl.isNullOrBlank() ||
                (coverFile != null && (!coverFile.isFile || coverFile.length() == 0L)) ||
                chapters.isEmpty() ||
                chapters.any { it.externalId == "local-1" } ||
                chapters.any {
                    it.externalId.startsWith("epub:") &&
                        (it.sizeBytes == null || it.chapterNumber == null)
                }
            if (broken) {
                runCatching { refreshLocalBook(book) }
            } else if (book.author?.contains(", ") == true) {
                // Older builds credited translators/editors as authors.
                val file = File(book.url)
                val parsedAuthor = if (file.isFile &&
                    ImportMetadataParser.kindFor(file.name) ==
                    ranarth.kagiri.core.ImportKind.EPUB
                ) {
                    runCatching { EpubParser.parse(file)?.author }.getOrNull()
                } else {
                    null
                }
                if (parsedAuthor != null && parsedAuthor != book.author) {
                    runCatching { refreshLocalBook(book) }
                }
            }
        }
    }

    suspend fun loadDownloadedChapterContent(
        bookId: Long,
        chapterId: Long,
    ): Result<ChapterContent>? {
        val dir = File(appContext.filesDir, "downloads/$bookId/$chapterId")
        val htmlFile = File(dir, "chapter.html")
        if (!htmlFile.isFile) return null
        return runCatching {
            val html = htmlFile.readText().replace(
                Regex("""src=(["'])(images/[^"']+)\1"""),
            ) { match ->
                val image = File(dir, match.groupValues[2])
                if (image.isFile) {
                    "src=${match.groupValues[1]}${image.toURI()}${match.groupValues[1]}"
                } else {
                    match.value
                }
            }
            if (html.isBlank()) throw IOException(KagiriLocale.tr("Downloaded chapter is empty"))
            ChapterContent.NovelHtml(html)
        }
    }

    private suspend fun downloadNovelImages(html: String, dir: File): String {
        val imageDir = File(dir, "images").apply { mkdirs() }
        var rewritten = html
        val urls = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(html).map { it.groupValues[1] }.distinct().toList()
        urls.forEachIndexed { index, url ->
            if (!url.startsWith("http://", ignoreCase = true) &&
                !url.startsWith("https://", ignoreCase = true)
            ) {
                return@forEachIndexed
            }
            runCatching {
                val extension = url.substringBefore('?').substringAfterLast('.', "jpg")
                    .lowercase().takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif", "svg", "avif") }
                    ?: "jpg"
                val target = File(imageDir, "image-%03d.%s".format(index + 1, extension))
                if (!target.isFile || target.length() == 0L) {
                    target.writeBytes(httpGetBytes(url, viaImageLane = true))
                }
                if (target.isFile && target.length() > 0L) {
                    rewritten = rewritten.replace(url, "images/${target.name}")
                }
            }
        }
        return rewritten
    }

    suspend fun loadLocalChapterContent(
        bookId: Long,
        chapterId: Long,
    ): Result<ChapterContent> = withContext(Dispatchers.IO) {
        runCatching {
            val book = database.bookDao().getById(bookId)
                ?: throw IOException(KagiriLocale.tr("Book not found"))
            val chapter = database.chapterDao().getById(chapterId)
                ?: throw IOException(KagiriLocale.tr("Chapter not found"))
            val file = File(book.url)
            if (!file.isFile) throw IOException(KagiriLocale.tr("Imported file is missing on this device"))
            val kind = ImportMetadataParser.kindFor(file.name)
            when (kind) {
                ranarth.kagiri.core.ImportKind.EPUB -> {
                    val entryPath = chapter.url.substringBefore('#')
                    val fragment = chapter.url.substringAfter('#', "")
                        .takeIf { it.isNotBlank() }
                    val imageDir = File(
                        appContext.cacheDir,
                        "epub-images/${book.id}/${chapter.id}",
                    )
                    var html = EpubParser.chapterHtml(
                        file,
                        entryPath,
                        fragment,
                        imageDir,
                    )
                    if (html.isNullOrBlank()) {
                        // Self-heal imports stored by an older build:
                        // re-extract metadata/chapters from the retained
                        // EPUB file, then retry with the refreshed row
                        // matched by external id or unique title.
                        runCatching { refreshLocalBook(book) }
                        val refreshed = database.chapterDao()
                            .getByBookId(book.id)
                        val match = refreshed.firstOrNull {
                            it.externalId == chapter.externalId
                        } ?: refreshed.filter {
                            it.title.equals(chapter.title, ignoreCase = true)
                        }.singleOrNull()
                        if (match != null) {
                            html = EpubParser.chapterHtml(
                                file,
                                match.url.substringBefore('#'),
                                match.url.substringAfter('#', "")
                                    .takeIf { it.isNotBlank() },
                                imageDir,
                            )
                        }
                    }
                    ChapterContent.NovelHtml(
                        html?.takeIf { it.isNotBlank() }
                            ?: throw IOException(
                                KagiriLocale.tr(
                                    "No content found in this EPUB chapter",
                                ),
                            ),
                    )
                }
                ranarth.kagiri.core.ImportKind.FB2 -> {
                    val index = chapter.externalId.removePrefix("fb2:")
                        .toIntOrNull() ?: 0
                    val fb2 = Fb2Parser.parse(file)
                        ?: throw IOException(KagiriLocale.tr("Could not read this FB2 file"))
                    val section = fb2.chapters.getOrNull(index)
                        ?: throw IOException(KagiriLocale.tr("No text found in this chapter"))
                    ChapterContent.NovelHtml(section.html)
                }
                ranarth.kagiri.core.ImportKind.TXT -> {
                    val index = chapter.externalId.removePrefix("txt:")
                        .toIntOrNull() ?: 0
                    val sections = splitTextChapters(file.readText())
                    val section = sections.getOrNull(index)
                        ?: throw IOException(KagiriLocale.tr("No text found in this chapter"))
                    ChapterContent.NovelHtml(
                        section.second.split(Regex("\\n{2,}"))
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .joinToString("\n") { "<p>${escapeHtmlText(it)}</p>" },
                    )
                }
                ranarth.kagiri.core.ImportKind.CBZ,
                ranarth.kagiri.core.ImportKind.ZIP_IMAGES,
                -> {
                    val metadata = ImportMetadataParser.parse(file)
                    val pagesDir = File(
                        appContext.cacheDir,
                        "local-pages/${book.id}",
                    ).apply { mkdirs() }
                    val pages = metadata.imageEntryNames.mapIndexed { index, entry ->
                        val extension = entry.substringAfterLast('.', "jpg")
                        val destination = File(pagesDir, "$index.$extension")
                        if (!destination.isFile) {
                            EpubParser.extractEntry(file, entry, destination)
                        }
                        SourcePage(index, Uri.fromFile(destination).toString())
                    }.filter { File(Uri.parse(it.imageUrl).path.orEmpty()).isFile }
                    if (pages.isEmpty()) throw IOException(KagiriLocale.tr("No pages found in this archive"))
                    ChapterContent.MangaPages(pages)
                }
                else -> throw IOException(KagiriLocale.tr("This local format cannot be read yet"))
            }
        }.recoverCatching { error ->
            if (error is CancellationException) throw error
            throw IOException(error.message ?: KagiriLocale.tr("Could not load chapter"), error)
        }
    }

    private suspend fun refreshLocalBook(book: BookEntity) {
        val now = System.currentTimeMillis()
        if (database.libraryDao().getByBookId(book.id) == null) {
            database.libraryDao().upsert(
                LibraryEntryEntity(bookId = book.id, addedAt = now, lastOpenedAt = now),
            )
        }
        val file = File(book.url)
        if (!file.isFile) return
        val metadata = runCatching { ImportMetadataParser.parse(file) }
            .getOrElse { ImportMetadataParser.parseFileName(file.name) }
        val epub = if (metadata.kind == ranarth.kagiri.core.ImportKind.EPUB) {
            EpubParser.parse(file)
        } else {
            null
        }
        val fb2 = if (metadata.kind == ranarth.kagiri.core.ImportKind.FB2) {
            Fb2Parser.parse(file)
        } else {
            null
        }
        val fb2CoverUrl = fb2?.coverBytes?.let { bytes ->
            val destination = File(
                appContext.filesDir,
                "covers/${book.externalId}.${fb2.coverExtension ?: "jpg"}",
            )
            runCatching {
                destination.parentFile?.mkdirs()
                destination.writeBytes(bytes)
                Uri.fromFile(destination).toString()
            }.getOrNull()
        }
        val coverCandidates = listOfNotNull(
            epub?.coverEntryPath,
            metadata.coverEntryName,
        ).distinct()
        val extractedCoverUrl = coverCandidates.firstNotNullOfOrNull { entry ->
            val extension = entry.substringAfterLast('.', "jpg").lowercase()
                .takeIf {
                    it in setOf(
                        "jpg", "jpeg", "png", "webp", "gif", "avif", "bmp", "svg",
                    )
                } ?: "jpg"
            val destination = File(
                appContext.filesDir,
                "covers/${book.externalId}.$extension",
            )
            if (EpubParser.extractEntry(file, entry, destination)) {
                Uri.fromFile(destination).toString()
            } else {
                null
            }
        }
        val existingCoverUrl = book.coverUrl?.takeIf { url ->
            url.isNotBlank() && when {
                url.startsWith("file:") ->
                    runCatching { File(Uri.parse(url).path.orEmpty()) }
                        .getOrNull()
                        ?.let { it.isFile && it.length() > 0L } == true
                url.startsWith("/") ->
                    File(url).let { it.isFile && it.length() > 0L }
                else -> true
            }
        }
        val coverUrl = fb2CoverUrl ?: extractedCoverUrl ?: existingCoverUrl
        val refreshed = book.copy(
            title = epub?.title?.takeIf { it.isNotBlank() }
                ?: fb2?.title?.takeIf { it.isNotBlank() }
                ?: metadata.title.ifBlank { book.title },
            author = epub?.author ?: fb2?.author ?: metadata.author ?: book.author,
            description = epub?.description ?: fb2?.description ?: book.description,
            coverUrl = coverUrl,
            genres = epub?.genres?.takeIf { it.isNotEmpty() }?.joinToString(",")
                ?: fb2?.genres?.takeIf { it.isNotEmpty() }?.joinToString(",")
                ?: book.genres,
            mediaType = if (ImportMetadataParser.isNovelKind(metadata.kind)) {
                "NOVEL"
            } else {
                "MANGA"
            },
            updatedAt = now,
        )
        database.bookDao().upsert(refreshed)
        syncLocalChapters(refreshed, metadata, epub, fb2, file, now)
    }

    private suspend fun syncLocalChapters(
        book: BookEntity,
        metadata: ImportMetadata,
        epub: ranarth.kagiri.core.EpubBook?,
        fb2: ranarth.kagiri.core.Fb2Book?,
        file: File,
        now: Long,
    ) {
        val desired: List<LocalChapterSeed> = when {
            epub != null && epub.chapters.isNotEmpty() -> epub.chapters.map { chapter ->
                val url = if (chapter.fragment.isNullOrBlank()) {
                    chapter.entryPath
                } else {
                    "${chapter.entryPath}#${chapter.fragment}"
                }
                LocalChapterSeed(
                    externalId = "epub:$url",
                    title = chapter.title,
                    url = url,
                    sizeBytes = chapter.sizeBytes,
                    chapterNumber = chapter.number,
                    hasChapterNumber = true,
                )
            }
            fb2 != null && fb2.chapters.isNotEmpty() -> fb2.chapters.mapIndexed { index, chapter ->
                LocalChapterSeed(
                    externalId = "fb2:$index",
                    title = chapter.title,
                    url = file.absolutePath,
                    sizeBytes = chapter.sizeBytes,
                )
            }
            metadata.kind == ranarth.kagiri.core.ImportKind.TXT -> {
                splitTextChapters(runCatching { file.readText() }.getOrDefault(""))
                    .mapIndexed { index, section ->
                        LocalChapterSeed(
                            externalId = "txt:$index",
                            title = section.first,
                            url = file.absolutePath,
                        )
                    }
            }
            else -> listOf(
                LocalChapterSeed(
                    externalId = "local-1",
                    title = book.title,
                    url = book.url,
                ),
            )
        }
        val existing = database.chapterDao().getByBookId(book.id)
        val existingByExternalId = existing.associateBy { it.externalId }
        val matchedOld = desired.map { seed ->
            existingByExternalId[seed.externalId]
                ?: existing.filter {
                    it.title.equals(seed.title, ignoreCase = true)
                }.singleOrNull()
        }
        val keptIds = matchedOld.filterNotNull().map { it.id }.toSet()
        existing.filter { it.id !in keptIds }
            .forEach { database.chapterDao().delete(it) }
        database.chapterDao().upsertAll(
            desired.mapIndexed { index, seed ->
                val old = matchedOld[index]
                ChapterEntity(
                    id = old?.id ?: 0L,
                    bookId = book.id,
                    externalId = seed.externalId,
                    title = seed.title,
                    chapterNumber = if (seed.hasChapterNumber) {
                        seed.chapterNumber
                    } else {
                        (index + 1).toDouble()
                    },
                    volume = metadata.volume?.toString(),
                    url = seed.url,
                    isRead = old?.isRead ?: false,
                    isReadManually = old?.isReadManually ?: false,
                    lastPageRead = old?.lastPageRead ?: 0,
                    totalPages = old?.totalPages ?: 0,
                    isDownloaded = old?.isDownloaded ?: false,
                    sizeBytes = seed.sizeBytes ?: old?.sizeBytes,
                    updatedAt = now,
                )
            },
        )
    }

    private fun splitTextChapters(text: String): List<Pair<String, String>> {
        val heading = Regex(
            "(?im)^(chapter|chap\\.?|bab|prologue|epilogue)\\b[^\\n]*$",
        )
        val matches = heading.findAll(text).toList()
        if (matches.isEmpty()) {
            return listOf(KagiriLocale.tr("Chapter 1") to text.trim())
        }
        return matches.mapIndexed { index, match ->
            val start = match.range.last + 1
            val end = matches.getOrNull(index + 1)?.range?.first ?: text.length
            match.value.trim() to text.substring(start, end).trim()
        }.filter { it.second.isNotBlank() }
            .ifEmpty { listOf(KagiriLocale.tr("Chapter 1") to text.trim()) }
    }

    private fun escapeHtmlText(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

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

    /** GET for translation providers: advanced-limits timeout and retries. */
    private suspend fun httpGetTranslationText(url: String): String =
        executeTranslationRequest {
            withContext(Dispatchers.IO) {
                val request = Request.Builder().url(url).get().build()
                translationHttpClient()
                    .newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw TranslationHttpException(
                                code = response.code,
                                message = KagiriLocale.tr("HTTP %s for translation request").format(response.code),
                                retryAfterMs = retryAfterMs(response),
                            )
                        }
                        response.body?.string()
                            ?: throw IOException(KagiriLocale.tr("Empty translation response"))
                    }
            }
        }

    private suspend fun httpGetBytes(
        url: String,
        viaImageLane: Boolean = false,
    ): ByteArray = withContext(Dispatchers.IO) {
        val client = if (viaImageLane) {
            KagiriImageLane.init(appContext)
            KagiriImageLane.client()
        } else {
            KagiriHttpClient.fromSettings(settingsStore)
        }
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(KagiriLocale.tr("HTTP %s for %s").format(response.code, url))
            }
            response.body?.bytes() ?: throw IOException(KagiriLocale.tr("Empty response for %s").format(url))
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

    private companion object {
        const val MAX_DOWNLOAD_ATTEMPTS = 3
        const val MAX_SIDELOAD_BYTES = 2_000_000
        val yandexFreeSidLock = Any()
        var yandexFreeSid: String? = null
        var yandexFreeSidFetchedAt: Long = 0L
    }
}

internal fun openAiChatCompletionsUrl(endpoint: String): String {
    val base = endpoint.trim().trimEnd('/')
    if (base.endsWith("/chat/completions")) return base
    val afterScheme = base.substringAfter("://", base)
    return if (afterScheme.contains('/')) {
        "$base/chat/completions"
    } else {
        "$base/v1/chat/completions"
    }
}

/**
 * OpenAI reasoning models (o-series, GPT-5) reject max_tokens and need
 * max_completion_tokens; other OpenAI and OpenAI-compatible models use
 * max_tokens.
 */
internal fun openAiMaxTokensField(provider: String, model: String): String {
    if (provider != TranslationProviderIds.OPENAI) return "max_tokens"
    val id = model.trim().lowercase().substringAfterLast('/')
    val reasoning = id.startsWith("gpt-5") ||
        Regex("^o[134](-|$)").containsMatchIn(id)
    return if (reasoning) "max_completion_tokens" else "max_tokens"
}

internal fun translationModelChain(primary: String, fallbackModels: String): List<String> =
    (listOf(primary.trim()) + fallbackModels.lineSequence().map { it.trim() })
        .filter { it.isNotEmpty() }
        .distinct()
        .take(6)

internal fun applyTranslationTuning(payload: JSONObject, tuningJson: String) {
    val raw = tuningJson.trim()
    if (raw.isEmpty()) return
    if (raw.length > 32_768) {
        throw IllegalStateException(KagiriLocale.tr("Translation Tuning JSON is too large"))
    }
    if (!raw.startsWith("{") || !raw.endsWith("}")) {
        throw IllegalStateException(KagiriLocale.tr("Translation Tuning JSON must be a JSON object"))
    }
    val tuning = try {
        JSONObject(raw)
    } catch (e: Exception) {
        throw IllegalStateException(
            KagiriLocale.tr("Translation Tuning JSON is invalid: %s").format(e.message.orEmpty()),
            e,
        )
    }
    mergeTranslationTuning(payload, tuning, topLevel = true)
}

private fun mergeTranslationTuning(
    target: JSONObject,
    tuning: JSONObject,
    topLevel: Boolean,
) {
    tuning.keys().forEach { key ->
        if (topLevel && (key == "model" || key == "messages" || key == "stream" ||
                key == "system" || key == "max_tokens" ||
                key == "max_completion_tokens" || key == "contents" ||
                key == "systemInstruction")) {
            return@forEach
        }
        val value = tuning.opt(key)
        val existing = target.opt(key)
        when {
            value == null || value === JSONObject.NULL -> target.remove(key)
            value is JSONObject && existing is JSONObject ->
                mergeTranslationTuning(existing, value, topLevel = false)
            else -> target.put(key, value)
        }
    }
}


internal fun splitYandexFreeText(text: String, maxChars: Int = 3500): List<String> {
    if (text.length <= maxChars) return listOf(text)
    val chunks = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        var end = minOf(start + maxChars, text.length)
        if (end < text.length) {
            val boundary = text.lastIndexOfAny(
                charArrayOf('\n', '.', '!', '?', ';', ',', ' '),
                startIndex = end - 1,
            )
            if (boundary > start + maxChars / 2) end = boundary + 1
        }
        chunks += text.substring(start, end)
        start = end
    }
    return chunks
}

internal fun unescapeHtmlEntities(text: String): String =
    text.replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
