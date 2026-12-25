package com.elysifyre.runner.data.aria2

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** One aria2 notification: `aria2.onDownloadComplete` and friends, with the task's gid. */
data class Aria2Event(
    val method: String,
    val gid: String?,
)

/** Parses aria2's WebSocket messages (docs/PLAN.md §9.8 R1). */
object Aria2Events {
    /**
     * Reads one notification; null for anything that is not one.
     *
     * aria2 answers a WebSocket Ping frame with `{"id":null,…,"error":{"code":-32600,…}}` — that
     * reply carries no `method` and is ignored here (the socket sends no pings either).
     */
    fun parse(text: String): Aria2Event? {
        val obj = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        val method = obj["method"]?.let { (it as? JsonPrimitive)?.contentOrNull } ?: return null
        val params = obj["params"] as? JsonArray
        val first = params?.firstOrNull() as? JsonObject
        val gid = first?.get("gid")?.let { (it as? JsonPrimitive)?.contentOrNull }
        return Aria2Event(method, gid)
    }
}

/**
 * Subscribes to aria2's JSON-RPC notifications over a WebSocket and reconnects on its own.
 *
 * Notifications are state changes only (start / pause / complete / error …) — aria2 pushes no
 * progress updates, so the UI keeps polling for speed and percentage (see
 * `rememberDownloadSnapshot`). Events that happened before the connection was up are not
 * replayed, which is why [connected] fires on every (re)connect: the caller resyncs the whole
 * task list then.
 */
class Aria2EventSocket(
    private val port: () -> Int,
) {
    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .build()

    private val _events =
        MutableSharedFlow<Aria2Event>(extraBufferCapacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<Aria2Event> = _events.asSharedFlow()

    private val _connected =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val connected: SharedFlow<Unit> = _connected.asSharedFlow()

    private var job: Job? = null

    /** Starts the connect/reconnect loop in [scope]; calling it twice keeps the first loop. */
    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return
        job =
            scope.launch(Dispatchers.IO) {
                var backoffMs = INITIAL_BACKOFF_MS
                while (isActive) {
                    val opened = connectOnce()
                    if (opened) backoffMs = INITIAL_BACKOFF_MS
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                }
            }
    }

    /** Suspends until the socket closes or fails; true when it had opened. */
    private suspend fun connectOnce(): Boolean =
        suspendCancellableCoroutine { cont ->
            val rpcPort = port()
            val request = Request.Builder().url("ws://127.0.0.1:$rpcPort/jsonrpc").build()
            var opened = false
            val socket =
                client.newWebSocket(
                    request,
                    object : WebSocketListener() {
                        override fun onOpen(
                            webSocket: WebSocket,
                            response: Response,
                        ) {
                            opened = true
                            Log.i(TAG, "ws connected on port $rpcPort")
                            _connected.tryEmit(Unit)
                        }

                        override fun onMessage(
                            webSocket: WebSocket,
                            text: String,
                        ) {
                            Aria2Events.parse(text)?.let { event ->
                                Log.d(TAG, "event ${event.method} ${event.gid.orEmpty()}")
                                _events.tryEmit(event)
                            }
                        }

                        override fun onClosing(
                            webSocket: WebSocket,
                            code: Int,
                            reason: String,
                        ) {
                            webSocket.close(NORMAL_CLOSURE, null)
                        }

                        override fun onClosed(
                            webSocket: WebSocket,
                            code: Int,
                            reason: String,
                        ) {
                            if (cont.isActive) cont.resume(opened)
                        }

                        override fun onFailure(
                            webSocket: WebSocket,
                            t: Throwable,
                            response: Response?,
                        ) {
                            Log.d(TAG, "ws closed: ${t.message}")
                            if (cont.isActive) cont.resume(opened)
                        }
                    },
                )
            cont.invokeOnCancellation { socket.cancel() }
        }

    private companion object {
        const val TAG = "Aria2EventSocket"
        const val INITIAL_BACKOFF_MS = 1_000L
        const val MAX_BACKOFF_MS = 30_000L
        const val NORMAL_CLOSURE = 1000
    }
}
