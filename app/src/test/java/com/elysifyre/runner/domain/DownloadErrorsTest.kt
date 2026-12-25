package com.elysifyre.runner.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadErrorsTest {
    @Test
    fun networkAndTimeoutCodes() {
        assertEquals(DownloadErrorKind.Network, DownloadErrors.kindOf("2"))
        assertEquals(DownloadErrorKind.Network, DownloadErrors.kindOf("6"))
        assertEquals(DownloadErrorKind.Network, DownloadErrors.kindOf("19"))
    }

    @Test
    fun resourceNotFoundCodes() {
        assertEquals(DownloadErrorKind.NotFound, DownloadErrors.kindOf("3"))
        assertEquals(DownloadErrorKind.NotFound, DownloadErrors.kindOf("4"))
    }

    @Test
    fun storageCodes() {
        assertEquals(DownloadErrorKind.Storage, DownloadErrors.kindOf("9"))
        assertEquals(DownloadErrorKind.Storage, DownloadErrors.kindOf("13"))
        assertEquals(DownloadErrorKind.Storage, DownloadErrors.kindOf("17"))
    }

    @Test
    fun serverCodes() {
        assertEquals(DownloadErrorKind.Server, DownloadErrors.kindOf("22"))
        assertEquals(DownloadErrorKind.Server, DownloadErrors.kindOf("24"))
    }

    @Test
    fun badFileCodes() {
        assertEquals(DownloadErrorKind.BadFile, DownloadErrors.kindOf("25"))
        assertEquals(DownloadErrorKind.BadFile, DownloadErrors.kindOf("32"))
    }

    @Test
    fun unknownAndMissingCodes() {
        assertEquals(DownloadErrorKind.Unknown, DownloadErrors.kindOf(null))
        assertEquals(DownloadErrorKind.Unknown, DownloadErrors.kindOf(""))
        assertEquals(DownloadErrorKind.Unknown, DownloadErrors.kindOf("not a number"))
        assertEquals(DownloadErrorKind.Unknown, DownloadErrors.kindOf("1"))
        assertEquals(DownloadErrorKind.Unknown, DownloadErrors.kindOf("999"))
    }
}
