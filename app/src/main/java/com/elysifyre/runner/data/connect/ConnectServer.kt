package com.elysifyre.runner.data.connect

import android.content.Context
import android.util.Log
import com.elysifyre.runner.data.net.LocalAddress
import com.elysifyre.runner.domain.connect.ConnectBackend
import com.elysifyre.runner.domain.connect.ConnectHttp
import com.elysifyre.runner.domain.connect.ConnectResponse
import com.elysifyre.runner.domain.connect.ConnectRouter
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Runner Connect's HTTP listener: a `ServerSocket` on 127.0.0.1 only (never on the LAN —
 * that is aria2 RPC's `rpc-listen-all`), one short thread per connection.
 */
class ConnectServer(
    private val token: () -> String,
    private val backend: ConnectBackend,
) {
    private var serverSocket: ServerSocket? = null
    private val workers = Executors.newCachedThreadPool { r -> Thread(r, "runner-connect").apply { isDaemon = true } }

    /** The port actually bound; 0 while stopped. */
    val port: Int
        get() = serverSocket?.localPort ?: 0

    @Synchronized
    fun start(): Int {
        if (serverSocket != null) return port
        val socket = ServerSocket()
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0))
        serverSocket = socket
        Thread({
            while (!socket.isClosed) {
                val client =
                    try {
                        socket.accept()
                    } catch (e: Exception) {
                        break
                    }
                workers.execute { serve(client) }
            }
        }, "runner-connect-accept").apply {
            isDaemon = true
            start()
        }
        Log.i(TAG, "listening on 127.0.0.1:$port")
        return port
    }

    private fun serve(client: Socket) {
        runCatching {
            client.use { s ->
                s.soTimeout = 10_000
                val input = BufferedInputStream(s.getInputStream())
                val output = BufferedOutputStream(s.getOutputStream())
                val request = ConnectHttp.readRequest(input)
                val response =
                    if (request ==
                        null
                    ) {
                        ConnectResponse.error(400, "bad request")
                    } else {
                        ConnectRouter.handle(request, token(), backend)
                    }
                ConnectHttp.writeResponse(output, response)
            }
        }.onFailure { Log.w(TAG, "request failed: ${it.message}") }
    }

    @Synchronized
    fun stop() {
        serverSocket?.let { runCatching { it.close() } }
        serverSocket = null
    }

    private companion object {
        const val TAG = "RunnerConnect"
    }
}

/** Process-wide handle: started with the engine, stopped when the user switches it off. */
object RunnerConnect {
    @Volatile private var server: ConnectServer? = null

    @Volatile private var store: ConnectStore? = null

    fun store(context: Context): ConnectStore = store ?: ConnectStore(context.applicationContext).also { store = it }

    /** The connection code the extension needs (`port:token`); empty while Connect is off. */
    fun connectionCode(context: Context): String {
        val running = server ?: return ""
        return "${running.port}:${store(context).token}"
    }

    /** True when the listener is up. */
    fun isRunning(): Boolean = server != null

    /** Starts or stops the listener so it matches the switch. */
    @Synchronized
    fun sync(context: Context) {
        val app = context.applicationContext
        if (store(app).enabled && server == null) {
            server = ConnectServer({ store(app).token }, RunnerConnectBackend(app)).also { it.start() }
        } else if (!store(app).enabled) {
            server?.stop()
            server = null
        }
    }

    /** `http://<lan ip>` when the device has one; null offline. */
    fun lanAddress(): String? = LocalAddress.lanIpv4()?.let { "http://$it" }
}
