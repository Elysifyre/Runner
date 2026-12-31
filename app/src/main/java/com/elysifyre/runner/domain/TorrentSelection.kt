package com.elysifyre.runner.domain

/** One file a torrent lists, with the 1-based index aria2's `select-file` uses. */
data class TorrentFile(
    val index: Int,
    val path: String,
    val length: Long,
) {
    /** The name shown in the picker: the last path segment. */
    val name: String get() = path.substringAfterLast('/').ifEmpty { path }
}

/** What aria2 currently knows about a torrent's files. */
data class TorrentFiles(
    val files: List<TorrentFile>,
    val metadataReady: Boolean,
) {
    /**
     * True when the list can be shown. aria2 lists a single placeholder file named
     * `[METADATA]…` while it is still fetching a magnet link's metadata — that is not a real
     * file list, so the picker keeps waiting instead of offering it.
     */
    val selectable: Boolean get() = metadataReady && files.isNotEmpty() && files.none { it.isMetadataPlaceholder }

    /** True for the placeholder aria2 reports before a magnet link's metadata has arrived. */
    val TorrentFile.isMetadataPlaceholder: Boolean get() = path.startsWith("[METADATA]")
}

/**
 * A magnet link has no file list until aria2 has fetched the metadata, so the picker is opened
 * as soon as the task exists and waits for [TorrentFiles.metadataReady].
 */
object TorrentSelection {
    /** True when the link is a magnet (metadata must be fetched before files can be picked). */
    fun isMagnet(uri: String): Boolean = uri.trim().startsWith("magnet:", ignoreCase = true)

    /** The `select-file` value for a selection, or "" when every file is selected. */
    fun selectFileFor(
        files: List<TorrentFile>,
        selected: Set<Int>,
    ): String {
        val all = files.map { it.index }.toSet()
        if (selected.isEmpty() || selected.containsAll(all)) return ""
        return SelectFile.fromIndices(selected)
    }
}
