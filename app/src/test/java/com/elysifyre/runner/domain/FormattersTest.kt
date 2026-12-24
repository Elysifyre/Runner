package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {
    @Test
    fun bytesZeroAndNegative() {
        assertEquals("0 B", Formatters.bytes(0))
        assertEquals("0 B", Formatters.bytes(-5))
    }

    @Test
    fun bytesUnderOneKb() {
        assertEquals("1023 B", Formatters.bytes(1023))
    }

    @Test
    fun bytesKbMbGb() {
        assertEquals("1.0 KB", Formatters.bytes(1024))
        assertEquals("1.5 KB", Formatters.bytes(1536))
        assertEquals("1.0 MB", Formatters.bytes(1024L * 1024))
        assertEquals("1.0 GB", Formatters.bytes(1024L * 1024 * 1024))
    }

    @Test
    fun speedAddsPerSecond() {
        assertEquals("0 B/s", Formatters.speed(0))
        assertEquals("1.0 KB/s", Formatters.speed(1024))
    }

    @Test
    fun durationUnknown() {
        assertEquals("--:--", Formatters.duration(-1))
    }

    @Test
    fun durationMinutesSeconds() {
        assertEquals("02:03", Formatters.duration(123))
        assertEquals("00:00", Formatters.duration(0))
    }

    @Test
    fun durationHours() {
        assertEquals("1:02:03", Formatters.duration(3723))
    }

    @Test
    fun eta() {
        assertEquals(0L, Formatters.eta(0, 100))
        assertEquals(-1L, Formatters.eta(100, 0))
        assertEquals(10L, Formatters.eta(1000, 100))
    }
}
