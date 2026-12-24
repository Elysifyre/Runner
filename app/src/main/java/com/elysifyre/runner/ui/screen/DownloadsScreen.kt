package com.elysifyre.runner.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadSnapshot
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Downloads page: a collapsing large title, the running tasks and a + FAB.
 */
@Composable
fun DownloadsScreen(
    snapshot: DownloadSnapshot,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    CouiPage(
        title = stringResource(R.string.downloads_title),
        modifier = modifier,
        bottomBar = bottomBar,
        actions = {
            if (snapshot.running.isNotEmpty()) {
                IconButton(
                    onClick = { scope.launch(Dispatchers.IO) { RunnerEngine.repository.pauseAll() } },
                ) {
                    Icon(
                        imageVector = COUIIcons.Pause,
                        contentDescription = stringResource(R.string.downloads_pause_all),
                        tint = io.github.suqi8.coui.kmp.theme.COUITheme.colorScheme.labelPrimary,
                    )
                }
                IconButton(
                    onClick = { scope.launch(Dispatchers.IO) { RunnerEngine.repository.unpauseAll() } },
                ) {
                    Icon(
                        imageVector = COUIIcons.Play,
                        contentDescription = stringResource(R.string.downloads_resume_all),
                        tint = io.github.suqi8.coui.kmp.theme.COUITheme.colorScheme.labelPrimary,
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(
                    imageVector = COUIIcons.Add,
                    contentDescription = stringResource(R.string.downloads_add),
                )
            }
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
                    onPause = { scope.launch(Dispatchers.IO) { RunnerEngine.repository.pause(task.gid) } },
                    onResume = { scope.launch(Dispatchers.IO) { RunnerEngine.repository.unpause(task.gid) } },
                    onRemove = { scope.launch(Dispatchers.IO) { RunnerEngine.repository.remove(task.gid) } },
                )
            }
        }
    }
}
