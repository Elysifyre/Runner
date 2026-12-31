package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectFileTest {
    @Test
    fun indicesCompactIntoRanges() {
        assertEquals("1-3,5", SelectFile.fromIndices(listOf(1, 2, 3, 5)))
        assertEquals("1", SelectFile.fromIndices(listOf(1)))
        assertEquals("2-4", SelectFile.fromIndices(listOf(4, 2, 3)))
        assertEquals("", SelectFile.fromIndices(emptyList()))
        assertEquals("1,3", SelectFile.fromIndices(listOf(3, 1)))
    }

    @Test
    fun rangesExpandBackToIndices() {
        assertEquals(setOf(1, 2, 3, 5), SelectFile.toIndices("1-3,5"))
        assertEquals(setOf(2), SelectFile.toIndices("2"))
        assertTrue(SelectFile.toIndices("").isEmpty())
    }

    @Test
    fun validationRejectsZeroAndBackwardsRanges() {
        assertTrue(SelectFile.isValid(""))
        assertTrue(SelectFile.isValid("1-3,5"))
        assertFalse(SelectFile.isValid("0"))
        assertFalse(SelectFile.isValid("3-1"))
        assertFalse(SelectFile.isValid("abc"))
        assertFalse(SelectFile.isValid("1-"))
        assertFalse(SelectFile.isValid("1,,2"))
    }

    @Test
    fun roundTrip() {
        val indices = setOf(1, 4, 5, 6, 9)
        assertEquals(indices, SelectFile.toIndices(SelectFile.fromIndices(indices)))
    }

    @Test
    fun selectFileOptionIsMapped() {
        val options = TaskOptions(selectFile = "1-3").toAria2Options()
        assertEquals("1-3", options["select-file"])
        assertEquals(emptyMap<String, String>(), TaskOptions(selectFile = " ").toAria2Options())
    }

    @Test
    fun metadataPlaceholderIsNotARealFileList() {
        val placeholder = TorrentFiles(listOf(TorrentFile(1, "[METADATA]test", 0)), metadataReady = true)
        assertFalse(placeholder.selectable)
        val real = TorrentFiles(listOf(TorrentFile(1, "a.txt", 10)), metadataReady = true)
        assertTrue(real.selectable)
        assertFalse(TorrentFiles(emptyList(), metadataReady = true).selectable)
        assertFalse(TorrentFiles(listOf(TorrentFile(1, "a.txt", 10)), metadataReady = false).selectable)
    }

    @Test
    fun selectingEveryFileSendsNoSelectFile() {
        val files = listOf(TorrentFile(1, "dir/a.txt", 10), TorrentFile(2, "dir/b.txt", 20))
        assertEquals("", TorrentSelection.selectFileFor(files, setOf(1, 2)))
        assertEquals("2", TorrentSelection.selectFileFor(files, setOf(2)))
        assertTrue(TorrentSelection.isMagnet("magnet:?xt=urn:btih:x"))
        assertFalse(TorrentSelection.isMagnet("https://example.com/a.torrent"))
        assertEquals("a.txt", files[0].name)
    }
}
