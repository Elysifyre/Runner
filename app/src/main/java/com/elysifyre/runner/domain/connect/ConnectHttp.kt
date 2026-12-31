package com.elysifyre.runner.domain.connect

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/**
 * The little HTTP/1.1 Runner Connect needs on the socket: read one request, write one
 * response. Kept deliberately small — one request per connection, no chunked bodies.
 */
object ConnectHttp {
    /** A body larger than this is cut off with 413; the extension sends links, not files. */
    const val MAX_BODY_BYTES = 1 shl 20

    fun readRequest(input: InputStream): ConnectRequest? {
        val requestLine = input.readLine() ?: return null
        val parts = requestLine.split(' ')
        if (parts.size < 2) return null
        val headers = HashMap<String, String>()
        while (true) {
            val line = input.readLine() ?: break
            if (line.isEmpty()) break
            val name = line.substringBefore(':').trim().lowercase()
            if (line.indexOf(':') > 0) headers[name] = line.substringAfter(':').trim()
        }
        val length = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
        val body = ByteArray(length)
        var read = 0
        try {
            while (read < length) {
                val n = input.read(body, read, length - read)
                if (n < 0) throw EOFException("body cut short")
                read += n
            }
        } catch (e: EOFException) {
            return null
        }
        return ConnectRequest(parts[0].uppercase(), parts[1], headers, String(body, Charsets.UTF_8))
    }

    fun writeResponse(
        output: OutputStream,
        response: ConnectResponse,
    ) {
        val body = response.body.toByteArray(Charsets.UTF_8)
        val reason =
            when (response.status) {
                200 -> "OK"
                204 -> "No Content"
                400 -> "Bad Request"
                401 -> "Unauthorized"
                403 -> "Forbidden"
                404 -> "Not Found"
                405 -> "Method Not Allowed"
                else -> "Error"
            }
        val head =
            buildString {
                append("HTTP/1.1 ")
                    .append(response.status)
                    .append(' ')
                    .append(reason)
                    .append("\r\n")
                append("Content-Type: application/json; charset=utf-8\r\n")
                append("Content-Length: ").append(body.size).append("\r\n")
                append("Connection: close\r\n")
                response.extraHeaders.forEach { (name, value) ->
                    append(name).append(": ").append(value).append("\r\n")
                }
                append("\r\n")
            }
        output.write(head.toByteArray(Charsets.ISO_8859_1))
        output.write(body)
        output.flush()
    }

    /** One ISO-8859-1 line without its CRLF; headers are ASCII and the body is read as bytes. */
    private fun InputStream.readLine(): String? {
        val buffer = StringBuilder()
        while (true) {
            val c = read()
            if (c < 0) return if (buffer.isEmpty()) null else buffer.toString()
            if (c == '\n'.code) {
                if (buffer.isNotEmpty() && buffer.last() == '\r') buffer.setLength(buffer.length - 1)
                return buffer.toString()
            }
            if (buffer.length > 16_384) throw EOFException("line too long")
            buffer.append(c.toChar())
        }
    }
}
