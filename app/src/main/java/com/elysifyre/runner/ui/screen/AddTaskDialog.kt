package com.elysifyre.runner.ui.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.data.net.LinkProbe
import com.elysifyre.runner.data.net.ProbeResult
import com.elysifyre.runner.domain.Checksums
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.domain.Links
import com.elysifyre.runner.domain.TaskOptions
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Add download" dialog: a URL field (one link per line, several at once work too), a paste
 * button, a file picker, a "probe" button and a collapsible advanced section for per-task
 * options (docs/PLAN.md §9.3 decision 13).
 *
 * The clipboard is never read on its own (docs/PLAN.md §9.1 decision 7): the paste button is
 * the one place it is used. A `.torrent` or a Metalink document is a file rather than a URL,
 * so it goes through the system picker and comes back here as a [Uri].
 *
 * An [OverlayDialog] must live inside a COUI `Scaffold` — the page's
 * `overlays = { … }` slot (see docs/PLAN.md §4 rule 1).
 */
@Composable
fun AddTaskDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<String>, TaskOptions) -> Unit,
    modifier: Modifier = Modifier,
    onFilePicked: (Uri) -> Unit = {},
    prefill: String? = null,
) {
    var text by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    val fields = remember { TaskOptionFields() }
    var probing by remember { mutableStateOf(false) }
    var probeResult by remember { mutableStateOf<ProbeResult?>(null) }
    var probeFailed by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val trimmed = text.trim()
    val links = Links.parseAll(trimmed)
    val valid = links.isNotEmpty()
    // Any MIME type: a .torrent is reported as application/x-bittorrent by some file
    // managers and as octet-stream by others, so the content is checked when it is read.
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                text = ""
                onFilePicked(uri)
            }
        }

    /** Clears the dialog so the next open starts fresh. */
    fun reset() {
        text = ""
        showAdvanced = false
        fields.reset()
        probing = false
        probeResult = null
        probeFailed = false
    }

    /** Runs the `HEAD` probe for one link off the main thread; fills the name when it is empty. */
    fun probeLink(url: String) {
        probing = true
        probeFailed = false
        probeResult = null
        scope.launch {
            val result = withContext(Dispatchers.IO) { LinkProbe.probe(url) }
            probing = false
            probeResult = result
            probeFailed = result == null
            val name = result?.fileName
            if (name != null && fields.out.isBlank()) fields.out = name
        }
    }

    // A link shared into Runner (or a pending one from the caller) fills the field; the
    // clipboard is only used when the user presses the paste button.
    LaunchedEffect(show, prefill) {
        if (!show) return@LaunchedEffect
        reset()
        if (prefill != null) text = prefill
    }

    OverlayDialog(
        show = show && !showAdvanced,
        modifier = modifier,
        title = stringResource(R.string.add_title),
        onDismissRequest = {
            reset()
            onDismiss()
        },
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.add_label),
            useLabelAsPlaceholder = true,
            singleLine = false,
            minLines = 1,
            maxLines = 5,
            isError = trimmed.isNotEmpty() && !valid,
        )
        if (probing || probeFailed || probeResult != null) {
            ProbeStatus(
                probing = probing,
                failed = probeFailed,
                result = probeResult,
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                text = stringResource(R.string.add_paste),
                onClick = {
                    val clip =
                        clipboard
                            .getText()
                            ?.text
                            ?.trim()
                            .orEmpty()
                    if (clip.isNotEmpty()) text = clip
                },
            )
            TextButton(
                text = stringResource(R.string.add_probe),
                onClick = { links.firstOrNull()?.let { probeLink(it) } },
                enabled = links.size == 1 && !probing,
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(
                text = stringResource(R.string.add_pick_file),
                onClick = { filePicker.launch(arrayOf("*/*")) },
            )
            TextButton(
                text = stringResource(R.string.add_advanced_show),
                onClick = { showAdvanced = true },
            )
        }
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.add_cancel),
                    onClick = {
                        reset()
                        onDismiss()
                    },
                ),
            positive =
                DialogButtonBarAction(
                    text = stringResource(R.string.add_confirm),
                    enabled = valid && fields.valid,
                    recommended = true,
                    onClick = {
                        onConfirm(links, fields.build())
                        reset()
                    },
                ),
        )
    }
    AdvancedOptionsDialog(
        show = show && showAdvanced,
        fields = fields,
        onDismiss = { showAdvanced = false },
    )
}

/** The per-task option fields typed into the advanced dialog; blanks mean "use the default". */
private class TaskOptionFields {
    var out by mutableStateOf("")
    var dir by mutableStateOf("")
    var split by mutableStateOf("")
    var proxy by mutableStateOf("")
    var userAgent by mutableStateOf("")
    var referer by mutableStateOf("")
    var cookie by mutableStateOf("")
    var header by mutableStateOf("")
    var httpUser by mutableStateOf("")
    var httpPassword by mutableStateOf("")
    var checksum by mutableStateOf("")

    val splitOk: Boolean get() = split.isBlank() || (split.toIntOrNull()?.let { it in 1..16 } == true)

    val checksumOk: Boolean get() = Checksums.isValidOrEmpty(checksum) || Checksums.normalize(checksum).isNotEmpty()

    /** True when every field holds a value aria2 will accept. */
    val valid: Boolean get() = splitOk && checksumOk

    fun reset() {
        out = ""
        dir = ""
        split = ""
        proxy = ""
        userAgent = ""
        referer = ""
        cookie = ""
        header = ""
        httpUser = ""
        httpPassword = ""
        checksum = ""
    }

    /** The options as aria2 takes them, blanks dropped and the checksum normalised. */
    fun build(): TaskOptions =
        TaskOptions(
            dir = dir,
            out = out,
            split = split.toIntOrNull(),
            proxy = proxy,
            userAgent = userAgent,
            referer = referer,
            cookie = cookie,
            header = header,
            httpUser = httpUser,
            httpPassword = httpPassword,
            checksum = Checksums.normalize(checksum),
        )
}

/**
 * The collapsible advanced section of the add dialog, as a dialog of its own: a tall form with
 * eleven fields would push the buttons off the screen, so it scrolls inside its own panel.
 */
@Composable
private fun AdvancedOptionsDialog(
    show: Boolean,
    fields: TaskOptionFields,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = stringResource(R.string.add_advanced_show),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
        ) {
            OptionField(
                value = fields.out,
                onValueChange = { fields.out = it },
                label = stringResource(R.string.add_out),
            )
            OptionField(
                value = fields.dir,
                onValueChange = { fields.dir = it },
                label = stringResource(R.string.add_dir),
            )
            OptionField(
                value = fields.split,
                onValueChange = { fields.split = it },
                label = stringResource(R.string.add_split),
                isError = !fields.splitOk,
            )
            OptionField(
                value = fields.proxy,
                onValueChange = { fields.proxy = it },
                label = stringResource(R.string.add_proxy),
            )
            OptionField(
                value = fields.userAgent,
                onValueChange = { fields.userAgent = it },
                label = stringResource(R.string.add_user_agent),
            )
            OptionField(
                value = fields.referer,
                onValueChange = { fields.referer = it },
                label = stringResource(R.string.add_referer),
            )
            OptionField(
                value = fields.cookie,
                onValueChange = { fields.cookie = it },
                label = stringResource(R.string.add_cookie),
            )
            OptionField(
                value = fields.header,
                onValueChange = { fields.header = it },
                label = stringResource(R.string.add_header),
            )
            OptionField(
                value = fields.httpUser,
                onValueChange = { fields.httpUser = it },
                label = stringResource(R.string.add_http_user),
            )
            OptionField(
                value = fields.httpPassword,
                onValueChange = { fields.httpPassword = it },
                label = stringResource(R.string.add_http_password),
            )
            OptionField(
                value = fields.checksum,
                onValueChange = { fields.checksum = it },
                label = stringResource(R.string.add_checksum),
                isError = !fields.checksumOk,
            )
        }
        DialogButtonBar(
            negative = null,
            positive =
                DialogButtonBarAction(
                    text = stringResource(R.string.common_ok),
                    onClick = onDismiss,
                    recommended = true,
                ),
        )
    }
}

/** One line under the URL field: what the `HEAD` probe found, or that it is running / failed. */
@Composable
private fun ProbeStatus(
    probing: Boolean,
    failed: Boolean,
    result: ProbeResult?,
    modifier: Modifier = Modifier,
) {
    val colors = COUITheme.colorScheme
    val message =
        when {
            probing -> stringResource(R.string.add_probe_running)
            failed -> stringResource(R.string.add_probe_failed)
            else -> {
                val name = result?.fileName ?: "—"
                val size = result?.sizeBytes?.let { Formatters.bytes(it) } ?: "—"
                val resume =
                    stringResource(
                        if (result?.resumable == true) {
                            R.string.add_probe_resumable
                        } else {
                            R.string.add_probe_not_resumable
                        },
                    )
                "$name · $size · $resume"
            }
        }
    Text(
        text = message,
        color = if (failed) colors.error else colors.labelSecondary,
        style = COUITheme.textStyles.bodyS,
        modifier = modifier.fillMaxWidth(),
    )
}

/** One optional text field in the advanced section of the add dialog. */
@Composable
private fun OptionField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = label,
        useLabelAsPlaceholder = true,
        singleLine = true,
        isError = isError,
    )
}
