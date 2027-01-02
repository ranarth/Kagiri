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
import ranarth.kagiri.core.glossaryTermMatchesPair
import ranarth.kagiri.core.selectEffectiveGlossaryTerms
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.data.db.GlossaryEntryEntity
import ranarth.kagiri.data.db.KagiriDatabase

@RunWith(RobolectricTestRunner::class)
class GlossaryLanguagePairTest {
    private fun term(
        sourceTerm: String,
        targetTerm: String,
        sourceLang: String,
        targetLang: String,
        bookId: Long? = null,
        caseSensitive: Boolean = false,
    ) = GlossaryEntryEntity(
        bookId = bookId,
        sourceTerm = sourceTerm,
        targetTerm = targetTerm,
        sourceLang = sourceLang,
        targetLang = targetLang,
        caseSensitive = caseSensitive,
    )

    @Test
    fun arbitraryPairMatchesOnlyThatPair() {
        assertTrue(glossaryTermMatchesPair("ja", "es", "ja", "es"))
        assertFalse(glossaryTermMatchesPair("ja", "es", "ja", "id"))
        assertFalse(glossaryTermMatchesPair("ja", "es", "en", "es"))
        assertTrue(glossaryTermMatchesPair("ko", "fr", "ko", "fr"))
        assertTrue(glossaryTermMatchesPair("en", "en", "en", "en"))
        assertFalse(glossaryTermMatchesPair("en", "en", "en", "id"))
    }

    @Test
    fun autoSourceMatchesAnySourceButTargetMustMatch() {
        assertTrue(glossaryTermMatchesPair("auto", "pt", "ja", "pt"))
        assertTrue(glossaryTermMatchesPair("", "pt", "ko", "pt"))
        assertFalse(glossaryTermMatchesPair("auto", "pt", "ja", "id"))
        assertTrue(glossaryTermMatchesPair("ja", "es", "auto", "es"))
        assertFalse(glossaryTermMatchesPair("ja", "es", "auto", "id"))
    }

    @Test
    fun regionVariantsMatchBaseLanguage() {
        assertTrue(glossaryTermMatchesPair("zh-tw", "pt-br", "zh", "pt"))
        assertTrue(glossaryTermMatchesPair("JA", "ES", "ja", "es"))
    }

    @Test
    fun selectionFiltersPairAndPrefersPerBookThenExactSource() {
        val terms = listOf(
            term("MaoMao", "global auto", "auto", "es"),
            term("MaoMao", "global exact", "ja", "es"),
            term("MaoMao", "book exact", "ja", "es", bookId = 7L),
            term("MaoMao", "wrong target", "ja", "id", bookId = 7L),
            term("Other", "other pair", "ko", "fr", bookId = 7L),
            term("Longer term here", "long", "ja", "es"),
        )
        val selected = selectEffectiveGlossaryTerms(terms, "ja", "es")
        assertEquals(
            listOf("Longer term here", "MaoMao"),
            selected.map { it.sourceTerm },
        )
        assertEquals("book exact", selected.last().targetTerm)

        val globalOnly = selectEffectiveGlossaryTerms(
            terms.filter { it.bookId == null },
            "ja",
            "es",
        )
        assertEquals(
            "global exact",
            globalOnly.single { it.sourceTerm == "MaoMao" }.targetTerm,
        )
    }

    @Test
    fun arbitraryPairPersistsAndEditChangesExactCodes() = runBlocking {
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
            val id = repository.upsertGlossary(
                term("MaoMao", "MaoMao", " JA ", " ES "),
            )
            var saved = repository.glossaryAll.first().single()
            assertEquals("ja", saved.sourceLang)
            assertEquals("es", saved.targetLang)

            repository.upsertGlossary(
                saved.copy(sourceLang = "ko", targetLang = "fr"),
            )
            saved = repository.glossaryAll.first().single()
            assertEquals(id, saved.id)
            assertEquals("ko", saved.sourceLang)
            assertEquals("fr", saved.targetLang)
        } finally {
            database.close()
        }
    }
}
