package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.screens.chaptersInRange
import ranarth.kagiri.ui.screens.chapterSelectionKey
import ranarth.kagiri.ui.screens.formatChapterRangeValue
import ranarth.kagiri.ui.screens.selectedChaptersInBookOrder
import ranarth.kagiri.ui.screens.toggleChapterSelection

class ChapterRangeTest {
    private val chapters = listOf(
        SampleChapterUi("Ch. 1", "Chapter 1", "", dbId = 1),
        SampleChapterUi("Ch. 8.1", "Chapter 8.1", "", dbId = 2),
        SampleChapterUi("Ch. 8.2", "Chapter 8.2", "", dbId = 3),
        SampleChapterUi("Ch. 16", "Chapter 16", "", dbId = 4),
    )

    @Test
    fun rangeIncludesDecimalChapters() {
        assertEquals(
            listOf(2L, 3L),
            chaptersInRange(chapters, 8.0, 9.0).map { it.dbId },
        )
        assertEquals(
            listOf(1L, 2L, 3L, 4L),
            chaptersInRange(chapters, 1.0, 16.0).map { it.dbId },
        )
    }

    @Test
    fun reversedRangeIsEmpty() {
        assertEquals(emptyList<SampleChapterUi>(), chaptersInRange(chapters, 16.0, 1.0))
    }

    @Test
    fun holdSelectionTogglesAndKeepsBookOrder() {
        var selected = toggleChapterSelection(emptySet(), chapters[3])
        selected = toggleChapterSelection(selected, chapters[1])
        assertEquals(
            listOf(2L, 4L),
            selectedChaptersInBookOrder(chapters, selected).map { it.dbId },
        )
        selected = toggleChapterSelection(selected, chapters[3])
        assertEquals(setOf(chapterSelectionKey(chapters[1])), selected)
    }

    @Test
    fun rangeValuesFormatWithoutTrailingZero() {
        assertEquals("16", formatChapterRangeValue(16.0))
        assertEquals("8.2", formatChapterRangeValue(8.2))
    }
}
