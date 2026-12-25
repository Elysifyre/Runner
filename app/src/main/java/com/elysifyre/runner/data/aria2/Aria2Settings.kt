package com.elysifyre.runner.data.aria2

import android.content.Context
import android.content.SharedPreferences

/**
 * Persisted aria2 runtime settings: the RPC port, the secret and the last
 * session file path. Generated once and kept stable so a restarted engine
 * can be re-attached with the same credentials.
 */
class Aria2Settings(
    context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("aria2", Context.MODE_PRIVATE)

    val rpcPort: Int
        get() = prefs.getInt(KEY_PORT, 0).takeIf { it > 0 } ?: newPort()

    val rpcSecret: String
        get() = prefs.getString(KEY_SECRET, null) ?: newSecret()

    /** Global download speed cap in KB/s; 0 means unlimited. */
    val maxDownloadLimitKb: Int
        get() = prefs.getInt(KEY_MAX_DOWNLOAD_LIMIT, 0).coerceAtLeast(0)

    fun setMaxDownloadLimitKb(kb: Int) {
        prefs.edit().putInt(KEY_MAX_DOWNLOAD_LIMIT, kb.coerceAtLeast(0)).apply()
    }

    /** How many downloads aria2 runs at the same time. */
    val maxConcurrentDownloads: Int
        get() = prefs.getInt(KEY_MAX_CONCURRENT, DEFAULT_MAX_CONCURRENT).coerceIn(1, MAX_CONCURRENT_LIMIT)

    fun setMaxConcurrentDownloads(count: Int) {
        prefs.edit().putInt(KEY_MAX_CONCURRENT, count.coerceIn(1, MAX_CONCURRENT_LIMIT)).apply()
    }

    fun sessionFile(dir: String): String = "$dir/aria2.session"

    private fun newPort(): Int {
        // High, ephemeral-range port. Kept stable after the first pick.
        val port = (41000..49000).random()
        prefs.edit().putInt(KEY_PORT, port).apply()
        return port
    }

    private fun newSecret(): String {
        val secret = (1..32).map { (('a'..'z') + ('A'..'Z') + ('0'..'9')).random() }.joinToString("")
        prefs.edit().putString(KEY_SECRET, secret).apply()
        return secret
    }

    private companion object {
        const val KEY_PORT = "rpc_port"
        const val KEY_SECRET = "rpc_secret"
        const val KEY_MAX_DOWNLOAD_LIMIT = "max_download_limit_kb"
        const val KEY_MAX_CONCURRENT = "max_concurrent_downloads"
        const val DEFAULT_MAX_CONCURRENT = 3
        const val MAX_CONCURRENT_LIMIT = 10
    }
}
