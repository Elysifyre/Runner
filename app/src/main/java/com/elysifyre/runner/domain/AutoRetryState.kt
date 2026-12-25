package com.elysifyre.runner.domain

/**
 * Bookkeeping for automatic retries of failed downloads (docs/PLAN.md §9.3 decision 20).
 *
 * Keyed by URI because a retry re-adds the download and gets a fresh gid. Up to [MAX_ATTEMPTS]
 * tries are allowed, spaced by [delayMs]; only network failures are retried — anything else
 * (404, checksum, disk) would fail the same way again and is left for the user.
 */
class AutoRetryState {
    private val attempts = mutableMapOf<String, Int>()
    private val nextAt = mutableMapOf<String, Long>()

    /** The failed task that should be retried now, or null when nothing is due. */
    fun due(
        failed: List<DownloadTask>,
        nowMs: Long,
    ): DownloadTask? =
        failed.firstOrNull { task ->
            task.uri.isNotBlank() &&
                DownloadErrors.kindOf(task.errorCode, task.errorMessage) == DownloadErrorKind.Network &&
                (attempts[task.uri] ?: 0) < MAX_ATTEMPTS &&
                (nextAt[task.uri] ?: 0L) <= nowMs
        }

    /** Records that [task] is being retried at [nowMs]; the next try waits [delayMs]. */
    fun recordRetry(
        task: DownloadTask,
        nowMs: Long,
    ) {
        val made = (attempts[task.uri] ?: 0) + 1
        attempts[task.uri] = made
        nextAt[task.uri] = nowMs + delayMs(made - 1)
    }

    /** How many retries [uri] has used so far. */
    fun attemptsFor(uri: String): Int = attempts[uri] ?: 0

    /** Forgets [uri] — a download that finished starts from zero if it fails another time. */
    fun clear(uri: String) {
        attempts.remove(uri)
        nextAt.remove(uri)
    }

    companion object {
        /** How many automatic retries a failed download gets. */
        const val MAX_ATTEMPTS = 3

        /** Wait before attempt n (0-based): 5 s, 15 s, 60 s. */
        fun delayMs(attempt: Int): Long = BACKOFF_MS.getOrElse(attempt) { BACKOFF_MS.last() }

        private val BACKOFF_MS = listOf(5_000L, 15_000L, 60_000L)
    }
}
