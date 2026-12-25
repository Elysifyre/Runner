package com.elysifyre.runner.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Renaming a waiting/paused download has to carry the bytes aria2 already wrote: the partial
 * file and its `*.aria2` control file go with the new `out` name, otherwise aria2 starts over.
 */
class DownloadFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun plainNamesAreAccepted() {
        assertTrue(DownloadFiles.isValidName("report.pdf"))
        assertTrue(DownloadFiles.isValidName("a b (1).zip"))
    }

    @Test
    fun pathTraversalAndControlFilesAreRejected() {
        assertFalse(DownloadFiles.isValidName(""))
        assertFalse(DownloadFiles.isValidName("   "))
        assertFalse(DownloadFiles.isValidName("."))
        assertFalse(DownloadFiles.isValidName(".."))
        assertFalse(DownloadFiles.isValidName("../other/report.pdf"))
        assertFalse(DownloadFiles.isValidName("sub/report.pdf"))
        assertFalse(DownloadFiles.isValidName("sub\\report.pdf"))
        // aria2 stores its control data in "<name>.aria2"; a download must not be called that.
        assertFalse(DownloadFiles.isValidName("report.pdf.aria2"))
    }

    @Test
    fun partialAndControlFileAreRenamedTogether() {
        val dir = folder.root
        File(dir, "old.bin").writeText("bytes")
        File(dir, "old.bin.aria2").writeText("control")

        assertTrue(DownloadFiles.renamePartial(dir.path, "old.bin", "new.bin"))

        assertFalse(File(dir, "old.bin").exists())
        assertFalse(File(dir, "old.bin.aria2").exists())
        assertTrue(File(dir, "new.bin").exists())
        assertTrue(File(dir, "new.bin.aria2").exists())
    }

    @Test
    fun nothingWrittenYetIsFine() {
        val dir = folder.root
        assertTrue(DownloadFiles.renamePartial(dir.path, "not-there.bin", "new.bin"))
        assertFalse(File(dir, "new.bin").exists())
    }

    @Test
    fun anExistingTargetIsNotOverwritten() {
        val dir = folder.root
        File(dir, "old.bin").writeText("bytes")
        File(dir, "taken.bin").writeText("other")

        assertFalse(DownloadFiles.renamePartial(dir.path, "old.bin", "taken.bin"))

        assertTrue(File(dir, "old.bin").exists())
        assertTrue(File(dir, "taken.bin").exists())
    }
}
