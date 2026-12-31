package com.elysifyre.runner.data

import android.content.Context
import com.elysifyre.runner.data.aria2.Aria2ProcessManager
import com.elysifyre.runner.data.aria2.Aria2RpcClient
import com.elysifyre.runner.data.connect.RunnerConnect
import com.elysifyre.runner.data.repo.DownloadRepository

/**
 * App-wide holder for the aria2 engine: the process, the RPC client and the
 * repository. One instance per process; the service and the UI share it so
 * aria2 is started once.
 */
object RunnerEngine {
    @Volatile private var appContext: Context? = null

    @Volatile private var processCache: Aria2ProcessManager? = null

    @Volatile private var repositoryCache: DownloadRepository? = null

    /** Call once from Application/Activity/Service before using the engine. */
    fun init(context: Context) {
        appContext = context.applicationContext
        // Runner Connect follows its own switch (default on, 127.0.0.1 only).
        RunnerConnect.sync(context)
    }

    private fun requireContext(): Context = appContext ?: error("RunnerEngine.init(context) was not called")

    val processManager: Aria2ProcessManager
        get() =
            processCache ?: synchronized(this) {
                processCache ?: Aria2ProcessManager(requireContext()) {
                    // aria2 moved to a new RPC port, so the cached client points at a dead one.
                    repositoryCache = null
                }.also { processCache = it }
            }

    val repository: DownloadRepository
        get() =
            repositoryCache ?: synchronized(this) {
                repositoryCache ?: DownloadRepository(
                    Aria2RpcClient(
                        port = processManager.rpcPort,
                        secret = processManager.rpcSecret,
                    ),
                ).also { repositoryCache = it }
            }

    /**
     * Persists the global limits and applies them to a running engine right away.
     *
     * The values also go into aria2.conf on the next start, so they survive an engine
     * restart; `changeGlobalOption` only runs when there is an engine to talk to.
     * Blocking (RPC): call it off the main thread.
     */
    fun setLimits(
        speedLimitKb: Int,
        maxConcurrent: Int,
    ) {
        processManager.maxDownloadLimitKb = speedLimitKb
        processManager.maxConcurrentDownloads = maxConcurrent
        if (processManager.isRunning()) repository.applyLimits(speedLimitKb, maxConcurrent)
    }

    /**
     * Restarts a running engine so the proxy / header / BitTorrent settings written into
     * `aria2.conf` take effect.
     *
     * aria2 saves its session on SIGTERM and reads it back through `--input-file`, so unfinished
     * downloads resume instead of starting over. Blocking: call it off the main thread.
     */
    fun restartEngine() {
        val manager = processManager
        if (!manager.isRunning()) return
        manager.stop()
        manager.start()
    }
}
