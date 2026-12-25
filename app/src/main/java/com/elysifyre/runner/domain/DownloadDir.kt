package com.elysifyre.runner.domain

/**
 * Where aria2 writes downloads.
 *
 * aria2 only accepts real file paths, never `content://` URIs (docs/PLAN.md §4), so the choices
 * are the app's own external folder or — once the user granted "all files access" — a real folder
 * on shared storage. [PRESETS] covers the common ones; anything else can be typed in.
 */
object DownloadDir {
    /** The shared-storage root every preset and custom path lives under. */
    const val SHARED_ROOT = "/storage/emulated/0"

    /** Folders offered as presets, relative to [SHARED_ROOT]. */
    val PRESETS: List<String> = listOf("Download", "DCIM", "Movies", "Music", "Documents")

    /** The full path of a preset folder. */
    fun presetPath(name: String): String = "$SHARED_ROOT/$name"

    /**
     * True when [path] is a usable aria2 target: an absolute path on shared storage with no `.`
     * or `..` segments. It does not check that the folder exists — aria2 creates it.
     */
    fun isValidPath(path: String): Boolean {
        val trimmed = path.trim().trimEnd('/')
        if (trimmed.isEmpty() || trimmed == SHARED_ROOT) return false
        if (!trimmed.startsWith("$SHARED_ROOT/")) return false
        return trimmed.split('/').none { it == "." || it == ".." }
    }

    /** Trims a user-typed path the way it is stored (no trailing slash). */
    fun normalize(path: String): String = path.trim().trimEnd('/')
}
