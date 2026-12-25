package com.elysifyre.runner.data

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * Reads a `.torrent` file the user picked in the system file picker and encodes it the
 * way `aria2.addTorrent` wants it.
 *
 * aria2 only accepts the torrent's *content* over RPC (base64, one line) and cannot open a
 * `content://` Uri, so Runner reads the bytes itself and sends them on.
 */
object TorrentFiles {
    private const val TAG = "TorrentFiles"

    /** Every `.torrent` is a bencoded dictionary, so its first byte is `d`. */
    private const val BENCODE_DICT = 'd'.code.toByte()

    /** A real `.torrent` is a few KB; the cap stops a mis-picked video from being read whole. */
    const val MAX_BYTES: Int = 4 * 1024 * 1024

    /** True when [bytes] starts like a `.torrent` (a bencoded dictionary). */
    fun looksLikeTorrent(bytes: ByteArray): Boolean = bytes.isNotEmpty() && bytes[0] == BENCODE_DICT

    /** Single-line base64, which is what aria2's JSON-RPC accepts. */
    fun toBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    /**
     * Reads the picked file and returns its base64 content, or null when it cannot be read
     * or is not a torrent. Blocking: run it off the main thread.
     */
    fun readBase64(
        context: Context,
        uri: Uri,
    ): String? {
        val bytes =
            runCatching {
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
            }.onFailure { Log.w(TAG, "could not read $uri", it) }.getOrNull()
        if (bytes == null || !looksLikeTorrent(bytes)) return null
        return toBase64(bytes)
    }
}
