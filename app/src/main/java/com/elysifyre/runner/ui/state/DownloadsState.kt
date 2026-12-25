package com.elysifyre.runner.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.data.aria2.Aria2EventSocket
import com.elysifyre.runner.domain.DownloadSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Mirrors aria2 into a [DownloadSnapshot] as Compose state.
 *
 * Two clocks: a fast poll ([ACTIVE_POLL_MS]) while something is running — aria2 pushes no
 * progress updates, so speed and percentage need polling — and a slow one ([IDLE_POLL_MS]) when
 * the list is idle. State changes arrive over the WebSocket ([Aria2EventSocket]) and refresh the
 * snapshot right away, so a task that starts or finishes (even one started by another client)
 * shows up without waiting for the slow poll. A fresh connection also refreshes, because events
 * from before it are not replayed (docs/PLAN.md §9.8 R1).
 */
@Composable
fun rememberDownloadSnapshot(): State<DownloadSnapshot> =
    produceState(initialValue = DownloadSnapshot()) {
        val refresh =
            MutableSharedFlow<Unit>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        val socket = Aria2EventSocket { RunnerEngine.processManager.rpcPort }
        socket.start(this)
        launch { socket.events.collect { refresh.tryEmit(Unit) } }
        launch { socket.connected.collect { refresh.tryEmit(Unit) } }
        // One collector, so two snapshots never race each other into the state.
        launch { refresh.collect { value = snapshotNow() } }
        while (true) {
            value = snapshotNow()
            delay(if (value.running.isNotEmpty()) ACTIVE_POLL_MS else IDLE_POLL_MS)
        }
    }

/** One synchronous snapshot off the main thread; an empty one when the engine is not up. */
private suspend fun snapshotNow(): DownloadSnapshot =
    withContext(Dispatchers.IO) {
        runCatching { RunnerEngine.repository.snapshot() }.getOrDefault(DownloadSnapshot())
    }

/** Poll interval while a download is active or waiting: progress needs it. */
private const val ACTIVE_POLL_MS = 1_000L

/** Poll interval when nothing is running; the WebSocket wakes the list up on changes. */
private const val IDLE_POLL_MS = 12_000L
