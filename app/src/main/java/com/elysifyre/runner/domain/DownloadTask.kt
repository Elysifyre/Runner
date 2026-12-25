package com.elysifyre.runner.domain

/**
 * A download task, mapped from aria2's `tellStatus` fields.
 *
 * aria2 is the source of truth for task state (see docs/ARCHITECTURE.md §3);
 * this is a read-only projection for the UI.
 */
data class DownloadTask(
    val gid: String,
    val name: String,
    val status: DownloadStatus,
    val totalLength: Long,
    val completedLength: Long,
    val downloadSpeed: Long,
    val uploadSpeed: Long,
    val dir: String,
    val uri: String,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val numConnections: Int = 0,
    val isTorrent: Boolean = false,
    /** aria2's `checksum`, e.g. `sha-256=…`; empty when there is none. */
    val checksum: String = "",
) {
    /** 0f..1f; 0 when aria2 does not know the total length yet. */
    val progress: Float
        get() = if (totalLength <= 0L) 0f else (completedLength.toFloat() / totalLength)

    val isActive: Boolean get() = status == DownloadStatus.Active
    val isPaused: Boolean get() = status == DownloadStatus.Paused
}

/** aria2 `status` values, in the order aria2 reports them. */
enum class DownloadStatus(
    val raw: String,
) {
    Active("active"),
    Waiting("waiting"),
    Paused("paused"),
    Error("error"),
    Complete("complete"),
    Removed("removed"),
    ;

    companion object {
        fun from(raw: String): DownloadStatus = entries.firstOrNull { it.raw == raw } ?: Waiting
    }
}
