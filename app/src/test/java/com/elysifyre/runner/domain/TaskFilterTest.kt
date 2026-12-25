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

    private fun withStatus(
        gid: String,
        name: String,
        status: DownloadStatus,
        size: Long = 0,
    ) = DownloadTask(
        gid = gid,
        name = name,
        status = status,
        totalLength = size,
        completedLength = 0,
        downloadSpeed = 0,
        uploadSpeed = 0,
        dir = "/tmp",
        uri = "https://example.com/$name",
    )

    private val mixed =
        listOf(
            withStatus("a", "zeta.bin", DownloadStatus.Active, size = 10),
            withStatus("b", "alpha.bin", DownloadStatus.Waiting, size = 300),
            withStatus("c", "mid.bin", DownloadStatus.Paused, size = 20),
            withStatus("d", "err.bin", DownloadStatus.Error, size = 5),
            withStatus("e", "done.bin", DownloadStatus.Complete, size = 100),
        )

    @Test
    fun statusFilterKeepsOnlyThatGroup() {
        assertEquals(5, TaskFilter.byStatus(mixed, StatusFilter.All).size)
        assertEquals(listOf("a", "b", "c"), TaskFilter.byStatus(mixed, StatusFilter.Running).map { it.gid })
        assertEquals(listOf("e"), TaskFilter.byStatus(mixed, StatusFilter.Completed).map { it.gid })
        assertEquals(listOf("d"), TaskFilter.byStatus(mixed, StatusFilter.Failed).map { it.gid })
    }

    @Test
    fun sortByNameAndSize() {
        assertEquals(listOf("b", "e", "d", "c", "a"), TaskFilter.sorted(mixed, SortOrder.Name) { 0L }.map { it.gid })
        assertEquals(listOf("b", "e", "c", "a", "d"), TaskFilter.sorted(mixed, SortOrder.Size) { 0L }.map { it.gid })
    }

    @Test
    fun sortByAddedTimeNewestFirstAndUnknownLast() {
        val times = mapOf("a" to 100L, "b" to 300L, "c" to 0L, "d" to 0L, "e" to 200L)
        val order = TaskFilter.sorted(mixed, SortOrder.Added) { times[it.gid] ?: 0L }.map { it.gid }
        assertEquals(listOf("b", "e", "a"), order.take(3))
        assertEquals(setOf("c", "d"), order.drop(3).toSet())
    }

    @Test
    fun sortByStatusFollowsAria2Order() {
        val order = TaskFilter.sorted(mixed, SortOrder.Status) { 0L }.map { it.gid }
        assertEquals(listOf("a", "b", "c", "d", "e"), order)
    }
}
