package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.LibraryCardStyle
import ranarth.kagiri.core.normalizeLibraryCardStyle
import ranarth.kagiri.core.normalizeLibraryColumns
import ranarth.kagiri.core.orderChapters

@RunWith(RobolectricTestRunner::class)
class LibraryDisplaySettingsTest {
    @Test
    fun cardStyleNormalizationCoversAllStylesAndLegacyAliases() {
        assertEquals(LibraryCardStyle.MAT, normalizeLibraryCardStyle("mat"))
        assertEquals(LibraryCardStyle.STATUS_ABOVE, normalizeLibraryCardStyle("status_above"))
        assertEquals(LibraryCardStyle.ON_COVER, normalizeLibraryCardStyle("on_cover"))
        assertEquals(LibraryCardStyle.ON_COVER_ABOVE, normalizeLibraryCardStyle("on_cover_above"))
        assertEquals(LibraryCardStyle.PROGRESS_ABOVE, normalizeLibraryCardStyle("progress_above"))
        assertEquals(LibraryCardStyle.STATUS_ABOVE, normalizeLibraryCardStyle("above"))
        assertEquals(LibraryCardStyle.ON_COVER, normalizeLibraryCardStyle("covertitle"))
        assertEquals(LibraryCardStyle.MAT, normalizeLibraryCardStyle("belowcover"))
        assertEquals(LibraryCardStyle.PROGRESS_ABOVE, normalizeLibraryCardStyle("stats"))
        assertEquals(LibraryCardStyle.MAT, normalizeLibraryCardStyle(null))
        assertEquals(LibraryCardStyle.MAT, normalizeLibraryCardStyle("unknown"))
        assertEquals(
            listOf("Classic", "Header", "Overlay", "Overlay + Header", "Progress"),
            LibraryCardStyle.entries.map { it.label },
        )
    }

    @Test
    fun columnsClampToTwoThroughSix() {
        assertEquals(2, normalizeLibraryColumns(0))
        assertEquals(2, normalizeLibraryColumns(2))
        assertEquals(4, normalizeLibraryColumns(4))
        assertEquals(6, normalizeLibraryColumns(6))
        assertEquals(6, normalizeLibraryColumns(9))
    }

    @Test
    fun chapterOrderNewestAndOldestWithDecimalAndUnknownNumbers() {
        data class Chapter(val number: Double?, val id: Long)

        val chapters = listOf(
            Chapter(2.0, 2L),
            Chapter(null, 9L),
            Chapter(10.5, 5L),
            Chapter(1.0, 1L),
            Chapter(2.0, 3L),
        )
        val oldest = orderChapters(chapters, newestFirst = false, number = { it.number }, tieBreaker = { it.id })
        assertEquals(listOf(1L, 2L, 3L, 5L, 9L), oldest.map { it.id })
        val newest = orderChapters(chapters, newestFirst = true, number = { it.number }, tieBreaker = { it.id })
        assertEquals(oldest.reversed().map { it.id }, newest.map { it.id })
    }

    @Test
    fun libraryDisplaySettingsPersist() {
        val context = RuntimeEnvironment.getApplication()
        val store = KagiriSettingsStore(context)
        store.libraryColumns = 9
        assertEquals(6, KagiriSettingsStore(context).libraryColumns)
        store.libraryColumns = 1
        assertEquals(2, KagiriSettingsStore(context).libraryColumns)
        store.libraryCardStyle = LibraryCardStyle.PROGRESS_ABOVE
        assertEquals(
            LibraryCardStyle.PROGRESS_ABOVE,
            KagiriSettingsStore(context).libraryCardStyle,
        )
        assertTrue(store.chapterOrderNewestFirst)
        store.chapterOrderNewestFirst = false
        assertFalse(KagiriSettingsStore(context).chapterOrderNewestFirst)
        store.libraryViewMode = "list"
        assertEquals("list", KagiriSettingsStore(context).libraryViewMode)
        store.libraryViewMode = "bogus"
        assertEquals("grid", KagiriSettingsStore(context).libraryViewMode)
        store.librarySort = "unread"
        assertEquals("unread", KagiriSettingsStore(context).librarySort)
        store.librarySort = "bogus"
        assertEquals("recent", KagiriSettingsStore(context).librarySort)
    }
}
