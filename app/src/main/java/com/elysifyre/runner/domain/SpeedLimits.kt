package com.elysifyre.runner.domain

/** The speed caps Runner offers and how aria2 spells them. */
object SpeedLimits {
    /** The caps the UI offers, in KB/s; 0 means unlimited. */
    val CHOICES_KB = listOf(0, 256, 512, 1024, 2048, 5120)

    /** Where [kb] sits in [CHOICES_KB]; 0 (unlimited) when it is not one of the offered caps. */
    fun indexOf(kb: Int): Int = CHOICES_KB.indexOf(kb).takeIf { it >= 0 } ?: 0

    /** [kb] as aria2 wants it in `max-overall-download-limit` / `max-download-limit`. */
    fun aria2Value(kb: Int): String = if (kb > 0) "${kb}K" else "0"

    /**
     * aria2's own answer (`"0"`, `"524288"`, `"512K"`, `"2M"`) as KB/s; 0 when unreadable.
     *
     * `getGlobalOption` / `getOption` normalise plain numbers to bytes per second, but a value
     * given with a unit can come back with it, so both spellings are accepted.
     */
    fun kbPerSecond(text: String?): Int {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return 0
        val (number, multiplier) =
            when (raw.last().uppercaseChar()) {
                'K' -> raw.dropLast(1).toLongOrNull() to 1024L
                'M' -> raw.dropLast(1).toLongOrNull() to 1024L * 1024L
                else -> raw.toLongOrNull() to 1L
            }
        val bytes = (number ?: return 0) * multiplier
        return (bytes / 1024L).toInt().coerceAtLeast(0)
    }
}
