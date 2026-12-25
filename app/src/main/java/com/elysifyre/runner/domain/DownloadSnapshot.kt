package com.elysifyre.runner.domain

/** One poll of aria2's active/waiting/stopped lists, merged for the UI. */
data class DownloadSnapshot(
    val active: List<DownloadTask> = emptyList(),
    val waiting: List<DownloadTask> = emptyList(),
    val stopped: List<DownloadTask> = emptyList(),
    val globalDownloadSpeed: Long = 0,
    val globalUploadSpeed: Long = 0,
) {
    val running: List<DownloadTask> get() = active + waiting
    val completed: List<DownloadTask> get() = stopped.filter { it.status == DownloadStatus.Complete }
    val failed: List<DownloadTask> get() = stopped.filter { it.status == DownloadStatus.Error }

    val isEmpty: Boolean get() = active.isEmpty() && waiting.isEmpty() && stopped.isEmpty()

    companion object {
        /**
         * The snapshot out of the three lists one poll returned.
         *
         * The three `tell*` calls are separate RPCs, so a download that starts, finishes or
         * fails while they run is reported twice — in `active`/`waiting` *and* in `stopped`
         * (or in both `active` and `waiting`). A gid belongs to exactly one section: the first
         * one that saw it, in the order active → waiting → stopped. The list is keyed by gid
         * and Compose refuses a key used twice, so a duplicate is a crash, not a cosmetic slip.
         */
        fun merge(
            active: List<DownloadTask>,
            waiting: List<DownloadTask>,
            stopped: List<DownloadTask>,
            globalDownloadSpeed: Long = 0L,
            globalUploadSpeed: Long = 0L,
        ): DownloadSnapshot {
            val seen = HashSet<String>(active.size + waiting.size + stopped.size)
            return DownloadSnapshot(
                active = active.filter { seen.add(it.gid) },
                waiting = waiting.filter { seen.add(it.gid) },
                stopped = stopped.filter { seen.add(it.gid) },
                globalDownloadSpeed = globalDownloadSpeed,
                globalUploadSpeed = globalUploadSpeed,
            )
        }
    }
}
