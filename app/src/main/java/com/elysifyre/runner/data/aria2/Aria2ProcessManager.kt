package com.elysifyre.runner.data.aria2

import android.content.Context
import android.util.Log
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Owns the aria2c child process: start, stop, health check.
 *
 * The binary is started from `nativeLibraryDir` with a generated aria2.conf.
 * All calls are blocking; callers run them off the main thread.
 */
class Aria2ProcessManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val binary = Aria2BinaryProvider(appContext)
    private val settings = Aria2Settings(appContext)

    private var process: Process? = null

    val rpcPort: Int get() = settings.rpcPort
    val rpcSecret: String get() = settings.rpcSecret

    /** Directory aria2 writes into — app-private external storage, a real path. */
    val downloadDir: String
        get() {
            val ext = appContext.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
            return (ext ?: File(appContext.filesDir, "downloads")).path
        }

    fun isRunning(): Boolean = process?.let { it.isAlive } ?: false

    /**
     * Starts aria2c and waits until its RPC answers `aria2.getVersion`.
     * Returns false when the binary is missing, the process exits early, or
     * the RPC never comes up.
     */
    fun start(): Boolean {
        if (isRunning()) return true
        val exe =
            binary.binaryFile() ?: run {
                Log.e(TAG, "aria2c binary not found in nativeLibraryDir")
                return false
            }
        val dir = File(downloadDir).apply { mkdirs() }
        val conf = File(appContext.filesDir, "aria2.conf")
        val options =
            Aria2Options(
                dir = dir.path,
                rpcPort = settings.rpcPort,
                rpcSecret = settings.rpcSecret,
                sessionFile = settings.sessionFile(appContext.filesDir.path),
                inputFile = settings.sessionFile(appContext.filesDir.path),
            )
        conf.writeText(options.toConfText())

        val pb =
            ProcessBuilder(exe.absolutePath, "--conf-path=${conf.absolutePath}")
                .redirectErrorStream(true)
                .directory(dir)
        return try {
            process = pb.start()
            Log.i(TAG, "aria2c started: port=${options.rpcPort}")
            waitForRpc()
        } catch (e: Exception) {
            Log.e(TAG, "aria2c failed to start", e)
            false
        }
    }

    /**
     * Stops aria2c. aria2 writes its session file on exit; we then give it a
     * moment to flush before forcing the process down.
     */
    fun stop() {
        val p = process ?: return
        runCatching { p.destroy() } // SIGTERM: aria2 saves the session and exits
        val exited = runCatching { p.waitFor(3, TimeUnit.SECONDS) }.getOrDefault(false)
        if (!exited) p.destroyForcibly()
        process = null
    }

    private fun waitForRpc(): Boolean {
        val client = Aria2RpcClient(settings.rpcPort, settings.rpcSecret, timeoutMs = 1_000)
        repeat(20) { i ->
            if (process?.isAlive != true) return false.also { Log.e(TAG, "aria2c exited before RPC") }
            if (runCatching { client.getVersion() }.isSuccess) return true
            Thread.sleep(150L * (i + 1))
        }
        return false.also { Log.e(TAG, "aria2c RPC did not come up") }
    }

    private companion object {
        const val TAG = "Aria2Process"
    }
}
