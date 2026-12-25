package com.elysifyre.runner.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.elysifyre.runner.R
import com.elysifyre.runner.domain.DownloadErrorKind
import com.elysifyre.runner.domain.DownloadErrors
import com.elysifyre.runner.domain.DownloadTask

/**
 * A one-line, localised hint at *why* a task failed, read from aria2's `errorCode`.
 *
 * Null when the code is unknown: aria2's own English message is then the only thing there is.
 * Display text lives in the string resources, not in code (docs/PLAN.md §4 rule 4).
 */
@Composable
fun errorKindHint(task: DownloadTask): String? =
    when (DownloadErrors.kindOf(task.errorCode, task.errorMessage)) {
        DownloadErrorKind.Network -> stringResource(R.string.error_kind_network)
        DownloadErrorKind.NotFound -> stringResource(R.string.error_kind_not_found)
        DownloadErrorKind.Storage -> stringResource(R.string.error_kind_storage)
        DownloadErrorKind.Server -> stringResource(R.string.error_kind_server)
        DownloadErrorKind.BadFile -> stringResource(R.string.error_kind_bad_file)
        DownloadErrorKind.Unknown -> null
    }
