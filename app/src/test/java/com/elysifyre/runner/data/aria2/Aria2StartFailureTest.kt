package com.elysifyre.runner.data.aria2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Aria2StartFailureTest {
    @Test
    fun bindFailureIsAPortConflict() {
        assertTrue(
            Aria2StartFailure.isPortConflict(
                listOf(
                    "12/25 21:00:00 [ERROR] [SocketCore.cc:584] Failed to bind socket.",
                    "12/25 21:00:00 [ERROR] [SocketCore.cc:584] Error: Address already in use",
                ),
            ),
        )
    }

    @Test
    fun theMarkerIsCaseInsensitive() {
        assertTrue(Aria2StartFailure.isPortConflict(listOf("error: FAILED TO BIND 127.0.0.1:41000")))
    }

    @Test
    fun otherStartupProblemsAreNotAPortConflict() {
        assertFalse(Aria2StartFailure.isPortConflict(emptyList()))
        assertFalse(
            Aria2StartFailure.isPortConflict(
                listOf(
                    "No such file or directory",
                    "Exception caught",
                    "Download complete: /tmp/x",
                ),
            ),
        )
    }
}
