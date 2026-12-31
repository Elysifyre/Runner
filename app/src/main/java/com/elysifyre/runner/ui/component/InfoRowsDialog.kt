package com.elysifyre.runner.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.delay

/** One line of an [InfoRowsDialog]: a label, its value and a copy button. */
data class InfoRow(
    val label: String,
    val value: String,
)

/**
 * A dialog that shows values the user needs elsewhere (connection code, RPC secret) with a
 * copy button per row. [show] keeps it hidden; [onDismiss] closes it.
 */
@Composable
fun InfoRowsDialog(
    title: String,
    summary: String,
    rows: List<InfoRow>,
    show: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val copied = stringResource(R.string.common_copied)
    val copy = stringResource(R.string.common_copy)
    var justCopied by remember(show) { mutableStateOf<String?>(null) }
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            rows.forEach { row ->
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = row.label,
                        style = COUITheme.textStyles.bodyS,
                        color = COUITheme.colorScheme.labelSecondary,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = row.value,
                            style = COUITheme.textStyles.bodyM,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = if (justCopied == row.value) copied else copy,
                            onClick = {
                                clipboard.setText(AnnotatedString(row.value))
                                justCopied = row.value
                            },
                        )
                    }
                }
            }
        }
        DialogButtonBar(
            negative = null,
            positive = DialogButtonBarAction(text = stringResource(R.string.common_ok), onClick = onDismiss),
        )
    }
    // The "copied" label goes back to "copy" after a moment.
    LaunchedEffect(justCopied) {
        if (justCopied != null) {
            delay(1_500)
            justCopied = null
        }
    }
}
