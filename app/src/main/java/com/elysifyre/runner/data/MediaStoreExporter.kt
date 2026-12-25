package com.elysifyre.runner.data

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File

/**
 * Copies a finished download from aria2's private directory into the public
 * Downloads collection (MediaStore), so other apps and the file manager can see it.
 *
 * Writing to `MediaStore.Downloads` needs no storage permission on API 29+; the
 * file is read from `context.getExternalFilesDir(DIRECTORY_DOWNLOADS)` (the app's
 * own directory), which is readable without any permission.
 */
object MediaStoreExporter {
    private const val TAG = "MediaStoreExporter"

    /**
     * Copies [file] into the public Downloads collection under [name] (the file's own name
     * when no name is given — the "save as" dialog edits it).
     *
     * Returns the created display name, or null on failure. Blocking: run on IO.
     */
    fun export(
        context: Context,
        file: File,
        name: String = file.name,
    ): String? {
        if (!file.isFile) return null
        val displayName = name.trim().ifEmpty { file.name }
        val resolver = context.contentResolver
        // MediaStore renames a duplicate DISPLAY_NAME to "name (1).ext", so drop the
        // previous export of this same name first to keep /Download tidy.
        runCatching {
            resolver.delete(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                arrayOf(displayName, "${Environment.DIRECTORY_DOWNLOADS}%"),
            )
        }.onFailure { Log.w(TAG, "could not remove previous export of $displayName", it) }
        val values =
            ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, guessMime(displayName))
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return null
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            displayName
        } catch (e: Exception) {
            Log.w(TAG, "export failed", e)
            resolver.delete(uri, null, null)
            null
        }
    }

    private fun guessMime(name: String): String =
        when (name.substringAfterLast('.', "").lowercase()) {
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "mp4" -> "video/mp4"
            "mp3" -> "audio/mpeg"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            else -> "application/octet-stream"
        }
}
