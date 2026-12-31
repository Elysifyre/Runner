package com.elysifyre.runner.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.elysifyre.runner.R
import com.elysifyre.runner.data.AppPrefs
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.service.DownloadService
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
import kotlinx.coroutines.withContext

private enum class Tab { Downloads, Completed, Settings }

/**
 * App root: three tabs built from the COUI `CouiPage` scaffold, with a
 * COUI `NavigationBar` in each page's `bottomBar` slot.
 */
@Composable
fun RunnerApp(
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = true,
    onBlurEnabledChange: (Boolean) -> Unit = {},
    colorMode: String = AppPrefs.COLOR_SYSTEM,
    onColorModeChange: (String) -> Unit = {},
    darkStyle: String = AppPrefs.DARK_STYLE_FOLLOW,
    onDarkStyleChange: (String) -> Unit = {},
    sharedUrl: String? = null,
    onSharedUrlHandled: () -> Unit = {},
    sharedFiles: List<Uri> = emptyList(),
    onSharedFilesHandled: () -> Unit = {},
) {
    var tab by remember { mutableStateOf(Tab.Downloads) }
    val snapshot by rememberDownloadSnapshot()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs = remember(context) { AppPrefs(context) }
    var taskNotifications by remember { mutableStateOf(prefs.taskNotifications) }
    var autoRetry by remember { mutableStateOf(prefs.autoRetry) }
    var listDensity by remember { mutableStateOf(prefs.listDensity) }
    var animations by remember { mutableStateOf(prefs.animations) }

    // Android 13+ asks before Runner can show anything in the notification drawer — the
    // per-task notifications included. Asking on first launch means a download started later
    // already has its notifications allowed.
    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (!notificationsGranted(context)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /** Persists the switch; turning it on asks for the permission again if it is still missing. */
    fun updateTaskNotifications(enabled: Boolean) {
        taskNotifications = enabled
        prefs.taskNotifications = enabled
        if (enabled && !notificationsGranted(context)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // aria2 only lives while the service does, so a cold start would show an empty list
    // even when the session file still holds unfinished downloads. Bring the service back
    // up when there is saved work; an empty session starts nothing (no notification).
    LaunchedEffect(Unit) {
        val restore =
            withContext(Dispatchers.IO) {
                runCatching {
                    val engine = RunnerEngine.processManager
                    !engine.isRunning() && engine.hasSavedSession()
                }.onFailure { Log.w(TAG, "could not read the session", it) }.getOrDefault(false)
            }
        if (restore) DownloadService.start(context)
    }

    // A link (or .torrent / Metalink files) shared into Runner from another app lands on the
    // Downloads page, where the add dialog opens with it filled in or the files are queued.
    LaunchedEffect(sharedUrl, sharedFiles) {
        if (sharedUrl != null || sharedFiles.isNotEmpty()) tab = Tab.Downloads
    }

    var speedLimitKb by remember { mutableStateOf(RunnerEngine.processManager.maxDownloadLimitKb) }
    var maxConcurrent by remember { mutableStateOf(RunnerEngine.processManager.maxConcurrentDownloads) }

    /** Persists the new limits and pushes them to a running engine (no restart needed). */
    fun updateLimits(
        speedKb: Int = speedLimitKb,
        parallel: Int = maxConcurrent,
    ) {
        speedLimitKb = speedKb
        maxConcurrent = parallel
        scope.launch(Dispatchers.IO) {
            runCatching { RunnerEngine.setLimits(speedKb, parallel) }
                .onFailure { Log.w(TAG, "could not apply the limits", it) }
        }
    }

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
                    bottomBar = bottomBar,
                    pendingUrl = sharedUrl,
                    onPendingUrlHandled = onSharedUrlHandled,
                    pendingFiles = sharedFiles,
                    onPendingFilesHandled = onSharedFilesHandled,
                    compact = listDensity == AppPrefs.DENSITY_COMPACT,
                )
            Tab.Completed ->
                CompletedScreen(
                    snapshot = snapshot,
                    bottomBar = bottomBar,
                )
            Tab.Settings ->
                SettingsScreen(
                    downloadDir = RunnerEngine.processManager.downloadDir,
                    blurEnabled = blurEnabled,
                    onBlurEnabledChange = onBlurEnabledChange,
                    colorMode = colorMode,
                    onColorModeChange = onColorModeChange,
                    darkStyle = darkStyle,
                    onDarkStyleChange = onDarkStyleChange,
                    listDensity = listDensity,
                    onListDensityChange = { density ->
                        listDensity = density
                        prefs.listDensity = density
                    },
                    animations = animations,
                    onAnimationsChange = { enabled ->
                        animations = enabled
                        prefs.animations = enabled
                    },
                    speedLimitKb = speedLimitKb,
                    onSpeedLimitChange = { kb -> updateLimits(speedKb = kb) },
                    maxConcurrent = maxConcurrent,
                    onMaxConcurrentChange = { count -> updateLimits(parallel = count) },
                    taskNotifications = taskNotifications,
                    onTaskNotificationsChange = { enabled -> updateTaskNotifications(enabled) },
                    autoRetry = autoRetry,
                    onAutoRetryChange = { enabled ->
                        autoRetry = enabled
                        prefs.autoRetry = enabled
                    },
                    onEngineSettingsChanged = {
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.restartEngine() }
                                .onFailure { Log.w(TAG, "could not restart the engine", it) }
                        }
                    },
                    bottomBar = bottomBar,
                )
        }
    }
}

private const val TAG = "RunnerApp"

/** True when Runner may post notifications: Android 13+ needs the runtime permission. */
private fun notificationsGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
