package com.elysifyre.runner.domain.connect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ConnectHttpTest {
    @Test
    fun readsARequestWithABody() {
        val raw =
            "POST /api/v1/tasks HTTP/1.1\r\nHost: 127.0.0.1\r\nOrigin: moz-extension://x\r\n" +
                "Content-Length: 7\r\n\r\n{\"a\":1}"
        val request = ConnectHttp.readRequest(ByteArrayInputStream(raw.toByteArray()))!!
        assertEquals("POST", request.method)
        assertEquals("/api/v1/tasks", request.path)
        assertEquals("moz-extension://x", request.origin)
        assertEquals("{\"a\":1}", request.body)
    }

    @Test
    fun aCutOffBodyIsNotARequest() {
        val raw = "POST /x HTTP/1.1\r\nContent-Length: 50\r\n\r\nshort"
        assertNull(ConnectHttp.readRequest(ByteArrayInputStream(raw.toByteArray())))
        assertNull(ConnectHttp.readRequest(ByteArrayInputStream("garbage".toByteArray())))
    }

    @Test
    fun writesAResponse() {
        val out = ByteArrayOutputStream()
        ConnectHttp.writeResponse(out, ConnectResponse.error(200, "fine"))
        val text = out.toString("ISO-8859-1")
        assertTrue(text.startsWith("HTTP/1.1 200 OK\r\n"))
        assertTrue(text.contains("Content-Length: 16\r\n"))
        assertTrue(text.endsWith("{\"error\":\"fine\"}"))
    }
}
