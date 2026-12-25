package com.elysifyre.runner.domain

/**
 * Checks a proxy the way aria2 reads `--all-proxy`.
 *
 * aria2's format is `[http://][USER:PASSWORD@]HOST[:PORT]` — it speaks HTTP proxies only. A
 * `socks5://…` value makes aria2 exit at startup with "unrecognized proxy format", which takes
 * the whole engine down, so the value is checked before it ever reaches aria2.conf.
 */
object ProxyUrl {
    private const val SCHEME = "http://"

    /** True when [text] is empty (no proxy) or an aria2-style HTTP proxy. */
    fun isValid(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        val rest =
            if (trimmed.startsWith(SCHEME, ignoreCase = true)) {
                trimmed.substring(SCHEME.length)
            } else {
                trimmed
            }
        if (rest.isEmpty()) return false
        // No other scheme, no path, no spaces: what is left is [USER:PASSWORD@]HOST[:PORT].
        if (rest.contains('/') || rest.contains("://")) return false
        return rest.none { it.isWhitespace() }
    }
}
