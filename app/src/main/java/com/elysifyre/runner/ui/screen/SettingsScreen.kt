package com.elysifyre.runner.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.CouiTopBarStyle
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Settings page: the COUI settings recipe —
 * `PreferenceCategory` + `Card` + `CardListGroup { item { ... } }`.
 *
 * No hand-made dividers and no padding around row icons; the group draws them.
 */
@Composable
fun SettingsScreen(
    downloadDir: String,
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = true,
    onBlurEnabledChange: (Boolean) -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    var dialog by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
    // The exemption is granted in a separate system screen, so the row re-reads it while the
    // page is on screen instead of only when it is first composed.
    val batteryExempt by produceState(
        initialValue = isBatteryExempt(powerManager, context.packageName),
    ) {
        while (true) {
            value = withContext(Dispatchers.IO) { isBatteryExempt(powerManager, context.packageName) }
            delay(EXEMPT_POLL_MS)
        }
    }
    // The real engine version comes from aria2.getVersion; until the engine is up there is
    // nothing to ask, so the build-time version is the fallback and the page re-tries.
    val engineVersion by produceState<String?>(initialValue = null) {
        while (value == null) {
            value = withContext(Dispatchers.IO) { RunnerEngine.repository.engineVersion() }
            if (value == null) delay(ENGINE_RETRY_MS)
        }
    }
    val engineText =
        engineVersion?.let { stringResource(R.string.settings_engine_summary_version, it) }
            ?: stringResource(R.string.settings_engine_summary)
    val licenceText = stringResource(R.string.settings_open_source_text)

    CouiPage(
        title = stringResource(R.string.settings_title),
        modifier = modifier,
        topBarStyle = CouiTopBarStyle.SettingsHome,
        bottomBar = bottomBar,
        overlays = {
            InfoDialog(
                show = dialog,
                onDismiss = { dialog = null },
            )
        },
    ) {
        item(key = "download_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_download))
        }
        item(key = "download_card") {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_download_dir),
                            summary = downloadDir,
                            onClick = { dialog = downloadDir },
                        )
                    }
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.settings_blur),
                            summary = stringResource(R.string.settings_blur_summary),
                            checked = blurEnabled,
                            onCheckedChange = onBlurEnabledChange,
                        )
                    }
                    item {
                        // The engine is a foreground service; the OEM's battery saver is what
                        // kills it in the background, so the page links to the system exemption.
                        ArrowPreference(
                            title = stringResource(R.string.settings_battery),
                            summary =
                                stringResource(
                                    if (batteryExempt) {
                                        R.string.settings_battery_summary_on
                                    } else {
                                        R.string.settings_battery_summary_off
                                    },
                                ),
                            onClick = {
                                if (batteryExempt) {
                                    dialog = context.getString(R.string.settings_battery_summary_on)
                                } else {
                                    requestIgnoreBatteryOptimization(context)
                                }
                            },
                        )
                    }
                }
            }
        }

        item(key = "about_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_about))
        }
        item(key = "about_card") {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_engine),
                            summary = engineText,
                            onClick = { dialog = engineText },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_open_source),
                            onClick = { dialog = licenceText },
                        )
                    }
                }
            }
        }
    }
}

/**
 * A simple info dialog: the [show] string is the body, one "OK" button closes it.
 */
@Composable
private fun InfoDialog(
    show: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayDialog(
        show = show != null,
        modifier = modifier,
        title = stringResource(R.string.settings_title),
        summary = show.orEmpty(),
        onDismissRequest = onDismiss,
    ) {
        DialogButtonBar(
            negative = null,
            positive =
                DialogButtonBarAction(
                    text = stringResource(R.string.common_ok),
                    onClick = onDismiss,
                ),
        )
    }
}

/** How long the engine row waits before asking aria2 for its version again. */
private const val ENGINE_RETRY_MS = 2_000L

/** How often the battery-optimisation row re-reads the exemption. */
private const val EXEMPT_POLL_MS = 2_000L

/** True when Android will let Runner's foreground service keep running in the background. */
private fun isBatteryExempt(
    powerManager: PowerManager?,
    packageName: String,
): Boolean = powerManager?.isIgnoringBatteryOptimizations(packageName) == true

/**
 * Opens the system dialog that exempts Runner from battery optimisation, falling back to the
 * list of apps when a device does not offer the per-app dialog.
 */
private fun requestIgnoreBatteryOptimization(context: Context) {
    val direct =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )
    runCatching { context.startActivity(direct) }
        .onFailure { Log.w(TAG, "battery optimisation dialog unavailable", it) }
        .recoverCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        .onFailure { Log.w(TAG, "battery optimisation settings unavailable", it) }
}

private const val TAG = "SettingsScreen"
