package ranarth.kagiri.tts

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ranarth.kagiri.core.NovelTtsSettings
import ranarth.kagiri.ui.KagiriLocale

data class SpeechVoice(
    val id: String,
    val name: String,
    val enginePackage: String,
    val engineLabel: String,
    val localeTag: String,
    val quality: Int,
    val networkRequired: Boolean,
)

data class SpeechEngineInfo(val packageName: String, val label: String)

object KagiriSpeech {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val mutableState = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = mutableState.asStateFlow()

    private val mutableVoices = MutableStateFlow<List<SpeechVoice>>(emptyList())
    val voices: StateFlow<List<SpeechVoice>> = mutableVoices.asStateFlow()

    private val mutableEngines = MutableStateFlow<List<SpeechEngineInfo>>(emptyList())
    val engines: StateFlow<List<SpeechEngineInfo>> = mutableEngines.asStateFlow()

    private var appContext: Context? = null
    private var engine: TextToSpeech? = null
    private var enginePackage: String? = null
    private var settings = NovelTtsSettings()
    private var sourceLang = ""
    private var targetLang = ""
    private var segments: List<SpeechSegment> = emptyList()
    private var segmentIndex = 0
    private var generation = 0
    private var resumeWhenEngineReady = false
    private var chapterHandler: ((Int, Boolean) -> Unit)? = null
    private var chapterHandlerToken: Any? = null

    private val sleepTick = object : Runnable {
        override fun run() {
            val current = mutableState.value
            if (!current.isActive) return
            if (sleepTimerExpired(
                    current.sleepEndsAtElapsedMs,
                    SystemClock.elapsedRealtime(),
                )
            ) {
                stop()
                return
            }
            mainHandler.postDelayed(this, 1_000L)
        }
    }

    fun prepare(context: Context, newSettings: NovelTtsSettings) {
        runOnMain {
            appContext = context.applicationContext
            settings = newSettings.normalized()
            ensureEngine()
        }
    }

    fun applySettings(context: Context, newSettings: NovelTtsSettings) {
        runOnMain {
            appContext = context.applicationContext
            val normalized = newSettings.normalized()
            val engineChanged = engine != null &&
                normalized.enginePackage != enginePackage.orEmpty()
            settings = normalized
            if (engineChanged) {
                val wasSpeaking = mutableState.value.isSpeaking
                if (wasSpeaking) {
                    generation++
                    engine?.stop()
                    dispatch(SpeechEvent.Pause)
                    resumeWhenEngineReady = true
                }
                recreateEngine()
            } else {
                ensureEngine()
                engine?.setSpeechRate(settings.speedPercent / 100f)
                engine?.setPitch(settings.pitchPercent / 100f)
            }
            restartSleepTicker()
        }
    }

    fun registerChapterHandler(handler: (Int, Boolean) -> Unit): Any {
        val token = Any()
        runOnMain {
            chapterHandler = handler
            chapterHandlerToken = token
            mutableState.value = mutableState.value.copy(chapterControlsAvailable = true)
        }
        return token
    }

    fun unregisterChapterHandler(token: Any) {
        runOnMain {
            if (chapterHandlerToken === token) {
                chapterHandler = null
                chapterHandlerToken = null
                mutableState.value =
                    mutableState.value.copy(chapterControlsAvailable = false)
            }
        }
    }

    fun setNotificationsBlocked(blocked: Boolean) {
        runOnMain {
            mutableState.value = mutableState.value.copy(notificationsBlocked = blocked)
        }
    }

    fun startChapter(
        context: Context,
        chapter: SpeechChapter,
        chapterSegments: List<SpeechSegment>,
        newSettings: NovelTtsSettings,
        originalLang: String,
        translationLang: String,
        freshSleepTimer: Boolean,
    ) {
        runOnMain {
            appContext = context.applicationContext
            if (chapterSegments.isEmpty()) {
                dispatch(SpeechEvent.Fail(KagiriLocale.tr("No text returned for this chapter.")))
                return@runOnMain
            }
            val engineChanged = engine != null &&
                newSettings.normalized().enginePackage != enginePackage.orEmpty()
            settings = newSettings.normalized()
            sourceLang = originalLang
            targetLang = translationLang
            segments = chapterSegments
            segmentIndex = 0
            generation++
            resumeWhenEngineReady = false
            if (freshSleepTimer) {
                mutableState.value = mutableState.value.copy(
                    sleepEndsAtElapsedMs = sleepDeadlineElapsedMs(
                        SystemClock.elapsedRealtime(),
                        settings.sleepTimerMinutes,
                    ),
                )
            }
            dispatch(
                SpeechEvent.StartChapter(
                    chapter,
                    chapterSegments.first().paragraphIndex,
                ),
            )
            SpeechService.start(context)
            restartSleepTicker()
            if (engineChanged) recreateEngine() else ensureEngine()
            if (mutableState.value.engineReady) speakCurrentSegment()
        }
    }

    fun pause() {
        runOnMain {
            val status = mutableState.value.status
            if (status != SpeechStatus.Speaking &&
                status != SpeechStatus.Starting &&
                status != SpeechStatus.LoadingChapter
            ) {
                return@runOnMain
            }
            generation++
            resumeWhenEngineReady = false
            engine?.stop()
            dispatch(SpeechEvent.Pause)
        }
    }

    fun resume(context: Context) {
        runOnMain {
            appContext = context.applicationContext
            if (!mutableState.value.isPaused) return@runOnMain
            dispatch(SpeechEvent.Resume)
            SpeechService.start(context)
            restartSleepTicker()
            ensureEngine()
            if (mutableState.value.status == SpeechStatus.LoadingChapter) {
                return@runOnMain
            }
            if (mutableState.value.engineReady) {
                speakCurrentSegment()
            } else {
                resumeWhenEngineReady = true
            }
        }
    }

    fun stop() {
        runOnMain {
            generation++
            resumeWhenEngineReady = false
            engine?.stop()
            segments = emptyList()
            segmentIndex = 0
            mainHandler.removeCallbacks(sleepTick)
            dispatch(SpeechEvent.Stop)
        }
    }

    fun skipChapter(next: Boolean): Boolean {
        var accepted = false
        runOnMain {
            val current = mutableState.value
            val chapter = current.chapter ?: return@runOnMain
            val target = chapter.chapterIndex + if (next) 1 else -1
            val allowed = if (next) current.canSkipNext else current.canSkipPrevious
            val handler = chapterHandler
            if (!allowed || handler == null || target < 0) return@runOnMain
            accepted = true
            generation++
            resumeWhenEngineReady = false
            engine?.stop()
            segments = emptyList()
            segmentIndex = 0
            dispatch(SpeechEvent.LoadChapter(target))
            handler(target, false)
        }
        return accepted
    }

    fun failChapterLoad(message: String) {
        runOnMain {
            if (mutableState.value.status != SpeechStatus.LoadingChapter) return@runOnMain
            generation++
            segments = emptyList()
            segmentIndex = 0
            mainHandler.removeCallbacks(sleepTick)
            dispatch(SpeechEvent.Fail(message))
        }
    }

    fun previewVoice(
        context: Context,
        voiceId: String?,
        localeTag: String,
        text: String,
    ) {
        runOnMain {
            appContext = context.applicationContext
            val currentEngine = engine
            if (currentEngine == null || !mutableState.value.engineReady) return@runOnMain
            if (mutableState.value.isSpeaking) pause()
            generation++
            currentEngine.stop()
            applyVoice(currentEngine, voiceId.orEmpty(), localeTag)
            currentEngine.setSpeechRate(settings.speedPercent / 100f)
            currentEngine.setPitch(settings.pitchPercent / 100f)
            currentEngine.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                Bundle(),
                "kagiri-preview-$generation",
            )
        }
    }

    private fun ensureEngine() {
        if (engine != null) return
        val context = appContext ?: return
        createEngine(context)
    }

    private fun recreateEngine() {
        val old = engine
        engine = null
        enginePackage = null
        mutableState.value = mutableState.value.copy(engineReady = false)
        old?.stop()
        old?.shutdown()
        ensureEngine()
    }

    private fun createEngine(context: Context) {
        val requestedPackage = settings.enginePackage
        enginePackage = requestedPackage
        var created: TextToSpeech? = null
        val listener = TextToSpeech.OnInitListener { status ->
            runOnMain {
                if (engine !== created) return@runOnMain
                val readyEngine = created
                if (status != TextToSpeech.SUCCESS || readyEngine == null) {
                    mutableState.value = mutableState.value.copy(engineReady = false)
                    if (mutableState.value.isActive) {
                        dispatch(
                            SpeechEvent.Fail(
                                KagiriLocale.tr(
                                    "Text to speech is not available on this device.",
                                ),
                            ),
                        )
                            }
                    return@runOnMain
                }
                readyEngine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                mutableEngines.value = readyEngine.engines.map {
                    SpeechEngineInfo(it.name, it.label)
                }
                val defaultPackage = readyEngine.defaultEngine.orEmpty()
                val label = readyEngine.engines.firstOrNull {
                    it.name == defaultPackage
                }?.label ?: defaultPackage.ifBlank { KagiriLocale.tr("System TTS") }
                mutableVoices.value = readyEngine.voices.orEmpty().map { voice ->
                    SpeechVoice(
                        id = voice.name,
                        name = voice.locale.displayName.ifBlank { voice.name },
                        enginePackage = defaultPackage,
                        engineLabel = label,
                        localeTag = voice.locale.toLanguageTag(),
                        quality = voice.quality,
                        networkRequired = voice.isNetworkConnectionRequired,
                    )
                }
                readyEngine.setSpeechRate(settings.speedPercent / 100f)
                readyEngine.setPitch(settings.pitchPercent / 100f)
                readyEngine.setOnUtteranceProgressListener(utteranceListener)
                dispatch(SpeechEvent.EngineReady)
                val current = mutableState.value
                if (current.status == SpeechStatus.Speaking ||
                    (current.isPaused && resumeWhenEngineReady)
                ) {
                    resumeWhenEngineReady = false
                    if (current.isPaused) dispatch(SpeechEvent.Resume)
                    speakCurrentSegment()
                }
            }
        }
        created = if (requestedPackage.isBlank()) {
            TextToSpeech(context, listener)
        } else {
            TextToSpeech(context, listener, requestedPackage)
        }
        engine = created
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            runOnMain {
                if (isCurrentUtterance(utteranceId)) {
                    dispatch(SpeechEvent.SegmentStarted)
                }
            }
        }

        override fun onDone(utteranceId: String?) {
            runOnMain {
                if (!isCurrentUtterance(utteranceId)) return@runOnMain
                segmentIndex++
                if (segmentIndex >= segments.size) {
                    finishChapter()
                } else {
                    speakCurrentSegment()
                }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            onUtteranceError(utteranceId)
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            onUtteranceError(utteranceId)
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) = Unit
    }

    private fun onUtteranceError(utteranceId: String?) {
        runOnMain {
            if (!isCurrentUtterance(utteranceId)) return@runOnMain
            mainHandler.removeCallbacks(sleepTick)
            dispatch(
                SpeechEvent.Fail(
                    KagiriLocale.tr("Text to speech stopped with an error."),
                ),
            )
        }
    }

    private fun isCurrentUtterance(utteranceId: String?): Boolean =
        utteranceId == utteranceId()

    private fun utteranceId(): String = "kagiri-speech-$generation-$segmentIndex"

    private fun speakCurrentSegment() {
        val currentEngine = engine ?: return
        if (!mutableState.value.engineReady) return
        val segment = segments.getOrNull(segmentIndex)
        if (segment == null) {
            finishChapter()
            return
        }
        dispatch(SpeechEvent.SegmentAdvanced(segment.paragraphIndex))
        applyVoice(
            currentEngine,
            if (segment.translated) settings.translationVoiceId else settings.originalVoiceId,
            if (segment.translated) targetLang else sourceLang,
        )
        currentEngine.setSpeechRate(settings.speedPercent / 100f)
        currentEngine.setPitch(settings.pitchPercent / 100f)
        val result = currentEngine.speak(
            segment.text,
            TextToSpeech.QUEUE_FLUSH,
            Bundle(),
            utteranceId(),
        )
        if (result != TextToSpeech.SUCCESS) {
            mainHandler.removeCallbacks(sleepTick)
            dispatch(
                SpeechEvent.Fail(KagiriLocale.tr("Text to speech could not start.")),
            )
        }
    }

    private fun finishChapter() {
        val current = mutableState.value
        val chapter = current.chapter
        segments = emptyList()
        segmentIndex = 0
        val handler = chapterHandler
        if (chapter != null && handler != null && shouldAutoAdvanceChapter(
                autoNextChapter = settings.autoNextChapter,
                hasNextChapter = chapter.hasNextChapter,
                chapterControlsAvailable = current.chapterControlsAvailable,
            )
        ) {
            val target = chapter.chapterIndex + 1
            dispatch(SpeechEvent.LoadChapter(target))
            handler(target, true)
            return
        }
        mainHandler.removeCallbacks(sleepTick)
        dispatch(SpeechEvent.Finish)
    }

    private fun applyVoice(
        currentEngine: TextToSpeech,
        voiceId: String,
        fallbackLang: String,
    ) {
        val voice = currentEngine.voices?.firstOrNull { it.name == voiceId }
        if (voice != null) {
            currentEngine.voice = voice
            return
        }
        val locale = if (fallbackLang.isNotBlank() && fallbackLang != "auto") {
            Locale.forLanguageTag(fallbackLang)
        } else {
            Locale.getDefault()
        }
        val result = currentEngine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            currentEngine.setLanguage(Locale.getDefault())
        }
    }

    private fun restartSleepTicker() {
        mainHandler.removeCallbacks(sleepTick)
        if (mutableState.value.isActive &&
            mutableState.value.sleepEndsAtElapsedMs != null
        ) {
            mainHandler.postDelayed(sleepTick, 1_000L)
        }
    }

    private fun dispatch(event: SpeechEvent) {
        mutableState.value = reduceSpeech(mutableState.value, event)
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
