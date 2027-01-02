package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.data.db.BookEntity
import ranarth.kagiri.data.mergeSourceBookEntity
import ranarth.kagiri.sourceapi.PublicationStatus
import ranarth.kagiri.sourceapi.SourceBook
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.screens.continueChapterFor
import ranarth.kagiri.ui.screens.hasActualReadingProgress

class BookDetailLogicTest {
    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()

    private fun chapter(
        number: Int,
        isRead: Boolean = false,
        progress: Int = 0,
    ) = SampleChapterUi(
        number = "Ch. $number",
        title = "Chapter $number",
        releaseDate = "",
        isRead = isRead,
        dbId = number.toLong(),
        progressPercent = progress,
    )

    private fun book(
        chapters: List<SampleChapterUi>,
        lastChapterId: Long? = null,
        lastReadAt: Long = 0L,
    ) = SampleBookUi(
        id = "1",
        title = "Title",
        author = "",
        source = "Source",
        status = "Ongoing",
        isCompleted = false,
        isLightNovel = false,
        genres = emptyList(),
        description = "",
        chapters = chapters,
        dbId = 1L,
        lastReadAt = lastReadAt,
        lastChapterId = lastChapterId,
    )

    @Test
    fun unreadBookStartsAtFirstChapterWithoutProgress() {
        val chapters = (1..49).map { chapter(it) }
        val target = book(chapters, lastReadAt = 123L)
        assertFalse(hasActualReadingProgress(target))
        assertEquals(1L, continueChapterFor(target)?.dbId)
    }

    @Test
    fun continueUsesHistoryThenNextUnreadAfterRead() {
        val chapters = listOf(
            chapter(1, isRead = true),
            chapter(2),
            chapter(3),
        )
        assertEquals(
            3L,
            continueChapterFor(book(chapters, lastChapterId = 3L))?.dbId,
        )
        assertEquals(2L, continueChapterFor(book(chapters))?.dbId)
        val readThroughThree = (1..4).map { chapter(it, isRead = it <= 3) }
        assertEquals(
            4L,
            continueChapterFor(book(readThroughThree, lastChapterId = 3L))?.dbId,
        )
        assertTrue(hasActualReadingProgress(book(chapters)))
    }

    @Test
    fun continueUsesPartialProgressAndAllReadRestarts() {
        val partial = listOf(
            chapter(1, isRead = true),
            chapter(2, progress = 40),
            chapter(3),
        )
        assertEquals(2L, continueChapterFor(book(partial))?.dbId)
        assertEquals(
            2L,
            continueChapterFor(book(partial, lastChapterId = 2L))?.dbId,
        )
        assertEquals(1, partial.count { it.isRead })
        val allRead = (1..3).map { chapter(it, isRead = true) }
        assertEquals(1L, continueChapterFor(book(allRead))?.dbId)
    }

    @Test
    fun seedMergeKeepsCachedDetailWhenListingIsSparse() {
        val existing = BookEntity(
            id = 7L,
            sourceId = "src",
            externalId = "https://example.test/book",
            title = "Cached Title",
            author = "Cached Author",
            description = "Cached description",
            coverUrl = "https://example.test/cover.jpg",
            status = "ONGOING",
            genres = "Action, Drama",
            rating = 8.5f,
            ratingCount = 120,
            url = "https://example.test/book",
        )
        val entry = SourceCatalogEntry(
            id = "src",
            name = "Source",
            language = "en",
            version = "1",
            url = "https://example.test",
            icon = "",
            contentType = "manga",
        )
        val listing = SourceBook(
            id = existing.url,
            title = "Listing Title",
            url = existing.url,
            status = PublicationStatus.UNKNOWN,
        )
        val merged = mergeSourceBookEntity(existing, entry, listing, null, now = 99L)
        assertEquals(7L, merged.id)
        assertEquals("Listing Title", merged.title)
        assertEquals("Cached Author", merged.author)
        assertEquals("Cached description", merged.description)
        assertEquals(existing.coverUrl, merged.coverUrl)
        assertEquals("ONGOING", merged.status)
        assertEquals("Action, Drama", merged.genres)
        assertEquals(8.5f, merged.rating)
        assertEquals(120, merged.ratingCount)
    }
}
