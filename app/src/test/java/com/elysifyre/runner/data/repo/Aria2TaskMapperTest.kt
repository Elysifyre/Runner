package com.elysifyre.runner.data.repo

import com.elysifyre.runner.domain.DownloadStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locks down which aria2 fields become the task's name, URI and state. */
class Aria2TaskMapperTest {
    private fun map(json: String) = Aria2TaskMapper.map(Json.parseToJsonElement(json).jsonObject)

    @Test
    fun nameAndUriComeFromTheFirstFile() {
        val task =
            map(
                """
                {"gid":"a1","status":"active","totalLength":"100","completedLength":"40",
                 "downloadSpeed":"10","connections":"5",
                 "files":[{"path":"/d/Download/README.md","uris":[{"uri":"https://example.com/README.md"}]}]}
                """.trimIndent(),
            )
        assertEquals("README.md", task.name)
        assertEquals("https://example.com/README.md", task.uri)
        assertEquals(DownloadStatus.Active, task.status)
        assertEquals(5, task.numConnections)
        assertFalse(task.isTorrent)
    }

    @Test
    fun aTaskWithoutAFilePathFallsBackToTheUriSegment() {
        // A paused download restored from the session has no file yet, and a failed one may
        // have no path at all: the last URI segment is a better label than the GID.
        val restored =
            map(
                """
                {"gid":"b2","status":"paused","files":[{"path":"",
                 "uris":[{"uri":"https://example.com/files/report.pdf"}]}]}
                """.trimIndent(),
            )
        assertEquals("report.pdf", restored.name)

        val failed =
            map(
                """
                {"gid":"b3","status":"error","errorCode":"3","errorMessage":"Resource not found",
                 "files":[{"path":"","uris":[{"uri":"https://example.com/nope"}]}]}
                """.trimIndent(),
            )
        assertEquals("nope", failed.name)
        assertEquals("Resource not found", failed.errorMessage)
        assertEquals("3", failed.errorCode)
    }

    @Test
    fun magnetAndTorrentTasksWithoutAPathKeepTheGid() {
        val magnet =
            map("""{"gid":"c3","status":"active","files":[{"path":"","uris":[{"uri":"magnet:?xt=urn:btih:abc"}]}]}""")
        assertEquals("c3", magnet.name)
        assertEquals("magnet:?xt=urn:btih:abc", magnet.uri)

        val torrent =
            map("""{"gid":"c4","status":"active","bittorrent":{},"files":[{"path":"/d/Download/iso.iso","uris":[]}]}""")
        assertEquals("iso.iso", torrent.name)
        assertTrue(torrent.isTorrent)
        assertEquals("", torrent.uri)
    }
}
