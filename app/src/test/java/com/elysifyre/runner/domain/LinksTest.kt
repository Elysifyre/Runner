package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinksTest {
    @Test
    fun directLinksAndMagnetsAreSupported() {
        assertTrue(Links.isSupported("https://example.com/a.zip"))
        assertTrue(Links.isSupported("http://example.com/a.zip"))
        assertTrue(Links.isSupported("ftp://example.com/a.zip"))
        assertTrue(Links.isSupported("sftp://example.com/a.zip"))
        assertTrue(Links.isSupported("magnet:?xt=urn:btih:abc"))
        assertTrue(Links.isSupported("  HTTPS://Example.com/A.zip  "))
    }

    @Test
    fun otherTextIsNotALink() {
        assertFalse(Links.isSupported(""))
        assertFalse(Links.isSupported("example.com/a.zip"))
        assertFalse(Links.isSupported("magnet"))
        assertFalse(Links.isSupported("content://media/external/file/1"))
    }

    @Test
    fun firstLinkPicksTheUrlOutOfSharedText() {
        assertEquals(
            "https://example.com/a.zip",
            Links.firstLink("look at this: https://example.com/a.zip"),
        )
        assertEquals(
            "magnet:?xt=urn:btih:abc",
            Links.firstLink("magnet:?xt=urn:btih:abc"),
        )
    }

    @Test
    fun firstLinkKeepsTextWhenThereIsNoLink() {
        assertEquals("just some words", Links.firstLink("  just some words  "))
    }

    @Test
    fun parseAllTakesEveryLinkInOrderWithoutDuplicates() {
        val text =
            """
            https://example.com/a.zip
            not a link
            magnet:?xt=urn:btih:abc
            https://example.com/a.zip
              https://example.com/b.zip
            """.trimIndent()
        assertEquals(
            listOf(
                "https://example.com/a.zip",
                "magnet:?xt=urn:btih:abc",
                "https://example.com/b.zip",
            ),
            Links.parseAll(text),
        )
    }

    @Test
    fun parseAllOnTextWithoutLinksIsEmpty() {
        assertEquals(emptyList<String>(), Links.parseAll(""))
        assertEquals(emptyList<String>(), Links.parseAll("no links here"))
    }
}
