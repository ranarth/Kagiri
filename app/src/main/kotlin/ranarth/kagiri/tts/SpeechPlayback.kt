package ranarth.kagiri.tts

enum class SpeechStatus { Idle, Starting, Speaking, Paused, LoadingChapter, Failed }

data class SpeechSegment(
    val paragraphIndex: Int,
    val text: String,
    val translated: Boolean,
)

data class SpeechChapter(
    val bookTitle: String,
    val chapterTitle: String,
    val bookId: Long?,
    val chapterId: Long?,
    val chapterIndex: Int,
    val paragraphCount: Int,
    val hasPreviousChapter: Boolean,
    val hasNextChapter: Boolean,
)

data class SpeechState(
    val status: SpeechStatus = SpeechStatus.Idle,
    val chapter: SpeechChapter? = null,
    val paragraphIndex: Int = -1,
    val pendingChapterIndex: Int = -1,
    val chapterControlsAvailable: Boolean = false,
    val engineReady: Boolean = false,
    val error: String? = null,
    val notificationsBlocked: Boolean = false,
    val sleepEndsAtElapsedMs: Long? = null,
) {
    val isActive: Boolean
        get() = status == SpeechStatus.Starting ||
            status == SpeechStatus.Speaking ||
            status == SpeechStatus.Paused ||
            status == SpeechStatus.LoadingChapter
    val isSpeaking: Boolean get() = status == SpeechStatus.Speaking
    val isPaused: Boolean get() = status == SpeechStatus.Paused
    val canSkipNext: Boolean
        get() = isActive && chapterControlsAvailable &&
            chapter?.hasNextChapter == true && status != SpeechStatus.LoadingChapter
    val canSkipPrevious: Boolean
        get() = isActive && chapterControlsAvailable &&
            chapter?.hasPreviousChapter == true && status != SpeechStatus.LoadingChapter
}

sealed interface SpeechEvent {
    data class StartChapter(val chapter: SpeechChapter, val paragraphIndex: Int) : SpeechEvent
    data object EngineReady : SpeechEvent
    data object SegmentStarted : SpeechEvent
    data class SegmentAdvanced(val paragraphIndex: Int) : SpeechEvent
    data object Pause : SpeechEvent
    data object Resume : SpeechEvent
    data class LoadChapter(val targetIndex: Int) : SpeechEvent
    data object Finish : SpeechEvent
    data object Stop : SpeechEvent
    data class Fail(val message: String) : SpeechEvent
}

fun reduceSpeech(state: SpeechState, event: SpeechEvent): SpeechState = when (event) {
    is SpeechEvent.StartChapter -> state.copy(
        status = if (state.engineReady) SpeechStatus.Speaking else SpeechStatus.Starting,
        chapter = event.chapter,
        paragraphIndex = event.paragraphIndex,
        pendingChapterIndex = -1,
        error = null,
    )
    SpeechEvent.EngineReady -> state.copy(
        engineReady = true,
        status = if (state.status == SpeechStatus.Starting) {
            SpeechStatus.Speaking
        } else {
            state.status
        },
    )
    SpeechEvent.SegmentStarted -> if (state.isActive) {
        state.copy(status = SpeechStatus.Speaking, error = null)
    } else {
        state
    }
    is SpeechEvent.SegmentAdvanced -> if (state.isActive) {
        state.copy(status = SpeechStatus.Speaking, paragraphIndex = event.paragraphIndex)
    } else {
        state
    }
    SpeechEvent.Pause -> if (
        state.status == SpeechStatus.Speaking ||
        state.status == SpeechStatus.Starting ||
        state.status == SpeechStatus.LoadingChapter
    ) {
        state.copy(status = SpeechStatus.Paused)
    } else {
        state
    }
    SpeechEvent.Resume -> if (state.status == SpeechStatus.Paused) {
        state.copy(
            status = when {
                state.pendingChapterIndex >= 0 -> SpeechStatus.LoadingChapter
                state.engineReady -> SpeechStatus.Speaking
                else -> SpeechStatus.Starting
            },
        )
    } else {
        state
    }
    is SpeechEvent.LoadChapter -> if (state.isActive) {
        state.copy(
            status = SpeechStatus.LoadingChapter,
            paragraphIndex = -1,
            pendingChapterIndex = event.targetIndex,
            error = null,
        )
    } else {
        state
    }
    SpeechEvent.Finish, SpeechEvent.Stop -> state.copy(
        status = SpeechStatus.Idle,
        chapter = null,
        paragraphIndex = -1,
        pendingChapterIndex = -1,
        error = null,
        sleepEndsAtElapsedMs = null,
    )
    is SpeechEvent.Fail -> state.copy(
        status = SpeechStatus.Failed,
        paragraphIndex = -1,
        pendingChapterIndex = -1,
        error = event.message,
        sleepEndsAtElapsedMs = null,
    )
}

fun shouldAutoAdvanceChapter(
    autoNextChapter: Boolean,
    hasNextChapter: Boolean,
    chapterControlsAvailable: Boolean,
): Boolean = autoNextChapter && hasNextChapter && chapterControlsAvailable

fun sleepDeadlineElapsedMs(nowElapsedMs: Long, sleepTimerMinutes: Int): Long? =
    if (sleepTimerMinutes > 0) nowElapsedMs + sleepTimerMinutes * 60_000L else null

fun sleepTimerExpired(deadlineElapsedMs: Long?, nowElapsedMs: Long): Boolean =
    deadlineElapsedMs != null && nowElapsedMs >= deadlineElapsedMs

fun splitSpeechText(text: String): List<String> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return emptyList()
    val sentences = trimmed.split(Regex("(?<=[.!?…])\\s+"))
    val chunks = mutableListOf<String>()
    var current = StringBuilder()
    for (sentence in sentences) {
        if (sentence.length > 1000) {
            if (current.isNotEmpty()) {
                chunks += current.toString()
                current = StringBuilder()
            }
            chunks += sentence.chunked(1000)
            continue
        }
        if (current.length + sentence.length + 1 > 1000 && current.isNotEmpty()) {
            chunks += current.toString()
            current = StringBuilder()
        }
        if (current.isNotEmpty()) current.append(' ')
        current.append(sentence)
    }
    if (current.isNotEmpty()) chunks += current.toString()
    return chunks
}
