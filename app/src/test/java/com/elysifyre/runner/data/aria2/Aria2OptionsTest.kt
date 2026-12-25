package com.elysifyre.runner.data.aria2

import com.elysifyre.runner.domain.SameFilePolicy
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
    fun connectionAndRetryOptionsAreWritten() {
        val lines = options().toConfLines()
        assertTrue(lines.contains("max-connection-per-server=1"))
        assertTrue(lines.contains("max-tries=5"))
        assertTrue(lines.contains("retry-wait=0"))
        assertTrue(lines.contains("connect-timeout=60"))
        assertTrue(lines.contains("timeout=60"))
        assertTrue(lines.contains("check-certificate=true"))
        assertTrue(lines.contains("disable-ipv6=false"))
        assertTrue(lines.contains("conditional-get=false"))
        assertTrue(lines.contains("remote-time=false"))
        assertTrue(lines.contains("http-accept-gzip=false"))
    }

    @Test
    fun uploadLimitAndLowestSpeedOnlyWhenPositive() {
        val plain = options().toConfLines()
        assertFalse(plain.any { it.startsWith("max-overall-upload-limit") })
        assertFalse(plain.any { it.startsWith("lowest-speed-limit") })

        val tuned = options().copy(maxUploadLimitKb = 256, lowestSpeedLimitKb = 10).toConfLines()
        assertTrue(tuned.contains("max-overall-upload-limit=256K"))
        assertTrue(tuned.contains("lowest-speed-limit=10K"))
    }

    @Test
    fun perSchemeProxiesHeadersAndAuthOnlyWhenSet() {
        val plain = options().toConfLines()
        assertFalse(plain.any { it.startsWith("no-proxy=") })
        assertFalse(plain.any { it.startsWith("http-proxy=") })
        assertFalse(plain.any { it.startsWith("http-user=") })
        assertFalse(plain.any { it.startsWith("ftp-passwd=") })

        val configured =
            options()
                .copy(
                    noProxy = "localhost,127.0.0.1",
                    httpProxy = "http://127.0.0.1:8080",
                    httpsProxy = "http://127.0.0.1:8443",
                    ftpProxy = "http://127.0.0.1:2121",
                    headers = listOf("X-Token: abc", " ", "Accept-Language: zh"),
                    httpUser = "alice",
                    httpPassword = "s3cret",
                    ftpUser = "bob",
                    ftpPassword = "hunter2",
                ).toConfLines()
        assertTrue(configured.contains("no-proxy=localhost,127.0.0.1"))
        assertTrue(configured.contains("http-proxy=http://127.0.0.1:8080"))
        assertTrue(configured.contains("https-proxy=http://127.0.0.1:8443"))
        assertTrue(configured.contains("ftp-proxy=http://127.0.0.1:2121"))
        assertTrue(configured.contains("header=X-Token: abc"))
        assertTrue(configured.contains("header=Accept-Language: zh"))
        assertEquals(2, configured.count { it.startsWith("header=") })
        assertTrue(configured.contains("http-user=alice"))
        assertTrue(configured.contains("http-passwd=s3cret"))
        assertTrue(configured.contains("ftp-user=bob"))
        assertTrue(configured.contains("ftp-passwd=hunter2"))
    }

    @Test
    fun torrentOptionsAreWritten() {
        val lines = options().toConfLines()
        assertTrue(lines.contains("seed-ratio=1.0"))
        assertTrue(lines.contains("bt-max-peers=55"))
        assertTrue(lines.contains("listen-port=6881"))
        assertTrue(lines.contains("bt-remove-unselected-file=false"))

        val tuned = options().copy(seedRatio = 2.5, btMaxPeers = 20, btListenPort = 0, btRemoveUnselectedFile = true)
        assertTrue(tuned.toConfLines().contains("seed-ratio=2.5"))
        assertTrue(tuned.toConfLines().contains("bt-max-peers=20"))
        assertTrue(tuned.toConfLines().contains("listen-port=0"))
        assertTrue(tuned.toConfLines().contains("bt-remove-unselected-file=true"))
    }

    @Test
    fun rpcCanBeOpenedToTheLanWhenAsked() {
        assertTrue(options().toConfLines().contains("rpc-listen-all=false"))
        assertTrue(options().copy(rpcListenAll = true).toConfLines().contains("rpc-listen-all=true"))
    }

    @Test
    fun sameFilePolicyMapsToTheTwoAria2Switches() {
        val rename = options().toConfLines()
        assertTrue(rename.contains("auto-file-renaming=true"))
        assertTrue(rename.contains("allow-overwrite=false"))

        val overwrite = options().copy(sameFilePolicy = SameFilePolicy.Overwrite).toConfLines()
        assertTrue(overwrite.contains("auto-file-renaming=false"))
        assertTrue(overwrite.contains("allow-overwrite=true"))

        val skip = options().copy(sameFilePolicy = SameFilePolicy.Skip).toConfLines()
        assertTrue(skip.contains("auto-file-renaming=false"))
        assertTrue(skip.contains("allow-overwrite=false"))
    }

    @Test
    fun confTextEndsWithNewline() {
        assertTrue(options().toConfText().endsWith("\n"))
        assertEquals(options().toConfLines().size, options().toConfText().lines().count { it.isNotEmpty() })
    }
}
