package com.elysifyre.runner.data.aria2

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks down the JSON-RPC request shape aria2 requires.
 *
 * The `aria2.addUri` URI list must be ONE array parameter (`[token, ["url"]]`),
 * not the URIs spread over params — aria2 answers HTTP 400
 * "The parameter at 0 has wrong type." otherwise.
 */
class Aria2RpcClientTest {
    private val secret = "s3cr3t"

    private fun params(body: String): JsonArray =
        Aria2RpcClient.JSON
            .parseToJsonElement(body)
            .jsonObject["params"]!!
            .jsonArray

    @Test
    fun addUriWrapsUrisInASingleArrayParameter() {
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.addUri",
                params = { add(buildJsonArray { add("https://example.com/a.zip") }) },
                options = emptyMap(),
                secret = secret,
            )
        val p = params(body)
        assertEquals("token:$secret", (p[0] as JsonPrimitive).content)
        val uris = p[1] as JsonArray // <-- must be an array, not a string
        assertEquals("https://example.com/a.zip", (uris[0] as JsonPrimitive).content)
    }

    @Test
    fun addUriAppendsOptionsAsLastParameter() {
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.addUri",
                params = { add(buildJsonArray { add("https://example.com/a.zip") }) },
                options = mapOf("dir" to "/tmp"),
                secret = secret,
            )
        val options = params(body)[2] as JsonObject
        assertEquals("/tmp", (options["dir"] as JsonPrimitive).content)
    }

    @Test
    fun simpleMethodsCarryToken() {
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.getVersion",
                params = null,
                options = emptyMap(),
                secret = secret,
            )
        assertEquals("token:$secret", (params(body)[0] as JsonPrimitive).content)
        assertEquals(1, params(body).size)
    }

    @Test
    fun removeDownloadResultSendsTheGidAsAPlainString() {
        // A completed task is not an active download: aria2.remove would answer
        // HTTP 400 "Active Download not found for GID#…", so the completed page
        // must use removeDownloadResult with the gid as one plain string param.
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.removeDownloadResult",
                params = { add("5a3347c86e478a3d") },
                options = emptyMap(),
                secret = secret,
            )
        val obj = Aria2RpcClient.JSON.parseToJsonElement(body).jsonObject
        assertEquals("aria2.removeDownloadResult", (obj["method"] as JsonPrimitive).content)
        val p = params(body)
        assertEquals("token:$secret", (p[0] as JsonPrimitive).content)
        assertEquals("5a3347c86e478a3d", (p[1] as JsonPrimitive).content)
    }

    @Test
    fun addTorrentSendsTheBase64ThenAnEmptyUrisArray() {
        // aria2.addTorrent([secret, ]torrent, [uris[, options]]) — the torrent goes as the
        // base64 of the file content and the uris array has to be there (empty) so that an
        // options object, when given, lands in the right position.
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.addTorrent",
                params = {
                    add("ZDM6YWJjZQ==")
                    add(buildJsonArray {})
                },
                options = mapOf("dir" to "/tmp"),
                secret = secret,
            )
        val p = params(body)
        assertEquals("token:$secret", (p[0] as JsonPrimitive).content)
        assertEquals("ZDM6YWJjZQ==", (p[1] as JsonPrimitive).content)
        assertEquals(0, (p[2] as JsonArray).size)
        assertEquals("/tmp", ((p[3] as JsonObject)["dir"] as JsonPrimitive).content)
    }

    @Test
    fun addMetalinkSendsTheBase64ThenOptions() {
        // aria2.addMetalink([secret, ]metalink[, options[, position]]) — the document follows
        // the token directly, so options are the third parameter.
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.addMetalink",
                params = { add("PD9tZXRhbGluaz4=") },
                options = mapOf("dir" to "/tmp"),
                secret = secret,
            )
        val p = params(body)
        assertEquals("token:$secret", (p[0] as JsonPrimitive).content)
        assertEquals("PD9tZXRhbGluaz4=", (p[1] as JsonPrimitive).content)
        assertEquals("/tmp", ((p[2] as JsonObject)["dir"] as JsonPrimitive).content)
    }

    @Test
    fun changeOptionSendsTheGidThenTheOptionObject() {
        // aria2.changeOption([secret, ]gid, options) — used to rename a waiting/paused download.
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.changeOption",
                params = { add("5a3347c86e478a3d") },
                options = mapOf("out" to "report.pdf"),
                secret = secret,
            )
        val p = params(body)
        assertEquals("token:$secret", (p[0] as JsonPrimitive).content)
        assertEquals("5a3347c86e478a3d", (p[1] as JsonPrimitive).content)
        assertEquals("report.pdf", ((p[2] as JsonObject)["out"] as JsonPrimitive).content)
    }

    @Test
    fun changeGlobalOptionSendsOnlyTheTokenThenTheOptions() {
        // aria2.changeGlobalOption([secret, ]options) — used for the live speed limit and the
        // parallel-download count, so the change reaches downloads already in flight.
        val body =
            Aria2RpcClient.buildRequest(
                id = "1",
                method = "aria2.changeGlobalOption",
                params = null,
                options = mapOf("max-overall-download-limit" to "512K", "max-concurrent-downloads" to "2"),
                secret = secret,
            )
        val p = params(body)
        assertEquals(2, p.size)
        assertEquals("token:$secret", (p[0] as JsonPrimitive).content)
        val opts = p[1] as JsonObject
        assertEquals("512K", (opts["max-overall-download-limit"] as JsonPrimitive).content)
        assertEquals("2", (opts["max-concurrent-downloads"] as JsonPrimitive).content)
    }

    @Test
    fun requestCarriesJsonRpcVersionAndId() {
        val body =
            Aria2RpcClient.buildRequest("42", "aria2.getVersion", null, emptyMap(), secret)
        val obj = Aria2RpcClient.JSON.parseToJsonElement(body).jsonObject
        assertEquals("2.0", (obj["jsonrpc"] as JsonPrimitive).content)
        assertEquals("42", (obj["id"] as JsonPrimitive).content)
        assertEquals("aria2.getVersion", (obj["method"] as JsonPrimitive).content)
        assertTrue(body.contains("\"params\""))
    }
}
