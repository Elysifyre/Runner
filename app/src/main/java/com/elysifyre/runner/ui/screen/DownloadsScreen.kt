package com.elysifyre.runner.ui.screen

import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.data.DownloadFiles
import com.elysifyre.runner.data.PickedFileKind
import com.elysifyre.runner.data.PickedFiles
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.data.StatsStore
import com.elysifyre.runner.data.TagStore
import com.elysifyre.runner.data.net.WebPages
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.domain.SortOrder
import com.elysifyre.runner.domain.SpeedLimits
import com.elysifyre.runner.domain.StatusFilter
import com.elysifyre.runner.domain.TaskFilter
import com.elysifyre.runner.domain.TaskOptions
import com.elysifyre.runner.domain.TorrentFile
import com.elysifyre.runner.domain.TorrentSelection
import com.elysifyre.runner.service.DownloadService
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.component.ConfirmDialog
import com.elysifyre.runner.ui.component.DownloadTaskCard
import com.elysifyre.runner.ui.component.EmptyIllustration
import com.elysifyre.runner.ui.component.EmptyKind
import com.elysifyre.runner.ui.component.NameDialog
import com.elysifyre.runner.ui.component.Sparkline
import com.elysifyre.runner.ui.component.SwipeActionKind
import com.elysifyre.runner.ui.component.TaskSpeedLimitDialog
import com.elysifyre.runner.ui.isWideWindow
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Chip
import io.github.suqi8.coui.kmp.basic.EmptyState
import io.github.suqi8.coui.kmp.basic.FloatingActionButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarSearchState
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Import
import io.github.suqi8.coui.kmp.icon.extended.Link
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.SelectAll
import io.github.suqi8.coui.kmp.icon.extended.Sort
import io.github.suqi8.coui.kmp.layout.ListDialogItem
import io.github.suqi8.coui.kmp.overlay.OverlaySingleChoiceDialog
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Downloads page: a collapsing large title, the running tasks, the failed ones and a + FAB.
 *
 * The [AddTaskDialog] lives in the page's `overlays` slot so it keeps the page
 * backdrop and does not get disposed with a lazy item (docs/PLAN.md 搂4 rule 1).
 */
@Composable
fun DownloadsScreen(
    snapshot: DownloadSnapshot,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    pendingUrl: String? = null,
    onPendingUrlHandled: () -> Unit = {},
    pendingFiles: List<Uri> = emptyList(),
    onPendingFilesHandled: () -> Unit = {},
    compact: Boolean = false,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var detailTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var renameTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var speedLimitTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var prefill by remember { mutableStateOf<String?>(null) }
    var confirmClearFailed by remember { mutableStateOf(false) }
    // The task a left-swipe delete is waiting on: deleting always asks first (docs/DESIGN.md §5.2).
    var swipeDeleteTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf(StatusFilter.All) }
    var sortOrder by rememberSaveable { mutableStateOf(SortOrder.Added) }
    var showSortDialog by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var selectedGids by remember { mutableStateOf(setOf<String>()) }
    var batchSpeedLimit by remember { mutableStateOf(false) }
    var tagTargets by remember { mutableStateOf<List<DownloadTask>?>(null) }
    var showWebLinks by remember { mutableStateOf(false) }
    var webLinks by remember { mutableStateOf<List<String>?>(null) }
    var webLinksFetching by remember { mutableStateOf(false) }
    var webLinksFailed by remember { mutableStateOf(false) }
    val searchState = rememberTopAppBarSearchState(active = searching)
    val pageListState = rememberLazyListState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val tagStore = remember(context) { TagStore(context) }
    val statsStore = remember(context) { StatsStore.get(context) }
    var speedHistory by remember { mutableStateOf(listOf<Long>()) }

    // Remember when each task was first seen (for "newest first" sorting) and drop the records of
    // tasks aria2 no longer lists. Both calls are no-ops when nothing changed. The same snapshot
    // feeds the speed sparkline: one point per poll.
    LaunchedEffect(snapshot) {
        speedHistory = (speedHistory + snapshot.globalDownloadSpeed).takeLast(SPEED_HISTORY)
        val live = (snapshot.running + snapshot.stopped).map { it.gid }
        withContext(Dispatchers.IO) {
            tagStore.rememberSeen(live, System.currentTimeMillis())
            tagStore.prune(live.toSet())
        }
    }

    /** Tasks in the current filter and sort order. */
    fun ordered(tasks: List<DownloadTask>): List<DownloadTask> =
        TaskFilter.sorted(TaskFilter.byStatus(tasks, statusFilter), sortOrder) { tagStore.addedAt(it.gid) }

    /** Enters selection mode with [task] picked, or toggles it when already selecting. */
    fun toggleSelection(task: DownloadTask) {
        selecting = true
        selectedGids = if (task.gid in selectedGids) selectedGids - task.gid else selectedGids + task.gid
    }

    /** Runs [action] for every selected task off the main thread; failures are logged. */
    fun batch(
        label: String,
        action: (DownloadTask) -> Unit,
    ) {
        val picked = (snapshot.running + snapshot.failed).filter { it.gid in selectedGids }
        scope.launch(Dispatchers.IO) {
            picked.forEach { task ->
                runCatching { action(task) }.onFailure { Log.e(TAG, "$label failed for ${task.gid}", it) }
            }
        }
    }

    /** Leaves selection mode and forgets what was picked. */
    fun clearSelection() {
        selecting = false
        selectedGids = emptySet()
    }

    /** The torrent whose file list the picker is showing, or null when it is closed. */
    var torrentPickerGid by remember { mutableStateOf<String?>(null) }
    var torrentPickerFiles by remember { mutableStateOf(listOf<TorrentFile>()) }
    var torrentPickerReady by remember { mutableStateOf(false) }
    var torrentPickerName by remember { mutableStateOf("") }

    /**
     * Opens the file picker for [gid] and polls aria2 until the torrent metadata arrives.
     *
     * A magnet link only has a file list after aria2 has fetched the metadata; the task shows
     * up in the list straight away, so the dialog waits on it instead of blocking the add.
     */
    suspend fun openTorrentPicker(gid: String) {
        torrentPickerGid = gid
        torrentPickerFiles = emptyList()
        torrentPickerReady = false
        torrentPickerName = gid
        // Give the task a moment to show up in the polled snapshot, then read its files.
        repeat(60) {
            if (torrentPickerGid != gid) return
            val files =
                withContext(Dispatchers.IO) { runCatching { RunnerEngine.repository.torrentFiles(gid) }.getOrNull() }
            if (files != null) {
                torrentPickerFiles = files.files
                torrentPickerReady = files.selectable
                if (files.selectable) {
                    torrentPickerName =
                        (snapshot.running + snapshot.stopped).firstOrNull { it.gid == gid }?.name ?: gid
                    return
                }
            }
            delay(1_000)
        }
    }

    // A link shared into Runner from another app: open the dialog with it already filled in.
    LaunchedEffect(pendingUrl) {
        if (pendingUrl != null) {
            prefill = pendingUrl
            showAddDialog = true
            onPendingUrlHandled()
        }
    }

    /** Puts the task's URI on the clipboard and confirms it in the page snackbar. */
    fun copyLink(task: DownloadTask) {
        clipboard.setText(AnnotatedString(task.uri))
        scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.downloads_link_copied)) }
    }

    /** Runs one task action off the main thread and logs a failure instead of crashing. */
    fun taskAction(
        task: DownloadTask,
        label: String,
        action: () -> Unit,
    ) {
        scope.launch(Dispatchers.IO) {
            runCatching { action() }.onFailure { Log.e(TAG, "$label failed for ${task.gid}", it) }
        }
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

    /**
     * Adds a `.torrent` / Metalink from a `content://` Uri.
     *
     * Both the file picker and a file shared in from another app hand out a content Uri, and
     * aria2 only takes the file's bytes over RPC, so read, classify and encode them first.
     */
    fun addPickedFile(uri: Uri) {
        scope.launch {
            val picked = withContext(Dispatchers.IO) { PickedFiles.read(context, uri) }
            if (picked == null) {
                Log.e(TAG, "not a .torrent or Metalink: $uri")
                snackbarHostState.showSnackbar(context.getString(R.string.add_file_invalid))
            } else {
                addWithEngine("picked $uri") {
                    when (picked.kind) {
                        PickedFileKind.Torrent -> RunnerEngine.repository.addTorrent(picked.base64)
                        PickedFileKind.Metalink -> RunnerEngine.repository.addMetalink(picked.base64)
                    }
                }
            }
        }
    }

    /** Nudges a waiting download one place up (-1) or down (+1) in aria2's queue. */
    fun moveInQueue(
        gid: String,
        delta: Int,
    ) {
        scope.launch(Dispatchers.IO) {
            runCatching { RunnerEngine.repository.moveInQueue(gid, delta) }
                .onFailure { Log.e(TAG, "changePosition failed for $gid", it) }
        }
    }

    /**
     * Only a waiting/paused single-file download can be renamed: a torrent's names come from
     * the torrent, and aria2 restarts an active download when one of its options changes.
     */
    fun canRename(task: DownloadTask): Boolean =
        !task.isTorrent && (task.status == DownloadStatus.Waiting || task.status == DownloadStatus.Paused)

    /** Renames a waiting/paused download and reports the outcome in the page snackbar. */
    fun renameDownload(
        task: DownloadTask,
        newName: String,
    ) {
        scope.launch {
            val renamed =
                withContext(Dispatchers.IO) {
                    runCatching { RunnerEngine.repository.rename(task, newName) }
                        .onFailure { Log.e(TAG, "rename failed for ${task.gid}", it) }
                        .getOrDefault(false)
                }
            val message =
                if (renamed) {
                    context.getString(R.string.rename_done, newName.trim())
                } else {
                    context.getString(R.string.rename_failed)
                }
            snackbarHostState.showSnackbar(message)
        }
    }

    /**
     * Reads a `.txt` link list or an aria2 input file from a `content://` Uri and adds the
     * links that are not already in the list (docs/PLAN.md 12.8 "瀵煎叆/瀵煎嚭").
     */
    fun importLinks(uri: Uri) {
        scope.launch {
            val parsed = withContext(Dispatchers.IO) { PickedFiles.readLinks(context, uri) }
            when {
                parsed == null -> snackbarHostState.showSnackbar(context.getString(R.string.import_failed))
                parsed.isEmpty() -> snackbarHostState.showSnackbar(context.getString(R.string.import_empty))
                else -> {
                    val known = (snapshot.running + snapshot.stopped).map { it.uri }.toSet()
                    val fresh = parsed.filterNot { it in known }
                    if (fresh.isEmpty()) {
                        snackbarHostState.showSnackbar(context.getString(R.string.add_duplicate))
                    } else {
                        addWithEngine(fresh.joinToString(" ")) {
                            fresh.forEach { url -> RunnerEngine.repository.addUri(url) }
                        }
                        snackbarHostState.showSnackbar(context.getString(R.string.import_done, fresh.size))
                    }
                }
            }
        }
    }

    // Picks a .txt link list or an aria2 input file (docs/PLAN.md 12.8 "瀵煎叆/瀵煎嚭").
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importLinks(uri)
        }

    // .torrent / Metalink files shared into Runner from another app: queue them straight away.
    LaunchedEffect(pendingFiles) {
        if (pendingFiles.isEmpty()) return@LaunchedEffect
        onPendingFilesHandled()
        pendingFiles.forEach { addPickedFile(it) }
    }

    // The dialog follows the task: aria2 is polled every second, so the numbers in it stay live.
    val detailTask =
        detailTarget?.let { target ->
            (snapshot.running + snapshot.failed).firstOrNull { it.gid == target.gid } ?: target
        }

    // The detail page replaces the whole screen while a task is open; its dialogs live in its
    // own Scaffold so they keep the page backdrop. On a wide window the list stays beside the
    // detail instead (docs/DESIGN.md §5.3 / §7, D9), so the full-screen path is phone-only.
    val wide = isWideWindow()
    if (detailTask != null && !wide) {
        val task = detailTask
        TaskDetailScreen(
            task = task,
            tag = tagStore.tagOf(task.gid),
            onBack = { detailTarget = null },
            speedHistory = speedHistory,
            onPause =
                if (task.status == DownloadStatus.Active || task.status == DownloadStatus.Waiting) {
                    { taskAction(task, "pause") { RunnerEngine.repository.pause(task.gid) } }
                } else {
                    null
                },
            onResume =
                if (task.status == DownloadStatus.Paused) {
                    { taskAction(task, "unpause") { RunnerEngine.repository.unpause(task.gid) } }
                } else {
                    null
                },
            onRetry =
                if (task.status == DownloadStatus.Error) {
                    { taskAction(task, "retry") { RunnerEngine.repository.retry(task) } }
                } else {
                    null
                },
            onRename = if (canRename(task)) ({ renameTarget = task }) else null,
            onSpeedLimit =
                if (task.status != DownloadStatus.Complete && task.status != DownloadStatus.Removed) {
                    { speedLimitTarget = task }
                } else {
                    null
                },
            onMoveToTop =
                if (snapshot.waiting.indexOfFirst { it.gid == task.gid } > 0) {
                    { taskAction(task, "moveToTop") { RunnerEngine.repository.moveToTop(task.gid) } }
                } else {
                    null
                },
            onRetryFewerConnections =
                if (task.status == DownloadStatus.Error && task.uri.isNotBlank()) {
                    {
                        addWithEngine("fewer connections ${task.gid}") {
                            RunnerEngine.repository.retry(task, TaskOptions(split = 1, maxConnectionPerServer = 1))
                        }
                    }
                } else {
                    null
                },
            onRetryLater =
                if (task.status == DownloadStatus.Error && task.uri.isNotBlank()) {
                    {
                        DownloadService.start(context)
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                if (!RunnerEngine.processManager.start()) return@runCatching
                                val gid = RunnerEngine.repository.retry(task, TaskOptions(paused = true))
                                DownloadService.scheduleResume(gid, RETRY_LATER_MS)
                            }.onFailure { Log.e(TAG, "retry later failed for ${task.gid}", it) }
                        }
                    }
                } else {
                    null
                },
            onCopyLink = { copyLink(task) },
            onEditTag = { tagTargets = listOf(task) },
            onRemove = {
                if (task.status == DownloadStatus.Error) {
                    taskAction(task, "remove") { RunnerEngine.repository.removeCompleted(task.gid) }
                } else {
                    taskAction(task, "remove") { RunnerEngine.repository.remove(task.gid) }
                }
                detailTarget = null
            },
            overlays = {
                TaskDialogs(
                    renameTarget = renameTarget,
                    speedLimitTarget = speedLimitTarget,
                    tagTargets = tagTargets,
                    onRenameDismiss = { renameTarget = null },
                    onRenameConfirm = { target, newName ->
                        renameTarget = null
                        renameDownload(target, newName)
                    },
                    onSpeedLimitDismiss = { speedLimitTarget = null },
                    onSpeedLimitSelect = { target, kb ->
                        speedLimitTarget = null
                        taskAction(target, "speed limit") { RunnerEngine.repository.setTaskSpeedLimit(target.gid, kb) }
                    },
                    onTagDismiss = { tagTargets = null },
                    onTagConfirm = { targets, value ->
                        tagTargets = null
                        scope.launch(Dispatchers.IO) { targets.forEach { tagStore.setTag(it.gid, value) } }
                    },
                )
                TorrentFilesDialog(
                    show = torrentPickerGid != null,
                    files = torrentPickerFiles,
                    metadataReady = torrentPickerReady,
                    taskName = torrentPickerName,
                    onDismiss = { torrentPickerGid = null },
                    onConfirm = { indices ->
                        val gid = torrentPickerGid ?: return@TorrentFilesDialog
                        val selectFile = TorrentSelection.selectFileFor(torrentPickerFiles, indices)
                        torrentPickerGid = null
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                if (selectFile.isNotEmpty()) {
                                    RunnerEngine.repository.changeOption(gid, mapOf("select-file" to selectFile))
                                }
                                RunnerEngine.repository.removeUnselectedTorrentFiles(gid)
                            }.onFailure { Log.w(TAG, "select-file failed for $gid", it) }
                        }
                    },
                )
            },
        )
        return
    }

    val sortItems =
        listOf(
            stringResource(R.string.sort_added),
            stringResource(R.string.sort_name),
            stringResource(R.string.sort_size),
            stringResource(R.string.sort_status),
        ).map { ListDialogItem(text = it) }
    val unlimitedLabel = stringResource(R.string.settings_speed_unlimited)
    val batchSpeedItems =
        remember(unlimitedLabel) {
            SpeedLimits.CHOICES_KB.map { kb -> ListDialogItem(text = Formatters.speedLimit(kb, unlimitedLabel)) }
        }

    // On a wide window (≥600dp) the list and the open task sit side by side
    // (docs/DESIGN.md §5.3 / §7, D9); on a phone the detail replaces the list.

    @Composable
    fun listPage(pageModifier: Modifier) {
        // The list half of the wide layout and the whole page on a phone: same content.
        CouiPage(
            title = stringResource(R.string.downloads_title),
            modifier = pageModifier,
            bottomBar = bottomBar,
            snackbarHostState = snackbarHostState,
            listState = pageListState,
            searchState = searchState,
            refreshable = true,
            onRefresh = {
                scope.launch(Dispatchers.IO) {
                    runCatching { RunnerEngine.repository.snapshot() }
                        .onFailure { Log.w(TAG, "refresh failed", it) }
                }
            },
            topBarBottomContent = {
                TopAppBarSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    expanded = searching,
                    onExpandedChange = {
                        searching = it
                        if (!it) query = ""
                    },
                    cancelText = stringResource(R.string.common_cancel),
                    label = stringResource(R.string.search_hint),
                )
            },
            actions = {
                IconButton(onClick = { showWebLinks = true }) {
                    Icon(
                        imageVector = COUIIcons.Link,
                        contentDescription = stringResource(R.string.weblinks_button),
                        tint = COUITheme.colorScheme.labelPrimary,
                    )
                }
                IconButton(onClick = { importLauncher.launch(arrayOf("text/*", "application/octet-stream")) }) {
                    Icon(
                        imageVector = COUIIcons.Import,
                        contentDescription = stringResource(R.string.import_button),
                        tint = COUITheme.colorScheme.labelPrimary,
                    )
                }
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
                IconButton(onClick = { showSortDialog = true }) {
                    Icon(
                        imageVector = COUIIcons.Sort,
                        contentDescription = stringResource(R.string.downloads_sort),
                        tint = COUITheme.colorScheme.labelPrimary,
                    )
                }
                if (selecting) {
                    IconButton(onClick = { clearSelection() }) {
                        Icon(
                            imageVector = COUIIcons.Close,
                            contentDescription = stringResource(R.string.downloads_select_cancel),
                            tint = COUITheme.colorScheme.labelPrimary,
                        )
                    }
                } else {
                    IconButton(onClick = { selecting = true }) {
                        Icon(
                            imageVector = COUIIcons.SelectAll,
                            contentDescription = stringResource(R.string.downloads_select),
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
            searchResults = {
                val matches = TaskFilter.matching(snapshot.running + snapshot.failed, query)
                if (matches.isEmpty()) {
                    item(key = "search_empty") {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(top = 80.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                EmptyIllustration(EmptyKind.Search, Modifier.size(160.dp))
                                EmptyState(
                                    title = stringResource(R.string.search_empty_title),
                                    subtitle = stringResource(R.string.search_empty_summary),
                                )
                            }
                        }
                    }
                } else {
                    items(matches, key = { "search-${it.gid}" }) { task ->
                        DownloadTaskCard(
                            modifier = Modifier.animateItem(),
                            task = task,
                            compact = compact,
                            onClick = { detailTarget = task },
                            onSwipeAction = { action ->
                                when (action) {
                                    SwipeActionKind.Pause ->
                                        taskAction(
                                            task,
                                            "pause",
                                        ) { RunnerEngine.repository.pause(task.gid) }
                                    SwipeActionKind.Delete -> swipeDeleteTarget = task
                                }
                            },
                            onPause =
                                if (task.status == DownloadStatus.Active || task.status == DownloadStatus.Waiting) {
                                    { taskAction(task, "pause") { RunnerEngine.repository.pause(task.gid) } }
                                } else {
                                    null
                                },
                            onResume =
                                if (task.status == DownloadStatus.Paused) {
                                    { taskAction(task, "unpause") { RunnerEngine.repository.unpause(task.gid) } }
                                } else {
                                    null
                                },
                            onRetry =
                                if (task.status == DownloadStatus.Error) {
                                    { taskAction(task, "retry") { RunnerEngine.repository.retry(task) } }
                                } else {
                                    null
                                },
                            onCopyLink = { copyLink(task) },
                            onRemove = {
                                if (task.status == DownloadStatus.Error) {
                                    taskAction(task, "remove") { RunnerEngine.repository.removeCompleted(task.gid) }
                                } else {
                                    taskAction(task, "remove") { RunnerEngine.repository.remove(task.gid) }
                                }
                            },
                        )
                    }
                }
            },
            overlays = {
                WebLinksDialog(
                    show = showWebLinks,
                    links = webLinks,
                    fetching = webLinksFetching,
                    failed = webLinksFailed,
                    onDismiss = {
                        showWebLinks = false
                        webLinks = null
                        webLinksFailed = false
                    },
                    onFetch = { url ->
                        webLinksFetching = true
                        webLinksFailed = false
                        webLinks = null
                        scope.launch {
                            val found =
                                withContext(Dispatchers.IO) {
                                    runCatching { WebPages.fetchLinks(url) }.getOrNull()
                                }
                            webLinksFetching = false
                            webLinksFailed = found == null
                            webLinks = found
                        }
                    },
                    onAdd = { links ->
                        showWebLinks = false
                        webLinks = null
                        val known = (snapshot.running + snapshot.stopped).map { it.uri }.toSet()
                        val fresh = links.filterNot { it in known }
                        if (fresh.isEmpty()) {
                            scope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.add_duplicate))
                            }
                        } else {
                            addWithEngine(fresh.joinToString(" ")) {
                                fresh.forEach { url -> RunnerEngine.repository.addUri(url) }
                            }
                        }
                    },
                )
                AddTaskDialog(
                    show = showAddDialog,
                    onDismiss = {
                        showAddDialog = false
                        prefill = null
                    },
                    onConfirm = { links, options ->
                        showAddDialog = false
                        prefill = null
                        // A link that is already in the list (running, waiting, finished or failed) is
                        // skipped instead of being added twice.
                        val known = (snapshot.running + snapshot.stopped).map { it.uri }.toSet()
                        val fresh = links.filterNot { it in known }
                        if (fresh.isEmpty()) {
                            scope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.add_duplicate))
                            }
                        } else {
                            addWithEngine(fresh.joinToString(" ")) {
                                // One addUri per link: several URIs in one call are mirrors of one file.
                                val magnetGid =
                                    fresh
                                        .firstOrNull { TorrentSelection.isMagnet(it) }
                                        ?.let { url -> RunnerEngine.repository.addUri(url, options) }
                                fresh.filterNot { TorrentSelection.isMagnet(it) }.forEach { url ->
                                    RunnerEngine.repository.addUri(url, options)
                                }
                                // A magnet link's files are unknown until aria2 fetches the metadata;
                                // open the picker on the task and wait for it.
                                if (magnetGid != null) scope.launch { openTorrentPicker(magnetGid) }
                            }
                        }
                    },
                    prefill = prefill,
                    onFilePicked = { uri ->
                        showAddDialog = false
                        addPickedFile(uri)
                    },
                )
                TaskDialogs(
                    renameTarget = renameTarget,
                    speedLimitTarget = speedLimitTarget,
                    tagTargets = tagTargets,
                    onRenameDismiss = { renameTarget = null },
                    onRenameConfirm = { task, newName ->
                        renameTarget = null
                        renameDownload(task, newName)
                    },
                    onSpeedLimitDismiss = { speedLimitTarget = null },
                    onSpeedLimitSelect = { task, kb ->
                        speedLimitTarget = null
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.setTaskSpeedLimit(task.gid, kb) }
                                .onFailure { Log.e(TAG, "speed limit failed for ${task.gid}", it) }
                        }
                    },
                    onTagDismiss = { tagTargets = null },
                    onTagConfirm = { targets, value ->
                        tagTargets = null
                        scope.launch(Dispatchers.IO) {
                            targets.forEach { tagStore.setTag(it.gid, value) }
                        }
                        clearSelection()
                    },
                )
                TorrentFilesDialog(
                    show = torrentPickerGid != null,
                    files = torrentPickerFiles,
                    metadataReady = torrentPickerReady,
                    taskName = torrentPickerName,
                    onDismiss = { torrentPickerGid = null },
                    onConfirm = { indices ->
                        val gid = torrentPickerGid ?: return@TorrentFilesDialog
                        val selectFile = TorrentSelection.selectFileFor(torrentPickerFiles, indices)
                        torrentPickerGid = null
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                if (selectFile.isNotEmpty()) {
                                    RunnerEngine.repository.changeOption(gid, mapOf("select-file" to selectFile))
                                }
                                // The rest of the torrent's files stay behind as empty placeholders
                                // unless aria2 is told to delete them.
                                RunnerEngine.repository.removeUnselectedTorrentFiles(gid)
                            }.onFailure { Log.w(TAG, "select-file failed for $gid", it) }
                        }
                    },
                )
                OverlaySingleChoiceDialog(
                    show = showSortDialog,
                    items = sortItems,
                    selectedIndex = SortOrder.entries.indexOf(sortOrder),
                    onSelectedIndexChange = { index ->
                        sortOrder = SortOrder.entries[index]
                        showSortDialog = false
                    },
                    title = stringResource(R.string.downloads_sort),
                    onDismissRequest = { showSortDialog = false },
                )
                OverlaySingleChoiceDialog(
                    show = batchSpeedLimit,
                    items = batchSpeedItems,
                    selectedIndex = 0,
                    onSelectedIndexChange = { index ->
                        batchSpeedLimit = false
                        val kb = SpeedLimits.CHOICES_KB[index]
                        batch("batch speed limit") { task -> RunnerEngine.repository.setTaskSpeedLimit(task.gid, kb) }
                        clearSelection()
                    },
                    title = stringResource(R.string.downloads_batch_speed_limit),
                    onDismissRequest = { batchSpeedLimit = false },
                )
                ConfirmDialog(
                    show = swipeDeleteTarget != null,
                    title = stringResource(R.string.downloads_action_remove),
                    summary =
                        stringResource(
                            R.string.downloads_swipe_delete_summary,
                            swipeDeleteTarget?.name.orEmpty(),
                        ),
                    confirmText = stringResource(R.string.downloads_action_remove),
                    onDismiss = { swipeDeleteTarget = null },
                    onConfirm = {
                        val target = swipeDeleteTarget ?: return@ConfirmDialog
                        swipeDeleteTarget = null
                        if (target.status == DownloadStatus.Error) {
                            taskAction(target, "remove") { RunnerEngine.repository.removeCompleted(target.gid) }
                        } else {
                            taskAction(target, "remove") { RunnerEngine.repository.remove(target.gid) }
                        }
                    },
                )
                ConfirmDialog(
                    show = confirmClearFailed,
                    title = stringResource(R.string.downloads_clear_failed_title),
                    summary = stringResource(R.string.downloads_clear_failed_summary),
                    confirmText = stringResource(R.string.downloads_clear_failed_title),
                    onDismiss = { confirmClearFailed = false },
                    onConfirm = {
                        confirmClearFailed = false
                        val gids = snapshot.failed.map { it.gid }
                        scope.launch(Dispatchers.IO) {
                            runCatching { RunnerEngine.repository.removeCompleted(gids) }
                                .onFailure { Log.e(TAG, "could not clear the failed list", it) }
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
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            EmptyIllustration(EmptyKind.Downloads, Modifier.size(160.dp))
                            EmptyState(
                                title = stringResource(R.string.downloads_empty_title),
                                subtitle = stringResource(R.string.downloads_empty_summary),
                            )
                        }
                    }
                }
            } else {
                item(key = "stats_card") {
                    val stats = statsStore.current()
                    Card(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.stats_today,
                                            Formatters.bytes(stats.todayDown),
                                            Formatters.bytes(stats.todayUp),
                                        ),
                                    color = COUITheme.colorScheme.labelPrimary,
                                    style = COUITheme.textStyles.bodyM,
                                )
                                Text(
                                    text =
                                        stringResource(
                                            R.string.stats_total,
                                            Formatters.bytes(stats.totalDown),
                                            Formatters.bytes(stats.totalUp),
                                        ),
                                    color = COUITheme.colorScheme.labelSecondary,
                                    style = COUITheme.textStyles.bodyS,
                                )
                            }
                            Sparkline(
                                values = speedHistory,
                                modifier = Modifier.width(96.dp).height(32.dp),
                            )
                        }
                    }
                }
                item(key = "filter_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Chip(
                            selected = statusFilter == StatusFilter.All,
                            onClick = { statusFilter = StatusFilter.All },
                            label = stringResource(R.string.downloads_filter_all),
                        )
                        Chip(
                            selected = statusFilter == StatusFilter.Running,
                            onClick = { statusFilter = StatusFilter.Running },
                            label = stringResource(R.string.downloads_filter_running),
                        )
                        Chip(
                            selected = statusFilter == StatusFilter.Failed,
                            onClick = { statusFilter = StatusFilter.Failed },
                            label = stringResource(R.string.downloads_filter_failed),
                        )
                    }
                }
                if (selecting) {
                    item(key = "batch_row") {
                        BatchActionBar(
                            count = selectedGids.size,
                            onPause = {
                                batch("batch pause") { task ->
                                    if (task.status == DownloadStatus.Active || task.status == DownloadStatus.Waiting) {
                                        RunnerEngine.repository.pause(task.gid)
                                    }
                                }
                                clearSelection()
                            },
                            onResume = {
                                batch("batch resume") { task ->
                                    if (task.status == DownloadStatus.Paused) RunnerEngine.repository.unpause(task.gid)
                                }
                                clearSelection()
                            },
                            onDelete = {
                                batch("batch delete") { task ->
                                    if (task.status == DownloadStatus.Error) {
                                        RunnerEngine.repository.removeCompleted(task.gid)
                                    } else {
                                        RunnerEngine.repository.remove(task.gid)
                                    }
                                }
                                clearSelection()
                            },
                            onSpeedLimit = { batchSpeedLimit = true },
                            onTag = {
                                tagTargets =
                                    (snapshot.running + snapshot.failed).filter { it.gid in selectedGids }
                            },
                        )
                    }
                }
                val runningShown = ordered(snapshot.running)
                if (runningShown.isNotEmpty()) {
                    item(key = "running_header") {
                        PreferenceCategory(
                            title = stringResource(R.string.downloads_section_running, runningShown.size),
                        )
                    }
                }
                items(runningShown, key = { "running-${it.gid}" }) { task ->
                    // Only a waiting download has a place in the queue, and only if there is
                    // something to move past in that direction.
                    val waitingIndex = snapshot.waiting.indexOfFirst { it.gid == task.gid }
                    DownloadTaskCard(
                        modifier = Modifier.animateItem(),
                        task = task,
                        compact = compact,
                        onClick = if (selecting) ({ toggleSelection(task) }) else ({ detailTarget = task }),
                        onLongPress = { toggleSelection(task) },
                        selectable = selecting,
                        selected = task.gid in selectedGids,
                        onSwipeAction = { action ->
                            when (action) {
                                SwipeActionKind.Pause ->
                                    taskAction(
                                        task,
                                        "pause",
                                    ) { RunnerEngine.repository.pause(task.gid) }
                                SwipeActionKind.Delete -> swipeDeleteTarget = task
                            }
                        },
                        onMoveUp = if (waitingIndex > 0) ({ moveInQueue(task.gid, -1) }) else null,
                        onMoveDown =
                            if (waitingIndex >= 0 && waitingIndex < snapshot.waiting.lastIndex) {
                                ({ moveInQueue(task.gid, +1) })
                            } else {
                                null
                            },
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
                val failedShown = ordered(snapshot.failed)
                if (failedShown.isNotEmpty()) {
                    item(key = "failed_header") {
                        PreferenceCategory(
                            title = stringResource(R.string.downloads_section_failed_count, failedShown.size),
                            endWidget = {
                                TextButton(
                                    text = stringResource(R.string.downloads_clear_failed),
                                    onClick = { confirmClearFailed = true },
                                )
                            },
                        )
                    }
                    items(failedShown, key = { "failed-${it.gid}" }) { task ->
                        DownloadTaskCard(
                            modifier = Modifier.animateItem(),
                            task = task,
                            compact = compact,
                            onClick = if (selecting) ({ toggleSelection(task) }) else ({ detailTarget = task }),
                            onLongPress = { toggleSelection(task) },
                            selectable = selecting,
                            selected = task.gid in selectedGids,
                            onSwipeAction = { action ->
                                when (action) {
                                    SwipeActionKind.Pause ->
                                        taskAction(
                                            task,
                                            "pause",
                                        ) { RunnerEngine.repository.pause(task.gid) }
                                    SwipeActionKind.Delete -> swipeDeleteTarget = task
                                }
                            },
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

    /** The right-hand half of the wide layout: the open task, or a hint when none is open. */
    @Composable
    fun detailPane() {
        val task = detailTask
        if (task == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    title = stringResource(R.string.detail_none_title),
                    subtitle = stringResource(R.string.detail_none_summary),
                )
            }
            return
        }
        TaskDetailScreen(
            task = task,
            tag = tagStore.tagOf(task.gid),
            onBack = { detailTarget = null },
            speedHistory = speedHistory,
            onPause =
                if (task.status == DownloadStatus.Active || task.status == DownloadStatus.Waiting) {
                    { taskAction(task, "pause") { RunnerEngine.repository.pause(task.gid) } }
                } else {
                    null
                },
            onResume =
                if (task.status == DownloadStatus.Paused) {
                    { taskAction(task, "unpause") { RunnerEngine.repository.unpause(task.gid) } }
                } else {
                    null
                },
            onRetry =
                if (task.status == DownloadStatus.Error) {
                    { taskAction(task, "retry") { RunnerEngine.repository.retry(task) } }
                } else {
                    null
                },
            onRename = if (canRename(task)) ({ renameTarget = task }) else null,
            onSpeedLimit =
                if (task.status != DownloadStatus.Complete && task.status != DownloadStatus.Removed) {
                    { speedLimitTarget = task }
                } else {
                    null
                },
            onCopyLink = { copyLink(task) },
            onEditTag = { tagTargets = listOf(task) },
            onRemove = {
                if (task.status == DownloadStatus.Error) {
                    taskAction(task, "remove") { RunnerEngine.repository.removeCompleted(task.gid) }
                } else {
                    taskAction(task, "remove") { RunnerEngine.repository.remove(task.gid) }
                }
                detailTarget = null
            },
        )
    }

    if (wide) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { listPage(Modifier.fillMaxSize()) }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { detailPane() }
        }
    } else {
        listPage(modifier)
    }
}

private const val TAG = "DownloadsScreen"

/** The row shown while tasks are selected: what can be done with all of them at once. */
@Composable
private fun BatchActionBar(
    count: Int,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
    onSpeedLimit: () -> Unit,
    onTag: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.downloads_selected_count, count),
            color = COUITheme.colorScheme.labelSecondary,
            style = COUITheme.textStyles.bodyS,
        )
        TextButton(text = stringResource(R.string.downloads_batch_pause), onClick = onPause)
        TextButton(text = stringResource(R.string.downloads_batch_resume), onClick = onResume)
        TextButton(text = stringResource(R.string.downloads_batch_delete), onClick = onDelete)
        TextButton(text = stringResource(R.string.downloads_batch_speed_limit), onClick = onSpeedLimit)
        TextButton(text = stringResource(R.string.downloads_batch_tag), onClick = onTag)
    }
}

/**
 * The dialogs the list and the detail page share: rename, the per-task speed limit and the tag
 * editor. Each is driven by a nullable target, so a dialog shows exactly while its target is set.
 */
@Composable
private fun TaskDialogs(
    renameTarget: DownloadTask?,
    speedLimitTarget: DownloadTask?,
    tagTargets: List<DownloadTask>?,
    onRenameDismiss: () -> Unit,
    onRenameConfirm: (DownloadTask, String) -> Unit,
    onSpeedLimitDismiss: () -> Unit,
    onSpeedLimitSelect: (DownloadTask, Int) -> Unit,
    onTagDismiss: () -> Unit,
    onTagConfirm: (List<DownloadTask>, String) -> Unit,
) {
    TaskSpeedLimitDialog(
        task = speedLimitTarget,
        onDismiss = onSpeedLimitDismiss,
        onSelect = { kb -> speedLimitTarget?.let { onSpeedLimitSelect(it, kb) } },
    )
    NameDialog(
        title = stringResource(R.string.rename_title),
        summary = stringResource(R.string.rename_summary),
        label = stringResource(R.string.rename_label),
        confirmText = stringResource(R.string.rename_confirm),
        initialName = renameTarget?.name,
        onDismiss = onRenameDismiss,
        onConfirm = { newName -> renameTarget?.let { onRenameConfirm(it, newName) } },
        isValid = DownloadFiles::isValidName,
    )
    NameDialog(
        title = stringResource(R.string.downloads_batch_tag),
        summary = stringResource(R.string.downloads_batch_tag_summary),
        label = stringResource(R.string.downloads_batch_tag_label),
        confirmText = stringResource(R.string.common_ok),
        initialName = if (tagTargets != null) "" else null,
        onDismiss = onTagDismiss,
        onConfirm = { value -> tagTargets?.let { onTagConfirm(it, value) } },
        isValid = { true },
    )
}

/** How many poll samples the speed sparkline keeps (one per second, so the last 60 s). */
private const val SPEED_HISTORY = 60

/** How long "retry later" keeps a re-added download paused before the service resumes it. */
private const val RETRY_LATER_MS = 60_000L
