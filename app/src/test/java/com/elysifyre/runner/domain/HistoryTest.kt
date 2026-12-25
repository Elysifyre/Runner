package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryTest {
    @Test
    fun nothingToDropUnderTheLimit() {
        assertEquals(emptyList<String>(), History.excess(listOf("a", "b"), limit = 200))
    }

    @Test
    fun dropsTheOldestWhenOverTheLimit() {
        val gids = listOf("new", "mid", "old")
        assertEquals(listOf("old"), History.excess(gids, limit = 2))
    }

    @Test
    fun zeroLimitDropsEverything() {
        assertEquals(listOf("a", "b"), History.excess(listOf("a", "b"), limit = 0))
    }
}
