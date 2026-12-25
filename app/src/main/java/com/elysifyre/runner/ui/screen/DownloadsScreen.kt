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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.data.TorrentFiles
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.service.DownloadService
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.component.DownloadTaskCard
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.FloatingActionButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Downloads page: a collapsing large title, the running tasks, the failed ones and a + FAB.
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
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    /** Puts the task's URI on the clipboard and confirms it in the page snackbar. */
    fun copyLink(task: DownloadTask) {
        clipboard.setText(AnnotatedString(task.uri))
        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.downloads_link_copied)) }
    }

    /**
     * Brings the engine up and then runs [add] off the main thread.
     *
     * `start()` blocks until aria2's RPC answers, so the add works even when this is the
     * first action after launch.
     */
    fun addWithEngine(
        label: String,
        add: () -> Unit,
    ) {
        DownloadService.start(context)
        scope.launch(Dispatchers.IO) {
            if (!RunnerEngine.processManager.start()) {
                Log.e(TAG, "engine not started, cannot add $label")
                return@launch
            }
            runCatching { add() }.onFailure {
                Log.e(TAG, "adding $label failed", it)
                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.add_failed)) }
            }
        }
    }

    CouiPage(
        title = stringResource(R.string.downloads_title),
        modifier = modifier,
        bottomBar = bottomBar,
        snackbarHostState = snackbarHostState,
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
                    addWithEngine(url) { RunnerEngine.repository.addUri(url) }
                },
                onTorrentPicked = { uri ->
                    showAddDialog = false
                    // The picker hands out a content:// Uri and aria2 needs the torrent's
                    // bytes, so read and encode them first.
                    scope.launch {
                        val base64 = withContext(Dispatchers.IO) { TorrentFiles.readBase64(context, uri) }
                        if (base64 == null) {
                            Log.e(TAG, "not a .torrent file: $uri")
                            snackbarHostState.showSnackbar(context.getString(R.string.add_torrent_invalid))
                        } else {
                            addWithEngine("torrent $uri") { RunnerEngine.repository.addTorrent(base64) }
                        }
                    }
                },
            )
        },
    ) {
        if (snapshot.running.isEmpty() && snapshot.failed.isEmpty()) {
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
                    onCopyLink = { copyLink(task) },
                    onRemove = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.remove(task.gid) }
                                .onFailure { Log.e(TAG, "remove failed for ${task.gid}", it) }
                        }
                    },
                )
            }
            if (snapshot.failed.isNotEmpty()) {
                item(key = "failed_header") {
                    PreferenceCategory(title = stringResource(R.string.downloads_section_failed))
                }
                items(snapshot.failed, key = { it.gid }) { task ->
                    DownloadTaskCard(
                        task = task,
                        onRetry = {
                            scope.launch(Dispatchers.IO) {
                                runCatching { RunnerEngine.repository.retry(task) }
                                    .onFailure { Log.e(TAG, "retry failed for ${task.gid}", it) }
                            }
                        },
                        onCopyLink = { copyLink(task) },
                        // A failed task is a stopped record, so it is dropped the same way
                        // a finished one is.
                        onRemove = {
                            scope.launch(Dispatchers.IO) {
                                runCatching { RunnerEngine.repository.removeCompleted(task.gid) }
                                    .onFailure { Log.e(TAG, "remove failed for ${task.gid}", it) }
                            }
                        },
                    )
                }
            }
        }
    }
}

private const val TAG = "DownloadsScreen"
