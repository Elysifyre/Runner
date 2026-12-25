package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadDirTest {
    @Test
    fun presetsLiveUnderSharedStorage() {
        assertEquals("/storage/emulated/0/Download", DownloadDir.presetPath("Download"))
        assertTrue(DownloadDir.PRESETS.all { DownloadDir.isValidPath(DownloadDir.presetPath(it)) })
    }

    @Test
    fun validPaths() {
        assertTrue(DownloadDir.isValidPath("/storage/emulated/0/Runner"))
        assertTrue(DownloadDir.isValidPath("/storage/emulated/0/Runner/inbox/"))
    }

    @Test
    fun invalidPaths() {
        assertFalse(DownloadDir.isValidPath(""))
        assertFalse(DownloadDir.isValidPath("/storage/emulated/0"))
        assertFalse(DownloadDir.isValidPath("/storage/emulated/0/../data"))
        assertFalse(DownloadDir.isValidPath("/data/local/tmp"))
        assertFalse(DownloadDir.isValidPath("Download"))
    }

    @Test
    fun normalizeDropsTrailingSlashes() {
        assertEquals("/storage/emulated/0/Runner", DownloadDir.normalize(" /storage/emulated/0/Runner/ "))
    }
}
