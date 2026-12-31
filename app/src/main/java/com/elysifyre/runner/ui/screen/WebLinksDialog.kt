package com.elysifyre.runner.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.domain.Links
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * "Links on a page": fetches a page, lists the links on it and adds the ticked ones
 * (docs/PLAN.md 12.8 "网页链接探测（JSoup）").
 *
 * The fetch is done by [onFetch] off the main thread (OkHttp); this dialog only shows the
 * result and collects the selection. [links] is null until the page has been fetched.
 */
@Composable
fun WebLinksDialog(
    show: Boolean,
    links: List<String>?,
    fetching: Boolean,
    failed: Boolean,
    onFetch: (String) -> Unit,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var url by remember(show) { mutableStateOf("") }
    var selected by remember(show) { mutableStateOf(setOf<String>()) }
    val canFetch = url.trim().let { it.isNotEmpty() && Links.isSupported(it) }
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = stringResource(R.string.weblinks_title),
        summary = stringResource(R.string.weblinks_summary),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.weblinks_url),
                useLabelAsPlaceholder = true,
                singleLine = true,
                isError = url.isNotBlank() && !canFetch,
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text =
                        when {
                            fetching -> stringResource(R.string.weblinks_fetching)
                            failed -> stringResource(R.string.weblinks_failed)
                            links == null -> stringResource(R.string.weblinks_hint)
                            links.isEmpty() -> stringResource(R.string.weblinks_empty)
                            else -> stringResource(R.string.weblinks_count, links.size)
                        },
                    style = COUITheme.textStyles.bodyS,
                    color = if (failed) COUITheme.colorScheme.error else COUITheme.colorScheme.labelSecondary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.weblinks_fetch),
                    enabled = canFetch && !fetching,
                    onClick = {
                        selected = emptySet()
                        onFetch(url.trim())
                    },
                )
            }
            if (!links.isNullOrEmpty()) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    links.forEach { link ->
                        val checked = link in selected
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected = if (checked) selected - link else selected + link
                                    },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                state = if (checked) ToggleableState.On else ToggleableState.Off,
                                onClick = null,
                            )
                            Text(
                                text = link,
                                style = COUITheme.textStyles.bodyM,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.add_cancel),
                    onClick = onDismiss,
                ),
            positive =
                DialogButtonBarAction(
                    text = stringResource(R.string.weblinks_add, selected.size),
                    enabled = selected.isNotEmpty(),
                    recommended = true,
                    onClick = { onAdd(selected.toList()) },
                ),
        )
    }
}
