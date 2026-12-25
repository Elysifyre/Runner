package com.elysifyre.runner.data.aria2

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

/**
 * JSON-RPC 2.0 client for a local aria2c.
 *
 * Wire format (from the aria2 manual):
 *  - POST `http://127.0.0.1:<port>/jsonrpc`
 *  - body: `{"jsonrpc":"2.0","id":"…","method":"aria2.tellActive","params":["token:<secret>", …]}`
 *  - response: `{"id":"…","jsonrpc":"2.0","result":…}` or `{"error":{…}}`
 *
 * The RPC secret is the first positional parameter, prefixed with `token:`
 * (aria2's method-level authorization).
 *
 * All calls are blocking: callers run them off the main thread.
 */
class Aria2RpcClient(
    private val port: Int,
    private val secret: String,
    private val timeoutMs: Int = 5_000,
) {
    private val endpoint = "http://127.0.0.1:$port/jsonrpc"
    private var nextId = 0

    /** Thrown when aria2 answers with a JSON-RPC `error` object. */
    class RpcException(
        val code: Int,
        message: String,
    ) : Exception("aria2 RPC error $code: $message")

    // ---- methods ----

    fun getVersion(): JsonObject = call("aria2.getVersion").jsonObject

    fun getGlobalStat(): JsonObject = call("aria2.getGlobalStat").jsonObject

    fun addUri(
        uris: List<String>,
        options: Map<String, String> = emptyMap(),
    ): String =
        call("aria2.addUri", {
            // aria2.addUri takes the URIs as ONE array parameter: [token, [uri, …], options].
            add(buildJsonArray { uris.forEach { add(it) } })
        }, options).jsonPrimitive.content

    /**
     * Adds a BitTorrent download from the content of a `.torrent` file.
     *
     * The torrent is the file's *content*, base64-encoded on one line. The parameters are
     * positional: `[token, torrent, uris, options]` — `uris` are web seeds and Runner has
     * none, but the empty array has to be there because options come after it.
     */
    fun addTorrent(
        torrentBase64: String,
        options: Map<String, String> = emptyMap(),
    ): String =
        call("aria2.addTorrent", {
            add(torrentBase64)
            add(buildJsonArray {})
        }, options).jsonPrimitive.content

    /**
     * Adds the downloads described by a Metalink document (`.meta4` / `.metalink`).
     *
     * The document is base64-encoded and follows the token directly:
     * `[token, metalink, options]`. A Metalink may describe several files, so the answer is
     * the list of GIDs aria2 created.
     */
    fun addMetalink(
        metalinkBase64: String,
        options: Map<String, String> = emptyMap(),
    ): List<String> =
        call("aria2.addMetalink", {
            add(metalinkBase64)
        }, options).jsonArray.map { it.jsonPrimitive.content }

    /**
     * Changes one download's options (`aria2.changeOption`); answers `OK`.
     *
     * Only the options listed in aria2's "Input File" subsection are accepted (minus a few
     * exceptions). Runner only uses it for `out`, and only on a waiting/paused download —
     * changing an option of an *active* download makes aria2 restart it.
     */
    fun changeOption(
        gid: String,
        options: Map<String, String>,
    ): String = call("aria2.changeOption", { add(gid) }, options).jsonPrimitive.content

    /**
     * Changes global options at runtime (`aria2.changeGlobalOption`); answers `OK`.
     *
     * aria2 only accepts a subset of its options here — among them
     * `max-concurrent-downloads` and `max-overall-download-limit`, which is what Runner uses
     * so a new limit applies to running downloads without restarting the engine.
     */
    fun changeGlobalOption(options: Map<String, String>): String =
        call("aria2.changeGlobalOption", null, options).jsonPrimitive.content

    /**
     * Moves a download in the queue (`aria2.changePosition`); answers its new position.
     *
     * [how] is aria2's `POS_SET` / `POS_CUR` / `POS_END`. Runner nudges a *waiting* download
     * with `POS_CUR` ±1; aria2 only accepts waiting downloads here.
     */
    fun changePosition(
        gid: String,
        pos: Int,
        how: String = "POS_CUR",
    ): Int =
        call("aria2.changePosition", {
            add(gid)
            add(pos)
            add(how)
        }).jsonPrimitive.content.toInt()

    /** One download's own options (`aria2.getOption`), e.g. `max-download-limit`. */
    fun getOption(gid: String): JsonObject = call("aria2.getOption", { add(gid) }).jsonObject

    fun tellStatus(gid: String): JsonObject = call("aria2.tellStatus", { add(gid) }).jsonObject

    fun tellActive(): List<JsonObject> = call("aria2.tellActive").jsonArray.map { it.jsonObject }

    fun tellWaiting(
        offset: Int = 0,
        num: Int = 100,
    ): List<JsonObject> =
        call("aria2.tellWaiting", {
            add(offset)
            add(num)
        }).jsonArray.map { it.jsonObject }

    fun tellStopped(
        offset: Int = 0,
        num: Int = 100,
    ): List<JsonObject> =
        call("aria2.tellStopped", {
            add(offset)
            add(num)
        }).jsonArray.map { it.jsonObject }

    fun pause(gid: String): String = call("aria2.pause", { add(gid) }).jsonPrimitive.content

    fun unpause(gid: String): String = call("aria2.unpause", { add(gid) }).jsonPrimitive.content

    fun remove(gid: String): String = call("aria2.remove", { add(gid) }).jsonPrimitive.content

    /**
     * Removes a finished/error/removed task from aria2's result list.
     *
     * `aria2.remove` only accepts ACTIVE/WAITING/PAUSED downloads and answers
     * HTTP 400 "Active Download not found for GID#…" for a completed one;
     * `removeDownloadResult` is the call that makes a `complete` task disappear
     * from `tellStopped`.
     */
    fun removeDownloadResult(gid: String) = call("aria2.removeDownloadResult", { add(gid) })

    fun purgeDownloadResult() = call("aria2.purgeDownloadResult")

    fun pauseAll() = call("aria2.pauseAll")

    fun unpauseAll() = call("aria2.unpauseAll")

    // ---- transport ----

    /**
     * Sends one JSON-RPC request. [params] appends positional parameters
     * *after* the token parameter, which this method prepends.
     */
    private fun call(
        method: String,
        params: (JsonArrayBuilder.() -> Unit)? = null,
        options: Map<String, String> = emptyMap(),
    ): JsonElement {
        val id = (++nextId).toString()
        val body = buildRequest(id, method, params, options, secret)

        val bodyBytes = body.toByteArray(Charsets.UTF_8)

        val conn =
            (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                // aria2's RPC rejects a chunked request body ("Parse error"), so give the
                // body a fixed length instead of letting HttpURLConnection chunk it.
                setFixedLengthStreamingMode(bodyBytes.size)
            }
        conn.outputStream.use { out -> out.write(bodyBytes) }
        val code = conn.responseCode
        if (code != HttpURLConnection.HTTP_OK) {
            val errText =
                conn.errorStream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
            conn.disconnect()
            error("aria2 RPC HTTP $code for $method: $errText (request=$body)")
        }
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val obj = JSON.parseToJsonElement(text).jsonObject
        (obj["error"] as? JsonObject)?.let { err ->
            val code = (err["code"] as? JsonPrimitive)?.content?.toIntOrNull() ?: -1
            val message = (err["message"] as? JsonPrimitive)?.content ?: "unknown"
            throw RpcException(code, message)
        }
        return obj["result"] ?: error("aria2 RPC response has no result: $text")
    }

    companion object {
        val JSON =
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            }

        /**
         * Builds the JSON-RPC request body: `{"jsonrpc":"2.0","id":…,"method":…,"params":[token, …]}`.
         *
         * Kept separate from [call] so tests can assert the exact parameter shape aria2
         * requires (e.g. `aria2.addUri` wants the URIs as ONE array parameter).
         */
        internal fun buildRequest(
            id: String,
            method: String,
            params: (JsonArrayBuilder.() -> Unit)?,
            options: Map<String, String>,
            secret: String,
        ): String =
            buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", id)
                put("method", method)
                put(
                    "params",
                    buildJsonArray {
                        add("token:$secret")
                        params?.invoke(this)
                        if (options.isNotEmpty()) {
                            add(buildJsonObject { options.forEach { (k, v) -> put(k, v) } })
                        }
                    },
                )
            }.toString()

        /** Maps an aria2 JSON object to a primitive string map (RPC options). */
        fun JsonObject.stringMap(): Map<String, String> =
            entries.associate { (k, v) -> k to ((v as? JsonPrimitive)?.content ?: v.toString()) }
    }
}
