package com.elysifyre.runner.data.aria2

import com.elysifyre.runner.domain.SameFilePolicy

/**
 * Settings that become aria2.conf lines and command-line flags.
 *
 * Everything aria2 needs is written to a conf file rather than passed as loose
 * flags: it is easier to inspect, export and debug (docs/PLAN.md §4 rule 9).
 */
data class Aria2Options(
    /** Absolute directory aria2 writes into. Must be a real path (never content://). */
    val dir: String,
    val rpcPort: Int,
    val rpcSecret: String,
    val sessionFile: String,
    val inputFile: String,
    /** PEM CA bundle for HTTPS. Without it aria2 fails with "unable to get local issuer certificate". */
    val caCertificate: String? = null,
    /** Listen on all interfaces instead of 127.0.0.1 only (off by default, PLAN §9.1 decision 3). */
    val rpcListenAll: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val split: Int = 5,
    val maxConnectionPerServer: Int = 1,
    val minSplitSizeMb: Int = 1,
    /** 0 means unlimited. */
    val maxDownloadLimitKb: Int = 0,
    /** 0 means unlimited. */
    val maxUploadLimitKb: Int = 0,
    /** 0 means unlimited. */
    val maxTries: Int = 5,
    val retryWaitSeconds: Int = 0,
    val connectTimeoutSeconds: Int = 60,
    val timeoutSeconds: Int = 60,
    /** Abort a download that stays below this many KB/s; 0 disables the check. */
    val lowestSpeedLimitKb: Int = 0,
    val disableIpv6: Boolean = false,
    val conditionalGet: Boolean = false,
    val remoteTime: Boolean = false,
    val acceptGzip: Boolean = false,
    /** Keep aria2's certificate check on unless the user explicitly turns it off. */
    val checkCertificate: Boolean = true,
    val sameFilePolicy: SameFilePolicy = SameFilePolicy.Rename,
    /** `all-proxy` URL; empty connects directly. */
    val proxy: String = "",
    /** Hosts that bypass the proxy (`no-proxy`), comma separated. */
    val noProxy: String = "",
    /** Per-scheme proxies; empty falls back to [proxy]. */
    val httpProxy: String = "",
    val httpsProxy: String = "",
    val ftpProxy: String = "",
    /** `user-agent`; empty keeps aria2's own. */
    val userAgent: String = "",
    /** `referer` header; empty sends none. */
    val referer: String = "",
    /** Value of the `Cookie:` header; empty sends none. */
    val cookie: String = "",
    /** Extra `header=` lines, each a full `Name: value` line. */
    val headers: List<String> = emptyList(),
    /** HTTP / FTP credentials; empty sends none. */
    val httpUser: String = "",
    val httpPassword: String = "",
    val ftpUser: String = "",
    val ftpPassword: String = "",
    /** `seed-time` in minutes: 0 ends seeding as soon as the data is complete. */
    val seedTimeMinutes: Int = 0,
    /** `seed-ratio`: stop seeding once this ratio is reached. */
    val seedRatio: Double = 1.0,
    /** `bt-tracker`: comma separated tracker URLs; empty keeps aria2's defaults. */
    val trackers: String = "",
    val btMaxPeers: Int = 55,
    /** TCP listen port for BitTorrent; 0 disables listening. */
    val btListenPort: Int = 6881,
    val btRemoveUnselectedFile: Boolean = false,
) {
    /** Lines written to aria2.conf (one `key=value` per line). */
    fun toConfLines(): List<String> =
        buildList {
            add("dir=$dir")
            add("enable-rpc=true")
            add("rpc-listen-all=$rpcListenAll")
            add("rpc-listen-port=$rpcPort")
            add("rpc-secret=$rpcSecret")
            add("rpc-allow-origin-all=true")
            add("save-session=$sessionFile")
            add("input-file=$inputFile")
            add("save-session-interval=30")
            add("max-concurrent-downloads=$maxConcurrentDownloads")
            add("split=$split")
            add("max-connection-per-server=$maxConnectionPerServer")
            add("min-split-size=${minSplitSizeMb}M")
            add("max-tries=$maxTries")
            add("retry-wait=$retryWaitSeconds")
            add("connect-timeout=$connectTimeoutSeconds")
            add("timeout=$timeoutSeconds")
            add("disable-ipv6=$disableIpv6")
            add("conditional-get=$conditionalGet")
            add("remote-time=$remoteTime")
            add("http-accept-gzip=$acceptGzip")
            add("check-certificate=$checkCertificate")
            add("file-allocation=none")
            add("auto-file-renaming=${sameFilePolicy.autoFileRenaming}")
            add("allow-overwrite=${sameFilePolicy.allowOverwrite}")
            add("continue=true")
            add("follow-torrent=false")
            add("follow-metalink=false")
            // A magnet / .torrent download keeps *seeding* after the data is complete, and
            // aria2 reports it as "active" until seeding stops — it would never reach
            // "complete". seed-time=0 (the default here) ends seeding as soon as the download
            // finishes; a longer time keeps the task seeding for that many minutes.
            add("seed-time=$seedTimeMinutes")
            add("seed-ratio=$seedRatio")
            add("bt-max-peers=$btMaxPeers")
            add("listen-port=$btListenPort")
            add("bt-remove-unselected-file=$btRemoveUnselectedFile")
            if (proxy.isNotBlank()) add("all-proxy=$proxy")
            if (noProxy.isNotBlank()) add("no-proxy=$noProxy")
            if (httpProxy.isNotBlank()) add("http-proxy=$httpProxy")
            if (httpsProxy.isNotBlank()) add("https-proxy=$httpsProxy")
            if (ftpProxy.isNotBlank()) add("ftp-proxy=$ftpProxy")
            if (userAgent.isNotBlank()) add("user-agent=$userAgent")
            if (referer.isNotBlank()) add("referer=$referer")
            if (cookie.isNotBlank()) add("header=Cookie: $cookie")
            headers.filter { it.isNotBlank() }.forEach { add("header=$it") }
            if (httpUser.isNotBlank()) add("http-user=$httpUser")
            if (httpPassword.isNotBlank()) add("http-passwd=$httpPassword")
            if (ftpUser.isNotBlank()) add("ftp-user=$ftpUser")
            if (ftpPassword.isNotBlank()) add("ftp-passwd=$ftpPassword")
            if (trackers.isNotBlank()) add("bt-tracker=$trackers")
            add("quiet=false")
            add("log-level=notice")
            if (!caCertificate.isNullOrEmpty()) add("ca-certificate=$caCertificate")
            if (maxDownloadLimitKb > 0) add("max-overall-download-limit=${maxDownloadLimitKb}K")
            if (maxUploadLimitKb > 0) add("max-overall-upload-limit=${maxUploadLimitKb}K")
            if (lowestSpeedLimitKb > 0) add("lowest-speed-limit=${lowestSpeedLimitKb}K")
        }

    fun toConfText(): String = toConfLines().joinToString(separator = "\n", postfix = "\n")
}
