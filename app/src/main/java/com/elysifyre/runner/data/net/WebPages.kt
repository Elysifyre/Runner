package com.elysifyre.runner.data.net

import android.util.Log
import com.elysifyre.runner.domain.WebLinks
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Fetches a web page and pulls out the links on it (docs/PLAN.md 12.8 "网页链接探测（JSoup）").
 *
 * Blocking — call it off the main thread. The HTML parsing is [WebLinks] (pure, unit-tested);
 * this class is only the HTTP side: a plain GET with a browser-ish Accept header and a size cap.
 */
object WebPages {
    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

    /** Enough of a page to list its links; a video or a giant archive is not a link page. */
    private const val MAX_BYTES: Long = 2L * 1024 * 1024

    /**
     * Downloads [url] and returns the links on the page, or null when the page cannot be
     * fetched (network error, non-2xx status, not HTML).
     */
    fun fetchLinks(url: String): List<String>? =
        runCatching {
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val type = response.header("Content-Type").orEmpty()
                if (type.isNotEmpty() && !type.contains("html", ignoreCase = true)) return@use null
                val body = response.body ?: return@use null
                val bytes = body.byteStream().use { it.readNBytes(MAX_BYTES.toInt()) }
                WebLinks.extract(String(bytes, Charsets.UTF_8), response.request.url.toString())
            }
        }.onFailure { Log.w(TAG, "could not fetch $url", it) }
            .getOrNull()

    private const val TAG = "WebPages"
}
