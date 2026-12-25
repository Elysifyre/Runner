package com.elysifyre.runner.ui.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import com.elysifyre.runner.R
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog

/**
 * "Add download" dialog: one URL field, a confirm button and a file picker.
 *
 * An [OverlayDialog] must live inside a COUI `Scaffold` — the page's
 * `overlays = { … }` slot (see docs/PLAN.md §4 rule 1). It has no blur
 * parameters: the page's `LocalPanelMaterialBlur` provides them.
 *
 * When the dialog opens and the field is empty, a link already on the clipboard is
 * pre-filled (the usual "copy a link, then add it" flow). A `.torrent` or a Metalink
 * document is a file rather than a URL, so it goes through the system picker and comes
 * back here as a [Uri].
 */
@Composable
fun AddTaskDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFilePicked: (Uri) -> Unit = {},
) {
    var text by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val trimmed = text.trim()
    val valid = isValidUri(trimmed)
    // Any MIME type: a .torrent is reported as application/x-bittorrent by some file
    // managers and as octet-stream by others, so the content is checked when it is read.
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                text = ""
                onFilePicked(uri)
            }
        }

    LaunchedEffect(show) {
        if (show && text.isEmpty()) {
            val clip =
                clipboard
                    .getText()
                    ?.text
                    ?.trim()
                    .orEmpty()
            if (isValidUri(clip)) text = clip
        }
    }

    OverlayDialog(
        show = show,
        modifier = modifier,
        title = stringResource(R.string.add_title),
        onDismissRequest = {
            text = ""
            onDismiss()
        },
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.add_label),
            useLabelAsPlaceholder = true,
            singleLine = true,
            isError = trimmed.isNotEmpty() && !valid,
        )
        TextButton(
            text = stringResource(R.string.add_pick_file),
            onClick = { filePicker.launch(arrayOf("*/*")) },
        )
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.add_cancel),
                    onClick = {
                        text = ""
                        onDismiss()
                    },
                ),
            positive =
                DialogButtonBarAction(
                    text = stringResource(R.string.add_confirm),
                    enabled = valid,
                    recommended = true,
                    onClick = {
                        onConfirm(trimmed)
                        text = ""
                    },
                ),
        )
    }
}

/**
 * v0.1 accepts direct links and BitTorrent magnet links — the two URI kinds aria2's
 * `addUri` takes. The scheme check keeps a stray word from being sent to aria2.
 */
private fun isValidUri(text: String): Boolean {
    val lower = text.lowercase()
    if (lower.startsWith("magnet:?")) return true
    return lower.startsWith("http://") ||
        lower.startsWith("https://") ||
        lower.startsWith("ftp://") ||
        lower.startsWith("sftp://")
}
