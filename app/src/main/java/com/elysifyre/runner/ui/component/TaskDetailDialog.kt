package com.elysifyre.runner.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.Formatters
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * Everything aria2 knows about one task, in a dialog.
 *
 * A card only has room for a name, a status line and the buttons that fit its state; the
 * full path, the source link and a long error message live here. [onRename] is offered for
 * a waiting/paused download when the caller can rename it.
 */
@Composable
fun TaskDetailDialog(
    task: DownloadTask?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onRename: (() -> Unit)? = null,
    onSpeedLimit: (() -> Unit)? = null,
    onMoveToTop: (() -> Unit)? = null,
    onRetryFewerConnections: (() -> Unit)? = null,
    onRetryLater: (() -> Unit)? = null,
) {
    OverlayDialog(
        show = task != null,
        modifier = modifier,
        title = stringResource(R.string.detail_title),
        summary = task?.name.orEmpty(),
        onDismissRequest = onDismiss,
    ) {
        if (task != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DetailRow(stringResource(R.string.detail_status), statusLabel(task))
                DetailRow(
                    stringResource(R.string.detail_size),
                    "${Formatters.bytes(task.completedLength)} / ${Formatters.bytes(task.totalLength)}",
                )
                if (task.status == DownloadStatus.Active) {
                    DetailRow(stringResource(R.string.detail_speed), Formatters.speed(task.downloadSpeed))
                    if (task.numConnections > 0) {
                        DetailRow(stringResource(R.string.detail_connections), task.numConnections.toString())
                    }
                }
                if (task.dir.isNotBlank()) {
                    DetailRow(stringResource(R.string.detail_path), "${task.dir}/${task.name}")
                }
                if (task.uri.isNotBlank()) {
                    DetailRow(stringResource(R.string.detail_uri), task.uri)
                }
                if (task.status == DownloadStatus.Error) {
                    val hint = errorKindHint(task)
                    val message = task.errorMessage
                    val errorText =
                        if (hint != null && message != null) {
                            "$hint · $message"
                        } else {
                            hint ?: message ?: stringResource(R.string.downloads_status_error)
                        }
                    DetailRow(stringResource(R.string.detail_error), errorText)
                }
            }
            onMoveToTop?.let { pin ->
                TextButton(
                    text = stringResource(R.string.downloads_action_move_top),
                    onClick = pin,
                )
            }
            onRetryFewerConnections?.let { retry ->
                TextButton(
                    text = stringResource(R.string.downloads_action_retry_fewer),
                    onClick = retry,
                )
            }
            onRetryLater?.let { later ->
                TextButton(
                    text = stringResource(R.string.downloads_action_retry_later),
                    onClick = later,
                )
            }
            DialogButtonBar(
                negative =
                    onSpeedLimit?.let { limit ->
                        DialogButtonBarAction(
                            text = stringResource(R.string.downloads_action_speed_limit),
                            onClick = limit,
                        )
                    },
                neutral =
                    onRename?.let { rename ->
                        DialogButtonBarAction(
                            text = stringResource(R.string.downloads_action_rename),
                            onClick = rename,
                        )
                    },
                positive =
                    DialogButtonBarAction(
                        text = stringResource(R.string.common_close),
                        recommended = true,
                        onClick = onDismiss,
                    ),
            )
        }
    }
}

/** One label / value pair of the details list. */
@Composable
private fun DetailRow(
    label: String,
    value: String,
) {
    val colors = COUITheme.colorScheme
    val texts = COUITheme.textStyles
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(text = label, color = colors.labelSecondary, style = texts.bodyS)
        Text(text = value, color = colors.labelPrimary, style = texts.bodyM)
    }
}

/** The status as a word, for the details row. */
@Composable
private fun statusLabel(task: DownloadTask): String =
    when (task.status) {
        DownloadStatus.Active -> stringResource(R.string.downloads_status_active)
        DownloadStatus.Waiting -> stringResource(R.string.downloads_status_waiting)
        DownloadStatus.Paused -> stringResource(R.string.downloads_status_paused)
        DownloadStatus.Error -> stringResource(R.string.downloads_status_error)
        DownloadStatus.Complete -> stringResource(R.string.downloads_status_complete)
        DownloadStatus.Removed -> stringResource(R.string.downloads_status_removed)
    }
