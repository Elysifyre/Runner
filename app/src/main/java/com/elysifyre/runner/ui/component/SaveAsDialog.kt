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
 * "Save to Downloads" dialog: the file name that the export should get, editable.
 *
 * This is where a finished download is renamed — aria2 tracks a finished task by its
 * path, so the file aria2 wrote keeps its name; the copy that lands in the public
 * Downloads folder is the one the user names.
 *
 * [fileName] is the suggested name; `null` keeps the dialog hidden.
 */
@Composable
fun SaveAsDialog(
    fileName: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(fileName) { mutableStateOf(fileName.orEmpty()) }
    val trimmed = text.trim()
    // A path separator would make MediaStore refuse the row; keep the dialog in error.
    val valid = trimmed.isNotEmpty() && !trimmed.contains('/')

    OverlayDialog(
        show = fileName != null,
        modifier = modifier,
        title = stringResource(R.string.completed_save_as_title),
        summary = stringResource(R.string.completed_save_as_summary),
        onDismissRequest = onDismiss,
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.completed_save_as_label),
            useLabelAsPlaceholder = true,
            singleLine = true,
            isError = !valid,
        )
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                ),
            positive =
                DialogButtonBarAction(
                    text = stringResource(R.string.completed_save_as_confirm),
                    enabled = valid,
                    recommended = true,
                    onClick = { onConfirm(trimmed) },
                ),
        )
    }
}
