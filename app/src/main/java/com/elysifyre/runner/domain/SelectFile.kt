package com.elysifyre.runner.domain

/**
 * aria2's `select-file` option (docs/PLAN.md 12.8): which torrent files to download, as
 * 1-based indices and ranges (`"1,3-5"`). Empty means every file.
 *
 * The picker sends the chosen indices; this turns them into the compact range form aria2
 * expects and validates the text the user may have typed instead.
 */
object SelectFile {
    /** `select-file` accepts comma separated indices and `a-b` ranges. */
    private val TOKEN = Regex("^\\d+(-\\d+)?$")

    /** True when [value] is blank (all files) or a well-formed aria2 `select-file` value. */
    fun isValid(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return true
        return trimmed.split(',').all { token ->
            val text = token.trim()
            if (!TOKEN.matches(text)) return@all false
            val parts = text.split('-')
            val from = parts[0].toInt()
            if (from < 1) return@all false
            val to = parts.getOrNull(1)?.toInt() ?: from
            to >= from
        }
    }

    /**
     * Compacts 1-based file indices into aria2's range form, e.g. `[1,2,3,5]` → `"1-3,5"`.
     * Returns "" for an empty list (which means "all files").
     */
    fun fromIndices(indices: Collection<Int>): String {
        val sorted = indices.filter { it >= 1 }.distinct().sorted()
        if (sorted.isEmpty()) return ""
        val parts = mutableListOf<String>()
        var start = sorted.first()
        var prev = start
        for (index in sorted.drop(1)) {
            if (index == prev + 1) {
                prev = index
            } else {
                parts += if (start == prev) "$start" else "$start-$prev"
                start = index
                prev = index
            }
        }
        parts += if (start == prev) "$start" else "$start-$prev"
        return parts.joinToString(",")
    }

    /** The indices a `select-file` value names, or an empty set when it is blank/invalid. */
    fun toIndices(value: String): Set<Int> {
        if (!isValid(value)) return emptySet()
        val out = mutableSetOf<Int>()
        for (token in value.trim().split(',')) {
            val text = token.trim()
            if (text.isEmpty()) continue
            val parts = text.split('-')
            val from = parts[0].toInt()
            val to = parts.getOrNull(1)?.toInt() ?: from
            for (i in from..to) out += i
        }
        return out
    }
}
