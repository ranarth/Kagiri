package ranarth.kagiri

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import androidx.sqlite.db.framework.FrameworkSQLiteDatabase
import android.database.sqlite.SQLiteDatabase
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.data.db.BookEntity
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.DownloadQueueEntity
import ranarth.kagiri.data.db.HistoryEntity
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.data.db.TranslationFinalCacheEntity
import ranarth.kagiri.sourceapi.SourceBook

@RunWith(RobolectricTestRunner::class)
class LibrarySemanticsTest {
    @Test
    fun readingCreatesHistoryWithoutLibraryEntryUntilExplicitAdd() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, KagiriDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = KagiriRepository(
                context,
                KagiriSettingsStore(context),
                database,
            )
            val entry = SourceCatalogEntry(
                id = "fixture",
                name = "Fixture",
                language = "en",
                version = "1.0.0",
                url = "https://example.invalid/fixture.lua",
                icon = "",
                contentType = "MANGA",
            )
            val bookId = repository.seedSourceBook(
                entry,
                SourceBook(
                    id = "book-1",
                    title = "Fixture Book",
                    url = "https://example.invalid/book-1",
                ),
            ).getOrThrow()

            assertTrue(repository.library.first().isEmpty())
            assertFalse(repository.books.first().single().isInLibrary)

            database.chapterDao().upsertAll(
                listOf(ChapterEntity(
                    bookId = bookId,
                    externalId = "chapter-1",
                    title = "Chapter 1",
                    chapterNumber = 1.0,
                    url = "https://example.invalid/book-1/1",
                )),
            )
            val chapterId = database.chapterDao().getByBookId(bookId).single().id
            repository.recordChapterOpened(bookId, chapterId)

            assertTrue(repository.library.first().isEmpty())
            val historyBook = repository.books.first().single()
            assertFalse(historyBook.isInLibrary)
            assertEquals(chapterId, historyBook.lastChapterId)
            assertTrue(historyBook.lastReadAt > 0L)

            repository.addToLibrary(bookId)
            assertEquals(listOf(bookId), repository.library.first().map { it.book.id })
            assertTrue(repository.books.first().single().isInLibrary)

            repository.removeFromLibrary(bookId)
            assertTrue(repository.library.first().isEmpty())
            assertFalse(repository.books.first().single().isInLibrary)
            assertEquals(chapterId, repository.books.first().single().lastChapterId)
        } finally {
            database.close()
        }
    }

    @Test
    fun mangaAndNovelProgressPersistReadAndStatus() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, KagiriDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = KagiriRepository(
                context,
                KagiriSettingsStore(context),
                database,
            )
            for (mediaType in listOf("MANGA", "LIGHT_NOVEL")) {
                val bookId = database.bookDao().upsert(
                    BookEntity(
                        sourceId = "fixture",
                        externalId = "book-$mediaType",
                        title = "Fixture $mediaType",
                        mediaType = mediaType,
                        url = "https://example.invalid/$mediaType",
                    ),
                )
                database.chapterDao().upsertAll(
                    (1..4).map { number ->
                        ChapterEntity(
                            bookId = bookId,
                            externalId = "chapter-$number",
                            title = "Chapter $number",
                            chapterNumber = number.toDouble(),
                            url = "https://example.invalid/$mediaType/$number",
                        )
                    },
                )
                val chapters = database.chapterDao().getByBookId(bookId)
                    .sortedBy { it.chapterNumber }
                repository.recordChapterOpened(bookId, chapters[2].id)
                assertFalse(
                    repository.recordChapterProgress(
                        bookId, chapters[2].id, position = 5, total = 10, completed = false,
                    ),
                )
                var book = repository.books.first().single { it.book.id == bookId }
                assertFalse(book.chapters.single { it.id == chapters[2].id }.isRead)
                assertEquals(
                    5,
                    book.chapters.single { it.id == chapters[2].id }.lastPageRead,
                )
                assertTrue(chapters[2].id in book.historyChapterIds)

                assertTrue(
                    repository.recordChapterProgress(
                        bookId, chapters[2].id, position = 10, total = 10, completed = true,
                    ),
                )
                database.translationCacheDao().upsertFinal(
                    TranslationFinalCacheEntity(
                        cacheKey = "final-$mediaType",
                        bookId = bookId,
                        chapterId = chapters[2].id,
                        provider = "google",
                        sourceLang = "en",
                        targetLang = "id",
                        sourceHash = "hash",
                        translatedText = "translated",
                    ),
                )
                database.downloadQueueDao().enqueue(
                    DownloadQueueEntity(
                        bookId = bookId,
                        chapterId = chapters[1].id,
                        status = DownloadQueueEntity.DownloadStatus.COMPLETED,
                        progress = 100,
                    ),
                )
                book = repository.books.first().single { it.book.id == bookId }
                assertEquals(1, book.chapters.count { it.isRead })
                assertTrue(chapters[2].id in book.translatedChapterIds)
                assertEquals(
                    DownloadQueueEntity.DownloadStatus.COMPLETED,
                    book.downloadStates[chapters[1].id]?.status,
                )

                repository.markChapterRead(chapters[2].id, false)
                book = repository.books.first().single { it.book.id == bookId }
                val unread = book.chapters.single { it.id == chapters[2].id }
                assertFalse(unread.isRead)
                assertEquals(0, unread.lastPageRead)

                repository.markChapterRead(chapters[2].id, true)
                book = repository.books.first().single { it.book.id == bookId }
                val read = book.chapters.single { it.id == chapters[2].id }
                assertTrue(read.isRead)
                assertEquals(10, read.lastPageRead)
                assertEquals(10, read.totalPages)
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun partialChapterStaysUnreadAndWrongAutoReadIsRepaired() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val database = Room.inMemoryDatabaseBuilder(context, KagiriDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = KagiriRepository(
                context,
                KagiriSettingsStore(context),
                database,
            )
            val bookId = database.bookDao().upsert(
                BookEntity(
                    sourceId = "fixture",
                    externalId = "partial-book",
                    title = "Partial Book",
                    mediaType = "MANGA",
                    url = "https://example.invalid/partial",
                ),
            )
            database.chapterDao().upsertAll(
                (1..4).map { number ->
                    ChapterEntity(
                        bookId = bookId,
                        externalId = "chapter-$number",
                        title = "Chapter $number",
                        chapterNumber = number.toDouble(),
                        url = "https://example.invalid/partial/$number",
                    )
                },
            )
            val chapters = database.chapterDao().getByBookId(bookId)
                .sortedBy { it.chapterNumber }

            repository.recordChapterOpened(bookId, chapters[0].id)
            assertEquals(0, repository.readingStats.first().chaptersReadToday)
            assertTrue(
                repository.recordChapterProgress(
                    bookId, chapters[0].id, position = 10, total = 10,
                    completed = true,
                ),
            )
            assertEquals(1, repository.readingStats.first().chaptersReadToday)

            database.chapterDao().update(
                chapters[1].copy(isRead = true, lastPageRead = 10, totalPages = 10),
            )
            database.historyDao().upsert(
                HistoryEntity(
                    bookId = bookId,
                    chapterId = chapters[1].id,
                    lastReadAt = 200L,
                    pageIndex = 3,
                    scrollPosition = 40,
                ),
            )
            assertFalse(
                repository.recordChapterProgress(
                    bookId, chapters[1].id, position = 4, total = 10,
                    completed = false,
                ),
            )
            var book = repository.books.first().single { it.book.id == bookId }
            assertEquals(1, book.chapters.count { it.isRead })
            assertEquals(chapters[1].id, book.lastChapterId)
            assertFalse(book.chapters.single { it.id == chapters[1].id }.isRead)
            assertEquals(
                4,
                book.chapters.single { it.id == chapters[1].id }.lastPageRead,
            )
            assertEquals(1, repository.readingStats.first().chaptersReadToday)

            repository.markChapterRead(chapters[2].id, true)
            repository.recordChapterProgress(
                bookId, chapters[2].id, position = 2, total = 10,
                completed = false,
            )
            book = repository.books.first().single { it.book.id == bookId }
            val manual = book.chapters.single { it.id == chapters[2].id }
            assertTrue(manual.isRead)
            assertTrue(manual.isReadManually)

            assertTrue(
                repository.recordChapterProgress(
                    bookId, chapters[3].id, position = 10, total = 10,
                    completed = true,
                ),
            )
            repository.recordChapterProgress(
                bookId, chapters[3].id, position = 2, total = 10,
                completed = false,
            )
            book = repository.books.first().single { it.book.id == bookId }
            assertTrue(book.chapters.single { it.id == chapters[3].id }.isRead)
        } finally {
            database.close()
        }
    }

    @Test
    fun migration89RepairsHistoryOnlyAndPartialReadChapters() {
        val sqlite = SQLiteDatabase.create(null)
        try {
            sqlite.execSQL(
                "CREATE TABLE chapters (id INTEGER PRIMARY KEY, isRead INTEGER NOT NULL, " +
                    "lastPageRead INTEGER NOT NULL, totalPages INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE history (id INTEGER PRIMARY KEY, chapterId INTEGER NOT NULL)",
            )
            sqlite.execSQL("INSERT INTO chapters VALUES (1, 1, 0, 0)")
            sqlite.execSQL("INSERT INTO chapters VALUES (2, 1, 4, 10)")
            sqlite.execSQL("INSERT INTO chapters VALUES (3, 1, 10, 10)")
            sqlite.execSQL("INSERT INTO chapters VALUES (4, 1, 0, 0)")
            sqlite.execSQL("INSERT INTO history VALUES (1, 1)")
            KagiriDatabase.MIGRATION_8_9.migrate(FrameworkSQLiteDatabase(sqlite))
            val cursor = sqlite.rawQuery(
                "SELECT id, isRead, isReadManually FROM chapters ORDER BY id",
                null,
            )
            val rows = mutableListOf<Triple<Int, Int, Int>>()
            cursor.use {
                while (it.moveToNext()) {
                    rows += Triple(it.getInt(0), it.getInt(1), it.getInt(2))
                }
            }
            assertEquals(
                listOf(
                    Triple(1, 0, 0),
                    Triple(2, 0, 0),
                    Triple(3, 1, 0),
                    Triple(4, 1, 0),
                ),
                rows,
            )
        } finally {
            sqlite.close()
        }
    }
}
