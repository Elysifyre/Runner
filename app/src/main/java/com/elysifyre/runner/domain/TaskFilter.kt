package com.elysifyre.runner.domain

/** Narrows a task list to what the search box asks for. */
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
}
