package com.elysifyre.runner.data

import java.io.File

/**
 * File-system helpers for a download that aria2 has not finished yet.
 *
 * aria2 names a download's partial file and its `*.aria2` control file after the download's
 * `out` option, so renaming a download means renaming those two files too.
 */
object DownloadFiles {
    private const val CONTROL_SUFFIX = ".aria2"

    /**
     * True when [name] is a plain file name: no directory separator, not a dot name, and not
     * something aria2 would read as its own control file.
     */
    fun isValidName(name: String): Boolean =
        name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.endsWith(CONTROL_SUFFIX)

    /**
     * Renames the bytes aria2 has already written under [oldName] to [newName] — the partial
     * file and its `*.aria2` control file — so that a changed `out` option resumes the same
     * data instead of starting the download over.
     *
     * Returns false when a file with the target name already exists. A missing source file is
     * not a failure: it just means aria2 has not written anything yet.
     */
    fun renamePartial(
        dir: String,
        oldName: String,
        newName: String,
    ): Boolean {
        if (!isValidName(newName)) return false
        val directory = File(dir)
        val from = File(directory, oldName)
        val to = File(directory, newName)
        val fromControl = File(directory, oldName + CONTROL_SUFFIX)
        val toControl = File(directory, newName + CONTROL_SUFFIX)
        if (to.exists() || toControl.exists()) return false
        if (from.exists() && !from.renameTo(to)) return false
        if (fromControl.exists() && !fromControl.renameTo(toControl)) return false
        return true
    }
}
