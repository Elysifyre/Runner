package com.elysifyre.runner.domain

/**
 * Reads the files Runner itself imports (docs/PLAN.md 12.8 "导入/导出"): a `.txt` link list and
 * aria2's own input file (`--input-file`, the format `aria2.session` uses).
 *
 * An aria2 input file is blocks separated by blank lines: one URI per line and `name=value`
 * options under it. Only the URI is taken — Runner's per-task options are not carried across,
 * because most of the keys aria2 accepts there are not valid for `aria2.addUri` options either.
 */
object LinkImport {
    /** What the import found: the links and the number of lines/blocks that were ignored. */
    data class Result(
        val links: List<String>,
        val skipped: Int,
    )

    /**
     * Links from either a plain text file (one link per line, `#` comments and blank lines
     * ignored) or an aria2 input file. Both shapes are accepted by the same pass: a line that
     * is a supported link is taken, an option line (`out=…`) is not a link and is ignored.
     */
    fun parse(text: String): Result {
        val links = mutableListOf<String>()
        var skipped = 0
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (line.contains('=') && !Links.isSupported(line)) {
                // an aria2 option line such as `out=file.zip` — part of the block above
                continue
            }
            if (Links.isSupported(line)) {
                links += line
            } else {
                skipped++
            }
        }
        return Result(links.distinct(), skipped)
    }

    /** The links of a text file as a single aria2 `addUri` batch, in file order. */
    fun linksOnly(text: String): List<String> = parse(text).links
}
