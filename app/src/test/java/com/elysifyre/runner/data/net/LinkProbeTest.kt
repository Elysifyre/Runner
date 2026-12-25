package com.elysifyre.runner.data.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkProbeTest {
    @Test
    fun quotedFileName() {
        assertEquals("ubuntu.iso", LinkProbe.fileNameFrom("attachment; filename=\"ubuntu.iso\""))
    }

    @Test
    fun bareFileName() {
        assertEquals("file.bin", LinkProbe.fileNameFrom("attachment; filename=file.bin"))
    }

    @Test
    fun rfc5987FileName() {
        val header = "attachment; filename*=UTF-8''%E6%8A%A5%E5%91%8A%202026.pdf"
        assertEquals("报告 2026.pdf", LinkProbe.fileNameFrom(header))
    }

    @Test
    fun emptyDispositionGivesNull() {
        assertNull(LinkProbe.fileNameFrom(""))
        assertNull(LinkProbe.fileNameFrom("inline"))
    }
}
