package com.elysifyre.runner.domain

/** Which tasks a filter chip shows. */
enum class StatusFilter {
    All,
    Running,
    Completed,
    Failed,
}

/** How the task list is ordered. */
enum class SortOrder {
    /** Newest first; tasks without a recorded time sort last. */
    Added,

    /** Name A → Z, ignoring case. */
    Name,

    /** Largest first. */
    Size,

    /** aria2's own order: active → waiting → paused → error → complete. */
    Status,
}

/** Narrows, filters and orders task lists. */
object TaskFilter {
    /**
     * The tasks whose name or source link contains [query], ignoring case.
     *
     * A blank query returns the list as it is: the search results show everything while the box
     * is still empty, which is how the COUI results list behaves.
     */
    fun matching(
        tasks: List<DownloadTask>,
        query: String,
    ): List<DownloadTask> {
        val needle = query.trim()
        if (needle.isEmpty()) return tasks
        return tasks.filter {
            it.name.contains(needle, ignoreCase = true) || it.uri.contains(needle, ignoreCase = true)
        }
    }

    /** The tasks a [filter] chip shows; [StatusFilter.Running] covers active, waiting and paused. */
    fun byStatus(
        tasks: List<DownloadTask>,
        filter: StatusFilter,
    ): List<DownloadTask> =
        when (filter) {
            StatusFilter.All -> tasks
            StatusFilter.Running ->
                tasks.filter {
                    it.status == DownloadStatus.Active ||
                        it.status == DownloadStatus.Waiting ||
                        it.status == DownloadStatus.Paused
                }
            StatusFilter.Completed -> tasks.filter { it.status == DownloadStatus.Complete }
            StatusFilter.Failed -> tasks.filter { it.status == DownloadStatus.Error }
        }

    /** [tasks] in [order]; [addedAt] gives the recorded creation time (0 when unknown). */
    fun sorted(
        tasks: List<DownloadTask>,
        order: SortOrder,
        addedAt: (DownloadTask) -> Long,
    ): List<DownloadTask> =
        when (order) {
            SortOrder.Added -> tasks.sortedByDescending(addedAt)
            SortOrder.Name -> tasks.sortedBy { it.name.lowercase() }
            SortOrder.Size -> tasks.sortedByDescending { it.totalLength }
            SortOrder.Status -> tasks.sortedBy { it.status.ordinal }
        }
}
