package com.elysifyre.runner.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.elysifyre.runner.MainActivity
import com.elysifyre.runner.R
import com.elysifyre.runner.data.AppPrefs
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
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
 * Two kinds of notification: one summary that the foreground service requires, and — when
 * the setting is on — one per running task, plus a silent-to-noisy result ping when a task
 * finishes or fails. It also watches the engine: aria2 dying while the service is alive is
 * restarted with a backoff.
 *
 * Actions come back through [onStartCommand] (the notification buttons use
 * `PendingIntent`s into this service).
 */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null
    private var restartJob: Job? = null
    private var prefs: AppPrefs? = null

    /** gid -> the notification id showing that task. */
    private val taskIds = mutableMapOf<String, Int>()
    private var nextTaskId = FIRST_TASK_ID

    /** gid -> the status its per-task notification was last built for (drives the transitions). */
    private val shownStates = mutableMapOf<String, DownloadStatus>()

    /** Where the engine restart backoff currently is, and when the last start was asked for. */
    private var restartBackoffMs = RESTART_MIN_MS
    private var engineStartedAt = 0L

    override fun onCreate() {
        super.onCreate()
        RunnerEngine.init(applicationContext)
        prefs = AppPrefs(applicationContext)
        createChannels()
        startForeground(NOTIFICATION_ID, buildSummaryNotification(null))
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
            else -> {
                engineStartedAt = SystemClock.elapsedRealtime()
                scope.launch { runCatching { RunnerEngine.processManager.start() } }
            }
        }
        startPolling()
        // START_NOT_STICKY: a service that the user stopped must not be resurrected
        // by the system; the engine is started explicitly from the UI.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        pollJob?.cancel()
        restartJob?.cancel()
        cancelTaskNotifications(getSystemService(NotificationManager::class.java))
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
                    // An engine that is not running answers no RPC, and an empty snapshot would
                    // wipe the notifications that are on screen — keep them and restart aria2.
                    val alive = runCatching { RunnerEngine.processManager.isRunning() }.getOrDefault(false)
                    if (alive) {
                        val snapshot = runCatching { RunnerEngine.repository.snapshot() }.getOrNull()
                        if (snapshot != null) {
                            updateSummary(snapshot)
                            updateTaskNotifications(snapshot)
                        }
                    } else {
                        ensureEngineAlive()
                    }
                    delay(POLL_INTERVAL_MS)
                }
            }
    }

    private fun updateSummary(snapshot: DownloadSnapshot) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildSummaryNotification(snapshot))
    }

    /**
     * Keeps one notification per task that is (or was) downloading in this service's lifetime.
     *
     * Progress lives on a silent channel and is refreshed in place; a finished or failed task
     * gets a one-off ping on the alerting channel. A task that was never seen running — one
     * restored from the session as paused — gets nothing until it actually starts.
     */
    private fun updateTaskNotifications(snapshot: DownloadSnapshot) {
        val nm = getSystemService(NotificationManager::class.java)
        if (prefs?.taskNotifications != true) {
            cancelTaskNotifications(nm)
            return
        }
        val byGid = (snapshot.running + snapshot.stopped).associateBy { it.gid }
        // A task aria2 no longer knows about (deleted, or its result dropped) goes away with it.
        taskIds.keys.filter { it !in byGid }.forEach { gid ->
            taskIds.remove(gid)?.let(nm::cancel)
            shownStates.remove(gid)
        }
        for (task in byGid.values) {
            val previous = shownStates[task.gid]
            when (task.status) {
                DownloadStatus.Active -> showTaskProgress(nm, task)
                DownloadStatus.Paused, DownloadStatus.Waiting ->
                    if (previous != null) showTaskProgress(nm, task)
                DownloadStatus.Complete, DownloadStatus.Error ->
                    if (previous != null && previous != task.status) showTaskResult(nm, task)
                DownloadStatus.Removed -> Unit
            }
        }
    }

    private fun showTaskProgress(
        nm: NotificationManager,
        task: DownloadTask,
    ) {
        nm.notify(taskNotificationId(task.gid), buildTaskNotification(task))
        shownStates[task.gid] = task.status
    }

    private fun showTaskResult(
        nm: NotificationManager,
        task: DownloadTask,
    ) {
        nm.notify(taskNotificationId(task.gid), buildResultNotification(task))
        shownStates[task.gid] = task.status
    }

    /** The notification id for [gid], handed out once and reused while the task is tracked. */
    private fun taskNotificationId(gid: String): Int = taskIds.getOrPut(gid) { nextTaskId++ }

    private fun cancelTaskNotifications(nm: NotificationManager) {
        if (taskIds.isEmpty()) return
        taskIds.values.forEach(nm::cancel)
        taskIds.clear()
        shownStates.clear()
    }

    /** One running (or paused) download: name, bytes, speed and a progress bar. */
    private fun buildTaskNotification(task: DownloadTask): Notification =
        NotificationCompat
            .Builder(this, CHANNEL_TASK_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(task.name)
            .setContentText(taskProgressText(task))
            .setContentIntent(openAppIntent())
            .setOngoing(task.status == DownloadStatus.Active)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .apply {
                if (task.totalLength > 0L) {
                    setProgress(PROGRESS_MAX, (task.progress * PROGRESS_MAX).toInt(), false)
                } else {
                    // aria2 has not seen the response headers yet: no percentage to show.
                    setProgress(0, 0, true)
                }
            }.build()

    /** The one-off "finished" / "failed" ping for a task that was being watched. */
    private fun buildResultNotification(task: DownloadTask): Notification {
        val complete = task.status == DownloadStatus.Complete
        val text =
            if (complete) {
                getString(R.string.notif_task_complete, Formatters.bytes(task.totalLength))
            } else {
                getString(
                    R.string.notif_task_failed,
                    task.errorMessage ?: getString(R.string.downloads_status_error),
                )
            }
        return NotificationCompat
            .Builder(this, CHANNEL_RESULT_ID)
            .setSmallIcon(
                if (complete) {
                    android.R.drawable.stat_sys_download_done
                } else {
                    android.R.drawable.stat_notify_error
                },
            ).setContentTitle(task.name)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
    }

    private fun taskProgressText(task: DownloadTask): String =
        when (task.status) {
            DownloadStatus.Active ->
                getString(
                    R.string.notif_task_progress,
                    Formatters.bytes(task.completedLength),
                    Formatters.bytes(task.totalLength),
                    Formatters.speed(task.downloadSpeed),
                )
            DownloadStatus.Paused -> getString(R.string.downloads_status_paused)
            DownloadStatus.Waiting -> getString(R.string.downloads_status_waiting)
            else -> task.name
        }

    /**
     * Restarts aria2 when it died under a live service (crash, OOM kill, a lost race for its
     * RPC port), waiting out a backoff between attempts so a binary that cannot start is not
     * retried every second.
     */
    private fun ensureEngineAlive() {
        // The first start was asked for in onStartCommand; give it time to come up.
        if (SystemClock.elapsedRealtime() - engineStartedAt < STARTUP_GRACE_MS) return
        if (restartJob?.isActive == true) return
        restartJob =
            scope.launch {
                Log.w(TAG, "aria2 is gone, restarting it (backoff ${restartBackoffMs}ms)")
                engineStartedAt = SystemClock.elapsedRealtime()
                val started = runCatching { RunnerEngine.processManager.start() }.getOrDefault(false)
                if (started) {
                    restartBackoffMs = RESTART_MIN_MS
                    Log.i(TAG, "aria2 is running again")
                } else {
                    restartBackoffMs = (restartBackoffMs * 2).coerceAtMost(RESTART_MAX_MS)
                    delay(restartBackoffMs)
                }
            }
    }

    /** Opens Runner when a notification is tapped. */
    private fun openAppIntent(): PendingIntent =
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun buildSummaryNotification(snapshot: DownloadSnapshot?): Notification {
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

        val contentIntent = openAppIntent()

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

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        // Progress stays silent; only a finished or failed task is allowed to make a sound.
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TASK_ID,
                getString(R.string.notif_channel_tasks),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RESULT_ID,
                getString(R.string.notif_channel_results),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }

    private fun stopSelfAndEngine() {
        pollJob?.cancel()
        restartJob?.cancel()
        cancelTaskNotifications(getSystemService(NotificationManager::class.java))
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
        private const val CHANNEL_TASK_ID = "downloads_tasks"
        private const val CHANNEL_RESULT_ID = "downloads_results"
        private const val NOTIFICATION_ID = 1
        private const val FIRST_TASK_ID = 2
        private const val PROGRESS_MAX = 100
        private const val POLL_INTERVAL_MS = 1_000L

        /** How long the first engine start gets before the watchdog considers it dead. */
        private const val STARTUP_GRACE_MS = 5_000L

        /** Engine restart backoff: 5 s, doubling per failed attempt, never more than 60 s. */
        private const val RESTART_MIN_MS = 5_000L
        private const val RESTART_MAX_MS = 60_000L
        private const val TAG = "DownloadService"

        fun start(context: Context) {
            val intent = Intent(context, DownloadService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }
    }
}
