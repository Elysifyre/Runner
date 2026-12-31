package com.elysifyre.runner.data.connect

import android.content.Context
import android.content.SharedPreferences
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.TaskOptions
import com.elysifyre.runner.domain.connect.ConnectBackend
import com.elysifyre.runner.domain.connect.ConnectState
import com.elysifyre.runner.domain.connect.ConnectTask
import com.elysifyre.runner.service.DownloadService
import java.security.SecureRandom

/**
 * Persisted Runner Connect settings: the switch and the token the browser extension must
 * present. The port is chosen at start-up (the connection code tells the extension which).
 */
class ConnectStore(
    context: Context,
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("connect", Context.MODE_PRIVATE)

    /** Runner Connect is on by default: it only listens on 127.0.0.1 and only serves extensions. */
    val enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)

    fun setEnabled(value: Boolean) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    /** A random 48-hex-char secret, made once and kept until rotated. */
    val token: String
        get() = prefs.getString(KEY_TOKEN, null) ?: rotateToken()

    fun rotateToken(): String = newToken().also { prefs.edit().putString(KEY_TOKEN, it).apply() }

    private fun newToken(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_TOKEN = "token"
    }
}

/**
 * The engine behind Runner Connect: queues tasks through the repository and keeps the
 * service up so the new downloads are polled and notified.
 */
class RunnerConnectBackend(
    private val context: Context,
) : ConnectBackend {
    override val appVersion: String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

    override fun addTasks(items: List<ConnectTask>): List<ConnectBackend.AddResult> {
        // The extension may reach Runner while nothing is running: start the engine here, then
        // the service so the new tasks are polled.
        if (!RunnerEngine.processManager.isRunning() && !RunnerEngine.processManager.start()) {
            return items.map { ConnectBackend.AddResult(it.url, null, "engine did not start") }
        }
        DownloadService.start(context)
        return items.map { item ->
            runCatching {
                RunnerEngine.repository.addUri(
                    item.url,
                    TaskOptions(
                        referer = item.referer,
                        userAgent = item.userAgent,
                        cookie = item.cookie,
                        out = item.filename,
                        header = item.headers.firstOrNull().orEmpty(),
                    ),
                )
            }.fold(
                onSuccess = { gid -> ConnectBackend.AddResult(item.url, gid) },
                onFailure = { e -> ConnectBackend.AddResult(item.url, null, e.message ?: e.javaClass.simpleName) },
            )
        }
    }

    override fun state(): ConnectState {
        val snapshot = RunnerEngine.repository.snapshot()
        return ConnectState(snapshot.active.size, snapshot.globalDownloadSpeed, snapshot.globalUploadSpeed)
    }

    override fun pauseAll() {
        RunnerEngine.repository.pauseAll()
    }

    override fun resumeAll() {
        RunnerEngine.repository.unpauseAll()
    }
}
