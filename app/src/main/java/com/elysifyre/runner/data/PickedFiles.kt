package com.elysifyre.runner.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.elysifyre.runner.domain.LinkImport
import java.io.ByteArrayOutputStream
import java.util.Base64

/** The two file kinds aria2 can add when the file's content is sent over RPC. */
enum class PickedFileKind { Torrent, Metalink }

/** A picked file: what it turned out to be, and its content as single-line base64. */
data class PickedFile(
    val kind: PickedFileKind,
    val base64: String,
)

/**
 * Reads a file the user picked in the system picker — a `.torrent` or a Metalink document
 * (`.meta4` / `.metalink`) — and encodes it the way `aria2.addTorrent` / `aria2.addMetalink`
 * wants it.
 *
 * aria2 only accepts the file's *content* over RPC (base64, one line) and cannot open a
 * `content://` Uri, so Runner reads the bytes itself and decides which of the two it is.
 */
object PickedFiles {
    private const val TAG = "PickedFiles"

    /** Every `.torrent` is a bencoded dictionary, so its first byte is `d`. */
    private const val BENCODE_DICT = 'd'.code.toByte()

    /** A Metalink document is XML whose root element carries this name. */
    private const val METALINK_MARK = "<metalink"

    /** How far in to look for the root element (skips a BOM, comments and the XML prologue). */
    private const val METALINK_HEAD = 1024

    /** These files are a few KB; the cap stops a mis-picked video from being read whole. */
    const val MAX_BYTES: Int = 4 * 1024 * 1024

    /** Which kind of file [bytes] is, or null when it is neither of the two. */
    fun kindOf(bytes: ByteArray): PickedFileKind? {
        if (bytes.isEmpty()) return null
        if (bytes[0] == BENCODE_DICT) return PickedFileKind.Torrent
        val head = String(bytes, 0, minOf(bytes.size, METALINK_HEAD), Charsets.UTF_8)
        if (head.contains(METALINK_MARK, ignoreCase = true)) return PickedFileKind.Metalink
        return null
    }

    /** Single-line base64, which is what aria2's JSON-RPC accepts. */
    fun toBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    /**
     * Reads the picked file and returns its kind and base64 content, or null when it cannot be
     * read or is neither a torrent nor a Metalink. Blocking: run it off the main thread.
     */
    fun read(
        context: Context,
        uri: Uri,
    ): PickedFile? {
        val bytes =
            runCatching { readBytes(context, uri) }
                .onFailure { Log.w(TAG, "could not read $uri", it) }
                .getOrNull()
        if (bytes == null) return null
        val kind = kindOf(bytes) ?: return null
        return PickedFile(kind, toBase64(bytes))
    }

    /**
     * Reads a `.txt` link list or an aria2 input file and returns its links.
     *
     * Null when the file cannot be read; an empty list when it has no links. Blocking: run it
     * off the main thread.
     */
    fun readLinks(
        context: Context,
        uri: Uri,
    ): List<String>? {
        val bytes =
            runCatching { readBytes(context, uri) }
                .onFailure { Log.w(TAG, "could not read $uri", it) }
                .getOrNull() ?: return null
        return LinkImport.linksOnly(String(bytes, Charsets.UTF_8))
    }

    private fun readBytes(
        context: Context,
        uri: Uri,
    ): ByteArray? =
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BYTES) error("picked file is larger than $MAX_BYTES bytes")
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
}
