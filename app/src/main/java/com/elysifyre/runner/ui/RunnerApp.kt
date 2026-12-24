package com.elysifyre.runner.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.ui.screen.AddTaskDialog
import com.elysifyre.runner.ui.screen.CompletedScreen
import com.elysifyre.runner.ui.screen.DownloadsScreen
import com.elysifyre.runner.ui.screen.SettingsScreen
import com.elysifyre.runner.ui.state.rememberDownloadSnapshot
import io.github.suqi8.coui.kmp.basic.NavigationBar
import io.github.suqi8.coui.kmp.basic.NavigationBarItem
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Download
import io.github.suqi8.coui.kmp.icon.extended.FileDownloads
import io.github.suqi8.coui.kmp.icon.extended.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private enum class Tab { Downloads, Completed, Settings }

/**
 * App root: three tabs built from the COUI `CouiPage` scaffold, with a
 * COUI `NavigationBar` in each page's `bottomBar` slot.
 */
@Composable
fun RunnerApp(modifier: Modifier = Modifier) {
    var tab by remember { mutableStateOf(Tab.Downloads) }
    var showAddDialog by remember { mutableStateOf(false) }
    val snapshot by rememberDownloadSnapshot()
    val scope = rememberCoroutineScope()

    val bottomBar: @Composable () -> Unit = {
        NavigationBar {
            NavigationBarItem(
                selected = tab == Tab.Downloads,
                onClick = { tab = Tab.Downloads },
                icon = COUIIcons.Download,
                label = stringResource(R.string.tab_downloads),
            )
            NavigationBarItem(
                selected = tab == Tab.Completed,
                onClick = { tab = Tab.Completed },
                icon = COUIIcons.FileDownloads,
                label = stringResource(R.string.tab_completed),
            )
            NavigationBarItem(
                selected = tab == Tab.Settings,
                onClick = { tab = Tab.Settings },
                icon = COUIIcons.Settings,
                label = stringResource(R.string.tab_settings),
            )
        }
    }

    Box(modifier = modifier) {
        when (tab) {
            Tab.Downloads ->
                DownloadsScreen(
                    snapshot = snapshot,
                    onAdd = { showAddDialog = true },
                    bottomBar = bottomBar,
                )
            Tab.Completed ->
                CompletedScreen(
                    snapshot = snapshot,
                    bottomBar = bottomBar,
                )
            Tab.Settings ->
                SettingsScreen(
                    downloadDir = RunnerEngine.processManager.downloadDir,
                    bottomBar = bottomBar,
                )
        }
    }

    AddTaskDialog(
        show = showAddDialog,
        onDismiss = { showAddDialog = false },
        onConfirm = { url ->
            showAddDialog = false
            scope.launch(Dispatchers.IO) {
                runCatching { RunnerEngine.repository.addUri(url) }
            }
        },
    )
}
