package com.elysifyre.runner.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.FileKinds
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.ui.theme.Spacing
import com.elysifyre.runner.ui.theme.TaskCardTokens
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.LinearProgressIndicator
import io.github.suqi8.coui.kmp.basic.SwipeAction
import io.github.suqi8.coui.kmp.basic.SwipeActionItem
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.Colors
import io.github.suqi8.coui.kmp.theme.TextStyles

/**
 * One download row 鈥?the task card 2.0 of docs/DESIGN.md 搂5.1.
 *
 * A 44dp file-type container on the left, the title (one line) and a state-dependent meta line
 * (tnum so the numbers do not jitter), a 4dp progress bar with the percentage on its right, and
 * the actions that fit the task's state on the top right (a main action plus remove).
 *
 * [compact] is the "compact" list density: less padding and a shorter meta line (no ETA).
 * [selectable] shows the checkbox; [selected] is its state.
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
    compact: Boolean = false,
    onSwipeAction: ((SwipeActionKind) -> Unit)? = null,
) {
    val colors = COUITheme.colorScheme
    val texts = COUITheme.textStyles
    val kind = FileKinds.of(task.name, task.isTorrent)
    val padding = if (compact) TaskCardTokens.compactCardPadding else TaskCardTokens.standardCardPadding
    val pauseLabel = stringResource(R.string.downloads_action_pause)
    val deleteLabel = stringResource(R.string.downloads_action_remove)
    val canPause = task.status == DownloadStatus.Active || task.status == DownloadStatus.Waiting
    val swipeActions =
        remember(task.status, pauseLabel, deleteLabel) {
            buildList {
                if (canPause) {
                    add(SwipeAction(label = pauseLabel, icon = COUIIcons.Pause, contentDescription = pauseLabel))
                }
                add(SwipeAction(label = deleteLabel, icon = COUIIcons.Delete, contentDescription = deleteLabel))
            }
        }
    val card: @Composable () -> Unit = {
        TaskCardBody(
            task = task,
            kind = kind,
            padding = padding,
            colors = colors,
            texts = texts,
            onClick = onClick,
            onLongPress = onLongPress,
            onPause = onPause,
            onResume = onResume,
            onRetry = onRetry,
            onExport = onExport,
            onRemove = onRemove,
            compact = compact,
            modifier = if (onSwipeAction != null) Modifier else modifier,
        )
    }
    if (onSwipeAction != null) {
        SwipeActionItem(
            actions = swipeActions,
            onActionClick = { index ->
                // The action list is [Pause?, Delete]: index 0 is Pause only when the task can pause.
                val action = swipeActions.getOrNull(index) ?: return@SwipeActionItem
                val isPause = canPause && action.label == pauseLabel
                onSwipeAction(if (isPause) SwipeActionKind.Pause else SwipeActionKind.Delete)
            },
            modifier = modifier,
        ) {
            card()
        }
    } else {
        card()
    }
}

/** What a left swipe on a task card can ask for (docs/DESIGN.md 搂5.2). */
enum class SwipeActionKind { Pause, Delete }

/** The card itself, without the swipe wrapper: one place for the layout. */
@Composable
private fun TaskCardBody(
    task: DownloadTask,
    kind: FileKinds.Kind,
    padding: androidx.compose.ui.unit.Dp,
    colors: Colors,
    texts: io.github.suqi8.coui.kmp.theme.TextStyles,
    onClick: (() -> Unit)?,
    onLongPress: (() -> Unit)?,
    onPause: (() -> Unit)?,
    onResume: (() -> Unit)?,
    onRetry: (() -> Unit)?,
    onExport: (() -> Unit)?,
    onRemove: () -> Unit,
    compact: Boolean,
    modifier: Modifier,
) {
    Card(
        modifier = modifier.padding(horizontal = Spacing.page).padding(bottom = Spacing.cardGap),
        onClick = onClick,
        onLongPress = onLongPress,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(padding)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                FileTypeContainer(kind = kind)
                Spacer(Modifier.width(Spacing.iconText))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = task.name,
                            style = texts.bodyL,
                            color = colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        StatusBadge(task = task)
                    }
                    Spacer(Modifier.height(Spacing.xs))
                    MetaLine(task = task, compact = compact, colors = colors)
                    if (task.status == DownloadStatus.Error) {
                        val hint = errorKindHint(task)
                        if (hint != null) {
                            Spacer(Modifier.height(Spacing.xs))
                            Text(
                                text = hint,
                                style = texts.bodyS,
                                color = colors.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(Spacing.s))
                CardActions(
                    task = task,
                    onPause = onPause,
                    onResume = onResume,
                    onRetry = onRetry,
                    onExport = onExport,
                    onRemove = onRemove,
                )
            }
            Spacer(Modifier.height(Spacing.m))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = task.progress,
                    modifier = Modifier.weight(1f).height(TaskCardTokens.progressHeight),
                )
                Spacer(Modifier.width(Spacing.s))
                Text(
                    text = "${(task.progress * 100).toInt().coerceIn(0, 100)}%",
                    style = COUITheme.textStyles.bodyS.tnum(),
                    color = colors.labelSecondary,
                )
            }
        }
    }
}

/** The 44dp rounded container with the file-type glyph in its semantic colour (搂5.9). */
@Composable
private fun FileTypeContainer(kind: FileKinds.Kind) {
    val colors = COUITheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(TaskCardTokens.iconContainerSize)
                .clip(TaskCardTokens.iconContainerShape)
                .background(colors.container4),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = FileKinds.icon(kind),
            contentDescription = stringResource(kind.labelRes),
            tint = FileKinds.tint(kind, colors),
            modifier = Modifier.size(24.dp),
        )
    }
}

/** The state badge; Active has none (docs/DESIGN.md D3: only non-Active states get a badge). */
@Composable
private fun StatusBadge(task: DownloadTask) {
    val colors = COUITheme.colorScheme
    val (labelRes, container) =
        when (task.status) {
            DownloadStatus.Waiting -> R.string.downloads_status_waiting to colors.container4
            DownloadStatus.Paused -> R.string.downloads_status_paused to colors.container4
            DownloadStatus.Error -> R.string.downloads_status_error to colors.containerRed
            DownloadStatus.Complete -> R.string.downloads_status_complete to colors.containerGreen
            DownloadStatus.Removed -> R.string.downloads_status_removed to colors.container4
            DownloadStatus.Active -> return
        }
    Text(
        text = stringResource(labelRes),
        style = COUITheme.textStyles.caption,
        color = colors.labelPrimary,
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(container)
                .padding(horizontal = Spacing.s, vertical = Spacing.xs),
    )
}

/** The meta line under the title; fields follow the task's state (搂5.1 table). */
@Composable
private fun MetaLine(
    task: DownloadTask,
    compact: Boolean,
    colors: Colors,
) {
    val text =
        when (task.status) {
            DownloadStatus.Active -> {
                val speed = Formatters.speed(task.downloadSpeed)
                val done = "${Formatters.bytes(task.completedLength)} / ${Formatters.bytes(task.totalLength)}"
                if (compact) {
                    "$speed 路 $done"
                } else {
                    val eta = Formatters.eta(task.totalLength - task.completedLength, task.downloadSpeed)
                    val etaText =
                        if (eta >= 0L) " 路 " + stringResource(R.string.detail_eta, Formatters.duration(eta)) else ""
                    "$speed$etaText 路 $done"
                }
            }
            DownloadStatus.Waiting -> stringResource(R.string.downloads_status_waiting)
            DownloadStatus.Paused ->
                stringResource(R.string.downloads_status_paused) +
                    " 路 ${Formatters.bytes(task.completedLength)} / ${Formatters.bytes(task.totalLength)}"
            DownloadStatus.Error -> task.errorMessage ?: stringResource(R.string.downloads_status_error)
            DownloadStatus.Complete ->
                stringResource(R.string.downloads_status_complete) + " 路 " + Formatters.bytes(task.totalLength)
            DownloadStatus.Removed -> stringResource(R.string.downloads_status_removed)
        }
    Text(
        text = text,
        style = COUITheme.textStyles.bodyS.tnum(),
        color = if (task.status == DownloadStatus.Error) colors.error else colors.labelSecondary,
        maxLines = if (compact) 1 else 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The top-right actions: one main action that fits the state, then remove. */
@Composable
private fun CardActions(
    task: DownloadTask,
    onPause: (() -> Unit)?,
    onResume: (() -> Unit)?,
    onRetry: (() -> Unit)?,
    onExport: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    val colors = COUITheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onResume != null && (task.status == DownloadStatus.Paused || task.status == DownloadStatus.Waiting)) {
            IconButton(onClick = onResume) {
                Icon(
                    imageVector = COUIIcons.Play,
                    contentDescription = stringResource(R.string.downloads_action_resume),
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        } else if (onPause != null && (task.status == DownloadStatus.Active || task.status == DownloadStatus.Waiting)) {
            IconButton(onClick = onPause) {
                Icon(
                    imageVector = COUIIcons.Pause,
                    contentDescription = stringResource(R.string.downloads_action_pause),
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
        } else if (onExport != null && task.status == DownloadStatus.Complete) {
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
                contentDescription = stringResource(R.string.downloads_action_remove),
                tint = colors.labelSecondary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Equal-width digits so a speed / percentage that updates every second does not jitter. */
private fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")
