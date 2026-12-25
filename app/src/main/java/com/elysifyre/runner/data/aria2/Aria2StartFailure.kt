package com.elysifyre.runner.data.aria2

/**
 * Reads the lines aria2c printed while it was starting to tell one failure from another.
 *
 * The RPC port is picked at random the first time and then kept, so another app can be
 * sitting on it later; aria2 then dies saying it could not bind. That is the one failure a
 * new port fixes, so it is worth recognising in the output instead of guessing.
 */
object Aria2StartFailure {
    /** Fragments aria2 uses when the listen socket cannot be bound. */
    private val PORT_MARKERS = listOf("address already in use", "failed to bind", "failed to bind socket")

    /** True when [lines] contain a bind failure, i.e. a different RPC port may fix it. */
    fun isPortConflict(lines: List<String>): Boolean =
        lines.any { line -> PORT_MARKERS.any { marker -> line.contains(marker, ignoreCase = true) } }
}
