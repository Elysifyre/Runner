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
    /** Called when the RPC port was replaced, so cached RPC clients get rebuilt. */
    private val onRpcPortChanged: () -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val binary = Aria2BinaryProvider(appContext)
    private val settings = Aria2Settings(appContext)

    private var process: Process? = null

    /** The last lines aria2c printed; a failed start is diagnosed from them. */
    private val recentOutput = ArrayDeque<String>()

    val rpcPort: Int get() = settings.rpcPort
    val rpcSecret: String get() = settings.rpcSecret

    /** Global download speed cap in KB/s (0 = unlimited); written into aria2.conf on start. */
    var maxDownloadLimitKb: Int
        get() = settings.maxDownloadLimitKb
        set(value) = settings.setMaxDownloadLimitKb(value)

    /** How many downloads aria2 runs at the same time; written into aria2.conf on start. */
    var maxConcurrentDownloads: Int
        get() = settings.maxConcurrentDownloads
        set(value) = settings.setMaxConcurrentDownloads(value)

    /** `all-proxy` URL; empty connects directly. Takes effect when the engine (re)starts. */
    var proxy: String
        get() = settings.proxy
        set(value) = settings.setProxy(value)

    /** `user-agent`; empty keeps aria2's own. */
    var userAgent: String
        get() = settings.userAgent
        set(value) = settings.setUserAgent(value)

    /** `referer` header; empty sends none. */
    var referer: String
        get() = settings.referer
        set(value) = settings.setReferer(value)

    /** Value of the `Cookie:` header; empty sends none. */
    var cookie: String
        get() = settings.cookie
        set(value) = settings.setCookie(value)

    /** `seed-time` in minutes; 0 ends seeding as soon as a torrent's data is complete. */
    var seedTimeMinutes: Int
        get() = settings.seedTimeMinutes
        set(value) = settings.setSeedTimeMinutes(value)

    /** `bt-tracker`: comma separated tracker URLs; empty keeps aria2's defaults. */
    var trackers: String
        get() = settings.trackers
        set(value) = settings.setTrackers(value)

    /** Directory aria2 writes into — app-private external storage, a real path. */
    val downloadDir: String
        get() {
            val ext = appContext.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
            return (ext ?: File(appContext.filesDir, "downloads")).path
        }

    fun isRunning(): Boolean = process?.let { it.isAlive } ?: false

    /**
     * True when aria2's session file still lists downloads from a previous run.
     *
     * aria2 saves active / waiting / paused downloads on exit (complete ones are not
     * saved), so a non-empty file means there is unfinished work to bring back.
     */
    fun hasSavedSession(): Boolean {
        val session = File(settings.sessionFile(appContext.filesDir.path))
        return session.isFile && session.length() > 0L
    }

    /**
     * Starts aria2c and waits until its RPC answers `aria2.getVersion`.
     * Returns false when the binary is missing, the process exits early, or
     * the RPC never comes up.
     */
    @Synchronized
    fun start(): Boolean {
        if (isRunning()) return true
        if (startOnce()) return true
        // aria2 died before its RPC came up. A port another app grabbed since it was picked is
        // the one cause a new port fixes; anything else fails the same way and is reported as is.
        if (!Aria2StartFailure.isPortConflict(recentLines())) return false
        Log.w(TAG, "RPC port ${settings.rpcPort} is taken, retrying with a new one")
        settings.regeneratePort()
        onRpcPortChanged()
        return startOnce()
    }

    /** One attempt: write aria2.conf, spawn aria2c, wait for `aria2.getVersion` to answer. */
    private fun startOnce(): Boolean {
        synchronized(recentOutput) { recentOutput.clear() }
        val exe =
            binary.binaryFile() ?: run {
                Log.e(TAG, "aria2c binary not found in nativeLibraryDir")
                return false
            }
        val dir = File(downloadDir).apply { mkdirs() }
        val conf = File(appContext.filesDir, "aria2.conf")
        val session = File(settings.sessionFile(appContext.filesDir.path))
        // aria2 exits with "No such file or directory" when --input-file is missing.
        if (!session.exists()) session.createNewFile()
        val caCert = copyCaBundle()
        val options =
            Aria2Options(
                dir = dir.path,
                rpcPort = settings.rpcPort,
                rpcSecret = settings.rpcSecret,
                sessionFile = settings.sessionFile(appContext.filesDir.path),
                inputFile = settings.sessionFile(appContext.filesDir.path),
                caCertificate = caCert?.absolutePath,
                maxConcurrentDownloads = settings.maxConcurrentDownloads,
                maxDownloadLimitKb = settings.maxDownloadLimitKb,
                proxy = settings.proxy,
                userAgent = settings.userAgent,
                referer = settings.referer,
                cookie = settings.cookie,
                seedTimeMinutes = settings.seedTimeMinutes,
                trackers = settings.trackers,
            )
        conf.writeText(options.toConfText())

        val pb =
            ProcessBuilder(exe.absolutePath, "--conf-path=${conf.absolutePath}")
                .redirectErrorStream(true)
                .directory(dir)
        return try {
            val p = pb.start()
            process = p
            Log.i(TAG, "aria2c started: port=${options.rpcPort}")
            // Drain stdout+stderr: a full pipe would block aria2c, and its output is
            // what tells us why it exited (logcat tag Aria2Process).
            drainOutput(p)
            waitForRpc()
        } catch (e: Exception) {
            Log.e(TAG, "aria2c failed to start", e)
            false
        }
    }

    /** Pipes aria2c's combined stdout+stderr into logcat until the process ends. */
    private fun drainOutput(p: Process) {
        Thread({
            runCatching {
                p.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        Log.i(TAG, "aria2c: $line")
                        note(line)
                    }
                }
            }.onFailure { Log.w(TAG, "aria2c output reader stopped", it) }
            runCatching { Log.i(TAG, "aria2c exited with code ${p.exitValue()}") }
        }, "aria2-out").start()
    }

    /** Keeps the tail of aria2c's output for [Aria2StartFailure]. */
    private fun note(line: String) {
        synchronized(recentOutput) {
            if (recentOutput.size >= RECENT_LINES) recentOutput.removeFirst()
            recentOutput.addLast(line)
        }
    }

    private fun recentLines(): List<String> = synchronized(recentOutput) { recentOutput.toList() }

    /**
     * Stops aria2c. aria2 writes its session file on exit; we then give it a
     * moment to flush before forcing the process down.
     */
    @Synchronized
    fun stop() {
        val p = process ?: return
        runCatching { p.destroy() } // SIGTERM: aria2 saves the session and exits
        val exited = runCatching { p.waitFor(3, TimeUnit.SECONDS) }.getOrDefault(false)
        if (!exited) p.destroyForcibly()
        process = null
    }

    /**
     * Copies the bundled CA bundle (assets/cacert.pem) to filesDir once, so aria2
     * can be given a real path via `--ca-certificate`. Without it HTTPS downloads
     * fail with "SSL/TLS handshake failure: unable to get local issuer certificate".
     */
    private fun copyCaBundle(): File? {
        val out = File(appContext.filesDir, "cacert.pem")
        // A PEM bundle starts with '#'; anything else means a broken copy.
        if (out.exists() && out.length() > 0L && out.inputStream().use { it.read() } == '#'.code) return out
        return runCatching {
            appContext.assets.open("cacert.pem").use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            out
        }.onFailure { Log.w(TAG, "no CA bundle in assets", it) }.getOrNull()
    }

    private fun waitForRpc(): Boolean {
        val client = Aria2RpcClient(settings.rpcPort, settings.rpcSecret, timeoutMs = 1_000)
        var lastError: Throwable? = null
        repeat(20) { i ->
            if (process?.isAlive != true) return false.also { Log.e(TAG, "aria2c exited before RPC") }
            val result = runCatching { client.getVersion() }
            if (result.isSuccess) return true
            lastError = result.exceptionOrNull()
            Thread.sleep(150L * (i + 1))
        }
        return false.also { Log.e(TAG, "aria2c RPC did not come up; last error=$lastError") }
    }

    private companion object {
        const val TAG = "Aria2Process"

        /** How many lines of aria2c output are kept to diagnose a failed start. */
        const val RECENT_LINES = 40
    }
}
