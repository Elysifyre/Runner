package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficStatsTest {
    @Test
    fun firstSampleStartsBothTotals() {
        val stats = TrafficStats().plus(1_000, 200, today = "2026-12-26")
        assertEquals("2026-12-26", stats.day)
        assertEquals(1_000, stats.todayDown)
        assertEquals(200, stats.todayUp)
        assertEquals(1_000, stats.totalDown)
        assertEquals(200, stats.totalUp)
    }

    @Test
    fun sameDayAccumulates() {
        val stats =
            TrafficStats()
                .plus(1_000, 200, today = "2026-12-26")
                .plus(500, 0, today = "2026-12-26")
        assertEquals(1_500, stats.todayDown)
        assertEquals(200, stats.todayUp)
        assertEquals(1_500, stats.totalDown)
    }

    @Test
    fun newDayResetsTodayButKeepsLifetime() {
        val stats =
            TrafficStats()
                .plus(1_000, 200, today = "2026-12-26")
                .plus(300, 100, today = "2026-12-27")
        assertEquals("2026-12-27", stats.day)
        assertEquals(300, stats.todayDown)
        assertEquals(100, stats.todayUp)
        assertEquals(1_300, stats.totalDown)
        assertEquals(300, stats.totalUp)
    }

    @Test
    fun negativeSamplesAreIgnored() {
        val stats = TrafficStats().plus(-5, -7, today = "2026-12-26")
        assertEquals(0, stats.todayDown)
        assertEquals(0, stats.totalUp)
    }
}
