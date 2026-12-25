package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskFilterTest {
    private fun task(
        gid: String,
        name: String,
        uri: String,
    ) = DownloadTask(
        gid = gid,
        name = name,
        status = DownloadStatus.Complete,
        totalLength = 100,
        completedLength = 100,
        downloadSpeed = 0,
        uploadSpeed = 0,
        dir = "/tmp",
        uri = uri,
    )

    private val tasks =
        listOf(
            task("1", "Runner.apk", "https://github.com/Elysifyre/Runner/releases/download/v0.6.0/app-release.apk"),
            task("2", "gh_2.60.0_linux_amd64.tar.gz", "https://github.com/cli/cli/releases/download/v2.60.0/gh.tar.gz"),
            task("3", "NOTICE", "https://raw.githubusercontent.com/Elysifyre/Runner/main/NOTICE"),
        )

    @Test
    fun aBlankQueryKeepsEverything() {
        assertEquals(tasks, TaskFilter.matching(tasks, ""))
        assertEquals(tasks, TaskFilter.matching(tasks, "   "))
    }

    @Test
    fun nameMatchesIgnoreCase() {
        assertEquals(listOf("1"), TaskFilter.matching(tasks, "runner.apk").map { it.gid })
        assertEquals(listOf("2"), TaskFilter.matching(tasks, "GH_2.60").map { it.gid })
    }

    @Test
    fun uriMatchesToo() {
        assertEquals(listOf("3"), TaskFilter.matching(tasks, "raw.githubusercontent").map { it.gid })
        assertEquals(listOf("1", "2"), TaskFilter.matching(tasks, "github.com").map { it.gid })
    }

    @Test
    fun noMatchIsAnEmptyList() {
        assertEquals(emptyList<DownloadTask>(), TaskFilter.matching(tasks, "nothing-like-this"))
    }
}
