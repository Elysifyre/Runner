package com.elysifyre.runner.domain

/** What kind of problem stopped a download, so the UI can hint at the cause. */
enum class DownloadErrorKind { Network, NotFound, Storage, Server, BadFile, Unknown }

/**
 * Reads aria2's `errorCode` and says which kind of failure it is.
 *
 * The numbers are the exit/status codes from aria2's manual (1.37.0, "EXIT STATUS"): they are
 * stable across releases, unlike `errorMessage` which is untranslated English prose written for
 * a terminal. Runner still shows aria2's own message — this only adds a hint above it.
 */
object DownloadErrors {
    /** Time-outs, slow connections, connection failures and DNS problems. */
    private val NETWORK = setOf(2, 5, 6, 19)

    /** The server has no such resource (404 and friends). */
    private val NOT_FOUND = setOf(3, 4)

    /** No space, file already exists, rename/open/create/write failures. */
    private val STORAGE = setOf(9, 13, 14, 15, 16, 17, 18)

    /** The server refused or mishandled the request: resume, redirects, auth, overload. */
    private val SERVER = setOf(8, 21, 22, 23, 24, 29)

    /** The downloaded bytes or the description file cannot be used as they are. */
    private val BAD_FILE = setOf(10, 25, 26, 27, 28, 32)

    /**
     * The kind for aria2's `errorCode` string; [DownloadErrorKind.Unknown] when absent or odd.
     *
     * aria2 reports a refused connection as `errorCode=1` ("unknown error"), so [errorMessage]
     * is consulted as a fallback: a message that names a connection problem is a network error
     * even when the code says nothing.
     */
    fun kindOf(
        errorCode: String?,
        errorMessage: String? = null,
    ): DownloadErrorKind {
        val byCode = kindOfCode(errorCode)
        if (byCode != DownloadErrorKind.Unknown) return byCode
        val message = errorMessage.orEmpty()
        if (NETWORK_HINTS.any { message.contains(it, ignoreCase = true) }) return DownloadErrorKind.Network
        return DownloadErrorKind.Unknown
    }

    /** The kind for the code alone. */
    private fun kindOfCode(errorCode: String?): DownloadErrorKind {
        val code = errorCode?.trim()?.toIntOrNull() ?: return DownloadErrorKind.Unknown
        return when (code) {
            in NETWORK -> DownloadErrorKind.Network
            in NOT_FOUND -> DownloadErrorKind.NotFound
            in STORAGE -> DownloadErrorKind.Storage
            in SERVER -> DownloadErrorKind.Server
            in BAD_FILE -> DownloadErrorKind.BadFile
            else -> DownloadErrorKind.Unknown
        }
    }

    /** Phrases aria2 uses when the connection itself failed (errorCode=1 cases included). */
    private val NETWORK_HINTS = listOf("establish connection", "connection refused", "name resolution", "timed out")
}
