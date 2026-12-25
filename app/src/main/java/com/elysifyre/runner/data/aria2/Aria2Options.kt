package com.elysifyre.runner.data.aria2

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
    val maxConcurrentDownloads: Int = 3,
    val split: Int = 5,
    val minSplitSizeMb: Int = 1,
    /** 0 means unlimited. */
    val maxDownloadLimitKb: Int = 0,
    val autoFileRenaming: Boolean = true,
    val allowOverwrite: Boolean = false,
    /** `all-proxy` URL; empty connects directly. */
    val proxy: String = "",
    /** `user-agent`; empty keeps aria2's own. */
    val userAgent: String = "",
    /** `referer` header; empty sends none. */
    val referer: String = "",
    /** Value of the `Cookie:` header; empty sends none. */
    val cookie: String = "",
    /** `seed-time` in minutes: 0 ends seeding as soon as the data is complete. */
    val seedTimeMinutes: Int = 0,
    /** `bt-tracker`: comma separated tracker URLs; empty keeps aria2's defaults. */
    val trackers: String = "",
) {
    /** Lines written to aria2.conf (one `key=value` per line). */
    fun toConfLines(): List<String> =
        buildList {
            add("dir=$dir")
            add("enable-rpc=true")
            add("rpc-listen-all=false")
            add("rpc-listen-port=$rpcPort")
            add("rpc-secret=$rpcSecret")
            add("rpc-allow-origin-all=true")
            add("save-session=$sessionFile")
            add("input-file=$inputFile")
            add("save-session-interval=30")
            add("max-concurrent-downloads=$maxConcurrentDownloads")
            add("split=$split")
            add("min-split-size=${minSplitSizeMb}M")
            add("file-allocation=none")
            add("auto-file-renaming=$autoFileRenaming")
            add("allow-overwrite=$allowOverwrite")
            add("continue=true")
            add("follow-torrent=false")
            add("follow-metalink=false")
            // A magnet / .torrent download keeps *seeding* after the data is complete, and
            // aria2 reports it as "active" until seeding stops — it would never reach
            // "complete". seed-time=0 (the default here) ends seeding as soon as the download
            // finishes; a longer time keeps the task seeding for that many minutes.
            add("seed-time=$seedTimeMinutes")
            if (proxy.isNotBlank()) add("all-proxy=$proxy")
            if (userAgent.isNotBlank()) add("user-agent=$userAgent")
            if (referer.isNotBlank()) add("referer=$referer")
            if (cookie.isNotBlank()) add("header=Cookie: $cookie")
            if (trackers.isNotBlank()) add("bt-tracker=$trackers")
            add("quiet=false")
            add("log-level=notice")
            if (!caCertificate.isNullOrEmpty()) add("ca-certificate=$caCertificate")
            if (maxDownloadLimitKb > 0) add("max-overall-download-limit=${maxDownloadLimitKb}K")
        }

    fun toConfText(): String = toConfLines().joinToString(separator = "\n", postfix = "\n")
}
