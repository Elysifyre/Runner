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
import com.elysifyre.runner.data.StatsStore
import com.elysifyre.runner.data.repo.DownloadRepository
import com.elysifyre.runner.domain.AutoRetryState
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.domain.History
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Foreground service that keeps aria2 alive in the background and mirrors its
 * progress in a notification.
 *
 * Two kinds of notification: one summary that the foreground service requires, and 鈥?when
 * the setting is on 鈥?one per running task, plus a silent-to-noisy result ping when a task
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

    /** gid -> what its progress notification last said, so an unchanged one is not re-posted. */
    private val taskSignatures = mutableMapOf<String, String>()

    /** What the summary notification last said; a poll that changes nothing leaves it alone. */
    private var summarySignature: String? = null

    /** Auto-retry bookkeeping for network failures (docs/PLAN.md 搂9.3 decision 20). */
    private val retryState = AutoRetryState()

    /** Traffic totals; created in [onCreate] because it needs a context. */
    private var statsStore: StatsStore? = null

    /** When the last traffic sample was taken (elapsedRealtime), 0 before the first poll. */
    private var lastTrafficAt = 0L

    /** Where the engine restart backoff currently is, and when the last start was asked for. */
    private var restartBackoffMs = RESTART_MIN_MS
    private var engineStartedAt = 0L

    override fun onCreate() {
        super.onCreate()
        RunnerEngine.init(applicationContext)
        prefs = AppPrefs(applicationContext)
        statsStore = StatsStore.get(applicationContext)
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
            ACTION_TASK_PAUSE -> taskAction(intent) { gid -> RunnerEngine.repository.pause(gid) }
            ACTION_TASK_RESUME -> taskAction(intent) { gid -> RunnerEngine.repository.unpause(gid) }
            ACTION_TASK_REMOVE -> taskAction(intent) { gid -> removeTask(gid) }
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
        statsStore?.flush()
        cancelTaskNotifications(getSystemService(NotificationManager::class.java))
        // The user swiped the app away or the system killed the service: aria2 must
        // go with it, otherwise it keeps writing files with no one showing progress.
        runCatching { RunnerEngine.processManager.stop() }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Runs one per-task notification action off the main thread. */
    private fun taskAction(
        intent: Intent,
        action: (String) -> Unit,
    ) {
        val gid = intent.getStringExtra(EXTRA_GID) ?: return
        scope.launch {
            runCatching { action(gid) }.onFailure { Log.w(TAG, "task action failed for $gid", it) }
        }
    }

    /**
     * Drops a download from its notification: `aria2.remove` while it is still in the queue,
     * `removeDownloadResult` for a finished/failed record (`remove` refuses those).
     */
    private fun removeTask(gid: String) {
        runCatching { RunnerEngine.repository.remove(gid) }
            .recoverCatching { RunnerEngine.repository.removeCompleted(gid) }
            .onFailure { Log.w(TAG, "could not remove $gid", it) }
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob =
            scope.launch {
                while (isActive) {
                    // An engine that is not running answers no RPC, and an empty snapshot would
                    // wipe the notifications that are on screen 鈥?keep them and restart aria2.
                    val alive = runCatching { RunnerEngine.processManager.isRunning() }.getOrDefault(false)
                    if (alive) {
                        resumeScheduled()
                        val snapshot = runCatching { RunnerEngine.repository.snapshot() }.getOrNull()
                        if (snapshot != null) {
                            autoRetryFailed(snapshot)
                            trimHistory(snapshot)
                            addTraffic(snapshot)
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

    /**
     * Keeps the finished / failed history at [DownloadRepository.HISTORY_LIMIT] records by
     * dropping the oldest ones (aria2 lists stopped downloads newest first).
     */
    private fun trimHistory(snapshot: DownloadSnapshot) {
        val excess = History.excess(snapshot.stopped.map { it.gid }, DownloadRepository.HISTORY_LIMIT)
        if (excess.isEmpty()) return
        runCatching { RunnerEngine.repository.removeCompleted(excess) }
            .onFailure { Log.w(TAG, "could not trim the history", it) }
    }

    /** Adds the bytes transferred since the last poll to today's and the lifetime totals. */
    private fun addTraffic(snapshot: DownloadSnapshot) {
        val now = SystemClock.elapsedRealtime()
        val last = lastTrafficAt
        lastTrafficAt = now
        if (last == 0L) return
        val seconds = ((now - last) / 1_000.0).coerceAtMost(MAX_SAMPLE_SECONDS)
        statsStore?.add(
            (snapshot.globalDownloadSpeed * seconds).toLong(),
            (snapshot.globalUploadSpeed * seconds).toLong(),
        )
    }

    /**
     * Resumes the downloads the user asked to retry later, once their wait is over.
     *
     * "Retry later" re-adds the download paused and records the gid in [scheduledResume]; the
     * poll loop wakes it up here. A gid aria2 no longer knows answers an error, which is ignored.
     */
    private fun resumeScheduled() {
        if (scheduledResume.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        val due = scheduledResume.filterValues { it <= now }.keys.toList()
        due.forEach { gid ->
            scheduledResume.remove(gid)
            runCatching { RunnerEngine.repository.unpause(gid) }
                .onFailure { Log.w(TAG, "could not resume $gid", it) }
        }
    }

    /**
     * Retries a network failure automatically, up to three times with a growing wait.
     *
     * A retry drops the failed record and adds the URI again, so the task comes back with a new
     * gid. A finished download clears its counter so a later failure starts from zero.
     */
    private fun autoRetryFailed(snapshot: DownloadSnapshot) {
        if (prefs?.autoRetry != true) return
        snapshot.completed.forEach { retryState.clear(it.uri) }
        val now = SystemClock.elapsedRealtime()
        val task = retryState.due(snapshot.failed, now) ?: return
        retryState.recordRetry(task, now)
        Log.i(TAG, "auto-retry ${task.gid} (attempt ${retryState.attemptsFor(task.uri)})")
        runCatching { RunnerEngine.repository.retry(task) }
            .onFailure { Log.w(TAG, "auto-retry failed for ${task.gid}", it) }
    }

    private fun updateSummary(snapshot: DownloadSnapshot) {
        // Re-posting an identical notification every second only churns the shade (and keeps an
        // accessibility dump from ever seeing the UI at rest), so unchanged polls are skipped.
        val active = snapshot.active
        val signature =
            "${(active + snapshot.waiting).size}|${snapshot.globalDownloadSpeed}|" +
                active.sumOf { it.completedLength }
        if (signature == summarySignature) return
        summarySignature = signature
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildSummaryNotification(snapshot))
    }

    /**
     * Keeps one notification per task that is (or was) downloading in this service's lifetime.
     *
     * Progress lives on a silent channel and is refreshed in place; a finished or failed task
     * gets a one-off ping on the alerting channel. A task that was never seen running 鈥?one
     * restored from the session as paused 鈥?gets nothing until it actually starts.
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
            taskSignatures.remove(gid)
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
        val signature = "${task.status}|${task.completedLength}|${task.totalLength}|${task.downloadSpeed}"
        if (shownStates[task.gid] == task.status && taskSignatures[task.gid] == signature) return
        taskSignatures[task.gid] = signature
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
        taskSignatures.clear()
    }

    /** One running (or paused) download: name, bytes, speed and a progress bar. */
    private fun buildTaskNotification(task: DownloadTask): Notification =
        NotificationCompat
            .Builder(this, CHANNEL_PROGRESS_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(task.name)
            .setContentText(taskProgressText(task))
            .setContentIntent(openAppIntent())
            .setGroup(GROUP_KEY)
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
                if (task.status == DownloadStatus.Paused) {
                    addAction(
                        0,
                        getString(R.string.downloads_action_resume),
                        taskActionIntent(ACTION_TASK_RESUME, task.gid),
                    )
                } else {
                    addAction(
                        0,
                        getString(R.string.downloads_action_pause),
                        taskActionIntent(ACTION_TASK_PAUSE, task.gid),
                    )
                }
                addAction(
                    0,
                    getString(R.string.downloads_action_remove),
                    taskActionIntent(ACTION_TASK_REMOVE, task.gid),
                )
            }.build()

    /** A per-task action back into this service, carrying the gid it applies to. */
    private fun taskActionIntent(
        action: String,
        gid: String,
    ): PendingIntent =
        PendingIntent.getService(
            this,
            (action + gid).hashCode(),
            Intent(this, DownloadService::class.java).setAction(action).putExtra(EXTRA_GID, gid),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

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
            .Builder(this, if (complete) CHANNEL_COMPLETE_ID else CHANNEL_ERROR_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(task.name)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent())
            .setGroup(GROUP_KEY)
            .setAutoCancel(true)
            .setPriority(if (complete) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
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
            .Builder(this, CHANNEL_SERVICE_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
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
        // 4 channels (docs/DESIGN.md §5.7): the service summary, progress (silent), complete, error.
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SERVICE_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROGRESS_ID,
                getString(R.string.notif_channel_tasks),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_COMPLETE_ID,
                getString(R.string.notif_channel_results),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ERROR_ID,
                getString(R.string.notif_channel_error),
                NotificationManager.IMPORTANCE_HIGH,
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
        const val ACTION_TASK_PAUSE = "com.elysifyre.runner.action.TASK_PAUSE"
        const val ACTION_TASK_RESUME = "com.elysifyre.runner.action.TASK_RESUME"
        const val ACTION_TASK_REMOVE = "com.elysifyre.runner.action.TASK_REMOVE"
        const val EXTRA_GID = "gid"

        /** gid -> when to resume it (elapsedRealtime), set by "retry later". */
        private val scheduledResume = ConcurrentHashMap<String, Long>()

        private const val CHANNEL_SERVICE_ID = "downloads"
        private const val CHANNEL_PROGRESS_ID = "downloads_tasks"
        private const val CHANNEL_COMPLETE_ID = "downloads_complete"
        private const val CHANNEL_ERROR_ID = "downloads_error"

        /** Every Runner notification belongs to one group; the service notification is its summary. */
        private const val GROUP_KEY = "runner"
        private const val NOTIFICATION_ID = 1
        private const val FIRST_TASK_ID = 2
        private const val PROGRESS_MAX = 100
        private const val POLL_INTERVAL_MS = 1_000L

        /** How long the first engine start gets before the watchdog considers it dead. */
        private const val STARTUP_GRACE_MS = 5_000L

        /** Engine restart backoff: 5 s, doubling per failed attempt, never more than 60 s. */
        private const val RESTART_MIN_MS = 5_000L
        private const val RESTART_MAX_MS = 60_000L

        /** A traffic sample never counts more than this many seconds (a stalled poll must not add minutes). */
        private const val MAX_SAMPLE_SECONDS = 10.0
        private const val TAG = "DownloadService"

        fun start(context: Context) {
            val intent = Intent(context, DownloadService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        /**
         * Asks the running service to resume [gid] after [delayMs] 鈥?the "retry later" action.
         *
         * The UI and the service live in the same process, so a map is all the hand-off needs.
         */
        fun scheduleResume(
            gid: String,
            delayMs: Long,
        ) {
            scheduledResume[gid] = SystemClock.elapsedRealtime() + delayMs
        }
    }
}
