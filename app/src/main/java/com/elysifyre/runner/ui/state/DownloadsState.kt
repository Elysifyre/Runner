package com.elysifyre.runner.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Polls aria2 and exposes the merged [DownloadSnapshot] as Compose state.
 *
 * aria2 is the source of truth; this just mirrors it. Polling runs on
 * [Dispatchers.IO].
 */
@Composable
fun rememberDownloadSnapshot(pollMs: Long = 1_000L): State<DownloadSnapshot> =
    produceState(initialValue = DownloadSnapshot(), pollMs) {
        while (true) {
            val next =
                withContext(Dispatchers.IO) {
                    runCatching { RunnerEngine.repository.snapshot() }.getOrDefault(DownloadSnapshot())
                }
            value = next
            delay(pollMs)
        }
    }
