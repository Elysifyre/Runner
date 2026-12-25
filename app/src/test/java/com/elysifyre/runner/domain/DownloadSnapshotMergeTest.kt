package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadSnapshotMergeTest {
    private fun task(
        gid: String,
        status: DownloadStatus,
    ) = DownloadTask(
        gid = gid,
        name = "$gid.bin",
        status = status,
        totalLength = 100,
        completedLength = 0,
        downloadSpeed = 0,
        uploadSpeed = 0,
        dir = "/tmp",
        uri = "https://example.com/$gid",
    )

    @Test
    fun aTaskThatChangedStateMidPollStaysInOneSection() {
        // tellActive saw it running, tellStopped saw it fail: same gid twice in one poll.
        val snapshot =
            DownloadSnapshot.merge(
                active = listOf(task("a", DownloadStatus.Active)),
                waiting = emptyList(),
                stopped = listOf(task("a", DownloadStatus.Error)),
            )
        assertEquals(listOf("a"), snapshot.active.map { it.gid })
        assertEquals(emptyList<String>(), snapshot.stopped.map { it.gid })
        assertEquals(emptyList<String>(), snapshot.failed.map { it.gid })
    }

    @Test
    fun activeWinsOverWaitingAndWaitingOverStopped() {
        val snapshot =
            DownloadSnapshot.merge(
                active = listOf(task("a", DownloadStatus.Active)),
                waiting = listOf(task("a", DownloadStatus.Waiting), task("b", DownloadStatus.Waiting)),
                stopped =
                    listOf(
                        task("a", DownloadStatus.Complete),
                        task("b", DownloadStatus.Complete),
                        task("c", DownloadStatus.Complete),
                    ),
            )
        assertEquals(listOf("a"), snapshot.active.map { it.gid })
        assertEquals(listOf("b"), snapshot.waiting.map { it.gid })
        assertEquals(listOf("c"), snapshot.stopped.map { it.gid })
    }

    @Test
    fun theTotalsAreCarriedThrough() {
        val snapshot =
            DownloadSnapshot.merge(
                active = emptyList(),
                waiting = emptyList(),
                stopped = emptyList(),
                globalDownloadSpeed = 1234L,
                globalUploadSpeed = 56L,
            )
        assertEquals(1234L, snapshot.globalDownloadSpeed)
        assertEquals(56L, snapshot.globalUploadSpeed)
        assertEquals(true, snapshot.isEmpty)
    }
}
