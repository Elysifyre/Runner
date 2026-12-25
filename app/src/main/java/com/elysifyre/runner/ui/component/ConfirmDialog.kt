package com.elysifyre.runner.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.elysifyre.runner.R
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog

/**
 * Asks before doing something that cannot be undone, like clearing a whole list.
 *
 * An [OverlayDialog] has to sit inside a COUI `Scaffold` — the page's `overlays = { … }` slot
 * (docs/PLAN.md §4 rule 1). [show] = false keeps it hidden.
 */
@Composable
fun ConfirmDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                ),
            positive =
                DialogButtonBarAction(
                    text = confirmText,
                    recommended = true,
                    onClick = onConfirm,
                ),
        )
    }
}
