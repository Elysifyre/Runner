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
import androidx.core.app.NotificationManagerCompat
import com.elysifyre.runner.R
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.domain.ProxyUrl
import com.elysifyre.runner.domain.SpeedLimits
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.CouiTopBarStyle
import com.elysifyre.runner.ui.component.NameDialog
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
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
    speedLimitKb: Int = 0,
    onSpeedLimitChange: (Int) -> Unit = {},
    maxConcurrent: Int = 3,
    onMaxConcurrentChange: (Int) -> Unit = {},
    taskNotifications: Boolean = true,
    onTaskNotificationsChange: (Boolean) -> Unit = {},
    onEngineSettingsChanged: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
) {
    var dialog by remember { mutableStateOf<DialogInfo?>(null) }
    var editing by remember { mutableStateOf<SettingField?>(null) }
    val context = LocalContext.current
    val manager = RunnerEngine.processManager
    var proxy by remember { mutableStateOf(manager.proxy) }
    var userAgent by remember { mutableStateOf(manager.userAgent) }
    var referer by remember { mutableStateOf(manager.referer) }
    var cookie by remember { mutableStateOf(manager.cookie) }
    var trackers by remember { mutableStateOf(manager.trackers) }
    var seedTimeMinutes by remember { mutableStateOf(manager.seedTimeMinutes) }

    /** The value shown for [field]; also what its dialog starts with. */
    fun valueOf(field: SettingField): String =
        when (field) {
            SettingField.Proxy -> proxy
            SettingField.UserAgent -> userAgent
            SettingField.Referer -> referer
            SettingField.Cookie -> cookie
            SettingField.Trackers -> trackers
        }

    /** Persists [field] and asks the caller to restart the engine so aria2.conf is re-read. */
    fun applyField(
        field: SettingField,
        value: String,
    ) {
        when (field) {
            SettingField.Proxy -> {
                proxy = value
                manager.proxy = value
            }
            SettingField.UserAgent -> {
                userAgent = value
                manager.userAgent = value
            }
            SettingField.Referer -> {
                referer = value
                manager.referer = value
            }
            SettingField.Cookie -> {
                cookie = value
                manager.cookie = value
            }
            SettingField.Trackers -> {
                trackers = value
                manager.trackers = value
            }
        }
        onEngineSettingsChanged()
    }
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
    val notSet = stringResource(R.string.settings_not_set)
    val downloadDirInfo = stringResource(R.string.settings_download_dir_info, downloadDir)
    val seedOff = stringResource(R.string.bt_seed_off)
    val seedLabels =
        remember(seedOff, context) {
            SEED_TIME_CHOICES.map { minutes ->
                if (minutes <= 0) seedOff else context.getString(R.string.bt_seed_minutes, minutes)
            }
        }
    val unlimitedLabel = stringResource(R.string.settings_speed_unlimited)
    val speedLabels =
        remember(unlimitedLabel) {
            SpeedLimits.CHOICES_KB.map { Formatters.speedLimit(it, unlimitedLabel) }
        }
    val parallelLabels = remember { PARALLEL_CHOICES.map { it.toString() } }
    // Like the battery row below: the permission lives in a system screen, so the state is
    // re-read while the page is on screen.
    val notificationsEnabled by produceState(
        initialValue = notificationsEnabled(context),
    ) {
        while (true) {
            value = withContext(Dispatchers.IO) { notificationsEnabled(context) }
            delay(EXEMPT_POLL_MS)
        }
    }

    CouiPage(
        title = stringResource(R.string.settings_title),
        modifier = modifier,
        topBarStyle = CouiTopBarStyle.SettingsHome,
        bottomBar = bottomBar,
        overlays = {
            InfoDialog(
                dialog = dialog,
                onDismiss = { dialog = null },
            )
            editing?.let { field ->
                NameDialog(
                    title = stringResource(fieldTitle(field)),
                    summary = stringResource(fieldSummary(field)),
                    label = stringResource(fieldLabel(field)),
                    confirmText = stringResource(R.string.common_ok),
                    initialName = valueOf(field),
                    onDismiss = { editing = null },
                    onConfirm = { value ->
                        editing = null
                        applyField(field, value)
                    },
                    // Any text is a value here, including an empty one (which clears the option);
                    // the proxy is the one that has a format aria2 would refuse at startup.
                    isValid = { value -> field != SettingField.Proxy || ProxyUrl.isValid(value) },
                )
            }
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
                            onClick = {
                                dialog =
                                    DialogInfo(
                                        context.getString(R.string.settings_download_dir),
                                        downloadDirInfo,
                                    )
                            },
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
                        // aria2 applies both limits live (aria2.changeGlobalOption), so a change
                        // here also affects downloads that are already running.
                        OverlayDropdownPreference(
                            items = speedLabels,
                            selectedIndex = SpeedLimits.indexOf(speedLimitKb),
                            title = stringResource(R.string.settings_speed_limit),
                            summary = stringResource(R.string.settings_speed_limit_summary),
                            onSelectedIndexChange = { index -> onSpeedLimitChange(SpeedLimits.CHOICES_KB[index]) },
                        )
                    }
                    item {
                        OverlayDropdownPreference(
                            items = parallelLabels,
                            selectedIndex =
                                (maxConcurrent - PARALLEL_CHOICES.first).coerceIn(
                                    0,
                                    PARALLEL_CHOICES.last - PARALLEL_CHOICES.first,
                                ),
                            title = stringResource(R.string.settings_max_concurrent),
                            summary = stringResource(R.string.settings_max_concurrent_summary),
                            onSelectedIndexChange = { index -> onMaxConcurrentChange(PARALLEL_CHOICES.first + index) },
                        )
                    }
                    item {
                        // One notification per download, on top of the summary one. Only finished
                        // or failed tasks are allowed to make a sound (separate channel).
                        SwitchPreference(
                            title = stringResource(R.string.settings_task_notifications),
                            summary = stringResource(R.string.settings_task_notifications_summary),
                            checked = taskNotifications,
                            onCheckedChange = onTaskNotificationsChange,
                        )
                    }
                    if (!notificationsEnabled) {
                        item {
                            // The switch above cannot turn the system permission back on, so say
                            // so and lead to the screen that can.
                            ArrowPreference(
                                title = stringResource(R.string.settings_notifications_blocked),
                                summary = stringResource(R.string.settings_notifications_blocked_summary),
                                onClick = { openNotificationSettings(context) },
                            )
                        }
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
                                    dialog =
                                        DialogInfo(
                                            context.getString(R.string.settings_battery),
                                            context.getString(R.string.settings_battery_summary_on),
                                        )
                                } else {
                                    requestIgnoreBatteryOptimization(context)
                                }
                            },
                        )
                    }
                }
            }
        }

        item(key = "network_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_network))
        }
        item(key = "network_card") {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        // These four go into aria2.conf, so they reach aria2 when the engine
                        // restarts — the caller does that right after a value changes.
                        ArrowPreference(
                            title = stringResource(R.string.settings_proxy),
                            summary = proxy.ifBlank { notSet },
                            onClick = { editing = SettingField.Proxy },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_user_agent),
                            summary = userAgent.ifBlank { notSet },
                            onClick = { editing = SettingField.UserAgent },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_referer),
                            summary = referer.ifBlank { notSet },
                            onClick = { editing = SettingField.Referer },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_cookie),
                            summary = cookie.ifBlank { notSet },
                            onClick = { editing = SettingField.Cookie },
                        )
                    }
                }
            }
        }

        item(key = "bt_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_bt))
        }
        item(key = "bt_card") {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        OverlayDropdownPreference(
                            items = seedLabels,
                            selectedIndex = SEED_TIME_CHOICES.indexOf(seedTimeMinutes).coerceAtLeast(0),
                            title = stringResource(R.string.settings_seed_time),
                            summary = stringResource(R.string.settings_seed_time_summary),
                            onSelectedIndexChange = { index ->
                                val minutes = SEED_TIME_CHOICES[index]
                                seedTimeMinutes = minutes
                                manager.seedTimeMinutes = minutes
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_trackers),
                            summary = trackers.ifBlank { notSet },
                            onClick = { editing = SettingField.Trackers },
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
                            onClick = {
                                dialog = DialogInfo(context.getString(R.string.settings_engine), engineText)
                            },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_open_source),
                            onClick = {
                                dialog = DialogInfo(context.getString(R.string.settings_open_source), licenceText)
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * A simple info dialog: [dialog] carries a title and a body, one "OK" button closes it.
 */
@Composable
private fun InfoDialog(
    dialog: DialogInfo?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayDialog(
        show = dialog != null,
        modifier = modifier,
        title = dialog?.title.orEmpty(),
        summary = dialog?.body.orEmpty(),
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

/** The parallel-download counts the settings page offers; the labels are these numbers as text. */
private val PARALLEL_CHOICES = 1..5

/** True when Android will actually post Runner's notifications: system permission + app switch. */
private fun notificationsEnabled(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

/**
 * Opens the system notification settings for Runner — the only place the permission can be
 * given back after it was denied — falling back to the app's details page.
 */
private fun openNotificationSettings(context: Context) {
    val direct =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    runCatching { context.startActivity(direct) }
        .onFailure { Log.w(TAG, "notification settings unavailable", it) }
        .recoverCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
        }.onFailure { Log.w(TAG, "app details settings unavailable", it) }
}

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

/** What an info dialog shows: a title and a body. */
private data class DialogInfo(
    val title: String,
    val body: String,
)

/** The text settings, each edited through its own dialog. */
private enum class SettingField { Proxy, UserAgent, Referer, Cookie, Trackers }

private fun fieldTitle(field: SettingField): Int =
    when (field) {
        SettingField.Proxy -> R.string.settings_proxy
        SettingField.UserAgent -> R.string.settings_user_agent
        SettingField.Referer -> R.string.settings_referer
        SettingField.Cookie -> R.string.settings_cookie
        SettingField.Trackers -> R.string.settings_trackers
    }

private fun fieldLabel(field: SettingField): Int = fieldTitle(field)

private fun fieldSummary(field: SettingField): Int =
    when (field) {
        SettingField.Proxy -> R.string.settings_proxy_summary
        SettingField.UserAgent -> R.string.settings_user_agent_summary
        SettingField.Referer -> R.string.settings_referer_summary
        SettingField.Cookie -> R.string.settings_cookie_summary
        SettingField.Trackers -> R.string.settings_trackers_summary
    }

/** The `seed-time` values offered, in minutes; 0 stops seeding when the data is complete. */
private val SEED_TIME_CHOICES = listOf(0, 5, 30, 60)
