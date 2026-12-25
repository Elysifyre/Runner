package com.elysifyre.runner.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.Formatters
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.LinearProgressIndicator
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.ExpandLess
import io.github.suqi8.coui.kmp.icon.extended.ExpandMore
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * One download row: name, progress, speed, and the actions that fit the task's state.
 *
 * A COUI `Card` with 16dp page padding (the page gives the gap). Each optional callback
 * decides whether its button is shown: pause/resume for a live task, retry for a failed
 * one, export for a finished one, copy link whenever aria2 knows the URI.
 */
@Composable
fun DownloadTaskCard(
    task: DownloadTask,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onPause: (() -> Unit)? = null,
    onResume: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    onCopyLink: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    selectable: Boolean = false,
    selected: Boolean = false,
) {
    val colors = COUITheme.colorScheme
    val texts = COUITheme.textStyles

    // A tap on the card opens the details dialog (the page holds it in its overlays slot).
    Card(
        modifier = modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
        onClick = onClick,
        onLongPress = onLongPress,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectable) {
                    Checkbox(
                        state = if (selected) ToggleableState.On else ToggleableState.Off,
                        onClick = onClick,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.name,
                        color = colors.labelPrimary,
                        style = texts.bodyL,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.size(2.dp))
                    Text(
                        text = statusLine(task),
                        color = colors.labelSecondary,
                        style = texts.bodyS,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                // Queue order: only a waiting download can be moved, and only when there is
                // something to move past in that direction (the page decides by passing null).
                if (onMoveUp != null) {
                    IconButton(onClick = onMoveUp) {
                        Icon(
                            imageVector = COUIIcons.ExpandLess,
                            contentDescription = stringResource(R.string.downloads_action_move_up),
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                if (onMoveDown != null) {
                    IconButton(onClick = onMoveDown) {
                        Icon(
                            imageVector = COUIIcons.ExpandMore,
                            contentDescription = stringResource(R.string.downloads_action_move_down),
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                if (onPause != null &&
                    (task.status == DownloadStatus.Active || task.status == DownloadStatus.Waiting)
                ) {
                    IconButton(onClick = onPause) {
                        Icon(
                            imageVector = COUIIcons.Pause,
                            contentDescription = stringResource(R.string.downloads_action_pause),
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                } else if (onResume != null && task.status == DownloadStatus.Paused) {
                    IconButton(onClick = onResume) {
                        Icon(
                            imageVector = COUIIcons.Play,
                            contentDescription = stringResource(R.string.downloads_action_resume),
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                } else if (onRetry != null && task.status == DownloadStatus.Error && task.uri.isNotBlank()) {
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = COUIIcons.Refresh,
                            contentDescription = stringResource(R.string.downloads_action_retry),
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                if (onCopyLink != null && task.uri.isNotBlank()) {
                    IconButton(onClick = onCopyLink) {
                        Icon(
                            imageVector = COUIIcons.Copy,
                            contentDescription = stringResource(R.string.downloads_action_copy_link),
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                if (onExport != null && task.status == DownloadStatus.Complete) {
                    IconButton(onClick = onExport) {
                        Icon(
                            imageVector = COUIIcons.Folder,
                            contentDescription = stringResource(R.string.completed_action_export),
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = COUIIcons.Delete,
                        contentDescription = null,
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(Modifier.size(10.dp))
            LinearProgressIndicator(
                progress = task.progress,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun statusLine(task: DownloadTask): String =
    when (task.status) {
        DownloadStatus.Active ->
            "${Formatters.bytes(task.completedLength)} / ${Formatters.bytes(task.totalLength)}" +
                "  ${Formatters.speed(task.downloadSpeed)}"
        DownloadStatus.Waiting -> stringResource(R.string.downloads_status_waiting)
        DownloadStatus.Paused -> stringResource(R.string.downloads_status_paused)
        DownloadStatus.Error -> {
            val hint = errorKindHint(task)
            val message = task.errorMessage
            when {
                hint != null && message != null -> "$hint · $message"
                hint != null -> hint
                message != null -> message
                else -> stringResource(R.string.downloads_status_error)
            }
        }
        DownloadStatus.Complete ->
            stringResource(R.string.downloads_status_complete) + "  " + Formatters.bytes(task.totalLength)
        DownloadStatus.Removed -> stringResource(R.string.downloads_status_removed)
    }
