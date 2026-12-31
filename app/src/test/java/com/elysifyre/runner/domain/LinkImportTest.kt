package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LinkImportTest {
    @Test
    fun textListIgnoresCommentsAndBlanks() {
        val text =
            """
            # my links
            https://example.com/a.zip

            ftp://example.com/b.bin
            not a link at all
            https://example.com/a.zip
            """.trimIndent()
        val result = LinkImport.parse(text)
        assertEquals(listOf("https://example.com/a.zip", "ftp://example.com/b.bin"), result.links)
        assertEquals(1, result.skipped)
    }

    @Test
    fun aria2InputFileOptionsAreNotLinks() {
        val session =
            """
            https://example.com/a.zip
             gid=abc
             out=a.zip
             pause=true

            https://example.com/b.zip
             gid=def
            """.trimIndent()
        assertEquals(listOf("https://example.com/a.zip", "https://example.com/b.zip"), LinkImport.linksOnly(session))
    }

    @Test
    fun emptyFileHasNoLinks() {
        assertEquals(emptyList<String>(), LinkImport.linksOnly("  \n\n# nothing\n"))
    }

    @Test
    fun magnetLinksSurviveTheImport() {
        val magnet = "magnet:?xt=urn:btih:0123456789abcdef"
        assertEquals(listOf(magnet), LinkImport.linksOnly("$magnet\n"))
    }
}
