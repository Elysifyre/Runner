package com.elysifyre.runner.data.aria2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Aria2OptionsTest {
    private fun options() =
        Aria2Options(
            dir = "/data/user/0/com.elysifyre.runner/files/downloads",
            rpcPort = 43210,
            rpcSecret = "s3cr3t",
            sessionFile = "/data/user/0/com.elysifyre.runner/files/aria2.session",
            inputFile = "/data/user/0/com.elysifyre.runner/files/aria2.session",
        )

    @Test
    fun rpcNeverListensOnAllInterfaces() {
        val lines = options().toConfLines()
        assertTrue(lines.contains("rpc-listen-all=false"))
    }

    @Test
    fun rpcPortAndSecretAreWritten() {
        val lines = options().toConfLines()
        assertTrue(lines.contains("rpc-listen-port=43210"))
        assertTrue(lines.contains("rpc-secret=s3cr3t"))
    }

    @Test
    fun dirAndSessionAreWritten() {
        val lines = options().toConfLines()
        assertTrue(lines.any { it.startsWith("dir=/data/user/0/") })
        assertTrue(lines.any { it.startsWith("save-session=") })
        assertTrue(lines.any { it.startsWith("input-file=") })
    }

    @Test
    fun fileAllocationIsOffForPhones() {
        assertTrue(options().toConfLines().contains("file-allocation=none"))
    }

    @Test
    fun limitOnlyWhenPositive() {
        assertFalse(options().toConfLines().any { it.startsWith("max-overall-download-limit") })
        val limited = options().copy(maxDownloadLimitKb = 512)
        assertTrue(limited.toConfLines().contains("max-overall-download-limit=512K"))
    }

    @Test
    fun seedingStopsSoTorrentsReachComplete() {
        // aria2 reports a seeding torrent as "active"; with seed-time=0 it stops seeding as
        // soon as the data is complete, so the task reaches `complete` and shows up.
        assertTrue(options().toConfLines().contains("seed-time=0"))
    }

    @Test
    fun networkAndTorrentOptionsOnlyWhenSet() {
        val plain = options().toConfLines()
        assertFalse(plain.any { it.startsWith("all-proxy=") })
        assertFalse(plain.any { it.startsWith("user-agent=") })
        assertFalse(plain.any { it.startsWith("referer=") })
        assertFalse(plain.any { it.startsWith("header=") })
        assertFalse(plain.any { it.startsWith("bt-tracker=") })

        val configured =
            options()
                .copy(
                    proxy = "socks5://127.0.0.1:1080",
                    userAgent = "Runner/0.7",
                    referer = "https://example.com/",
                    cookie = "a=b; c=d",
                    seedTimeMinutes = 30,
                    trackers = "udp://tracker.example:80/announce,udp://tracker2.example:80/announce",
                ).toConfLines()
        assertTrue(configured.contains("all-proxy=socks5://127.0.0.1:1080"))
        assertTrue(configured.contains("user-agent=Runner/0.7"))
        assertTrue(configured.contains("referer=https://example.com/"))
        assertTrue(configured.contains("header=Cookie: a=b; c=d"))
        assertTrue(configured.contains("seed-time=30"))
        assertTrue(
            configured.contains("bt-tracker=udp://tracker.example:80/announce,udp://tracker2.example:80/announce"),
        )
    }

    @Test
    fun confTextEndsWithNewline() {
        assertTrue(options().toConfText().endsWith("\n"))
        assertEquals(options().toConfLines().size, options().toConfText().lines().count { it.isNotEmpty() })
    }
}
