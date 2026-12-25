package com.elysifyre.runner.domain

import kotlinx.serialization.Serializable

/** Download / upload totals, per day and lifetime (docs/PLAN.md stage 12.7). */
@Serializable
data class TrafficStats(
    /** The day the `today*` counters belong to, `yyyy-MM-dd`; empty before the first sample. */
    val day: String = "",
    val todayDown: Long = 0L,
    val todayUp: Long = 0L,
    val totalDown: Long = 0L,
    val totalUp: Long = 0L,
) {
    /**
     * Adds one sample. A different [today] starts the daily counters over; the lifetime totals
     * only ever grow. Negative samples are ignored.
     */
    fun plus(
        downBytes: Long,
        upBytes: Long,
        today: String,
    ): TrafficStats {
        val down = downBytes.coerceAtLeast(0L)
        val up = upBytes.coerceAtLeast(0L)
        val base = if (day == today) this else copy(day = today, todayDown = 0L, todayUp = 0L)
        return base.copy(
            todayDown = base.todayDown + down,
            todayUp = base.todayUp + up,
            totalDown = base.totalDown + down,
            totalUp = base.totalUp + up,
        )
    }
}
