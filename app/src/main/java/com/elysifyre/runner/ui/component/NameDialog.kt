package com.elysifyre.runner.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.elysifyre.runner.R
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog

/**
 * A dialog that asks for one file name.
 *
 * Used for the two places a download gets a name the user picks: renaming a waiting/paused
 * download (`aria2.changeOption(out=…)`) and naming a finished file on its way into the
 * public Downloads folder.
 *
 * [initialName] is the prefilled value; `null` keeps the dialog hidden.
 */
@Composable
fun NameDialog(
    title: String,
    summary: String,
    label: String,
    confirmText: String,
    initialName: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    isValid: (String) -> Boolean = { it.isNotBlank() && !it.contains('/') },
    singleLine: Boolean = true,
) {
    var text by remember(initialName) { mutableStateOf(initialName.orEmpty()) }
    val trimmed = text.trim()

    OverlayDialog(
        show = initialName != null,
        modifier = modifier,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = label,
            useLabelAsPlaceholder = true,
            singleLine = singleLine,
            isError = trimmed.isNotEmpty() && !isValid(trimmed),
        )
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                ),
            positive =
                DialogButtonBarAction(
                    text = confirmText,
                    enabled = isValid(trimmed),
                    recommended = true,
                    onClick = { onConfirm(trimmed) },
                ),
        )
    }
}
