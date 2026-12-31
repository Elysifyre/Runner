package com.elysifyre.runner.domain.connect

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * The Runner Connect wire protocol (docs/PLAN.md §9.5): the local HTTP API the browser
 * extension talks to. Pure logic — the socket lives in `data/connect`, the engine behind the
 * [ConnectBackend] interface — so authorisation and routing are unit-tested.
 */
data class ConnectRequest(
    val method: String,
    val path: String,
    /** Header names lower-cased. */
    val headers: Map<String, String>,
    val body: String,
) {
    val origin: String? get() = headers["origin"]
    val authorization: String? get() = headers["authorization"]
}

data class ConnectResponse(
    val status: Int,
    val body: String = "",
    val extraHeaders: Map<String, String> = emptyMap(),
) {
    companion object {
        fun json(
            status: Int,
            payload: JsonElement,
            headers: Map<String, String> = emptyMap(),
        ) = ConnectResponse(status, payload.toString(), headers + ("Content-Type" to "application/json; charset=utf-8"))

        fun error(
            status: Int,
            message: String,
            headers: Map<String, String> = emptyMap(),
        ) = json(status, buildJsonObject { put("error", JsonPrimitive(message)) }, headers)
    }
}

/** What the extension asks Runner to queue: one direct link plus what the browser knows about it. */
data class ConnectTask(
    val url: String,
    val referer: String = "",
    val userAgent: String = "",
    val cookie: String = "",
    val filename: String = "",
    /** `Name: value` lines; aria2's per-task `header` takes one, so the first is used. */
    val headers: List<String> = emptyList(),
)

/** For the extension's badge: how much is going on. */
data class ConnectState(
    val active: Int,
    val downloadSpeed: Long,
    val uploadSpeed: Long,
)

/** The engine side of Connect; the data layer implements it over `DownloadRepository`. */
interface ConnectBackend {
    val appVersion: String

    /** Adds every task it can; the gid is null where aria2 refused an item. */
    fun addTasks(items: List<ConnectTask>): List<AddResult>

    fun state(): ConnectState

    fun pauseAll()

    fun resumeAll()

    data class AddResult(
        val url: String,
        val gid: String?,
        val error: String? = null,
    )
}

/** Decision 27 (§9.4 L6): only extension origins, only with the token, only on 127.0.0.1. */
object ConnectAuth {
    private val EXTENSION_ORIGINS = listOf("chrome-extension://", "moz-extension://")

    fun allowedOrigin(origin: String?): Boolean =
        origin != null && EXTENSION_ORIGINS.any { origin.startsWith(it) && origin.length > it.length }

    /** Constant-time comparison of the `Authorization: Bearer <token>` header against [token]. */
    fun tokenMatches(
        authorization: String?,
        token: String,
    ): Boolean {
        if (authorization == null || !authorization.startsWith("Bearer ", ignoreCase = true)) return false
        val presented = authorization.substring(7)
        if (presented.length != token.length) return false
        var diff = 0
        for (i in token.indices) diff = diff or (presented[i].code xor token[i].code)
        return diff == 0
    }

    /** Null when the request may go through; otherwise the response to send. */
    fun gate(
        request: ConnectRequest,
        token: String,
    ): ConnectResponse? {
        if (!allowedOrigin(request.origin)) return ConnectResponse.error(403, "origin not allowed", cors(request))
        if (!tokenMatches(request.authorization, token)) return ConnectResponse.error(401, "bad token", cors(request))
        return null
    }

    fun cors(request: ConnectRequest): Map<String, String> =
        mapOf(
            "Access-Control-Allow-Origin" to request.origin.orEmpty(),
            "Access-Control-Allow-Methods" to "GET, POST, OPTIONS",
            "Access-Control-Allow-Headers" to "Authorization, Content-Type",
            // Chrome's Private Network Access: an extension may call 127.0.0.1 from a public page.
            "Access-Control-Allow-Private-Network" to "true",
        )
}
