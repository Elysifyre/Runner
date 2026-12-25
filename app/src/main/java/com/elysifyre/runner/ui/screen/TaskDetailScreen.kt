package com.elysifyre.runner.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.component.Sparkline
import com.elysifyre.runner.ui.component.errorKindHint
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.LinearProgressIndicator
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * Everything about one task, as a full page (docs/PLAN.md stage 12.7).
 *
 * Three cards: the overview (progress, speed, ETA, speed sparkline), the facts (status, path,
 * link, connections, tag, error) and the actions that make sense for the task's state — the
 * caller passes null for the ones that do not apply, exactly like the card does.
 */
@Composable
fun TaskDetailScreen(
    task: DownloadTask,
    tag: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    speedHistory: List<Long> = emptyList(),
    onPause: (() -> Unit)? = null,
    onResume: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onSpeedLimit: (() -> Unit)? = null,
    onMoveToTop: (() -> Unit)? = null,
    onRetryFewerConnections: (() -> Unit)? = null,
    onRetryLater: (() -> Unit)? = null,
    onCopyLink: () -> Unit = {},
    onEditTag: (() -> Unit)? = null,
    onRemove: () -> Unit = {},
    overlays: @Composable () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val colors = COUITheme.colorScheme
    val texts = COUITheme.textStyles
    val percent = (task.progress * 100).toInt().coerceIn(0, 100)
    val eta = Formatters.eta(task.totalLength - task.completedLength, task.downloadSpeed)
    val etaText = if (eta >= 0L) stringResource(R.string.detail_eta, Formatters.duration(eta)) else null

    val actions =
        buildList {
            onPause?.let { add(stringResource(R.string.downloads_action_pause) to it) }
            onResume?.let { add(stringResource(R.string.downloads_action_resume) to it) }
            onRetry?.let { add(stringResource(R.string.downloads_action_retry) to it) }
            onRetryFewerConnections?.let { add(stringResource(R.string.downloads_action_retry_fewer) to it) }
            onRetryLater?.let { add(stringResource(R.string.downloads_action_retry_later) to it) }

            onSpeedLimit?.let { add(stringResource(R.string.downloads_action_speed_limit) to it) }
            onRename?.let { add(stringResource(R.string.downloads_action_rename) to it) }
            onMoveToTop?.let { add(stringResource(R.string.downloads_action_move_top) to it) }
            add(stringResource(R.string.downloads_action_copy_link) to onCopyLink)
            add(stringResource(R.string.downloads_action_remove) to onRemove)
        }

    CouiPage(
        title = task.name,
        modifier = modifier,
        onBack = onBack,
        overlays = overlays,
    ) {
        item(key = "overview_category") {
            PreferenceCategory(title = stringResource(R.string.detail_section_overview))
        }
        item(key = "overview_card") {
            Card(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = "$percent%",
                        color = colors.labelPrimary,
                        style = texts.headlineS,
                    )
                    Spacer(Modifier.size(8.dp))
                    LinearProgressIndicator(progress = task.progress, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.size(8.dp))
                    val line =
                        buildList {
                            add(Formatters.bytes(task.completedLength) + " / " + Formatters.bytes(task.totalLength))
                            if (task.status == DownloadStatus.Active) {
                                add(Formatters.speed(task.downloadSpeed))
                                etaText?.let { add(it) }
                            }
                        }.joinToString(" · ")
                    Text(text = line, color = colors.labelSecondary, style = texts.bodyS)
                    if (speedHistory.size >= 2) {
                        Spacer(Modifier.size(12.dp))
                        Sparkline(
                            values = speedHistory,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        )
                    }
                }
            }
        }
        detailInfoItems(task = task, tag = tag, onCopyLink = onCopyLink, onEditTag = onEditTag)
        item(key = "actions_category") {
            PreferenceCategory(title = stringResource(R.string.detail_section_actions))
        }
        item(key = "actions_card") {
            Card(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    actions.chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { (label, action) ->
                                TextButton(
                                    text = label,
                                    onClick = action,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** The facts card of the detail page: status, path, link, connections, tag and the error. */
private fun LazyListScope.detailInfoItems(
    task: DownloadTask,
    tag: String?,
    onCopyLink: () -> Unit,
    onEditTag: (() -> Unit)?,
) {
    item(key = "info_category") {
        PreferenceCategory(title = stringResource(R.string.detail_section_info))
    }
    item(key = "info_card") {
        Card(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            CardListGroup {
                item {
                    BasicComponent(
                        title = stringResource(R.string.detail_status),
                        summary = statusLabel(task),
                    )
                }
                if (task.dir.isNotBlank()) {
                    item {
                        BasicComponent(
                            title = stringResource(R.string.detail_path),
                            summary = "${task.dir}/${task.name}",
                        )
                    }
                }
                if (task.uri.isNotBlank()) {
                    item {
                        BasicComponent(
                            title = stringResource(R.string.detail_uri),
                            summary = task.uri,
                            onClick = onCopyLink,
                        )
                    }
                }
                if (task.status == DownloadStatus.Active && task.numConnections > 0) {
                    item {
                        BasicComponent(
                            title = stringResource(R.string.detail_connections),
                            summary = task.numConnections.toString(),
                        )
                    }
                }
                if (task.checksum.isNotBlank()) {
                    item {
                        BasicComponent(
                            title = stringResource(R.string.detail_checksum),
                            summary = task.checksum,
                        )
                    }
                }
                item {
                    BasicComponent(
                        title = stringResource(R.string.detail_tag),
                        summary = tag ?: stringResource(R.string.settings_not_set),
                        onClick = onEditTag,
                    )
                }
                if (task.status == DownloadStatus.Error) {
                    item {
                        val hint = errorKindHint(task)
                        val message = task.errorMessage
                        val errorText =
                            when {
                                hint != null && message != null -> "$hint · $message"
                                hint != null -> hint
                                message != null -> message
                                else -> stringResource(R.string.downloads_status_error)
                            }
                        BasicComponent(
                            title = stringResource(R.string.detail_error),
                            summary = errorText,
                        )
                    }
                }
            }
        }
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
