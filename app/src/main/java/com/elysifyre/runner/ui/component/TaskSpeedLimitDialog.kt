package com.elysifyre.runner.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.domain.SpeedLimits
import io.github.suqi8.coui.kmp.layout.ListDialogItem
import io.github.suqi8.coui.kmp.overlay.OverlaySingleChoiceDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Picks one download's own speed cap (`aria2.changeOption` `max-download-limit`).
 *
 * The choices are the same caps the global setting offers; the current one is read from aria2
 * when the dialog opens, so it reflects what the task really has.
 */
@Composable
fun TaskSpeedLimitDialog(
    task: DownloadTask?,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlimited = stringResource(R.string.settings_speed_unlimited)
    val items =
        remember(unlimited) {
            SpeedLimits.CHOICES_KB.map { kb -> ListDialogItem(text = Formatters.speedLimit(kb, unlimited)) }
        }
    val current by produceState<Int?>(initialValue = null, task?.gid) {
        value =
            task?.let { target ->
                withContext(Dispatchers.IO) { RunnerEngine.repository.taskSpeedLimitKb(target.gid) }
            }
    }
    OverlaySingleChoiceDialog(
        show = task != null,
        items = items,
        selectedIndex = SpeedLimits.indexOf(current ?: 0),
        onSelectedIndexChange = { index -> onSelect(SpeedLimits.CHOICES_KB[index]) },
        modifier = modifier,
        title = stringResource(R.string.settings_speed_limit),
        summary = task?.name.orEmpty(),
        onDismissRequest = onDismiss,
    )
}
