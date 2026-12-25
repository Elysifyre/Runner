package com.elysifyre.runner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class TorrentFilesTest {
    @Test
    fun bencodedDictionaryIsATorrent() {
        assertTrue(TorrentFiles.looksLikeTorrent("d4:infod4:name1:aee".toByteArray()))
    }

    @Test
    fun emptyAndNonDictionaryFilesAreRejected() {
        assertFalse(TorrentFiles.looksLikeTorrent(ByteArray(0)))
        assertFalse(TorrentFiles.looksLikeTorrent("hello".toByteArray()))
        assertFalse(TorrentFiles.looksLikeTorrent(byteArrayOf(0x1f, 0x8b.toByte())))
    }

    @Test
    fun base64IsOneLineAndRoundTrips() {
        val torrent = "d3:abce".toByteArray()
        val encoded = TorrentFiles.toBase64(torrent)
        assertEquals("ZDM6YWJjZQ==", encoded)
        assertFalse(encoded.contains('\n'))
        val decoded = Base64.getDecoder().decode(encoded)
        assertEquals("d3:abce", String(decoded))
    }
}
