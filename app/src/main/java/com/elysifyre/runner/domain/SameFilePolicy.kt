package com.elysifyre.runner.domain

/**
 * What aria2 should do when the target file already exists.
 *
 * aria2 has two switches for this (`auto-file-renaming`, `allow-overwrite`); the three policies
 * Runner offers are combinations of them. "Ask" is not an aria2 option — it would be an app-level
 * check before adding a task and is not implemented yet (docs/PLAN.md stage 12.3).
 */
enum class SameFilePolicy(
    /** aria2 `auto-file-renaming`: keep both files, the new one gets a `.1` style name. */
    val autoFileRenaming: Boolean,
    /** aria2 `allow-overwrite`: replace the existing file. */
    val allowOverwrite: Boolean,
) {
    /** Keep both files (aria2's default). */
    Rename(autoFileRenaming = true, allowOverwrite = false),

    /** Replace the existing file. */
    Overwrite(autoFileRenaming = false, allowOverwrite = true),

    /** Leave the existing file alone; the new download fails with "file already exists". */
    Skip(autoFileRenaming = false, allowOverwrite = false),
    ;

    companion object {
        /** Parses the stored name; anything unknown falls back to [Rename]. */
        fun fromName(name: String?): SameFilePolicy = entries.firstOrNull { it.name == name } ?: Rename
    }
}
