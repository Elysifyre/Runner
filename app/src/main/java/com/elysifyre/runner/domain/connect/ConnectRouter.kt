package com.elysifyre.runner.domain.connect

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Maps a authorised request onto the [ConnectBackend] (docs/PLAN.md §9.5 endpoint list). */
object ConnectRouter {
    const val API_VERSION = 1

    private val json = Json { ignoreUnknownKeys = true }

    fun handle(
        request: ConnectRequest,
        token: String,
        backend: ConnectBackend,
    ): ConnectResponse {
        val denied = ConnectAuth.gate(request, token)
        if (denied != null) return denied
        val headers = ConnectAuth.cors(request)
        if (request.method == "OPTIONS") return ConnectResponse(204, "", headers)
        return try {
            route(request, backend, headers)
        } catch (e: Exception) {
            ConnectResponse.error(500, e.message ?: e.javaClass.simpleName, headers)
        }
    }

    private fun route(
        request: ConnectRequest,
        backend: ConnectBackend,
        headers: Map<String, String>,
    ): ConnectResponse =
        when (request.path.substringBefore('?')) {
            "/api/v1/ping" -> {
                if (request.method != "GET") return methodNotAllowed(headers)
                ConnectResponse.json(
                    200,
                    buildJsonObject {
                        put("app", "runner")
                        put("version", backend.appVersion)
                        put("api", API_VERSION)
                    },
                    headers,
                )
            }
            "/api/v1/tasks" -> {
                if (request.method != "POST") return methodNotAllowed(headers)
                val items = parseTasks(request.body) ?: return ConnectResponse.error(400, "bad body", headers)
                if (items.isEmpty()) return ConnectResponse.error(400, "no items", headers)
                val results = backend.addTasks(items)
                ConnectResponse.json(
                    200,
                    buildJsonObject {
                        put("added", JsonArray(results.filter { it.gid != null }.map { JsonPrimitive(it.gid!!) }))
                        put(
                            "failed",
                            JsonArray(
                                results.filter { it.gid == null }.map { r ->
                                    buildJsonObject {
                                        put("url", r.url)
                                        put("error", r.error ?: "refused")
                                    }
                                },
                            ),
                        )
                    },
                    headers,
                )
            }
            "/api/v1/state" -> {
                if (request.method != "GET") return methodNotAllowed(headers)
                val state = backend.state()
                ConnectResponse.json(
                    200,
                    buildJsonObject {
                        put("active", state.active)
                        put("downloadSpeed", state.downloadSpeed)
                        put("uploadSpeed", state.uploadSpeed)
                    },
                    headers,
                )
            }
            "/api/v1/remote" -> {
                if (request.method != "POST") return methodNotAllowed(headers)
                val action =
                    json
                        .parseToJsonElement(
                            request.body.ifBlank { "{}" },
                        ).jsonObject["action"]
                        ?.jsonPrimitive
                        ?.content
                when (action) {
                    "pause" -> backend.pauseAll()
                    "resume" -> backend.resumeAll()
                    else -> return ConnectResponse.error(400, "action must be pause or resume", headers)
                }
                ConnectResponse.json(200, buildJsonObject { put("ok", true) }, headers)
            }
            else -> ConnectResponse.error(404, "unknown path", headers)
        }

    private fun methodNotAllowed(headers: Map<String, String>) =
        ConnectResponse.error(405, "method not allowed", headers)

    /** Null when the body is not the `{items:[…]}` shape the protocol defines. */
    fun parseTasks(body: String): List<ConnectTask>? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val items = root["items"] as? JsonArray ?: return null
        return items.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val url = obj.string("url")
            if (url.isBlank()) return@mapNotNull null
            ConnectTask(
                url = url,
                referer = obj.string("referer"),
                userAgent = obj.string("userAgent"),
                cookie = obj.string("cookie"),
                filename = obj.string("filename"),
                headers = obj.headers(),
            )
        }
    }

    private fun JsonObject.string(key: String): String = (this[key] as? JsonPrimitive)?.content?.trim().orEmpty()

    /** `headers` may be an object (`{"X-A":"1"}`) or an array of `Name: value` lines. */
    private fun JsonObject.headers(): List<String> =
        when (val value = this["headers"]) {
            is JsonObject -> value.map { (name, v) -> "$name: ${(v as? JsonPrimitive)?.content.orEmpty()}" }
            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.content }
            else -> emptyList()
        }
}
