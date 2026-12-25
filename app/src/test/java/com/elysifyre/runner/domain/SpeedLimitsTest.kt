package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedLimitsTest {
    @Test
    fun aria2ValueKeepsKbAndSpellsZero() {
        assertEquals("0", SpeedLimits.aria2Value(0))
        assertEquals("512K", SpeedLimits.aria2Value(512))
        assertEquals("5120K", SpeedLimits.aria2Value(5120))
    }

    @Test
    fun kbPerSecondReadsBytesAndUnits() {
        assertEquals(0, SpeedLimits.kbPerSecond(null))
        assertEquals(0, SpeedLimits.kbPerSecond(""))
        assertEquals(0, SpeedLimits.kbPerSecond("0"))
        assertEquals(512, SpeedLimits.kbPerSecond("524288"))
        assertEquals(512, SpeedLimits.kbPerSecond("512K"))
        assertEquals(2048, SpeedLimits.kbPerSecond("2M"))
        assertEquals(0, SpeedLimits.kbPerSecond("not a number"))
    }

    @Test
    fun indexOfFallsBackToUnlimited() {
        assertEquals(0, SpeedLimits.indexOf(0))
        assertEquals(2, SpeedLimits.indexOf(512))
        assertEquals(5, SpeedLimits.indexOf(5120))
        assertEquals(0, SpeedLimits.indexOf(1234))
    }
}
