package ranarth.kagiri

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.ui.screens.EndOverscrollAccumulator

class EndOverscrollAccumulatorTest {
    @Test
    fun normalScrollAndFlingAtEndDoNotAdvanceChapter() {
        val accumulator = EndOverscrollAccumulator(thresholdPx = 100f)

        assertFalse(
            accumulator.onPostScroll(
                unconsumedY = -200f,
                atEnd = false,
                isDrag = true,
                nowMs = 0L,
            ),
        )
        assertFalse(
            accumulator.onPostScroll(
                unconsumedY = -200f,
                atEnd = true,
                isDrag = false,
                nowMs = 0L,
            ),
        )
    }

    @Test
    fun deliberateDragPastThresholdAdvancesOnceWithDebounce() {
        val accumulator = EndOverscrollAccumulator(thresholdPx = 100f)

        assertFalse(accumulator.onPostScroll(-60f, atEnd = true, isDrag = true, nowMs = 0L))
        assertTrue(accumulator.onPostScroll(-40f, atEnd = true, isDrag = true, nowMs = 16L))
        assertFalse(accumulator.onPostScroll(-200f, atEnd = true, isDrag = true, nowMs = 32L))

        accumulator.onGestureEnd()
        assertFalse(accumulator.onPostScroll(-200f, atEnd = true, isDrag = true, nowMs = 100L))
        assertTrue(accumulator.onPostScroll(-200f, atEnd = true, isDrag = true, nowMs = 1_300L))
    }

    @Test
    fun reversingOrLeavingEndResetsAccumulation() {
        val accumulator = EndOverscrollAccumulator(thresholdPx = 100f)

        assertFalse(accumulator.onPostScroll(-80f, atEnd = true, isDrag = true, nowMs = 0L))
        assertFalse(accumulator.onPostScroll(80f, atEnd = true, isDrag = true, nowMs = 16L))
        assertFalse(accumulator.onPostScroll(-80f, atEnd = true, isDrag = true, nowMs = 32L))
        assertFalse(accumulator.onPostScroll(-80f, atEnd = false, isDrag = true, nowMs = 48L))
        assertFalse(accumulator.onPostScroll(-80f, atEnd = true, isDrag = true, nowMs = 64L))
        assertTrue(accumulator.onPostScroll(-20f, atEnd = true, isDrag = true, nowMs = 80L))
    }
}
