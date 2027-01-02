package ranarth.kagiri.tts

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ranarth.kagiri.R
import ranarth.kagiri.ui.KagiriLocale

class SpeechService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var mediaSession: MediaSession
    private lateinit var wakeLock: PowerManager.WakeLock
    private var observeJob: Job? = null
    private var foreground = false
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var resumeOnFocusGain = false
    private var noisyReceiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                resumeOnFocusGain = false
                KagiriSpeech.pause()
            }
        }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        mainHandler.post {
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    if (resumeOnFocusGain && KagiriSpeech.state.value.isPaused) {
                        resumeOnFocusGain = false
                        KagiriSpeech.resume(this)
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasAudioFocus = false
                    resumeOnFocusGain = false
                    KagiriSpeech.pause()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                -> {
                    hasAudioFocus = false
                    if (KagiriSpeech.state.value.isSpeaking) {
                        resumeOnFocusGain = true
                        KagiriSpeech.pause()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Kagiri:SpeechPlayback")
            .apply { setReferenceCounted(false) }
        mediaSession = MediaSession(this, "KagiriSpeech").apply {
            setCallback(
                object : MediaSession.Callback() {
                    override fun onPlay() {
                        KagiriSpeech.resume(this@SpeechService)
                    }

                    override fun onPause() {
                        resumeOnFocusGain = false
                        KagiriSpeech.pause()
                    }

                    override fun onStop() {
                        resumeOnFocusGain = false
                        KagiriSpeech.stop()
                    }

                    override fun onSkipToNext() {
                        KagiriSpeech.skipChapter(next = true)
                    }

                    override fun onSkipToPrevious() {
                        KagiriSpeech.skipChapter(next = false)
                    }

                    override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                        val event = IntentCompat.getParcelableExtra(
                            mediaButtonIntent,
                            Intent.EXTRA_KEY_EVENT,
                            KeyEvent::class.java,
                        ) ?: return super.onMediaButtonEvent(mediaButtonIntent)
                        return handleMediaButton(event) ||
                            super.onMediaButtonEvent(mediaButtonIntent)
                    }
                },
                mainHandler,
            )
            isActive = true
        }
        registerNoisyReceiver()
        enterForeground(KagiriSpeech.state.value)
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                resumeOnFocusGain = false
                KagiriSpeech.pause()
            }
            ACTION_RESUME -> KagiriSpeech.resume(this)
            ACTION_STOP -> {
                resumeOnFocusGain = false
                KagiriSpeech.stop()
            }
            ACTION_NEXT -> KagiriSpeech.skipChapter(next = true)
            ACTION_PREVIOUS -> KagiriSpeech.skipChapter(next = false)
            ACTION_MEDIA_BUTTON -> {
                val event = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_KEY_EVENT,
                    KeyEvent::class.java,
                )
                if (event != null) handleMediaButton(event)
            }
        }
        val state = KagiriSpeech.state.value
        if (state.isActive) {
            KagiriSpeech.setNotificationsBlocked(!notificationsAllowed())
            enterForeground(state)
            updateMediaSession(state)
            updateWakeLock(state)
            if (state.isSpeaking) requestAudioFocus()
        } else {
            leaveForeground()
            stopSelf()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observeJob?.cancel()
        scope.cancel()
        unregisterNoisyReceiver()
        abandonAudioFocus()
        if (::wakeLock.isInitialized && wakeLock.isHeld) wakeLock.release()
        if (::mediaSession.isInitialized) {
            mediaSession.isActive = false
            mediaSession.release()
        }
        super.onDestroy()
    }

    private fun observeState() {
        observeJob = scope.launch {
            KagiriSpeech.state.collect { state ->
                if (!state.isActive) {
                    resumeOnFocusGain = false
                    abandonAudioFocus()
                    if (::wakeLock.isInitialized && wakeLock.isHeld) wakeLock.release()
                    updateMediaSession(state)
                    leaveForeground()
                    stopSelf()
                    return@collect
                }
                enterForeground(state)
                updateMediaSession(state)
                updateWakeLock(state)
                when {
                    state.isSpeaking -> requestAudioFocus()
                    state.isPaused && !resumeOnFocusGain -> abandonAudioFocus()
                }
            }
        }
    }

    private fun enterForeground(state: SpeechState) {
        val notification = buildNotification(state)
        if (foreground) {
            getSystemService(NotificationManager::class.java)
                ?.notify(NOTIFICATION_ID, notification)
            return
        }
        startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        foreground = true
    }

    private fun leaveForeground() {
        if (!foreground) return
        foreground = false
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun buildNotification(state: SpeechState): Notification {
        val chapter = state.chapter
        val title = chapter?.chapterTitle?.ifBlank { null }
            ?: KagiriLocale.tr("Text-to-speech")
        val text = when {
            state.status == SpeechStatus.LoadingChapter ->
                KagiriLocale.tr("Loading chapter...")
            state.isPaused -> KagiriLocale.tr("TTS paused")
            chapter != null && chapter.bookTitle.isNotBlank() -> chapter.bookTitle
            else -> KagiriLocale.tr("Reading aloud")
        }
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_speech_play)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(state.isSpeaking || state.status == SpeechStatus.LoadingChapter)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(contentIntent())
            .setDeleteIntent(serviceIntent(ACTION_STOP, REQUEST_DELETE))
        val compactActions = mutableListOf<Int>()
        var actionIndex = 0
        if (state.canSkipPrevious) {
            builder.addAction(
                Notification.Action.Builder(
                    R.drawable.ic_speech_previous,
                    KagiriLocale.tr("Previous chapter"),
                    serviceIntent(ACTION_PREVIOUS, REQUEST_PREVIOUS),
                ).build(),
            )
            actionIndex++
        }
        run {
            val playPauseIndex = actionIndex
            builder.addAction(
                if (state.isSpeaking ||
                    state.status == SpeechStatus.Starting ||
                    state.status == SpeechStatus.LoadingChapter
                ) {
                    Notification.Action.Builder(
                        R.drawable.ic_speech_pause,
                        KagiriLocale.tr("Pause"),
                        serviceIntent(ACTION_PAUSE, REQUEST_PAUSE),
                    ).build()
                } else {
                    Notification.Action.Builder(
                        R.drawable.ic_speech_play,
                        KagiriLocale.tr("Resume"),
                        serviceIntent(ACTION_RESUME, REQUEST_RESUME),
                    ).build()
                },
            )
            actionIndex++
            compactActions += playPauseIndex
        }
        builder.addAction(
            Notification.Action.Builder(
                R.drawable.ic_speech_stop,
                KagiriLocale.tr("Stop"),
                serviceIntent(ACTION_STOP, REQUEST_STOP),
            ).build(),
        )
        compactActions += actionIndex
        actionIndex++
        if (state.canSkipNext) {
            builder.addAction(
                Notification.Action.Builder(
                    R.drawable.ic_speech_next,
                    KagiriLocale.tr("Next chapter"),
                    serviceIntent(ACTION_NEXT, REQUEST_NEXT),
                ).build(),
            )
            compactActions += actionIndex
        }
        builder.setStyle(
            Notification.MediaStyle()
                .setMediaSession(mediaSession.sessionToken)
                .setShowActionsInCompactView(*compactActions.toIntArray()),
        )
        return builder.build()
    }

    private fun updateMediaSession(state: SpeechState) {
        if (!::mediaSession.isInitialized) return
        val chapter = state.chapter
        mediaSession.setMetadata(
            MediaMetadata.Builder()
                .putString(
                    MediaMetadata.METADATA_KEY_TITLE,
                    chapter?.chapterTitle?.ifBlank { null }
                        ?: KagiriLocale.tr("Text-to-speech"),
                )
                .putString(MediaMetadata.METADATA_KEY_ARTIST, chapter?.bookTitle.orEmpty())
                .putString(
                    MediaMetadata.METADATA_KEY_ALBUM,
                    KagiriLocale.tr("Text-to-speech"),
                )
                .build(),
        )
        var actions = PlaybackState.ACTION_STOP
        if (state.isPaused) {
            actions = actions or PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PLAY_PAUSE
        }
        if (state.isSpeaking ||
            state.status == SpeechStatus.Starting ||
            state.status == SpeechStatus.LoadingChapter
        ) {
            actions = actions or PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE
        }
        if (state.canSkipNext) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        if (state.canSkipPrevious) {
            actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        }
        val playbackState = when (state.status) {
            SpeechStatus.Speaking -> PlaybackState.STATE_PLAYING
            SpeechStatus.Paused -> PlaybackState.STATE_PAUSED
            SpeechStatus.Starting, SpeechStatus.LoadingChapter ->
                PlaybackState.STATE_BUFFERING
            SpeechStatus.Idle, SpeechStatus.Failed -> PlaybackState.STATE_STOPPED
        }
        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setActions(actions)
                .setState(
                    playbackState,
                    PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    if (state.isSpeaking) 1f else 0f,
                )
                .build(),
        )
        mediaSession.isActive = state.isActive
    }

    private fun handleMediaButton(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return true
        when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> KagiriSpeech.resume(this)
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                resumeOnFocusGain = false
                KagiriSpeech.pause()
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> {
                if (KagiriSpeech.state.value.isSpeaking) {
                    resumeOnFocusGain = false
                    KagiriSpeech.pause()
                } else {
                    KagiriSpeech.resume(this)
                }
            }
            KeyEvent.KEYCODE_MEDIA_STOP -> {
                resumeOnFocusGain = false
                KagiriSpeech.stop()
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> KagiriSpeech.skipChapter(next = true)
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> KagiriSpeech.skipChapter(next = false)
            else -> return false
        }
        return true
    }

    private fun requestAudioFocus() {
        if (hasAudioFocus) return
        val audioManager = getSystemService(AudioManager::class.java) ?: return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .build()
        audioFocusRequest = request
        hasAudioFocus = audioManager.requestAudioFocus(request) ==
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        val request = audioFocusRequest ?: return
        audioFocusRequest = null
        hasAudioFocus = false
        getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(request)
    }

    private fun updateWakeLock(state: SpeechState) {
        if (!::wakeLock.isInitialized) return
        val needed = state.status == SpeechStatus.Speaking ||
            state.status == SpeechStatus.Starting ||
            state.status == SpeechStatus.LoadingChapter
        if (needed) {
            wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS)
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(noisyReceiver, filter)
        }
        noisyReceiverRegistered = true
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(noisyReceiver) }
        noisyReceiverRegistered = false
    }

    private fun notificationsAllowed(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    private fun createChannel() {
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                KagiriLocale.tr("Text-to-speech"),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    private fun contentIntent(): PendingIntent? {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            } ?: return null
        return PendingIntent.getActivity(
            this,
            REQUEST_CONTENT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun serviceIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, SpeechService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        private const val CHANNEL_ID = "kagiri_speech"
        private const val NOTIFICATION_ID = 4207
        private const val WAKE_LOCK_TIMEOUT_MS = 30 * 60_000L
        private const val REQUEST_CONTENT = 1
        private const val REQUEST_PREVIOUS = 2
        private const val REQUEST_PAUSE = 3
        private const val REQUEST_RESUME = 4
        private const val REQUEST_STOP = 5
        private const val REQUEST_NEXT = 6
        private const val REQUEST_DELETE = 7

        const val ACTION_PAUSE = "ranarth.kagiri.tts.PAUSE"
        const val ACTION_RESUME = "ranarth.kagiri.tts.RESUME"
        const val ACTION_STOP = "ranarth.kagiri.tts.STOP"
        const val ACTION_NEXT = "ranarth.kagiri.tts.NEXT"
        const val ACTION_PREVIOUS = "ranarth.kagiri.tts.PREVIOUS"
        const val ACTION_MEDIA_BUTTON = "ranarth.kagiri.tts.MEDIA_BUTTON"

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, SpeechService::class.java),
            )
        }

    }
}

class SpeechMediaButtonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        if (!KagiriSpeech.state.value.isActive) return
        val serviceIntent = Intent(context, SpeechService::class.java)
            .setAction(SpeechService.ACTION_MEDIA_BUTTON)
            .putExtra(
                Intent.EXTRA_KEY_EVENT,
                IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_KEY_EVENT,
                    KeyEvent::class.java,
                ),
            )
        ContextCompat.startForegroundService(context, serviceIntent)
    }
}
