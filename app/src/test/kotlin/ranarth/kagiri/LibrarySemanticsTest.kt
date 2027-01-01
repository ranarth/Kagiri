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
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.db.KagiriDatabase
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
}
