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
        // Still the same drag that left and returned to the end: it
        // must not advance; only a fresh drag starting at the end can.
        assertFalse(accumulator.onPostScroll(-200f, atEnd = true, isDrag = true, nowMs = 64L))
        accumulator.onGestureEnd()
        assertTrue(accumulator.onPostScroll(-200f, atEnd = true, isDrag = true, nowMs = 80L))
    }

    @Test
    fun dragArrivingAtEndWhileScrollingDoesNotAdvance() {
        val accumulator = EndOverscrollAccumulator(thresholdPx = 100f)

        // Normal scrolling through content, reaching the bottom in
        // the same drag, then continuing to pull: no chapter jump.
        assertFalse(accumulator.onPostScroll(0f, atEnd = false, isDrag = true, nowMs = 0L))
        assertFalse(accumulator.onPostScroll(-500f, atEnd = true, isDrag = true, nowMs = 16L))
        assertFalse(accumulator.onPostScroll(-500f, atEnd = true, isDrag = true, nowMs = 32L))

        // A later deliberate pull that starts at the bottom does.
        accumulator.onGestureEnd()
        assertFalse(accumulator.onPostScroll(-60f, atEnd = true, isDrag = true, nowMs = 500L))
        assertTrue(accumulator.onPostScroll(-60f, atEnd = true, isDrag = true, nowMs = 516L))
    }
}
