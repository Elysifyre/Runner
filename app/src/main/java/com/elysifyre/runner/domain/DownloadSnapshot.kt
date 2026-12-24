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
}
