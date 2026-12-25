package com.elysifyre.runner.domain

/** The history rule of docs/PLAN.md stage 12.7: the finished list keeps the newest records only. */
object History {
    /**
     * The GIDs to drop from a stopped list ordered newest first, so at most [limit] records
     * remain. Empty when nothing has to go.
     */
    fun excess(
        gids: List<String>,
        limit: Int,
    ): List<String> {
        if (limit <= 0) return gids
        return if (gids.size <= limit) emptyList() else gids.drop(limit)
    }
}
