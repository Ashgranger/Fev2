package com.ashgranger.fevro.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ashgranger.fevro.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BrowserMediaSource {
    WEB_MEDIA,
    TTS
}

enum class BrowserMediaCommand {
    PLAY,
    PAUSE,
    TOGGLE_PLAY_PAUSE,
    NEXT,
    PREVIOUS,
    SEEK_FORWARD,
    SEEK_BACKWARD,
    STOP
}

data class BrowserMediaState(
    val source: BrowserMediaSource = BrowserMediaSource.WEB_MEDIA,
    val tabId: String = "",
    val title: String = "Playing media",
    val subtitle: String = "Fevro Browser",
    val isPlaying: Boolean = false,
    val supportsSkip: Boolean = true
)

/**
 * In-process bridge linking background media playback notifications & PiP RemoteActions
 * back to the active WebView or Reader TTS engine.
 */
object BrowserMediaHub {
    private val _stateFlow = MutableStateFlow(BrowserMediaState())
    val stateFlow: StateFlow<BrowserMediaState> = _stateFlow.asStateFlow()

    @Volatile
    var currentState: BrowserMediaState = BrowserMediaState()
        private set

    @Volatile
    private var commandHandler: ((source: BrowserMediaSource, tabId: String, command: BrowserMediaCommand) -> Unit)? = null

    fun setCommandHandler(
        handler: (source: BrowserMediaSource, tabId: String, command: BrowserMediaCommand) -> Unit
    ) {
        commandHandler = handler
    }

    fun updateMedia(
        context: Context,
        source: BrowserMediaSource,
        tabId: String,
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        supportsSkip: Boolean = true
    ) {
        val next = BrowserMediaState(
            source = source,
            tabId = tabId,
            title = title.ifBlank { "Playing media" },
            subtitle = subtitle.ifBlank { "Fevro Browser" },
            isPlaying = isPlaying,
            supportsSkip = supportsSkip
        )
        currentState = next
        _stateFlow.value = next
        runCatching {
            val intent = Intent(context, BrowserMediaPlaybackService::class.java).apply {
                action = BrowserMediaPlaybackService.ACTION_UPDATE
                putExtra(BrowserMediaPlaybackService.EXTRA_SOURCE, source.name)
                putExtra(BrowserMediaPlaybackService.EXTRA_TAB_ID, tabId)
                putExtra(BrowserMediaPlaybackService.EXTRA_TITLE, next.title)
                putExtra(BrowserMediaPlaybackService.EXTRA_SUBTITLE, next.subtitle)
                putExtra(BrowserMediaPlaybackService.EXTRA_IS_PLAYING, isPlaying)
                putExtra(BrowserMediaPlaybackService.EXTRA_SUPPORTS_SKIP, supportsSkip)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    fun stopMedia(
        context: Context,
        source: BrowserMediaSource? = null,
        tabId: String? = null
    ) {
        val cur = currentState
        if (source != null && cur.source != source) return
        if (!tabId.isNullOrBlank() && cur.tabId.isNotBlank() && cur.tabId != tabId) return
        currentState = BrowserMediaState()
        _stateFlow.value = BrowserMediaState()
        runCatching {
            context.stopService(Intent(context, BrowserMediaPlaybackService::class.java))
        }
    }

    fun dispatchCommand(command: BrowserMediaCommand) {
        val cur = currentState
        if (cur.tabId.isNotBlank()) {
            commandHandler?.invoke(cur.source, cur.tabId, command)
        }
    }
}

/**
 * Foreground media playback service so HTML5 video/audio & Reader TTS in Fevro Browser continue
 * playing cleanly with lock-screen & notification controls when the screen turns off or app backgrounds.
 */
class BrowserMediaPlaybackService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE -> {
                promoteToForeground(buildNotification(BrowserMediaHub.currentState))
            }
            ACTION_TOGGLE -> {
                BrowserMediaHub.dispatchCommand(BrowserMediaCommand.TOGGLE_PLAY_PAUSE)
            }
            ACTION_NEXT -> {
                BrowserMediaHub.dispatchCommand(BrowserMediaCommand.NEXT)
            }
            ACTION_PREV -> {
                BrowserMediaHub.dispatchCommand(BrowserMediaCommand.PREVIOUS)
            }
            ACTION_SEEK_FORWARD -> {
                BrowserMediaHub.dispatchCommand(BrowserMediaCommand.SEEK_FORWARD)
            }
            ACTION_SEEK_BACKWARD -> {
                BrowserMediaHub.dispatchCommand(BrowserMediaCommand.SEEK_BACKWARD)
            }
            ACTION_STOP -> {
                BrowserMediaHub.dispatchCommand(BrowserMediaCommand.STOP)
                BrowserMediaHub.stopMedia(this)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            else -> {
                if (BrowserMediaHub.currentState.tabId.isNotBlank()) {
                    promoteToForeground(buildNotification(BrowserMediaHub.currentState))
                } else {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(state: BrowserMediaState): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        } ?: Intent()
        val openPending = PendingIntent.getActivity(
            this,
            100,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = servicePendingIntent(ACTION_SEEK_BACKWARD, 101)
        val togglePending = servicePendingIntent(ACTION_TOGGLE, 102)
        val nextPending = servicePendingIntent(ACTION_SEEK_FORWARD, 103)
        val stopPending = servicePendingIntent(ACTION_STOP, 104)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.fevro_browser_icon)
            .setContentTitle(state.title)
            .setContentText(if (state.isPlaying) "${state.subtitle} • Playing" else "${state.subtitle} • Paused")
            .setContentIntent(openPending)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (state.supportsSkip) {
            builder.addAction(android.R.drawable.ic_media_rew, "-10s", prevPending)
        }
        builder.addAction(
            if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (state.isPlaying) "Pause" else "Play",
            togglePending
        )
        if (state.supportsSkip) {
            builder.addAction(android.R.drawable.ic_media_ff, "+10s", nextPending)
        }
        builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
        return builder.build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, BrowserMediaPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Media Playback",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Background audio and video playback controls for web pages"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "fevro_media_playback_channel"
        private const val NOTIFICATION_ID = 4202
        const val ACTION_UPDATE = "com.ashgranger.fevro.media.UPDATE"
        const val ACTION_TOGGLE = "com.ashgranger.fevro.media.TOGGLE"
        const val ACTION_NEXT = "com.ashgranger.fevro.media.NEXT"
        const val ACTION_PREV = "com.ashgranger.fevro.media.PREV"
        const val ACTION_SEEK_FORWARD = "com.ashgranger.fevro.media.SEEK_FORWARD"
        const val ACTION_SEEK_BACKWARD = "com.ashgranger.fevro.media.SEEK_BACKWARD"
        const val ACTION_STOP = "com.ashgranger.fevro.media.STOP"
        const val EXTRA_SOURCE = "extra_source"
        const val EXTRA_TAB_ID = "extra_tab_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_IS_PLAYING = "extra_is_playing"
        const val EXTRA_SUPPORTS_SKIP = "extra_supports_skip"
    }
}
