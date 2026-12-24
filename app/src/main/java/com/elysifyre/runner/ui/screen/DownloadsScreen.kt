package com.elysifyre.runner.ui.screen

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.service.DownloadService
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.component.DownloadTaskCard
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.FloatingActionButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Downloads page: a collapsing large title, the running tasks and a + FAB.
 *
 * The [AddTaskDialog] lives in the page's `overlays` slot so it keeps the page
 * backdrop and does not get disposed with a lazy item (docs/PLAN.md §4 rule 1).
 */
@Composable
fun DownloadsScreen(
    snapshot: DownloadSnapshot,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    CouiPage(
        title = stringResource(R.string.downloads_title),
        modifier = modifier,
        bottomBar = bottomBar,
        actions = {
            if (snapshot.running.isNotEmpty()) {
                IconButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.pauseAll() }
                                .onFailure { Log.e(TAG, "pauseAll failed", it) }
                        }
                    },
                ) {
                    Icon(
                        imageVector = COUIIcons.Pause,
                        contentDescription = stringResource(R.string.downloads_pause_all),
                        tint = COUITheme.colorScheme.labelPrimary,
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.unpauseAll() }
                                .onFailure { Log.e(TAG, "unpauseAll failed", it) }
                        }
                    },
                ) {
                    Icon(
                        imageVector = COUIIcons.Play,
                        contentDescription = stringResource(R.string.downloads_resume_all),
                        tint = COUITheme.colorScheme.labelPrimary,
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(
                    imageVector = COUIIcons.Add,
                    contentDescription = stringResource(R.string.downloads_add),
                )
            }
        },
        overlays = {
            AddTaskDialog(
                show = showAddDialog,
                onDismiss = { showAddDialog = false },
                onConfirm = { url ->
                    showAddDialog = false
                    DownloadService.start(context)
                    scope.launch(Dispatchers.IO) {
                        // start() blocks until aria2's RPC answers, so addUri works even
                        // when this is the first action after launch.
                        val started = RunnerEngine.processManager.start()
                        if (!started) {
                            Log.e(TAG, "engine not started, cannot add $url")
                            return@launch
                        }
                        runCatching { RunnerEngine.repository.addUri(url) }
                            .onFailure { Log.e(TAG, "addUri failed for $url", it) }
                    }
                },
            )
        },
    ) {
        if (snapshot.running.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier.fillMaxSize().padding(top = 80.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    EmptyState(
                        title = stringResource(R.string.downloads_empty_title),
                        subtitle = stringResource(R.string.downloads_empty_summary),
                    )
                }
            }
        } else {
            items(snapshot.running, key = { it.gid }) { task ->
                DownloadTaskCard(
                    task = task,
                    onPause = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.pause(task.gid) }
                                .onFailure { Log.e(TAG, "pause failed for ${task.gid}", it) }
                        }
                    },
                    onResume = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.unpause(task.gid) }
                                .onFailure { Log.e(TAG, "unpause failed for ${task.gid}", it) }
                        }
                    },
                    onRemove = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.remove(task.gid) }
                                .onFailure { Log.e(TAG, "remove failed for ${task.gid}", it) }
                        }
                    },
                )
            }
        }
    }
}

private const val TAG = "DownloadsScreen"
