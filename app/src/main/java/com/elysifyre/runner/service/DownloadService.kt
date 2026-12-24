package com.elysifyre.runner.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.elysifyre.runner.MainActivity
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps aria2 alive in the background and mirrors its
 * progress in a notification.
 *
 * Actions come back through [onStartCommand] (the notification buttons use
 * `PendingIntent`s into this service).
 */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        RunnerEngine.init(applicationContext)
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification(null))
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_PAUSE_ALL ->
                scope.launch {
                    runCatching { RunnerEngine.repository.pauseAll() }
                }
            ACTION_RESUME_ALL ->
                scope.launch {
                    runCatching { RunnerEngine.repository.unpauseAll() }
                }
            ACTION_STOP -> stopSelfAndEngine()
            else -> scope.launch { runCatching { RunnerEngine.processManager.start() } }
        }
        startPolling()
        // START_NOT_STICKY: a service that the user stopped must not be resurrected
        // by the system; the engine is started explicitly from the UI.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        pollJob?.cancel()
        // The user swiped the app away or the system killed the service: aria2 must
        // go with it, otherwise it keeps writing files with no one showing progress.
        runCatching { RunnerEngine.processManager.stop() }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob =
            scope.launch {
                while (isActive) {
                    val snapshot = runCatching { RunnerEngine.repository.snapshot() }.getOrNull()
                    updateNotification(snapshot)
                    delay(POLL_INTERVAL_MS)
                }
            }
    }

    private fun updateNotification(snapshot: DownloadSnapshot? = null) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(snapshot))
    }

    private fun buildNotification(snapshot: DownloadSnapshot?): Notification {
        val active = snapshot?.active.orEmpty()
        val waiting = snapshot?.waiting.orEmpty()
        val total = (active + waiting).size
        val speed = snapshot?.globalDownloadSpeed ?: 0L

        val title =
            if (total == 0) {
                getString(R.string.notif_idle_title)
            } else {
                getString(R.string.notif_downloading_title, total)
            }
        val text =
            if (total == 0) {
                getString(R.string.notif_idle_text)
            } else {
                getString(R.string.notif_speed_text, Formatters.speed(speed))
            }

        val contentIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        val progress =
            if (active.isEmpty() || active.all { it.totalLength <= 0L }) {
                null
            } else {
                val done = active.sumOf { it.completedLength }.toInt()
                val max = active.sumOf { it.totalLength }.toInt()
                Pair(done, max)
            }

        return NotificationCompat
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .apply {
                if (progress != null) {
                    setProgress(progress.second, progress.first, false)
                }
                addAction(0, getString(R.string.notif_action_pause), actionIntent(ACTION_PAUSE_ALL))
                addAction(0, getString(R.string.notif_action_resume), actionIntent(ACTION_RESUME_ALL))
                addAction(0, getString(R.string.notif_action_stop), actionIntent(ACTION_STOP))
            }.build()
    }

    private fun actionIntent(action: String): PendingIntent =
        PendingIntent.getService(
            this,
            action.hashCode(),
            Intent(this, DownloadService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
        nm.createNotificationChannel(channel)
    }

    private fun stopSelfAndEngine() {
        pollJob?.cancel()
        runCatching { RunnerEngine.processManager.stop() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_START = "com.elysifyre.runner.action.START"
        const val ACTION_PAUSE_ALL = "com.elysifyre.runner.action.PAUSE_ALL"
        const val ACTION_RESUME_ALL = "com.elysifyre.runner.action.RESUME_ALL"
        const val ACTION_STOP = "com.elysifyre.runner.action.STOP"

        private const val CHANNEL_ID = "downloads"
        private const val NOTIFICATION_ID = 1
        private const val POLL_INTERVAL_MS = 1_000L

        fun start(context: Context) {
            val intent = Intent(context, DownloadService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }
    }
}
