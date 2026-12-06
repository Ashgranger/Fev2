package com.ashgranger.fevro.engine

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.ashgranger.fevro.MainActivity
import com.ashgranger.fevro.R

data class DownloadForegroundState(
    val activeCount: Int = 0,
    val primaryFileName: String = "",
    val progressPercent: Int = 0,
    val isIndeterminate: Boolean = true,
    val totalSpeedBytesPerSec: Long = 0L
)

object DownloadForegroundHub {
    @Volatile
    var currentState: DownloadForegroundState = DownloadForegroundState()
        private set

    @Volatile
    private var pauseAllHandler: (() -> Unit)? = null

    fun setPauseAllHandler(handler: () -> Unit) {
        pauseAllHandler = handler
    }

    fun requestPauseAll() {
        pauseAllHandler?.invoke()
    }

    fun updateActiveDownloads(
        context: Context,
        activeCount: Int,
        primaryFileName: String,
        progressPercent: Int,
        isIndeterminate: Boolean,
        totalSpeedBytesPerSec: Long
    ) {
        if (activeCount <= 0) {
            currentState = DownloadForegroundState()
            SwiftDownloadForegroundService.stop(context.applicationContext)
            return
        }
        currentState = DownloadForegroundState(
            activeCount = activeCount,
            primaryFileName = primaryFileName.ifBlank { "Downloading file" },
            progressPercent = progressPercent.coerceIn(0, 100),
            isIndeterminate = isIndeterminate,
            totalSpeedBytesPerSec = totalSpeedBytesPerSec.coerceAtLeast(0L)
        )
        SwiftDownloadForegroundService.startOrUpdate(context.applicationContext)
    }

    fun stop(context: Context) {
        currentState = DownloadForegroundState()
        SwiftDownloadForegroundService.stop(context.applicationContext)
    }
}

/**
 * Foreground service (dataSync) keeping active browser downloads alive when the app
 * is backgrounded, with live notification progress, speed, and Pause All control.
 */
class SwiftDownloadForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_ALL) {
            DownloadForegroundHub.requestPauseAll()
            stopServiceCleanly()
            return START_NOT_STICKY
        }

        val state = DownloadForegroundHub.currentState
        if (state.activeCount <= 0) {
            stopServiceCleanly()
            return START_NOT_STICKY
        }

        val notification = buildProgressNotification(state)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    PROGRESS_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(PROGRESS_NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            postNotificationIfAllowed(this, PROGRESS_NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ enforces a 6-hour limit on dataSync foreground services; pause active
        // transfers and stop cleanly so the OS never throws RemoteServiceException.
        DownloadForegroundHub.requestPauseAll()
        stopServiceCleanly()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildProgressNotification(state: DownloadForegroundState): Notification {
        val openDownloadsIntent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_OPEN_DOWNLOADS
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            200,
            openDownloadsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(this, SwiftDownloadForegroundService::class.java).apply {
            action = ACTION_PAUSE_ALL
        }
        val pausePendingIntent = PendingIntent.getService(
            this,
            201,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (state.activeCount == 1) {
            state.primaryFileName
        } else {
            "Downloading ${state.activeCount} files"
        }

        val speedLabel = formatSpeed(state.totalSpeedBytesPerSec)
        val contentText = buildString {
            if (!state.isIndeterminate) {
                append("${state.progressPercent}%")
            } else {
                append("Downloading")
            }
            if (speedLabel.isNotEmpty()) {
                append(" • ")
                append(speedLabel)
            }
            if (state.activeCount > 1 && state.primaryFileName.isNotBlank()) {
                append(" • ")
                append(state.primaryFileName)
            }
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID_PROGRESS)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, state.progressPercent, state.isIndeterminate)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_pause,
                    "Pause",
                    pausePendingIntent
                ).build()
            )
            .build()
    }

    private fun stopServiceCleanly() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(PROGRESS_NOTIFICATION_ID)
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID_PROGRESS = "fevro_downloads_progress_channel"
        private const val CHANNEL_ID_COMPLETE = "fevro_downloads_complete_channel"
        private const val PROGRESS_NOTIFICATION_ID = 4301
        private const val ACTION_PAUSE_ALL = "com.ashgranger.fevro.downloads.ACTION_PAUSE_ALL"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, SwiftDownloadForegroundService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure {
                runCatching { context.startService(intent) }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, SwiftDownloadForegroundService::class.java))
            }
        }

        fun notifyDownloadCompleted(context: Context, fileName: String) {
            val appCtx = context.applicationContext
            ensureChannels(appCtx)
            val openIntent = Intent(appCtx, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_DOWNLOADS
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                appCtx,
                210 + (fileName.hashCode() and 0xFF),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(appCtx, CHANNEL_ID_COMPLETE)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(appCtx)
            }
            val notification = builder
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Download complete")
                .setContentText(fileName)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            postNotificationIfAllowed(appCtx, 4400 + (fileName.hashCode() and 0x7F), notification)
        }

        private fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID_PROGRESS,
                        "Active Downloads",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Live progress notifications while files are downloading"
                        setShowBadge(false)
                    }
                )
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID_COMPLETE,
                        "Completed Downloads",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Notifications when downloads finish"
                    }
                )
            }
        }

        private fun postNotificationIfAllowed(context: Context, id: Int, notification: Notification) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(id, notification)
        }

        private fun formatSpeed(bytesPerSec: Long): String {
            if (bytesPerSec <= 0L) return ""
            return when {
                bytesPerSec >= 1024L * 1024L -> String.format("%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
                bytesPerSec >= 1024L -> "${bytesPerSec / 1024L} KB/s"
                else -> "$bytesPerSec B/s"
            }
        }
    }
}
