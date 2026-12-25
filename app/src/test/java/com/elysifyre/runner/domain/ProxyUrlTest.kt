package com.elysifyre.runner.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyUrlTest {
    @Test
    fun emptyMeansDirectConnection() {
        assertTrue(ProxyUrl.isValid(""))
        assertTrue(ProxyUrl.isValid("   "))
    }

    @Test
    fun hostPortAndHttpFormsAreAccepted() {
        assertTrue(ProxyUrl.isValid("127.0.0.1:1080"))
        assertTrue(ProxyUrl.isValid("http://127.0.0.1:8080"))
        assertTrue(ProxyUrl.isValid("HTTP://user:secret@proxy.example.com:3128"))
        assertTrue(ProxyUrl.isValid("proxy.example.com"))
    }

    @Test
    fun socksAndOtherSchemesAreRejected() {
        // aria2 has no SOCKS support: this value stops the engine from starting.
        assertFalse(ProxyUrl.isValid("socks5://127.0.0.1:1080"))
        assertFalse(ProxyUrl.isValid("socks5h://host:1080"))
        assertFalse(ProxyUrl.isValid("https://proxy.example.com:8443"))
    }

    @Test
    fun brokenValuesAreRejected() {
        assertFalse(ProxyUrl.isValid("http://"))
        assertFalse(ProxyUrl.isValid("http://host:8080/path"))
        assertFalse(ProxyUrl.isValid("host with space"))
    }
}
