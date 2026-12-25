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
import com.elysifyre.runner.data.MediaStoreExporter
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.component.DownloadTaskCard
import com.elysifyre.runner.ui.component.NameDialog
import com.elysifyre.runner.ui.component.TaskDetailDialog
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Completed page: stopped downloads whose status is Complete.
 *
 * "Save to Downloads" asks for the name first ([NameDialog]), so a finished file can be
 * renamed on its way into the public Downloads folder.
 */
@Composable
fun CompletedScreen(
    snapshot: DownloadSnapshot,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var saveAsTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var detailTarget by remember { mutableStateOf<DownloadTask?>(null) }

    /** Copies the finished task's URI and confirms it in the page snackbar. */
    fun copyLink(task: DownloadTask) {
        clipboard.setText(AnnotatedString(task.uri))
        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.downloads_link_copied)) }
    }

    // The dialog follows the task, so a rename or a delete is reflected while it is open.
    val detailTask =
        detailTarget?.let { target ->
            snapshot.completed.firstOrNull { it.gid == target.gid } ?: target
        }

    CouiPage(
        title = stringResource(R.string.completed_title),
        modifier = modifier,
        bottomBar = bottomBar,
        snackbarHostState = snackbarHostState,
        overlays = {
            NameDialog(
                title = stringResource(R.string.completed_save_as_title),
                summary = stringResource(R.string.completed_save_as_summary),
                label = stringResource(R.string.completed_save_as_label),
                confirmText = stringResource(R.string.completed_save_as_confirm),
                initialName = saveAsTarget?.name,
                onDismiss = { saveAsTarget = null },
                onConfirm = { name ->
                    val task = saveAsTarget
                    saveAsTarget = null
                    if (task != null) {
                        scope.launch {
                            val file = File(task.dir, task.name)
                            val saved =
                                withContext(Dispatchers.IO) {
                                    runCatching { MediaStoreExporter.export(context, file, name) }
                                        .onFailure { Log.e(TAG, "export failed for ${task.name}", it) }
                                        .getOrNull()
                                }
                            val message =
                                if (saved != null) {
                                    context.getString(R.string.completed_export_done, saved)
                                } else {
                                    context.getString(R.string.completed_export_failed)
                                }
                            snackbarHostState.showSnackbar(message)
                        }
                    }
                },
            )
            TaskDetailDialog(
                task = detailTask,
                onDismiss = { detailTarget = null },
            )
        },
    ) {
        if (snapshot.completed.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier.fillMaxSize().padding(top = 80.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    EmptyState(
                        title = stringResource(R.string.completed_empty_title),
                        subtitle = stringResource(R.string.completed_empty_summary),
                    )
                }
            }
        } else {
            items(snapshot.completed, key = { "done-${it.gid}" }) { task ->
                DownloadTaskCard(
                    task = task,
                    onClick = { detailTarget = task },
                    onCopyLink = { copyLink(task) },
                    onRemove = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.removeCompleted(task.gid) }
                                .onFailure { Log.e(TAG, "remove completed failed for ${task.gid}", it) }
                        }
                    },
                    onExport = { saveAsTarget = task },
                )
            }
        }
    }
}

private const val TAG = "CompletedScreen"
