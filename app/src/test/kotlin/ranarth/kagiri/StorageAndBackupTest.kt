package ranarth.kagiri

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.data.BackupBook
import ranarth.kagiri.data.BackupCategories
import ranarth.kagiri.data.BackupChapter
import ranarth.kagiri.data.BackupPromptPreset
import ranarth.kagiri.data.BackupSettingEntry
import ranarth.kagiri.data.BackupTrackerLink
import ranarth.kagiri.data.KagiriBackupCodec
import ranarth.kagiri.data.KagiriBackupData
import ranarth.kagiri.data.KagiriBackupManager
import ranarth.kagiri.data.KagiriStorageManager
import ranarth.kagiri.data.StorageBucket
import ranarth.kagiri.data.autoBackupFilesToDelete
import ranarth.kagiri.data.filterBackupCategories
import ranarth.kagiri.data.isApiKeySetting
import ranarth.kagiri.data.migrateBackupIntervalDays
import ranarth.kagiri.data.orphanBookFolderIds
import ranarth.kagiri.data.storageDirectorySize
import ranarth.kagiri.data.db.BookEntity
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.HistoryEntity
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.data.db.LibraryEntryEntity
import ranarth.kagiri.data.db.TranslationFinalCacheEntity
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
class StorageAndBackupTest {
    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()

    private fun tempDir(): File = Files.createTempDirectory("kagiri-test").toFile()

    @Test
    fun directorySizeAndOrphanDetection() {
        val root = tempDir()
        File(root, "1").mkdirs()
        File(root, "1/page-001.jpg").writeBytes(ByteArray(100))
        File(root, "9").mkdirs()
        File(root, "9/page-001.jpg").writeBytes(ByteArray(50))
        File(root, "notes").mkdirs()
        assertEquals(150L, storageDirectorySize(root))
        assertEquals(listOf(9L), orphanBookFolderIds(root, setOf(1L)))
        assertEquals(0L, storageDirectorySize(File(root, "missing")))
    }

    @Test
    fun retentionOnlyDeletesOldestKagiriBackupsBeyondLimit() {
        val names = listOf(
            "kagiri-backup-20270101-000000.json",
            "kagiri-backup-20270102-000000.json",
            "kagiri-backup-20270103-000000.json",
            "other.json",
            "kagiri-backup-notes.txt",
        )
        assertEquals(
            listOf("kagiri-backup-20270101-000000.json"),
            autoBackupFilesToDelete(names, maxFiles = 2),
        )
        assertTrue(autoBackupFilesToDelete(names, maxFiles = 5).isEmpty())
    }

    @Test
    fun oldBackupIntervalsMigrateToWholeDays() {
        assertEquals(1, migrateBackupIntervalDays(60))
        assertEquals(1, migrateBackupIntervalDays(6 * 60))
        assertEquals(1, migrateBackupIntervalDays(12 * 60))
        assertEquals(1, migrateBackupIntervalDays(24 * 60))
        assertEquals(3, migrateBackupIntervalDays(3 * 24 * 60))
        assertEquals(7, migrateBackupIntervalDays(7 * 24 * 60))
        assertEquals(30, migrateBackupIntervalDays(90 * 24 * 60))
    }

    @Test
    fun apiKeySettingsAreRecognised() {
        assertTrue(isApiKeySetting("translation_api_keys"))
        assertTrue(isApiKeySetting("translation_api_keys_openai"))
        assertFalse(isApiKeySetting("translation_provider"))
    }

    @Test
    fun backupCodecRoundTripsV2AndReadsV1() {
        val data = KagiriBackupData(
            exportedAt = 42L,
            categories = BackupCategories(includeApiKeys = true, includeHistoryOnlyBooks = true),
            books = listOf(
                BackupBook(
                    sourceId = "src",
                    externalId = "b1",
                    title = "Title",
                    url = "https://example.invalid/b1",
                    chapters = listOf(
                        BackupChapter(externalId = "c1", title = "Ch 1", url = "u1", isRead = true),
                    ),
                ),
            ),
            trackerLinks = listOf(
                BackupTrackerLink(
                    sourceId = "src",
                    externalId = "b1",
                    tracker = "anilist",
                    remoteId = 7L,
                    remoteIdText = "7",
                    score = 8.5,
                ),
            ),
            promptPresets = listOf(BackupPromptPreset("p1", "Preset", "Translate", true)),
            selectedPromptPresetId = "p1",
            settings = listOf(BackupSettingEntry("theme_mode", "string", "FROSTED_DARK")),
            apiKeys = listOf(BackupSettingEntry("translation_api_keys", "string", "secret")),
            coverFiles = mapOf("b1.jpg" to "AA=="),
            pluginFiles = mapOf("src.lua" to "AA=="),
        )
        val decoded = KagiriBackupCodec.decode(KagiriBackupCodec.encode(data))
        assertEquals(2, decoded.version)
        assertEquals(data.books, decoded.books)
        assertEquals(data.trackerLinks, decoded.trackerLinks)
        assertEquals(data.promptPresets, decoded.promptPresets)
        assertEquals("p1", decoded.selectedPromptPresetId)
        assertEquals(data.settings, decoded.settings)
        assertEquals(data.apiKeys, decoded.apiKeys)
        assertEquals(data.coverFiles, decoded.coverFiles)
        assertEquals(data.pluginFiles, decoded.pluginFiles)
        assertTrue(decoded.categories.includeApiKeys)

        val v1 = """
            {"format":"kagiri-backup","version":1,"exportedAt":1,
             "books":[{"sourceId":"src","externalId":"b1","title":"T","url":"u"}],
             "library":[],"history":[],"glossary":[],"readingActivity":[]}
        """.trimIndent()
        val decodedV1 = KagiriBackupCodec.decode(v1)
        assertEquals(1, decodedV1.version)
        assertEquals(1, decodedV1.books.size)
        assertTrue(decodedV1.trackerLinks.isEmpty())
        assertFalse(decodedV1.categories.includeApiKeys)
    }

    @Test
    fun categoriesFilterDropsDisabledSections() {
        val data = KagiriBackupData(
            settings = listOf(
                BackupSettingEntry("theme_mode", "string", "FROSTED_DARK"),
                BackupSettingEntry("installed_sources", "stringSet", "[\"src\"]"),
            ),
            apiKeys = listOf(BackupSettingEntry("translation_api_keys", "string", "secret")),
            promptPresets = listOf(BackupPromptPreset("p1", "Preset", "Translate")),
            coverFiles = mapOf("b1.jpg" to "AA=="),
            pluginFiles = mapOf("src.lua" to "AA=="),
        )
        val filtered = filterBackupCategories(
            data,
            BackupCategories(
                includeCovers = false,
                includeSettings = true,
                includeApiKeys = false,
                includePlugins = false,
            ),
        )
        assertTrue(filtered.apiKeys.isEmpty())
        assertTrue(filtered.coverFiles.isEmpty())
        assertTrue(filtered.pluginFiles.isEmpty())
        assertEquals(listOf("theme_mode"), filtered.settings.map { it.key })
        assertEquals(1, filtered.promptPresets.size)

        val noSettings = filterBackupCategories(
            data,
            BackupCategories(includeSettings = false),
        )
        assertEquals(listOf("installed_sources"), noSettings.settings.map { it.key })
        assertTrue(noSettings.promptPresets.isEmpty())
    }

    @Test
    fun storageBucketsMeasureAndClearSafely() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, KagiriDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val mangaId = database.bookDao().upsert(
                BookEntity(
                    sourceId = "src", externalId = "m1", title = "Manga",
                    mediaType = "MANGA", url = "u",
                ),
            )
            val novelId = database.bookDao().upsert(
                BookEntity(
                    sourceId = "src", externalId = "n1", title = "Novel",
                    mediaType = "NOVEL", url = "u",
                ),
            )
            val historyOnlyId = database.bookDao().upsert(
                BookEntity(
                    sourceId = "src", externalId = "h1", title = "History only",
                    mediaType = "MANGA", url = "u",
                ),
            )
            database.libraryDao().upsert(LibraryEntryEntity(bookId = mangaId))
            database.libraryDao().upsert(LibraryEntryEntity(bookId = novelId))
            val mangaChapterId = database.chapterDao().let { dao ->
                dao.upsertAll(
                    listOf(
                        ChapterEntity(
                            bookId = mangaId, externalId = "c1", title = "Ch 1",
                            url = "u", isRead = true, lastPageRead = 3, isDownloaded = true,
                        ),
                    ),
                )
                dao.getByBookId(mangaId).single().id
            }
            val historyChapterId = database.chapterDao().let { dao ->
                dao.upsertAll(
                    listOf(
                        ChapterEntity(
                            bookId = historyOnlyId, externalId = "c1", title = "Ch 1", url = "u",
                        ),
                    ),
                )
                dao.getByBookId(historyOnlyId).single().id
            }
            database.historyDao().upsert(
                HistoryEntity(bookId = historyOnlyId, chapterId = historyChapterId, lastReadAt = 5L),
            )
            database.translationCacheDao().upsertFinal(
                TranslationFinalCacheEntity(
                    cacheKey = "manga-final", bookId = mangaId, chapterId = mangaChapterId,
                    provider = "p", sourceLang = "ja", targetLang = "id",
                    sourceHash = "h", translatedText = "manga text",
                ),
            )
            database.translationCacheDao().upsertFinal(
                TranslationFinalCacheEntity(
                    cacheKey = "novel-final", bookId = novelId,
                    provider = "p", sourceLang = "en", targetLang = "id",
                    sourceHash = "h", translatedText = "novel final text",
                ),
            )

            val mangaDownload = File(context.filesDir, "downloads/$mangaId/$mangaChapterId")
                .apply { mkdirs() }
            File(mangaDownload, "page-001.jpg").writeBytes(ByteArray(200))
            val novelDownload = File(context.filesDir, "downloads/$novelId/1").apply { mkdirs() }
            File(novelDownload, "chapter.html").writeBytes(ByteArray(300))
            val historyDownload = File(context.filesDir, "downloads/$historyOnlyId/$historyChapterId")
                .apply { mkdirs() }
            File(historyDownload, "page-001.jpg").writeBytes(ByteArray(70))
            val orphan = File(context.filesDir, "downloads/999999/1").apply { mkdirs() }
            File(orphan, "page-001.jpg").writeBytes(ByteArray(40))
            val rendered = File(context.cacheDir, "rendered-pages").apply { mkdirs() }
            File(rendered, "page.webp").writeBytes(ByteArray(90))
            val imageCache = File(context.cacheDir, "image_cache").apply { mkdirs() }
            File(imageCache, "cover.jpg").writeBytes(ByteArray(60))

            val storage = KagiriStorageManager(context, database)
            val snapshot = storage.snapshot()
            assertEquals(270L, snapshot.offlineMangaBytes)
            assertEquals(300L, snapshot.offlineTextBytes)
            assertEquals(60L, snapshot.imageCacheBytes)
            assertEquals(90L + "manga text".length, snapshot.mangaTranslationBytes)
            assertEquals(1, snapshot.outOfLibrary.bookCount)
            assertEquals(1, snapshot.outOfLibrary.orphanFolderCount)
            assertEquals(110L, snapshot.outOfLibrary.bytes)

            storage.clearBucket(StorageBucket.MANGA_TRANSLATIONS)
            assertFalse(File(rendered, "page.webp").exists())
            assertEquals(
                null,
                database.translationCacheDao().getFinal("manga-final"),
            )
            assertTrue(database.translationCacheDao().getFinal("novel-final") != null)

            storage.clearBucket(StorageBucket.IMAGE_CACHE)
            assertFalse(File(imageCache, "cover.jpg").exists())
            assertTrue(File(mangaDownload, "page-001.jpg").exists())

            storage.clearBucket(StorageBucket.OFFLINE_MANGA)
            assertFalse(mangaDownload.exists())
            assertTrue(File(novelDownload, "chapter.html").exists())
            val chapter = database.chapterDao().getById(mangaChapterId)!!
            assertFalse(chapter.isDownloaded)
            assertTrue(chapter.isRead)
            assertEquals(3, chapter.lastPageRead)
            assertTrue(database.libraryDao().getByBookId(mangaId) != null)

            storage.clearOutOfLibrary()
            assertEquals(null, database.bookDao().getById(historyOnlyId))
            assertFalse(File(context.filesDir, "downloads/999999").exists())
            assertTrue(database.bookDao().getById(mangaId) != null)
            assertTrue(database.bookDao().getById(novelId) != null)
            val after = storage.snapshot()
            assertEquals(0, after.outOfLibrary.bookCount)
            assertEquals(0, after.outOfLibrary.orphanFolderCount)
        } finally {
            database.close()
        }
    }

    @Test
    fun backupExportHonoursHistoryOnlyAndCategories() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, KagiriDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val libraryId = database.bookDao().upsert(
                BookEntity(sourceId = "src", externalId = "lib", title = "Lib", url = "u"),
            )
            val historyId = database.bookDao().upsert(
                BookEntity(sourceId = "src", externalId = "hist", title = "Hist", url = "u"),
            )
            database.libraryDao().upsert(LibraryEntryEntity(bookId = libraryId))
            database.chapterDao().upsertAll(
                listOf(
                    ChapterEntity(bookId = historyId, externalId = "c1", title = "Ch", url = "u"),
                ),
            )
            val chapterId = database.chapterDao().getByBookId(historyId).single().id
            database.historyDao().upsert(
                HistoryEntity(bookId = historyId, chapterId = chapterId, lastReadAt = 9L),
            )
            val manager = KagiriBackupManager(database, context)

            val withoutHistory = manager.exportData(
                BackupCategories(includeHistoryOnlyBooks = false),
            )
            assertEquals(listOf("lib"), withoutHistory.books.map { it.externalId })
            assertTrue(withoutHistory.history.isEmpty())

            val withHistory = manager.exportData(
                BackupCategories(includeHistoryOnlyBooks = true),
            )
            assertEquals(
                setOf("lib", "hist"),
                withHistory.books.map { it.externalId }.toSet(),
            )
            assertEquals(1, withHistory.history.size)
            assertEquals(
                1,
                withHistory.books.single { it.externalId == "hist" }.chapters.size,
            )
            assertTrue(withHistory.apiKeys.isEmpty())
        } finally {
            database.close()
        }
    }
}
