package com.elysifyre.runner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class PickedFilesTest {
    @Test
    fun bencodedDictionaryIsATorrent() {
        assertEquals(PickedFileKind.Torrent, PickedFiles.kindOf("d4:infod4:name1:aee".toByteArray()))
    }

    @Test
    fun xmlWithAMetalinkRootIsAMetalink() {
        val meta4 =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <metalink xmlns="urn:ietf:params:xml:ns:metalink">
              <file name="hello.txt"><size>5</size>
                <url>https://example.com/hello.txt</url>
              </file>
            </metalink>
            """.trimIndent()
        assertEquals(PickedFileKind.Metalink, PickedFiles.kindOf(meta4.toByteArray()))

        // A UTF-8 BOM in front of the prologue must not hide the root element.
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertEquals(PickedFileKind.Metalink, PickedFiles.kindOf(bom + meta4.toByteArray()))
    }

    @Test
    fun anythingElseIsRejected() {
        assertNull(PickedFiles.kindOf(ByteArray(0)))
        assertNull(PickedFiles.kindOf("hello".toByteArray()))
        assertNull(PickedFiles.kindOf(byteArrayOf(0x1f, 0x8b.toByte())))
        assertNull(PickedFiles.kindOf("<html><body>not a metalink</body></html>".toByteArray()))
    }

    @Test
    fun base64IsOneLineAndRoundTrips() {
        val torrent = "d3:abce".toByteArray()
        val encoded = PickedFiles.toBase64(torrent)
        assertEquals("ZDM6YWJjZQ==", encoded)
        assertFalse(encoded.contains('\n'))
        val decoded = Base64.getDecoder().decode(encoded)
        assertEquals("d3:abce", String(decoded))
    }

    @Test
    fun pickedFileCarriesItsKind() {
        val file = PickedFile(PickedFileKind.Metalink, "AAAA")
        assertTrue(file.kind == PickedFileKind.Metalink)
        assertEquals("AAAA", file.base64)
    }
}
