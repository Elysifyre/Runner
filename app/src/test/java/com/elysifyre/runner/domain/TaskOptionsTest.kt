package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskOptionsTest {
    @Test
    fun emptyOptionsMapToNothing() {
        assertTrue(TaskOptions().isEmpty)
        assertTrue(TaskOptions().toAria2Options().isEmpty())
    }

    @Test
    fun blankFieldsAreDropped() {
        val map = TaskOptions(dir = " ", out = "", userAgent = "", split = null).toAria2Options()
        assertTrue(map.isEmpty())
    }

    @Test
    fun everyFieldMapsToItsAria2Key() {
        val checksum = "sha-256=" + "a".repeat(64)
        val map =
            TaskOptions(
                dir = "/storage/emulated/0/Download",
                out = "ubuntu.iso",
                split = 8,
                maxConnectionPerServer = 4,
                proxy = "http://127.0.0.1:8080",
                userAgent = "Runner/0.8",
                referer = "https://example.com/",
                cookie = "a=b",
                httpUser = "alice",
                httpPassword = "s3cret",
                checksum = checksum,
            ).toAria2Options()
        assertEquals("/storage/emulated/0/Download", map["dir"])
        assertEquals("ubuntu.iso", map["out"])
        assertEquals("8", map["split"])
        assertEquals("4", map["max-connection-per-server"])
        assertEquals("http://127.0.0.1:8080", map["all-proxy"])
        assertEquals("Runner/0.8", map["user-agent"])
        assertEquals("https://example.com/", map["referer"])
        assertEquals("Cookie: a=b", map["header"])
        assertEquals("alice", map["http-user"])
        assertEquals("s3cret", map["http-passwd"])
        assertEquals(checksum, map["checksum"])
    }

    @Test
    fun cookieWinsOverTheSingleHeaderLine() {
        val both = TaskOptions(cookie = "a=b", header = "X-Token: abc").toAria2Options()
        assertEquals("Cookie: a=b", both["header"])
        val onlyHeader = TaskOptions(header = "X-Token: abc").toAria2Options()
        assertEquals("X-Token: abc", onlyHeader["header"])
    }

    @Test
    fun checksumFormatIsValidated() {
        assertTrue(Checksums.isValid("sha-256=" + "A".repeat(64)))
        assertTrue(Checksums.isValid("md5=" + "0".repeat(32)))
        assertFalse(Checksums.isValid("sha-256=1234"))
        assertFalse(Checksums.isValid("sha1=" + "a".repeat(40)))
        assertTrue(Checksums.isValidOrEmpty(""))
        assertFalse(Checksums.isValidOrEmpty("nonsense"))
    }

    @Test
    fun checksumIsBuiltFromHashAndAlgorithm() {
        assertEquals("sha-256=" + "a".repeat(64), Checksums.fromHash("A".repeat(64), "sha-256"))
        assertEquals("md5=" + "0".repeat(32), Checksums.fromHash("  " + "0".repeat(32) + " ", "md5"))
    }

    @Test
    fun checksumNormalizeAcceptsBareHashesAndFullValues() {
        assertEquals("sha-256=" + "a".repeat(64), Checksums.normalize("A".repeat(64)))
        assertEquals("md5=" + "b".repeat(32), Checksums.normalize("b".repeat(32)))
        assertEquals("sha-256=" + "c".repeat(64), Checksums.normalize("sha-256=" + "C".repeat(64)))
        assertEquals("", Checksums.normalize(""))
        assertEquals("", Checksums.normalize("not-a-hash"))
        assertEquals("", Checksums.normalize("sha-1=" + "d".repeat(40)))
    }
}
