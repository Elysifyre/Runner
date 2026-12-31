package com.elysifyre.runner.domain

/**
 * The link shapes Runner hands to aria2's `addUri`: direct downloads and magnet links.
 */
object Links {
    private val SUPPORTED = listOf("http://", "https://", "ftp://", "sftp://")
    private val WHITESPACE = Regex("\\s+")

    /** True when [text] is a link `aria2.addUri` can take. */
    fun isSupported(text: String): Boolean {
        val lower = text.trim().lowercase()
        return lower.startsWith("magnet:?") || SUPPORTED.any { lower.startsWith(it) }
    }

    /**
     * The first supported link inside [text].
     *
     * Other apps share "look at this: https://…" rather than a bare URL, so the link is
     * picked out of the text; when there is none the trimmed text is returned so the user
     * still sees what was shared.
     */
    fun firstLink(text: String): String {
        val trimmed = text.trim()
        return trimmed.split(WHITESPACE).firstOrNull { isSupported(it) } ?: trimmed
    }

    /**
     * Every supported link in [text], in the order they appear and without duplicates.
     *
     * The add dialog takes several links at once (one per line, or separated by blanks), so a
     * pasted list becomes one `addUri` per link — aria2 treats several URIs in *one* call as
     * mirrors of the same file, which is not what a list of links means.
     */
    fun parseAll(text: String): List<String> =
        text.split(WHITESPACE).filter { it.isNotEmpty() && isSupported(it) }.distinct()

    /**
     * The link inside a raw `href` value from a web page, or null.
     *
     * Pages write links as `//host/path`, `/path`, `?query` or absolute URLs; only the absolute
     * ones with a scheme Runner can hand to aria2 are useful here, so relative links are skipped
     * rather than guessed at.
     */
    fun fromHref(href: String): String? {
        val value = href.trim()
        if (value.isEmpty()) return null
        val lower = value.lowercase()
        val absolute = SUPPORTED.any { lower.startsWith(it) } || lower.startsWith("magnet:?")
        if (absolute) return value
        // protocol-relative (`//host/path`) becomes https; anything else stays relative
        if (value.startsWith("//")) {
            val https = "https:$value"
            return if (isSupported(https)) https else null
        }
        return null
    }
}
