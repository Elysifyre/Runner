package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebLinksTest {
    private val html =
        """
        <html><body>
          <a href="/relative">rel</a>
          <a href="https://example.com/a.zip">a</a>
          <a href="https://example.com/a.zip">dup</a>
          <a href="//cdn.example.com/b.iso">b</a>
          <a href="mailto:x@example.com">mail</a>
          <a href="magnet:?xt=urn:btih:abc">m</a>
          <area href="ftp://example.com/c.bin">
        </body></html>
        """.trimIndent()

    @Test
    fun onlyAbsoluteSupportedLinksAreTaken() {
        val links = WebLinks.extract(html, "https://example.com/page")
        assertEquals(
            listOf(
                "https://example.com/a.zip",
                "https://cdn.example.com/b.iso",
                "magnet:?xt=urn:btih:abc",
                "ftp://example.com/c.bin",
            ),
            links,
        )
    }

    @Test
    fun relativeLinksAreNotGuessedAt() {
        assertTrue(WebLinks.extract("<a href='/x'>x</a><a href='x/y'>y</a>", "https://example.com").isEmpty())
    }

    @Test
    fun fromHrefHandlesProtocolRelativeAndRejectsRelative() {
        assertEquals("https://host/x", Links.fromHref("//host/x"))
        assertEquals("https://example.com/a", Links.fromHref(" https://example.com/a "))
        assertEquals(null, Links.fromHref("/only/a/path"))
        assertEquals(null, Links.fromHref("javascript:void(0)"))
    }

    @Test
    fun malformedHtmlGivesNoLinksInsteadOfCrashing() {
        assertTrue(WebLinks.extract("<<<not html", "https://example.com").isEmpty())
    }

    @Test
    fun linkCountIsCapped() {
        val many = (1..250).joinToString("") { "<a href=\"https://example.com/$it\">x</a>" }
        assertEquals(WebLinks.LIMIT, WebLinks.extract(many, "https://example.com").size)
    }

    @Test
    fun fromHrefIsNotSupportedByIsSupportedForRelative() {
        assertFalse(Links.isSupported("/relative"))
    }
}
