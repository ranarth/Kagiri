package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.tts.SpeechChapter
import ranarth.kagiri.tts.SpeechEvent
import ranarth.kagiri.tts.SpeechState
import ranarth.kagiri.tts.SpeechStatus
import ranarth.kagiri.tts.reduceSpeech
import ranarth.kagiri.tts.shouldAutoAdvanceChapter
import ranarth.kagiri.tts.sleepDeadlineElapsedMs
import ranarth.kagiri.tts.sleepTimerExpired
import ranarth.kagiri.tts.splitSpeechText

class SpeechPlaybackTest {
    private val chapter = SpeechChapter(
        bookTitle = "Book",
        chapterTitle = "Chapter 2",
        bookId = 1L,
        chapterId = 2L,
        chapterIndex = 1,
        paragraphCount = 10,
        hasPreviousChapter = true,
        hasNextChapter = true,
    )

    @Test
    fun startWaitsForEngineThenSpeaks() {
        val starting = reduceSpeech(
            SpeechState(),
            SpeechEvent.StartChapter(chapter, paragraphIndex = 3),
        )
        assertEquals(SpeechStatus.Starting, starting.status)
        assertEquals(3, starting.paragraphIndex)
        val speaking = reduceSpeech(starting, SpeechEvent.EngineReady)
        assertEquals(SpeechStatus.Speaking, speaking.status)
        assertTrue(speaking.engineReady)
    }

    @Test
    fun pauseResumeAndSegmentAdvanceKeepPosition() {
        var state = reduceSpeech(
            SpeechState(engineReady = true, chapterControlsAvailable = true),
            SpeechEvent.StartChapter(chapter, paragraphIndex = 0),
        )
        state = reduceSpeech(state, SpeechEvent.SegmentAdvanced(4))
        state = reduceSpeech(state, SpeechEvent.Pause)
        assertEquals(SpeechStatus.Paused, state.status)
        assertEquals(4, state.paragraphIndex)
        state = reduceSpeech(state, SpeechEvent.Resume)
        assertEquals(SpeechStatus.Speaking, state.status)
        assertEquals(4, state.paragraphIndex)
    }

    @Test
    fun pauseFromIdleIsIgnoredAndStopClearsSession() {
        assertEquals(
            SpeechStatus.Idle,
            reduceSpeech(SpeechState(), SpeechEvent.Pause).status,
        )
        var state = reduceSpeech(
            SpeechState(engineReady = true, sleepEndsAtElapsedMs = 99L),
            SpeechEvent.StartChapter(chapter, paragraphIndex = 1),
        )
        state = reduceSpeech(state, SpeechEvent.Stop)
        assertEquals(SpeechStatus.Idle, state.status)
        assertNull(state.chapter)
        assertEquals(-1, state.paragraphIndex)
        assertNull(state.sleepEndsAtElapsedMs)
        assertTrue(state.engineReady)
    }

    @Test
    fun chapterLoadBlocksSkipsUntilNextChapterStarts() {
        var state = reduceSpeech(
            SpeechState(engineReady = true, chapterControlsAvailable = true),
            SpeechEvent.StartChapter(chapter, paragraphIndex = 9),
        )
        assertTrue(state.canSkipNext)
        assertTrue(state.canSkipPrevious)
        state = reduceSpeech(state, SpeechEvent.LoadChapter(targetIndex = 2))
        assertEquals(SpeechStatus.LoadingChapter, state.status)
        assertEquals(2, state.pendingChapterIndex)
        assertFalse(state.canSkipNext)
        state = reduceSpeech(
            state,
            SpeechEvent.StartChapter(chapter.copy(chapterIndex = 2), paragraphIndex = 0),
        )
        assertEquals(SpeechStatus.Speaking, state.status)
        assertEquals(-1, state.pendingChapterIndex)
    }

    @Test
    fun pauseDuringChapterLoadResumesIntoLoad() {
        var state = reduceSpeech(
            SpeechState(engineReady = true, chapterControlsAvailable = true),
            SpeechEvent.StartChapter(chapter, paragraphIndex = 9),
        )
        state = reduceSpeech(state, SpeechEvent.LoadChapter(targetIndex = 2))
        state = reduceSpeech(state, SpeechEvent.Pause)
        assertEquals(SpeechStatus.Paused, state.status)
        assertEquals(2, state.pendingChapterIndex)
        state = reduceSpeech(state, SpeechEvent.Resume)
        assertEquals(SpeechStatus.LoadingChapter, state.status)
        assertEquals(2, state.pendingChapterIndex)
    }

    @Test
    fun skipAvailabilityNeedsHandlerAndNeighbour() {
        val noHandler = reduceSpeech(
            SpeechState(engineReady = true),
            SpeechEvent.StartChapter(chapter, paragraphIndex = 0),
        )
        assertFalse(noHandler.canSkipNext)
        val lastChapter = reduceSpeech(
            SpeechState(engineReady = true, chapterControlsAvailable = true),
            SpeechEvent.StartChapter(
                chapter.copy(hasNextChapter = false),
                paragraphIndex = 0,
            ),
        )
        assertFalse(lastChapter.canSkipNext)
        assertTrue(lastChapter.canSkipPrevious)
    }

    @Test
    fun failureKeepsChapterForStatusButEndsSession() {
        var state = reduceSpeech(
            SpeechState(engineReady = true),
            SpeechEvent.StartChapter(chapter, paragraphIndex = 2),
        )
        state = reduceSpeech(state, SpeechEvent.Fail("boom"))
        assertEquals(SpeechStatus.Failed, state.status)
        assertFalse(state.isActive)
        assertEquals("boom", state.error)
        assertEquals(chapter, state.chapter)
    }

    @Test
    fun autoAdvanceNeedsSettingNeighbourAndHandler() {
        assertTrue(shouldAutoAdvanceChapter(true, true, true))
        assertFalse(shouldAutoAdvanceChapter(false, true, true))
        assertFalse(shouldAutoAdvanceChapter(true, false, true))
        assertFalse(shouldAutoAdvanceChapter(true, true, false))
    }

    @Test
    fun sleepTimerDeadlineAndExpiry() {
        assertNull(sleepDeadlineElapsedMs(nowElapsedMs = 1_000L, sleepTimerMinutes = 0))
        val deadline = sleepDeadlineElapsedMs(nowElapsedMs = 1_000L, sleepTimerMinutes = 15)
        assertEquals(901_000L, deadline)
        assertFalse(sleepTimerExpired(deadline, nowElapsedMs = 900_999L))
        assertTrue(sleepTimerExpired(deadline, nowElapsedMs = 901_000L))
        assertFalse(sleepTimerExpired(null, nowElapsedMs = Long.MAX_VALUE))
    }

    @Test
    fun splitSpeechTextChunksLongParagraphs() {
        assertEquals(emptyList<String>(), splitSpeechText("  "))
        assertEquals(listOf("One. Two!"), splitSpeechText("One. Two!"))
        val long = "a".repeat(2_500)
        val chunks = splitSpeechText(long)
        assertEquals(listOf(1000, 1000, 500), chunks.map { it.length })
    }
}
