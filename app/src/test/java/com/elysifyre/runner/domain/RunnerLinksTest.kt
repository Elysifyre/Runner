package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RunnerLinksTest {
    @Test
    fun oneEncodedUrl() {
        assertEquals(
            listOf("https://example.com/a.zip"),
            RunnerLinks.addLinks("runner://add?url=https%3A%2F%2Fexample.com%2Fa.zip"),
        )
    }

    @Test
    fun repeatedUrlsKeepTheirOrderAndDropDuplicates() {
        val raw =
            "runner://add?url=https%3A%2F%2Fexample.com%2F1" +
                "&url=https%3A%2F%2Fexample.com%2F2&url=https%3A%2F%2Fexample.com%2F1"
        assertEquals(
            listOf("https://example.com/1", "https://example.com/2"),
            RunnerLinks.addLinks(raw),
        )
    }

    @Test
    fun magnetLinksSurviveDecoding() {
        val raw = "runner://add?url=magnet%3A%3Fxt%3Durn%3Abtih%3Aabc%26dn%3Dtest"
        assertEquals(listOf("magnet:?xt=urn:btih:abc&dn=test"), RunnerLinks.addLinks(raw))
    }

    @Test
    fun aTextParameterIsSearchedForLinks() {
        val raw = "runner://add?text=look%20at%20https%3A%2F%2Fexample.com%2Fb"
        assertEquals(listOf("https://example.com/b"), RunnerLinks.addLinks(raw))
    }

    @Test
    fun otherLinksAndOtherHostsGiveNothing() {
        assertEquals(emptyList<String>(), RunnerLinks.addLinks("runner://open?url=https%3A%2F%2Fexample.com"))
        assertEquals(emptyList<String>(), RunnerLinks.addLinks("https://example.com/add?url=x"))
        assertEquals(emptyList<String>(), RunnerLinks.addLinks(null))
        assertEquals(emptyList<String>(), RunnerLinks.addLinks("runner://add?url=javascript%3Aalert(1)"))
    }
}
