package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.ui.GlossaryItemUi
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.screens.glossaryPerBookEntries

class GlossaryPerBookListTest {
    private fun book(id: Long, title: String) = SampleBookUi(
        id = "book-$id",
        title = title,
        author = "",
        source = "Local",
        status = "",
        isCompleted = false,
        isLightNovel = true,
        genres = emptyList(),
        description = "",
        chapters = emptyList(),
        dbId = id,
    )

    private fun term(id: Long, bookId: Long, sourceTerm: String) = GlossaryItemUi(
        id = id,
        bookId = bookId,
        sourceTerm = sourceTerm,
        targetTerm = "replacement-$id",
        pairLabel = "EN \u2192 ID",
        type = "Custom equivalent",
        note = "",
        sourceLang = "en",
        targetLang = "id",
    )

    private val books = listOf(
        book(1L, "No Terms Book"),
        book(2L, "Assassin Book"),
        book(3L, "Apothecary Book"),
    )
    private val items = listOf(
        term(10L, 2L, "Killer"),
        term(11L, 2L, "Guild"),
        term(12L, 3L, "Maomao"),
    )

    @Test
    fun booksWithoutTermsAreHidden() {
        val entries = glossaryPerBookEntries(books, items, "")

        assertEquals(listOf(2L, 3L), entries.map { it.book.dbId })
        assertEquals(listOf(2, 1), entries.map { it.terms.size })
    }

    @Test
    fun searchDoesNotResurrectZeroTermBooks() {
        assertEquals(
            emptyList<Long>(),
            glossaryPerBookEntries(books, items, "No Terms").map { it.book.dbId },
        )
        assertEquals(
            listOf(2L),
            glossaryPerBookEntries(books, items, "Assassin").map { it.book.dbId },
        )
    }

    @Test
    fun searchByTermShowsOnlyMatchingTerms() {
        val entries = glossaryPerBookEntries(books, items, "Killer")

        assertEquals(listOf(2L), entries.map { it.book.dbId })
        assertEquals(listOf("Killer"), entries.single().terms.map { it.sourceTerm })
    }

    @Test
    fun firstTermMakesBookAppearAndDeletingLastTermRemovesIt() {
        val withFirstTerm = items + term(13L, 1L, "Debut")
        assertEquals(
            listOf(1L, 2L, 3L),
            glossaryPerBookEntries(books, withFirstTerm, "").map { it.book.dbId },
        )

        val withoutLastTerm = items.filterNot { it.bookId == 3L }
        assertEquals(
            listOf(2L),
            glossaryPerBookEntries(books, withoutLastTerm, "").map { it.book.dbId },
        )
    }
}
