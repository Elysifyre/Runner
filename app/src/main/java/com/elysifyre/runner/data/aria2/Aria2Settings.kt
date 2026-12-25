package com.elysifyre.runner.data.aria2

import android.content.Context
import android.content.SharedPreferences
import com.elysifyre.runner.domain.SameFilePolicy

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

    /** `rpc-listen-all`: expose the RPC on the LAN (off by default, docs/PLAN.md §9.1 decision 3). */
    val rpcListenAll: Boolean
        get() = boolPref(KEY_RPC_LISTEN_ALL, false)

    fun setRpcListenAll(value: Boolean) = setBoolPref(KEY_RPC_LISTEN_ALL, value)

    /**
     * Download folder on shared storage; empty keeps the app's own external folder.
     *
     * Only used while "all files access" is granted (docs/PLAN.md §9.8 R3) — the engine falls back
     * to the app folder otherwise, see `Aria2ProcessManager.downloadDir`.
     */
    val downloadDir: String
        get() = stringPref(KEY_DOWNLOAD_DIR)

    fun setDownloadDir(value: String) {
        setStringPref(KEY_DOWNLOAD_DIR, value)
    }

    /**
     * True when aria2 runs one download at a time and starts the next one on completion.
     *
     * aria2 already starts the next waiting download when a slot frees up; this just caps the
     * slots at one (docs/PLAN.md stage 12.6).
     */
    val sequentialQueue: Boolean
        get() = boolPref(KEY_SEQUENTIAL_QUEUE, false)

    fun setSequentialQueue(value: Boolean) = setBoolPref(KEY_SEQUENTIAL_QUEUE, value)

    /** What aria2 does when the target file already exists (rename / overwrite / skip). */
    val sameFilePolicy: SameFilePolicy
        get() = SameFilePolicy.fromName(prefs.getString(KEY_SAME_FILE_POLICY, null))

    fun setSameFilePolicy(value: SameFilePolicy) {
        prefs.edit().putString(KEY_SAME_FILE_POLICY, value.name).apply()
    }

    /** `max-connection-per-server`. */
    val maxConnectionPerServer: Int
        get() = intPref(KEY_MAX_CONNECTION_PER_SERVER, 1, 1, MAX_CONNECTIONS_LIMIT)

    fun setMaxConnectionPerServer(value: Int) {
        setIntPref(KEY_MAX_CONNECTION_PER_SERVER, value, 1, MAX_CONNECTIONS_LIMIT)
    }

    /** `max-overall-upload-limit` in KB/s; 0 means unlimited. */
    val maxUploadLimitKb: Int
        get() = intPref(KEY_MAX_UPLOAD_LIMIT, 0, 0, Int.MAX_VALUE)

    fun setMaxUploadLimitKb(value: Int) = setIntPref(KEY_MAX_UPLOAD_LIMIT, value, 0, Int.MAX_VALUE)

    /** `max-tries`; 0 means unlimited. */
    val maxTries: Int
        get() = intPref(KEY_MAX_TRIES, 5, 0, 1000)

    fun setMaxTries(value: Int) = setIntPref(KEY_MAX_TRIES, value, 0, 1000)

    /** `retry-wait` in seconds. */
    val retryWaitSeconds: Int
        get() = intPref(KEY_RETRY_WAIT, 0, 0, 600)

    fun setRetryWaitSeconds(value: Int) = setIntPref(KEY_RETRY_WAIT, value, 0, 600)

    /** `connect-timeout` in seconds. */
    val connectTimeoutSeconds: Int
        get() = intPref(KEY_CONNECT_TIMEOUT, 60, 1, 600)

    fun setConnectTimeoutSeconds(value: Int) = setIntPref(KEY_CONNECT_TIMEOUT, value, 1, 600)

    /** `timeout` in seconds. */
    val timeoutSeconds: Int
        get() = intPref(KEY_TIMEOUT, 60, 1, 600)

    fun setTimeoutSeconds(value: Int) = setIntPref(KEY_TIMEOUT, value, 1, 600)

    /** `lowest-speed-limit` in KB/s; 0 disables the check. */
    val lowestSpeedLimitKb: Int
        get() = intPref(KEY_LOWEST_SPEED_LIMIT, 0, 0, Int.MAX_VALUE)

    fun setLowestSpeedLimitKb(value: Int) = setIntPref(KEY_LOWEST_SPEED_LIMIT, value, 0, Int.MAX_VALUE)

    val disableIpv6: Boolean
        get() = boolPref(KEY_DISABLE_IPV6, false)

    fun setDisableIpv6(value: Boolean) = setBoolPref(KEY_DISABLE_IPV6, value)

    val conditionalGet: Boolean
        get() = boolPref(KEY_CONDITIONAL_GET, false)

    fun setConditionalGet(value: Boolean) = setBoolPref(KEY_CONDITIONAL_GET, value)

    val remoteTime: Boolean
        get() = boolPref(KEY_REMOTE_TIME, false)

    fun setRemoteTime(value: Boolean) = setBoolPref(KEY_REMOTE_TIME, value)

    val acceptGzip: Boolean
        get() = boolPref(KEY_ACCEPT_GZIP, false)

    fun setAcceptGzip(value: Boolean) = setBoolPref(KEY_ACCEPT_GZIP, value)

    /** `check-certificate`; on unless the user explicitly turns it off. */
    val checkCertificate: Boolean
        get() = boolPref(KEY_CHECK_CERTIFICATE, true)

    fun setCheckCertificate(value: Boolean) = setBoolPref(KEY_CHECK_CERTIFICATE, value)

    /** `split`: connections per download. */
    val split: Int
        get() = intPref(KEY_SPLIT, 5, 1, 16)

    fun setSplit(value: Int) = setIntPref(KEY_SPLIT, value, 1, 16)

    /** `min-split-size` in MB. */
    val minSplitSizeMb: Int
        get() = intPref(KEY_MIN_SPLIT_SIZE, 1, 1, 1024)

    fun setMinSplitSizeMb(value: Int) = setIntPref(KEY_MIN_SPLIT_SIZE, value, 1, 1024)

    /** `no-proxy`: hosts that bypass the proxy, comma separated. */
    val noProxy: String
        get() = stringPref(KEY_NO_PROXY)

    fun setNoProxy(value: String) = setStringPref(KEY_NO_PROXY, value)

    val httpProxy: String
        get() = stringPref(KEY_HTTP_PROXY)

    fun setHttpProxy(value: String) = setStringPref(KEY_HTTP_PROXY, value)

    val httpsProxy: String
        get() = stringPref(KEY_HTTPS_PROXY)

    fun setHttpsProxy(value: String) = setStringPref(KEY_HTTPS_PROXY, value)

    val ftpProxy: String
        get() = stringPref(KEY_FTP_PROXY)

    fun setFtpProxy(value: String) = setStringPref(KEY_FTP_PROXY, value)

    /** Extra `header=` lines, one `Name: value` per entry (stored newline separated). */
    val headers: List<String>
        get() = stringPref(KEY_HEADERS).lines().map { it.trim() }.filter { it.isNotEmpty() }

    fun setHeaders(value: List<String>) = setStringPref(KEY_HEADERS, value.joinToString("\n"))

    val httpUser: String
        get() = stringPref(KEY_HTTP_USER)

    fun setHttpUser(value: String) = setStringPref(KEY_HTTP_USER, value)

    val httpPassword: String
        get() = stringPref(KEY_HTTP_PASSWORD)

    fun setHttpPassword(value: String) = setStringPref(KEY_HTTP_PASSWORD, value)

    val ftpUser: String
        get() = stringPref(KEY_FTP_USER)

    fun setFtpUser(value: String) = setStringPref(KEY_FTP_USER, value)

    val ftpPassword: String
        get() = stringPref(KEY_FTP_PASSWORD)

    fun setFtpPassword(value: String) = setStringPref(KEY_FTP_PASSWORD, value)

    /** `seed-ratio`: stop seeding once this ratio is reached. */
    val seedRatio: Double
        get() = prefs.getFloat(KEY_SEED_RATIO, 1.0f).toDouble().coerceIn(0.0, 100.0)

    fun setSeedRatio(value: Double) {
        prefs.edit().putFloat(KEY_SEED_RATIO, value.toFloat().coerceIn(0f, 100f)).apply()
    }

    /** `bt-max-peers`. */
    val btMaxPeers: Int
        get() = intPref(KEY_BT_MAX_PEERS, 55, 0, 1000)

    fun setBtMaxPeers(value: Int) = setIntPref(KEY_BT_MAX_PEERS, value, 0, 1000)

    /** `listen-port` for BitTorrent; 0 disables listening. */
    val btListenPort: Int
        get() = intPref(KEY_BT_LISTEN_PORT, 6881, 0, 65535)

    fun setBtListenPort(value: Int) = setIntPref(KEY_BT_LISTEN_PORT, value, 0, 65535)

    val btRemoveUnselectedFile: Boolean
        get() = boolPref(KEY_BT_REMOVE_UNSELECTED, false)

    fun setBtRemoveUnselectedFile(value: Boolean) = setBoolPref(KEY_BT_REMOVE_UNSELECTED, value)

    /**
     * The full aria2 option set for a start; [dir], [sessionFile] and [caCertificate] come from the caller.
     */
    fun options(
        dir: String,
        sessionFile: String,
        caCertificate: String?,
    ): Aria2Options =
        Aria2Options(
            dir = dir,
            rpcPort = rpcPort,
            rpcSecret = rpcSecret,
            sessionFile = sessionFile,
            inputFile = sessionFile,
            caCertificate = caCertificate,
            rpcListenAll = rpcListenAll,
            sameFilePolicy = sameFilePolicy,
            maxConcurrentDownloads = if (sequentialQueue) 1 else maxConcurrentDownloads,
            split = split,
            maxConnectionPerServer = maxConnectionPerServer,
            minSplitSizeMb = minSplitSizeMb,
            maxDownloadLimitKb = maxDownloadLimitKb,
            maxUploadLimitKb = maxUploadLimitKb,
            maxTries = maxTries,
            retryWaitSeconds = retryWaitSeconds,
            connectTimeoutSeconds = connectTimeoutSeconds,
            timeoutSeconds = timeoutSeconds,
            lowestSpeedLimitKb = lowestSpeedLimitKb,
            disableIpv6 = disableIpv6,
            conditionalGet = conditionalGet,
            remoteTime = remoteTime,
            acceptGzip = acceptGzip,
            checkCertificate = checkCertificate,
            proxy = proxy,
            noProxy = noProxy,
            httpProxy = httpProxy,
            httpsProxy = httpsProxy,
            ftpProxy = ftpProxy,
            userAgent = userAgent,
            referer = referer,
            cookie = cookie,
            headers = headers,
            httpUser = httpUser,
            httpPassword = httpPassword,
            ftpUser = ftpUser,
            ftpPassword = ftpPassword,
            seedTimeMinutes = seedTimeMinutes,
            seedRatio = seedRatio,
            trackers = trackers,
            btMaxPeers = btMaxPeers,
            btListenPort = btListenPort,
            btRemoveUnselectedFile = btRemoveUnselectedFile,
        )

    private fun intPref(
        key: String,
        default: Int,
        min: Int,
        max: Int,
    ): Int = prefs.getInt(key, default).coerceIn(min, max)

    private fun setIntPref(
        key: String,
        value: Int,
        min: Int,
        max: Int,
    ) {
        prefs.edit().putInt(key, value.coerceIn(min, max)).apply()
    }

    private fun boolPref(
        key: String,
        default: Boolean,
    ): Boolean = prefs.getBoolean(key, default)

    private fun setBoolPref(
        key: String,
        value: Boolean,
    ) {
        prefs.edit().putBoolean(key, value).apply()
    }

    private fun stringPref(key: String): String = prefs.getString(key, "").orEmpty()

    private fun setStringPref(
        key: String,
        value: String,
    ) {
        prefs.edit().putString(key, value.trim()).apply()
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
        const val KEY_RPC_LISTEN_ALL = "rpc_listen_all"
        const val KEY_SAME_FILE_POLICY = "same_file_policy"
        const val KEY_DOWNLOAD_DIR = "download_dir"
        const val KEY_SEQUENTIAL_QUEUE = "sequential_queue"
        const val KEY_SPLIT = "split"
        const val KEY_MAX_CONNECTION_PER_SERVER = "max_connection_per_server"
        const val KEY_MIN_SPLIT_SIZE = "min_split_size_mb"
        const val KEY_MAX_UPLOAD_LIMIT = "max_upload_limit_kb"
        const val KEY_MAX_TRIES = "max_tries"
        const val KEY_RETRY_WAIT = "retry_wait_seconds"
        const val KEY_CONNECT_TIMEOUT = "connect_timeout_seconds"
        const val KEY_TIMEOUT = "timeout_seconds"
        const val KEY_LOWEST_SPEED_LIMIT = "lowest_speed_limit_kb"
        const val KEY_DISABLE_IPV6 = "disable_ipv6"
        const val KEY_CONDITIONAL_GET = "conditional_get"
        const val KEY_REMOTE_TIME = "remote_time"
        const val KEY_ACCEPT_GZIP = "http_accept_gzip"
        const val KEY_CHECK_CERTIFICATE = "check_certificate"
        const val KEY_NO_PROXY = "no_proxy"
        const val KEY_HTTP_PROXY = "http_proxy"
        const val KEY_HTTPS_PROXY = "https_proxy"
        const val KEY_FTP_PROXY = "ftp_proxy"
        const val KEY_HEADERS = "extra_headers"
        const val KEY_HTTP_USER = "http_user"
        const val KEY_HTTP_PASSWORD = "http_password"
        const val KEY_FTP_USER = "ftp_user"
        const val KEY_FTP_PASSWORD = "ftp_password"
        const val KEY_SEED_RATIO = "seed_ratio"
        const val KEY_BT_MAX_PEERS = "bt_max_peers"
        const val KEY_BT_LISTEN_PORT = "bt_listen_port"
        const val KEY_BT_REMOVE_UNSELECTED = "bt_remove_unselected_file"
        const val MAX_CONNECTIONS_LIMIT = 16
        const val DEFAULT_MAX_CONCURRENT = 3
        const val MAX_CONCURRENT_LIMIT = 10
    }
}
