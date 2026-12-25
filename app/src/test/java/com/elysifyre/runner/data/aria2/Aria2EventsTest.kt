package com.elysifyre.runner.data.aria2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Aria2EventsTest {
    @Test
    fun downloadCompleteNotification() {
        val event =
            Aria2Events.parse(
                """{"jsonrpc":"2.0","method":"aria2.onDownloadComplete","params":[{"gid":"d71dab72a855fcec"}]}""",
            )
        assertEquals("aria2.onDownloadComplete", event?.method)
        assertEquals("d71dab72a855fcec", event?.gid)
    }

    @Test
    fun errorNotification() {
        val event =
            Aria2Events.parse(
                """{"jsonrpc":"2.0","method":"aria2.onDownloadError","params":[{"gid":"80aaa2454c6b7928"}]}""",
            )
        assertEquals("aria2.onDownloadError", event?.method)
        assertEquals("80aaa2454c6b7928", event?.gid)
    }

    @Test
    fun replyToAPingIsNotAnEvent() {
        // aria2 answers a WebSocket Ping frame with this; it has no method and must be ignored.
        assertNull(
            Aria2Events.parse("""{"id":null,"jsonrpc":"2.0","error":{"code":-32600,"message":"Invalid Request."}}"""),
        )
    }

    @Test
    fun garbageIsNotAnEvent() {
        assertNull(Aria2Events.parse("not json"))
        assertNull(Aria2Events.parse("{}"))
    }
}
