package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class AutoRetryStateTest {
    private fun failed(
        gid: String,
        uri: String,
        errorCode: String,
    ) = DownloadTask(
        gid = gid,
        name = "file.bin",
        status = DownloadStatus.Error,
        totalLength = 0L,
        completedLength = 0L,
        downloadSpeed = 0L,
        uploadSpeed = 0L,
        dir = "/tmp",
        uri = uri,
        errorCode = errorCode,
    )

    @Test
    fun networkFailureIsRetriedAfterTheFirstWait() {
        val state = AutoRetryState()
        val task = failed("g1", "https://example.com/a.bin", errorCode = "6") // DNS problem
        assertSame(task, state.due(listOf(task), nowMs = 0L))
        state.recordRetry(task, nowMs = 0L)
        assertEquals(1, state.attemptsFor(task.uri))
        assertNull("the next try must wait", state.due(listOf(task), nowMs = 1_000L))
        assertEquals(AutoRetryState.delayMs(0), 5_000L)
        assertSame(task, state.due(listOf(task), nowMs = 5_000L))
    }

    @Test
    fun otherFailuresAreLeftForTheUser() {
        val state = AutoRetryState()
        val notFound = failed("g2", "https://example.com/b.bin", errorCode = "3")
        val storage = failed("g3", "https://example.com/c.bin", errorCode = "9")
        assertNull(state.due(listOf(notFound, storage), nowMs = 0L))
    }

    @Test
    fun givesUpAfterThreeAttempts() {
        val state = AutoRetryState()
        val task = failed("g4", "https://example.com/d.bin", errorCode = "2")
        var now = 0L
        repeat(AutoRetryState.MAX_ATTEMPTS) { attempt ->
            assertSame(task, state.due(listOf(task), nowMs = now))
            state.recordRetry(task, nowMs = now)
            now += AutoRetryState.delayMs(attempt)
        }
        assertNull(state.due(listOf(task), nowMs = now + 1_000_000L))
        assertEquals(3, state.attemptsFor(task.uri))
    }

    @Test
    fun refusedConnectionReportedAsUnknownErrorIsStillRetried() {
        val state = AutoRetryState()
        val task =
            failed("g6", "https://example.com/f.bin", errorCode = "1").copy(
                errorMessage = "Failed to establish connection, cause: Connection refused",
            )
        assertSame(task, state.due(listOf(task), nowMs = 0L))
    }

    @Test
    fun clearResetsTheCounter() {
        val state = AutoRetryState()
        val task = failed("g5", "https://example.com/e.bin", errorCode = "2")
        state.recordRetry(task, nowMs = 0L)
        state.clear(task.uri)
        assertEquals(0, state.attemptsFor(task.uri))
    }
}
