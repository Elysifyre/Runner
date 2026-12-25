package com.elysifyre.runner.domain

/** Human-readable sizes, speeds and durations for the download list. */
object Formatters {
    private val units = arrayOf("B", "KB", "MB", "GB", "TB")

    /** 1536 -> "1.5 KB"; 0 -> "0 B". */
    fun bytes(value: Long): String {
        if (value <= 0L) return "0 B"
        var v = value.toDouble()
        var i = 0
        while (v >= 1024.0 && i < units.lastIndex) {
            v /= 1024.0
            i++
        }
        return if (i == 0) "$value B" else String.format("%.1f %s", v, units[i])
    }

    /** Bytes per second -> "1.5 MB/s". */
    fun speed(bytesPerSecond: Long): String = if (bytesPerSecond <= 0L) "0 B/s" else "${bytes(bytesPerSecond)}/s"

    /**
     * A speed cap in KB/s for the settings row: 0 -> [unlimited], 512 -> "512 KB/s",
     * 1024 -> "1 MB/s". Whole megabytes are shown as such because that is how the caps are
     * picked; anything else keeps KB/s so the exact cap stays visible.
     */
    fun speedLimit(
        kb: Int,
        unlimited: String,
    ): String =
        when {
            kb <= 0 -> unlimited
            kb % 1024 == 0 -> "${kb / 1024} MB/s"
            else -> "$kb KB/s"
        }

    /** Seconds -> "1:02:03" / "02:03". -1 means unknown. */
    fun duration(seconds: Long): String {
        if (seconds < 0L) return "--:--"
        val h = seconds / 3600
        val m = seconds % 3600 / 60
        val s = seconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }

    /** Remaining time from bytes left and speed; -1 when unknown. */
    fun eta(
        remainingBytes: Long,
        bytesPerSecond: Long,
    ): Long {
        if (remainingBytes <= 0L) return 0L
        if (bytesPerSecond <= 0L) return -1L
        return remainingBytes / bytesPerSecond
    }
}
