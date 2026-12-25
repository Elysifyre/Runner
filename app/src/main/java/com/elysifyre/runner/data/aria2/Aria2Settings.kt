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

    /** `all-proxy` URL for every download; empty means a direct connection. */
    val proxy: String
        get() = prefs.getString(KEY_PROXY, "").orEmpty()

    fun setProxy(value: String) {
        prefs.edit().putString(KEY_PROXY, value.trim()).apply()
    }

    /** `user-agent` sent with every request; empty keeps aria2's own. */
    val userAgent: String
        get() = prefs.getString(KEY_USER_AGENT, "").orEmpty()

    fun setUserAgent(value: String) {
        prefs.edit().putString(KEY_USER_AGENT, value.trim()).apply()
    }

    /** `referer` sent with every request; empty sends none. */
    val referer: String
        get() = prefs.getString(KEY_REFERER, "").orEmpty()

    fun setReferer(value: String) {
        prefs.edit().putString(KEY_REFERER, value.trim()).apply()
    }

    /** Value of the `Cookie:` request header; empty sends none. */
    val cookie: String
        get() = prefs.getString(KEY_COOKIE, "").orEmpty()

    fun setCookie(value: String) {
        prefs.edit().putString(KEY_COOKIE, value.trim()).apply()
    }

    /** `seed-time` in minutes; 0 stops seeding as soon as a torrent's data is complete. */
    val seedTimeMinutes: Int
        get() = prefs.getInt(KEY_SEED_TIME, 0).coerceAtLeast(0)

    fun setSeedTimeMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_SEED_TIME, minutes.coerceAtLeast(0)).apply()
    }

    /** `bt-tracker`: comma separated tracker URLs; empty uses aria2's default trackers. */
    val trackers: String
        get() = prefs.getString(KEY_TRACKERS, "").orEmpty()

    fun setTrackers(value: String) {
        prefs.edit().putString(KEY_TRACKERS, value.trim()).apply()
    }

    /**
     * Picks a different RPC port and keeps it from then on.
     *
     * Used when aria2 could not bind the port it had — another app took it after it was first
     * chosen — so the engine can come back with a port nothing else is sitting on.
     */
    fun regeneratePort(): Int {
        val old = prefs.getInt(KEY_PORT, 0)
        var port = newPortValue()
        while (port == old) port = newPortValue()
        prefs.edit().putInt(KEY_PORT, port).apply()
        return port
    }

    private fun newPort(): Int = regeneratePort()

    /** High, ephemeral-range port; random so two Runner installs do not collide. */
    private fun newPortValue(): Int = (41000..49000).random()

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
        const val KEY_PROXY = "all_proxy"
        const val KEY_USER_AGENT = "user_agent"
        const val KEY_REFERER = "referer"
        const val KEY_COOKIE = "cookie"
        const val KEY_SEED_TIME = "seed_time_minutes"
        const val KEY_TRACKERS = "bt_trackers"
        const val DEFAULT_MAX_CONCURRENT = 3
        const val MAX_CONCURRENT_LIMIT = 10
    }
}
