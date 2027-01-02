package ranarth.kagiri.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.ui.KagiriLocale
import java.io.File

enum class StorageBucket {
    DATABASE,
    IMAGE_CACHE,
    OFFLINE_TEXTS,
    OFFLINE_MANGA,
    MANGA_TRANSLATIONS,
}

data class OutOfLibraryUsage(
    val bookCount: Int = 0,
    val orphanFolderCount: Int = 0,
    val bytes: Long = 0L,
)

data class StorageSnapshot(
    val databaseBytes: Long = 0L,
    val imageCacheBytes: Long = 0L,
    val offlineTextBytes: Long = 0L,
    val offlineMangaBytes: Long = 0L,
    val mangaTranslationBytes: Long = 0L,
    val outOfLibrary: OutOfLibraryUsage = OutOfLibraryUsage(),
) {
    val totalBytes: Long
        get() = databaseBytes + imageCacheBytes + offlineTextBytes +
            offlineMangaBytes + mangaTranslationBytes

    fun bytesFor(bucket: StorageBucket): Long = when (bucket) {
        StorageBucket.DATABASE -> databaseBytes
        StorageBucket.IMAGE_CACHE -> imageCacheBytes
        StorageBucket.OFFLINE_TEXTS -> offlineTextBytes
        StorageBucket.OFFLINE_MANGA -> offlineMangaBytes
        StorageBucket.MANGA_TRANSLATIONS -> mangaTranslationBytes
    }
}

fun storageDirectorySize(file: File): Long = when {
    !file.exists() -> 0L
    file.isFile -> file.length()
    else -> file.listFiles()?.sumOf { storageDirectorySize(it) } ?: 0L
}

/** Numeric child folder ids under [parent] that do not belong to a known book. */
fun orphanBookFolderIds(parent: File, knownBookIds: Set<Long>): List<Long> =
    parent.listFiles()
        ?.filter { it.isDirectory }
        ?.mapNotNull { it.name.toLongOrNull() }
        ?.filter { it !in knownBookIds }
        ?.sorted()
        .orEmpty()

/**
 * Measured on-device storage for the Data and storage page.
 *
 * Layout: downloads/<bookId>/<chapterId> holds manga page-* files or a novel
 * chapter.html (+images/); imports/ holds local book files; covers/ holds
 * extracted local covers; cacheDir/rendered-pages holds translated manga
 * pages; filesDir/image_cache is Coil's durable disk cache (the cacheDir
 * twin is the pre-move location, still counted and cleared); epub-images/ and
 * local-pages/ are regenerable extraction caches. Translation text lives in
 * the Room database, split by the owning book's media type so clearing manga
 * translations never touches light-novel final translations.
 */
class KagiriStorageManager(
    context: Context,
    private val database: KagiriDatabase,
    private val cancelActiveDownloads: suspend (List<Long>) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val filesDir: File get() = appContext.filesDir
    private val cacheDir: File get() = appContext.cacheDir

    private fun downloadsDir() = File(filesDir, "downloads")
    private fun bookDownloadDir(bookId: Long) = File(downloadsDir(), bookId.toString())
    private fun imageCacheDirs() = listOf(
        File(filesDir, "image_cache"),
        File(cacheDir, "image_cache"),
        File(cacheDir, "manga"),
        File(cacheDir, "epub-images"),
        File(cacheDir, "local-pages"),
        File(filesDir, "images"),
    )

    private fun mangaTranslationDirs() = listOf(
        File(cacheDir, "rendered-pages"),
        File(filesDir, "translations"),
    )

    private fun databaseBytes(): Long {
        val dbFile = appContext.getDatabasePath(KagiriDatabase.DATABASE_NAME)
        return listOf("", "-wal", "-shm", "-journal")
            .sumOf { suffix -> File(dbFile.path + suffix).let { if (it.isFile) it.length() else 0L } }
    }

    suspend fun snapshot(): StorageSnapshot = withContext(Dispatchers.IO) {
        val books = database.bookDao().observeAll().first()
        val libraryIds = database.libraryDao().observeAll().first().map { it.bookId }.toSet()
        val mangaIds = books.filter { it.mediaType == "MANGA" }.map { it.id }
        val novelIds = books.filter { it.mediaType != "MANGA" }.map { it.id }
        val dao = database.translationCacheDao()
        StorageSnapshot(
            databaseBytes = databaseBytes(),
            imageCacheBytes = imageCacheDirs().sumOf { storageDirectorySize(it) },
            offlineTextBytes = novelIds.sumOf { storageDirectorySize(bookDownloadDir(it)) },
            offlineMangaBytes = mangaIds.sumOf { storageDirectorySize(bookDownloadDir(it)) },
            mangaTranslationBytes = mangaTranslationDirs().sumOf { storageDirectorySize(it) } +
                dao.mangaFinalTextBytes() + dao.mangaPartialTextBytes(),
            outOfLibrary = outOfLibraryUsage(books.map { it.id }.toSet(), libraryIds),
        )
    }

    private suspend fun outOfLibraryUsage(
        allBookIds: Set<Long>,
        libraryIds: Set<Long>,
    ): OutOfLibraryUsage {
        val books = database.bookDao().observeAll().first()
        val outBooks = books.filter { it.id !in libraryIds }
        val historyBookIds = database.historyDao().observeAll().first().map { it.bookId }.toSet()
        val dao = database.translationCacheDao()
        var residualBooks = 0
        var bytes = 0L
        for (book in outBooks) {
            val downloadBytes = storageDirectorySize(bookDownloadDir(book.id))
            val coverBytes = coverFilesFor(book.externalId).sumOf { it.length() }
            val cacheBytes = storageDirectorySize(File(cacheDir, "epub-images/${book.id}")) +
                storageDirectorySize(File(cacheDir, "local-pages/${book.id}"))
            val textBytes = dao.finalTextBytesForBook(book.id) + dao.partialTextBytesForBook(book.id)
            val hasResidual = downloadBytes > 0 || coverBytes > 0 || cacheBytes > 0 ||
                textBytes > 0 || book.id in historyBookIds
            if (hasResidual) {
                residualBooks++
                bytes += downloadBytes + coverBytes + cacheBytes + textBytes
            }
        }
        val orphanParents = listOf(downloadsDir(), File(cacheDir, "epub-images"), File(cacheDir, "local-pages"))
        var orphanFolders = 0
        for (parent in orphanParents) {
            for (orphanId in orphanBookFolderIds(parent, allBookIds)) {
                orphanFolders++
                bytes += storageDirectorySize(File(parent, orphanId.toString()))
            }
        }
        return OutOfLibraryUsage(residualBooks, orphanFolders, bytes)
    }

    private fun coverFilesFor(externalId: String): List<File> =
        File(filesDir, "covers").listFiles()
            ?.filter { it.isFile && it.name.substringBeforeLast('.') == externalId }
            .orEmpty()

    /** Clears one bucket. Returns bytes freed (measured before minus after). */
    suspend fun clearBucket(bucket: StorageBucket): Long = withContext(Dispatchers.IO) {
        val before = snapshot().bytesFor(bucket)
        when (bucket) {
            StorageBucket.DATABASE, StorageBucket.OFFLINE_TEXTS ->
                throw IllegalStateException(KagiriLocale.tr("Clearing this bucket is not supported"))
            StorageBucket.IMAGE_CACHE -> {
                runCatching {
                    coil3.SingletonImageLoader.get(appContext).apply {
                        memoryCache?.clear()
                        diskCache?.clear()
                    }
                }
                imageCacheDirs().forEach { it.deleteRecursively() }
            }
            StorageBucket.OFFLINE_MANGA -> clearOfflineManga()
            StorageBucket.MANGA_TRANSLATIONS -> {
                mangaTranslationDirs().forEach { it.deleteRecursively() }
                val dao = database.translationCacheDao()
                dao.deleteMangaFinals()
                dao.deleteMangaPartials()
            }
        }
        (before - snapshot().bytesFor(bucket)).coerceAtLeast(0L)
    }

    private suspend fun clearOfflineManga() {
        val books = database.bookDao().observeAll().first()
        val mangaIds = books.filter { it.mediaType == "MANGA" }.map { it.id }
        val chapters = database.chapterDao().observeAll().first()
            .filter { it.bookId in mangaIds.toSet() }
        val queue = database.downloadQueueDao().observeQueue().first()
            .filter { item -> chapters.any { it.id == item.chapterId } }
        cancelActiveDownloads(queue.map { it.id })
        if (chapters.isNotEmpty()) {
            database.downloadControlDao().deleteByChapterIds(chapters.map { it.id })
        }
        mangaIds.forEach { bookDownloadDir(it).deleteRecursively() }
        database.chapterDao().markMangaChaptersNotDownloaded(System.currentTimeMillis())
    }

    /**
     * Deletes residual data of books that are not in the library: their book
     * rows (cascading chapters, history, glossary, tracker links, stats),
     * downloads, covers, extraction caches and translation rows, plus orphan
     * folders whose book no longer exists. Library books are never touched.
     */
    suspend fun clearOutOfLibrary(): Long = withContext(Dispatchers.IO) {
        val before = snapshot().outOfLibrary.bytes
        val books = database.bookDao().observeAll().first()
        val libraryIds = database.libraryDao().observeAll().first().map { it.bookId }.toSet()
        val historyBookIds = database.historyDao().observeAll().first().map { it.bookId }.toSet()
        val dao = database.translationCacheDao()
        val outBooks = books.filter { it.id !in libraryIds }
        val residual = outBooks.filter { book ->
            storageDirectorySize(bookDownloadDir(book.id)) > 0 ||
                coverFilesFor(book.externalId).isNotEmpty() ||
                storageDirectorySize(File(cacheDir, "epub-images/${book.id}")) > 0 ||
                storageDirectorySize(File(cacheDir, "local-pages/${book.id}")) > 0 ||
                dao.finalTextBytesForBook(book.id) + dao.partialTextBytesForBook(book.id) > 0 ||
                book.id in historyBookIds
        }
        val chapterIds = database.chapterDao().observeAll().first()
            .filter { chapter -> residual.any { it.id == chapter.bookId } }
            .map { it.id }
        val queue = database.downloadQueueDao().observeQueue().first()
            .filter { it.chapterId in chapterIds.toSet() }
        cancelActiveDownloads(queue.map { it.id })
        for (book in residual) {
            bookDownloadDir(book.id).deleteRecursively()
            File(cacheDir, "epub-images/${book.id}").deleteRecursively()
            File(cacheDir, "local-pages/${book.id}").deleteRecursively()
            coverFilesFor(book.externalId).forEach { it.delete() }
            dao.deleteFinalsForBook(book.id)
            dao.deletePartialsForBook(book.id)
            database.bookDao().delete(book)
        }
        val remainingIds = database.bookDao().observeAll().first().map { it.id }.toSet()
        for (parent in listOf(downloadsDir(), File(cacheDir, "epub-images"), File(cacheDir, "local-pages"))) {
            orphanBookFolderIds(parent, remainingIds).forEach { orphanId ->
                File(parent, orphanId.toString()).deleteRecursively()
            }
        }
        (before - snapshot().outOfLibrary.bytes).coerceAtLeast(0L)
    }
}
