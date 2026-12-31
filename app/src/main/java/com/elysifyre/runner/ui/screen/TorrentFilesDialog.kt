package com.elysifyre.runner.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.domain.TorrentFile
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * "Choose files": the file list of a torrent or magnet link (docs/PLAN.md 12.8
 * "磁力先取元数据再选文件").
 *
 * A magnet link has no file list until aria2 has fetched its metadata, so the dialog also
 * shows a waiting state ([metadataReady] = false) while the caller keeps polling the task.
 * [onConfirm] gets the 1-based indices of the ticked files; an empty set means "all files".
 */
@Composable
fun TorrentFilesDialog(
    show: Boolean,
    files: List<TorrentFile>,
    metadataReady: Boolean,
    taskName: String,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // `null` means "nothing changed yet": the dialog starts with every file ticked.
    var picked by remember(show) { mutableStateOf<Set<Int>?>(null) }
    val selected = picked ?: files.map { it.index }.toSet()
    val allSelected = files.isNotEmpty() && selected.size == files.size
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = stringResource(R.string.torrent_select_title),
        summary = taskName,
        onDismissRequest = onDismiss,
    ) {
        TorrentFilesBody(
            files = files,
            metadataReady = metadataReady,
            selected = selected,
            allSelected = allSelected,
            onToggleAll = { picked = if (allSelected) emptySet() else files.map { it.index }.toSet() },
            onToggle = { index -> picked = if (index in selected) selected - index else selected + index },
        )
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.add_cancel),
                    onClick = onDismiss,
                ),
            positive =
                DialogButtonBarAction(
                    text = stringResource(R.string.torrent_select_confirm),
                    enabled = metadataReady && files.isNotEmpty() && selected.isNotEmpty(),
                    recommended = true,
                    onClick = { onConfirm(selected) },
                ),
        )
    }
}

/** The list part of [TorrentFilesDialog]: the waiting line or the files with their checkboxes. */
@Composable
private fun TorrentFilesBody(
    files: List<TorrentFile>,
    metadataReady: Boolean,
    selected: Set<Int>,
    allSelected: Boolean,
    onToggleAll: () -> Unit,
    onToggle: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!metadataReady || files.isEmpty()) {
            Text(
                text = stringResource(R.string.torrent_select_waiting),
                style = COUITheme.textStyles.bodyM,
                color = COUITheme.colorScheme.labelSecondary,
            )
            return@Column
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.torrent_select_count, selected.size, files.size),
                style = COUITheme.textStyles.bodyS,
                color = COUITheme.colorScheme.labelSecondary,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text =
                    stringResource(
                        if (allSelected) R.string.torrent_select_none else R.string.torrent_select_all,
                    ),
                onClick = onToggleAll,
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
        ) {
            files.forEach { file ->
                TorrentFileRow(file = file, checked = file.index in selected, onToggle = onToggle)
            }
        }
    }
}

/** One file in the picker: a checkbox, the name and the size. */
@Composable
private fun TorrentFileRow(
    file: TorrentFile,
    checked: Boolean,
    onToggle: (Int) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onToggle(file.index) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            onClick = null,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = file.name, style = COUITheme.textStyles.bodyM)
            Text(
                text = Formatters.bytes(file.length),
                style = COUITheme.textStyles.bodyS,
                color = COUITheme.colorScheme.labelSecondary,
            )
        }
    }
}
