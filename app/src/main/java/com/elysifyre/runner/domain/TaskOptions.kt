package com.elysifyre.runner.domain

/**
 * Options that apply to one download only — aria2's `addUri` / `addTorrent` options map.
 *
 * Every field is optional: an empty value leaves aria2's default (or the global setting) in
 * charge. aria2's RPC takes the options as a JSON object, so keys are unique: a task can carry
 * **one** extra `header` line (the global settings page supports several, see `Aria2Options`).
 */
data class TaskOptions(
    /** Save directory for this download; empty keeps the global one. Must be a real path. */
    val dir: String = "",
    /** File name (`out`); empty lets aria2 derive it from the URI / Content-Disposition. */
    val out: String = "",
    /** `split`: connections this download may open. */
    val split: Int? = null,
    /** `max-connection-per-server`. */
    val maxConnectionPerServer: Int? = null,
    /** `all-proxy`; empty uses the global proxy. */
    val proxy: String = "",
    val userAgent: String = "",
    val referer: String = "",
    /** Sent as `header=Cookie: …`; takes precedence over [header]. */
    val cookie: String = "",
    /** One extra `Name: value` header line; ignored when [cookie] is set. */
    val header: String = "",
    val httpUser: String = "",
    val httpPassword: String = "",
    /** `checksum` in aria2's `algo=hex` form, e.g. `sha-256=ab12…`; empty skips the check. */
    val checksum: String = "",
    /** Add the download paused (`pause=true`) — used by "retry later". */
    val paused: Boolean = false,
    /**
     * `select-file` — the torrent files to download, as aria2's 1-based ranges (`"1,3-5"`).
     * Empty downloads every file. Only valid once aria2 knows the torrent's file list.
     */
    val selectFile: String = "",
) {
    /** True when nothing is set — [toAria2Options] then returns an empty map. */
    val isEmpty: Boolean
        get() = toAria2Options().isEmpty()

    /** The options map passed to `aria2.addUri` / `aria2.addTorrent`; blank values are dropped. */
    fun toAria2Options(): Map<String, String> =
        buildMap {
            if (dir.isNotBlank()) put("dir", dir.trim())
            if (out.isNotBlank()) put("out", out.trim())
            split?.let { put("split", it.toString()) }
            maxConnectionPerServer?.let { put("max-connection-per-server", it.toString()) }
            if (proxy.isNotBlank()) put("all-proxy", proxy.trim())
            if (userAgent.isNotBlank()) put("user-agent", userAgent.trim())
            if (referer.isNotBlank()) put("referer", referer.trim())
            when {
                cookie.isNotBlank() -> put("header", "Cookie: ${cookie.trim()}")
                header.isNotBlank() -> put("header", header.trim())
            }
            if (httpUser.isNotBlank()) put("http-user", httpUser.trim())
            if (httpPassword.isNotBlank()) put("http-passwd", httpPassword)
            if (checksum.isNotBlank()) put("checksum", checksum.trim())
            if (paused) put("pause", "true")
            if (selectFile.isNotBlank()) put("select-file", selectFile.trim())
        }
}

/** Validates aria2's `checksum` option (`sha-256=<64 hex>` or `md5=<32 hex>`). */
object Checksums {
    private val SHA256 = Regex("^sha-256=[0-9a-fA-F]{64}$")
    private val MD5 = Regex("^md5=[0-9a-fA-F]{32}$")

    /** True when [value] is a well-formed checksum; an empty value means "no check" and is not valid here. */
    fun isValid(value: String): Boolean {
        val trimmed = value.trim()
        return SHA256.matches(trimmed) || MD5.matches(trimmed)
    }

    /** True when [value] is empty (no check) or a well-formed checksum. */
    fun isValidOrEmpty(value: String): Boolean = value.isBlank() || isValid(value)

    /** Builds the `algo=hex` value from a pasted hash: a 64-hex string is sha-256, a 32-hex one is md5. */
    fun fromHash(
        hash: String,
        algorithm: String,
    ): String = "$algorithm=${hash.trim().lowercase()}"

    /**
     * Accepts what a user is likely to paste — a bare hex hash (64 chars = sha-256, 32 = md5) or a
     * full `algo=hex` value — and returns aria2's form, or "" when the input is blank or unusable.
     */
    fun normalize(input: String): String {
        val value = input.trim()
        if (value.isEmpty()) return ""
        if (value.contains('=')) return if (isValid(value)) value.lowercase() else ""
        val lower = value.lowercase()
        return when (lower.length) {
            64 -> "sha-256=$lower"
            32 -> "md5=$lower"
            else -> ""
        }
    }
}
