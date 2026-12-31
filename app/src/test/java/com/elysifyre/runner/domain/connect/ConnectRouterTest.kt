package com.elysifyre.runner.domain.connect

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectRouterTest {
    private val backend =
        object : ConnectBackend {
            override val appVersion = "0.8.0"
            val added = mutableListOf<List<ConnectTask>>()
            var action = ""

            override fun addTasks(items: List<ConnectTask>): List<ConnectBackend.AddResult> {
                added += items
                return items.map { ConnectBackend.AddResult(it.url, "gid-" + it.url) }
            }

            override fun state() = ConnectState(active = 2, downloadSpeed = 4096, uploadSpeed = 0)

            override fun pauseAll() {
                action = "pause"
            }

            override fun resumeAll() {
                action = "resume"
            }
        }
    private val token = "t0k"
    private val ext = mapOf("origin" to "chrome-extension://abcdef", "authorization" to "Bearer $token")

    private fun req(
        method: String,
        path: String,
        headers: Map<String, String> = ext,
        body: String = "",
    ) = ConnectRequest(method, path, headers, body)

    private fun body(res: ConnectResponse) = Json.parseToJsonElement(res.body).jsonObject

    @Test
    fun onlyExtensionOriginsAreAllowed() {
        assertTrue(ConnectAuth.allowedOrigin("chrome-extension://abc"))
        assertTrue(ConnectAuth.allowedOrigin("moz-extension://abc"))
        assertEquals(false, ConnectAuth.allowedOrigin("chrome-extension://"))
        assertEquals(false, ConnectAuth.allowedOrigin("https://example.com"))
        assertEquals(false, ConnectAuth.allowedOrigin(null))
        assertEquals(403, ConnectRouter.handle(req("GET", "/api/v1/ping", ext - "origin"), token, backend).status)
    }

    @Test
    fun theTokenMustMatchExactly() {
        assertTrue(ConnectAuth.tokenMatches("Bearer t0k", token))
        assertTrue(ConnectAuth.tokenMatches("bearer t0k", token))
        assertEquals(false, ConnectAuth.tokenMatches("Bearer t0k ", token))
        assertEquals(
            401,
            ConnectRouter
                .handle(
                    req("GET", "/api/v1/ping", ext + ("authorization" to "Bearer nope")),
                    token,
                    backend,
                ).status,
        )
        assertEquals(
            401,
            ConnectRouter.handle(req("GET", "/api/v1/ping", ext - "authorization"), token, backend).status,
        )
    }

    @Test
    fun preflightAnswers204WithCorsHeaders() {
        val res = ConnectRouter.handle(req("OPTIONS", "/api/v1/tasks"), token, backend)
        assertEquals(204, res.status)
        assertEquals("chrome-extension://abcdef", res.extraHeaders["Access-Control-Allow-Origin"])
        assertEquals("true", res.extraHeaders["Access-Control-Allow-Private-Network"])
    }

    @Test
    fun pingReportsVersionAndApi() {
        val res = ConnectRouter.handle(req("GET", "/api/v1/ping"), token, backend)
        assertEquals(200, res.status)
        assertEquals("runner", body(res)["app"]!!.jsonPrimitive.content)
        assertEquals("0.8.0", body(res)["version"]!!.jsonPrimitive.content)
        assertEquals(1, body(res)["api"]!!.jsonPrimitive.content.toInt())
    }

    @Test
    fun tasksAreParsedAndQueuedOnePerItem() {
        val body =
            """{"items":[{"url":"https://e.com/a","referer":"https://e.com/","userAgent":"UA","cookie":"c=1",""" +
                """"filename":"a.bin","headers":{"X-A":"1"}},{"url":"https://e.com/b","headers":["X-B: 2"]}]}"""
        val res = ConnectRouter.handle(req("POST", "/api/v1/tasks", body = body), token, backend)
        assertEquals(200, res.status)
        val items = backend.added.single()
        assertEquals(2, items.size)
        assertEquals("https://e.com/", items[0].referer)
        assertEquals("a.bin", items[0].filename)
        assertEquals(listOf("X-A: 1"), items[0].headers)
        assertEquals(listOf("X-B: 2"), items[1].headers)
        assertEquals(2, body(res)["added"]!!.jsonArray.size)
    }

    @Test
    fun badTaskBodiesAreRejected() {
        assertEquals(400, ConnectRouter.handle(req("POST", "/api/v1/tasks", body = "nope"), token, backend).status)
        val empty = req("POST", "/api/v1/tasks", body = """{"items":[]}""")
        assertEquals(400, ConnectRouter.handle(empty, token, backend).status)
        assertNull(ConnectRouter.parseTasks("""{"nope":1}"""))
    }

    @Test
    fun failedItemsAreReportedSeparately() {
        val failing =
            object : ConnectBackend by backend {
                override fun addTasks(items: List<ConnectTask>) =
                    listOf(
                        ConnectBackend.AddResult(items[0].url, "g1"),
                        ConnectBackend.AddResult(items[1].url, null, "boom"),
                    )
            }
        val res =
            ConnectRouter.handle(
                req(
                    "POST",
                    "/api/v1/tasks",
                    body = """{"items":[{"url":"https://e.com/a"},{"url":"https://e.com/b"}]}""",
                ),
                token,
                failing,
            )
        assertEquals(1, body(res)["added"]!!.jsonArray.size)
        assertEquals(
            "boom",
            body(res)["failed"]!!
                .jsonArray[0]
                .jsonObject["error"]!!
                .jsonPrimitive.content,
        )
    }

    @Test
    fun stateAndRemoteWork() {
        assertEquals(
            2,
            body(
                ConnectRouter.handle(req("GET", "/api/v1/state"), token, backend),
            )["active"]!!.jsonPrimitive.content.toInt(),
        )
        assertEquals(
            200,
            ConnectRouter.handle(req("POST", "/api/v1/remote", body = """{"action":"pause"}"""), token, backend).status,
        )
        assertEquals("pause", backend.action)
        assertEquals(
            400,
            ConnectRouter.handle(req("POST", "/api/v1/remote", body = """{"action":"x"}"""), token, backend).status,
        )
    }

    @Test
    fun unknownPathsAndWrongMethods() {
        assertEquals(404, ConnectRouter.handle(req("GET", "/api/v1/nope"), token, backend).status)
        assertEquals(405, ConnectRouter.handle(req("POST", "/api/v1/ping"), token, backend).status)
    }
}
