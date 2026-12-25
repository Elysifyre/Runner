package com.elysifyre.runner.data.net

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

/** What a `HEAD` request tells about a link before the download starts. */
data class ProbeResult(
    val fileName: String?,
    val sizeBytes: Long?,
    val resumable: Boolean,
    val contentType: String?,
)

/**
 * Probes a link with `HEAD` before it is added: file name, size and whether the server honours
 * Range requests (so aria2 can resume it). Blocking — call it off the main thread.
 */
object LinkProbe {
    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

    /** Runs a `HEAD` request; null when the link cannot be reached or answers a non-2xx status. */
    fun probe(url: String): ProbeResult? =
        runCatching {
            val builder = Request.Builder().url(url)
            val request = builder.head().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val disposition = response.header("Content-Disposition").orEmpty()
                val name =
                    fileNameFrom(disposition)
                        ?: response.request.url.pathSegments
                            .lastOrNull()
                            ?.takeIf { it.isNotBlank() }
                val contentLength = response.header("Content-Length")
                ProbeResult(
                    fileName = name,
                    sizeBytes =
                        contentLength
                            ?.toLongOrNull()
                            ?.takeIf { it > 0 },
                    resumable = response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true,
                    contentType = response.header("Content-Type"),
                )
            }
        }.onFailure { Log.w(TAG, "HEAD failed for $url", it) }
            .getOrNull()

    /** Extracts the file name from a `Content-Disposition` header (RFC 5987 `filename*` or plain). */
    fun fileNameFrom(disposition: String): String? {
        val extended = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE).find(disposition)
        if (extended != null) {
            return runCatching { URLDecoder.decode(extended.groupValues[1], "UTF-8") }.getOrNull()
        }
        val plain = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(disposition)
        val value = plain?.groupValues?.get(1)
        return value?.trim()?.takeIf { it.isNotEmpty() }
    }

    private const val TAG = "LinkProbe"
}
