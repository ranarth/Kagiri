package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.ui.SampleChapterUi
import ranarth.kagiri.ui.screens.readerChapterHeading
import ranarth.kagiri.ui.screens.novelParagraphsWithoutDuplicateHeading
import ranarth.kagiri.ui.screens.readerChapterSelectionItems
import ranarth.kagiri.ui.screens.resumeChapterIndex

class ReaderChapterHeadingTest {
    @Test
    fun duplicateChapterNumberCollapses() {
        assertEquals("Chapter 1", readerChapterHeading("Ch. 1 · Chapter 1"))
        assertEquals("Chapter 15", readerChapterHeading("Ch. 15 · Chapter 15"))
    }

    @Test
    fun epubSpineNumberDoesNotDuplicateNamedChapter() {
        assertEquals(
            "Chapter 1: Maomao",
            readerChapterHeading("Ch. 2 · Chapter 1: Maomao"),
        )
        assertEquals(
            "Chapter 1: Maomao",
            chapterDisplayTitle(SampleChapterUi("Ch. 2", "Chapter 1: Maomao", "")),
        )
        assertEquals("Ch. 15 · The Fall", chapterDisplayTitle(SampleChapterUi("Ch. 15", "The Fall", "")))
    }

    @Test
    fun duplicateFirstParagraphRemovedWithoutLosingBody() {
        assertEquals(
            listOf(1 to "The story starts."),
            novelParagraphsWithoutDuplicateHeading(
                listOf("Chapter 1: Maomao", "The story starts."),
                "Ch. 2 · Chapter 1: Maomao",
            ),
        )
        assertEquals(
            listOf(0 to "Chapter 1: Maomao appears in the story."),
            novelParagraphsWithoutDuplicateHeading(
                listOf("Chapter 1: Maomao appears in the story."),
                "Ch. 2 · Chapter 1: Maomao",
            ),
        )
    }

    @Test
    fun distinctChapterNameKept() {
        assertEquals(
            "Chapter 15 · The Fall",
            readerChapterHeading("Ch. 15 · The Fall"),
        )
    }

    @Test
    fun plainTitlesUnchanged() {
        assertEquals("Chapter 3", readerChapterHeading("Ch. 3"))
        assertEquals("Prologue", readerChapterHeading("Prologue"))
    }

    @Test
    fun resumeUsesSavedPartialPosition() {
        assertEquals(0, resumeChapterIndex(0, 10, 10))
        assertEquals(3, resumeChapterIndex(4, 10, 10))
        assertEquals(6, resumeChapterIndex(4, 10, 20))
        assertEquals(9, resumeChapterIndex(10, 10, 10))
    }

    @Test
    fun chapterSelectionSearchKeepsOriginalIndex() {
        val chapters = listOf(
            SampleChapterUi("Ch. 3", "Chapter 3", ""),
            SampleChapterUi("Ch. 2", "The Fall", ""),
            SampleChapterUi("Ch. 1", "Chapter 1", ""),
        )
        assertEquals(
            listOf(1),
            readerChapterSelectionItems(chapters, "fall").map { it.first },
        )
        assertEquals(
            listOf(0, 1, 2),
            readerChapterSelectionItems(chapters, "").map { it.first },
        )
    }
}
