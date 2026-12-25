package com.elysifyre.runner.domain

import java.net.URLDecoder

/**
 * The `runner://add?url=…` deep link (docs/PLAN.md §9.4 decision 29).
 *
 * The browser extension opens this link when Runner is not running, so the app comes to the
 * front and the extension can retry over Runner Connect. A deep link only ever fills the add
 * dialog — it cannot start a download on its own.
 */
object RunnerLinks {
    /** The scheme the manifest claims. */
    const val SCHEME = "runner"

    /**
     * The supported links carried by [raw], in order and without duplicates. Empty unless [raw]
     * is `runner://add`. `url` may repeat (each value is percent-decoded); a `text` parameter is
     * searched for links the way shared text is.
     */
    fun addLinks(raw: String?): List<String> {
        val text = raw?.trim().orEmpty()
        val prefix = "$SCHEME://"
        if (!text.startsWith(prefix, ignoreCase = true)) return emptyList()
        val rest = text.substring(prefix.length)
        if (!rest.substringBefore('?').trimEnd('/').equals("add", ignoreCase = true)) return emptyList()
        val query = rest.substringAfter('?', "").substringBefore('#')
        val pairs = query.split('&').filter { it.isNotBlank() }
        val links =
            pairs
                .flatMap { pair ->
                    val value = decode(pair.substringAfter('=', ""))
                    when (pair.substringBefore('=').lowercase()) {
                        "url" -> listOf(value.trim())
                        "text" -> Links.parseAll(value)
                        else -> emptyList()
                    }
                }.filter { Links.isSupported(it) }
        return links.distinct()
    }

    private fun decode(value: String): String = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
