package com.elysifyre.runner.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.data.MediaStoreExporter
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.component.DownloadTaskCard
import io.github.suqi8.coui.kmp.basic.EmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Completed page: stopped downloads whose status is Complete.
 */
@Composable
fun CompletedScreen(
    snapshot: DownloadSnapshot,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    CouiPage(
        title = stringResource(R.string.completed_title),
        modifier = modifier,
        bottomBar = bottomBar,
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
            items(snapshot.completed, key = { it.gid }) { task ->
                DownloadTaskCard(
                    task = task,
                    onRemove = { scope.launch(Dispatchers.IO) { RunnerEngine.repository.remove(task.gid) } },
                    onExport = {
                        scope.launch(Dispatchers.IO) {
                            val file = File(task.dir, task.name)
                            MediaStoreExporter.export(context, file)
                        }
                    },
                )
            }
        }
    }
}
