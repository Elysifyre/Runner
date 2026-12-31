package com.elysifyre.runner.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import com.elysifyre.runner.data.AppPrefs
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.data.connect.RunnerConnect
import com.elysifyre.runner.domain.DownloadDir
import com.elysifyre.runner.domain.Formatters
import com.elysifyre.runner.domain.ProxyUrl
import com.elysifyre.runner.domain.SameFilePolicy
import com.elysifyre.runner.domain.SpeedLimits
import com.elysifyre.runner.ui.CouiPage
import com.elysifyre.runner.ui.CouiTopBarStyle
import com.elysifyre.runner.ui.component.ConfirmDialog
import com.elysifyre.runner.ui.component.InfoRow
import com.elysifyre.runner.ui.component.InfoRowsDialog
import com.elysifyre.runner.ui.component.NameDialog
import com.elysifyre.runner.ui.isWideWindow
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardListGroup
import io.github.suqi8.coui.kmp.basic.TextButton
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
    colorMode: String = AppPrefs.COLOR_SYSTEM,
    onColorModeChange: (String) -> Unit = {},
    darkStyle: String = AppPrefs.DARK_STYLE_FOLLOW,
    onDarkStyleChange: (String) -> Unit = {},
    listDensity: String = AppPrefs.DENSITY_STANDARD,
    onListDensityChange: (String) -> Unit = {},
    animations: Boolean = true,
    onAnimationsChange: (Boolean) -> Unit = {},
    speedLimitKb: Int = 0,
    onSpeedLimitChange: (Int) -> Unit = {},
    maxConcurrent: Int = 3,
    onMaxConcurrentChange: (Int) -> Unit = {},
    taskNotifications: Boolean = true,
    onTaskNotificationsChange: (Boolean) -> Unit = {},
    autoRetry: Boolean = true,
    onAutoRetryChange: (Boolean) -> Unit = {},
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
    val settings = manager.settings
    var split by remember { mutableStateOf(settings.split) }
    var sameFilePolicy by remember { mutableStateOf(settings.sameFilePolicy) }
    var sequentialQueue by remember { mutableStateOf(settings.sequentialQueue) }
    var choosingDir by remember { mutableStateOf(false) }
    var editingCustomDir by remember { mutableStateOf(false) }
    var dirRevision by remember { mutableStateOf(0) }
    // "All files access" lives in a system screen, so the state is re-read while the page is up.
    val allFilesAccess by produceState(initialValue = Environment.isExternalStorageManager()) {
        while (true) {
            value = withContext(Dispatchers.IO) { Environment.isExternalStorageManager() }
            delay(EXEMPT_POLL_MS)
        }
    }
    // What the engine actually writes into: the chosen shared folder once "all files access" is
    // granted, the app's own folder otherwise.
    val currentDir =
        remember(dirRevision, allFilesAccess, downloadDir) {
            if (allFilesAccess && settings.downloadDir.isNotBlank()) settings.downloadDir else downloadDir
        }
    var maxConnPerServer by remember { mutableStateOf(settings.maxConnectionPerServer) }
    var minSplitMb by remember { mutableStateOf(settings.minSplitSizeMb) }
    var maxTries by remember { mutableStateOf(settings.maxTries) }
    var retryWait by remember { mutableStateOf(settings.retryWaitSeconds) }
    var connectTimeout by remember { mutableStateOf(settings.connectTimeoutSeconds) }
    var timeout by remember { mutableStateOf(settings.timeoutSeconds) }
    var lowestSpeed by remember { mutableStateOf(settings.lowestSpeedLimitKb) }
    var maxUploadLimit by remember { mutableStateOf(settings.maxUploadLimitKb) }
    var disableIpv6 by remember { mutableStateOf(settings.disableIpv6) }
    var conditionalGet by remember { mutableStateOf(settings.conditionalGet) }
    var remoteTime by remember { mutableStateOf(settings.remoteTime) }
    var acceptGzip by remember { mutableStateOf(settings.acceptGzip) }
    var checkCertificate by remember { mutableStateOf(settings.checkCertificate) }
    var rpcListenAll by remember { mutableStateOf(settings.rpcListenAll) }
    val connectStore = remember { RunnerConnect.store(context) }
    var connectEnabled by remember { mutableStateOf(connectStore.enabled) }
    var connectToken by remember { mutableStateOf(connectStore.token) }
    var connectCode by remember { mutableStateOf(RunnerConnect.connectionCode(context)) }
    var showConnectCode by remember { mutableStateOf(false) }
    var showRotateToken by remember { mutableStateOf(false) }
    var showRpcInfo by remember { mutableStateOf(false) }
    var seedRatio by remember { mutableStateOf(settings.seedRatio) }
    var btMaxPeers by remember { mutableStateOf(settings.btMaxPeers) }
    var btRemoveUnselected by remember { mutableStateOf(settings.btRemoveUnselectedFile) }
    var noProxy by remember { mutableStateOf(settings.noProxy) }
    var httpProxy by remember { mutableStateOf(settings.httpProxy) }
    var httpsProxy by remember { mutableStateOf(settings.httpsProxy) }
    var ftpProxy by remember { mutableStateOf(settings.ftpProxy) }
    var headers by remember { mutableStateOf(settings.headers.joinToString("\n")) }
    var httpUser by remember { mutableStateOf(settings.httpUser) }
    var httpPassword by remember { mutableStateOf(settings.httpPassword) }
    var ftpUser by remember { mutableStateOf(settings.ftpUser) }
    var ftpPassword by remember { mutableStateOf(settings.ftpPassword) }
    var btListenPort by remember { mutableStateOf(settings.btListenPort.toString()) }

    /** The value shown for [field]; also what its dialog starts with. */
    fun valueOf(field: SettingField): String =
        when (field) {
            SettingField.Proxy -> proxy
            SettingField.UserAgent -> userAgent
            SettingField.Referer -> referer
            SettingField.Cookie -> cookie
            SettingField.Trackers -> trackers
            SettingField.NoProxy -> noProxy
            SettingField.HttpProxy -> httpProxy
            SettingField.HttpsProxy -> httpsProxy
            SettingField.FtpProxy -> ftpProxy
            SettingField.Headers -> headers
            SettingField.HttpUser -> httpUser
            SettingField.HttpPassword -> httpPassword
            SettingField.FtpUser -> ftpUser
            SettingField.FtpPassword -> ftpPassword
            SettingField.BtListenPort -> btListenPort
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
            SettingField.NoProxy -> {
                noProxy = value
                settings.setNoProxy(value)
            }
            SettingField.HttpProxy -> {
                httpProxy = value
                settings.setHttpProxy(value)
            }
            SettingField.HttpsProxy -> {
                httpsProxy = value
                settings.setHttpsProxy(value)
            }
            SettingField.FtpProxy -> {
                ftpProxy = value
                settings.setFtpProxy(value)
            }
            SettingField.Headers -> {
                headers = value
                settings.setHeaders(value.lines())
            }
            SettingField.HttpUser -> {
                httpUser = value
                settings.setHttpUser(value)
            }
            SettingField.HttpPassword -> {
                httpPassword = value
                settings.setHttpPassword(value)
            }
            SettingField.FtpUser -> {
                ftpUser = value
                settings.setFtpUser(value)
            }
            SettingField.FtpPassword -> {
                ftpPassword = value
                settings.setFtpPassword(value)
            }
            SettingField.BtListenPort -> {
                btListenPort = value
                value.toIntOrNull()?.let { settings.setBtListenPort(it) }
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
    val colorModeLabels =
        listOf(
            stringResource(R.string.color_mode_system),
            stringResource(R.string.color_mode_light),
            stringResource(R.string.color_mode_dark),
            stringResource(R.string.color_mode_monet_system),
            stringResource(R.string.color_mode_monet_light),
            stringResource(R.string.color_mode_monet_dark),
        )
    val densityLabels =
        listOf(
            stringResource(R.string.density_standard),
            stringResource(R.string.density_compact),
        )
    val darkStyleLabels =
        listOf(
            stringResource(R.string.dark_style_follow),
            stringResource(R.string.dark_style_enhanced),
            stringResource(R.string.dark_style_medium),
            stringResource(R.string.dark_style_gentle),
        )
    val offLabel = stringResource(R.string.settings_option_off)
    val splitLabels = remember { SPLIT_CHOICES.map { it.toString() } }
    val sameFileLabels =
        listOf(
            stringResource(R.string.same_file_rename),
            stringResource(R.string.same_file_overwrite),
            stringResource(R.string.same_file_skip),
        )
    val connPerServerLabels = remember { CONN_PER_SERVER_CHOICES.map { it.toString() } }
    val minSplitLabels = remember { MIN_SPLIT_CHOICES.map { context.getString(R.string.settings_megabytes, it) } }
    val maxTriesLabels =
        remember(unlimitedLabel) { MAX_TRIES_CHOICES.map { if (it == 0) unlimitedLabel else it.toString() } }
    val retryWaitLabels = remember { RETRY_WAIT_CHOICES.map { context.getString(R.string.settings_seconds, it) } }
    val timeoutLabels = remember { TIMEOUT_CHOICES.map { context.getString(R.string.settings_seconds, it) } }
    val lowestSpeedLabels =
        remember(offLabel) {
            LOWEST_SPEED_CHOICES.map { if (it == 0) offLabel else context.getString(R.string.settings_kbps, it) }
        }
    val seedRatioLabels = remember { SEED_RATIO_CHOICES.map { it.toString() } }
    val btMaxPeersLabels = remember { BT_MAX_PEERS_CHOICES.map { it.toString() } }
    val certificateSummary =
        if (checkCertificate) {
            stringResource(R.string.settings_check_certificate_summary)
        } else {
            stringResource(R.string.settings_check_certificate_warning)
        }
    val rpcListenSummary =
        if (rpcListenAll) {
            stringResource(R.string.settings_rpc_listen_all_warning)
        } else {
            stringResource(R.string.settings_rpc_listen_all_summary)
        }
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
        modifier = modifier.then(if (isWideWindow()) Modifier.widthIn(max = 640.dp) else Modifier),
        topBarStyle = CouiTopBarStyle.SettingsHome,
        bottomBar = bottomBar,
        overlays = {
            InfoRowsDialog(
                title = stringResource(R.string.settings_connect_code),
                summary = stringResource(R.string.settings_connect_code_summary),
                rows =
                    listOf(
                        InfoRow(
                            stringResource(R.string.settings_connect_code),
                            connectCode.ifBlank { stringResource(R.string.settings_connect_off) },
                        ),
                        InfoRow(
                            stringResource(R.string.settings_rpc_port),
                            connectCode.substringBefore(':').ifBlank { "—" },
                        ),
                        InfoRow(stringResource(R.string.settings_rpc_secret), connectToken),
                    ),
                show = showConnectCode,
                onDismiss = { showConnectCode = false },
            )
            val lanAddress = if (rpcListenAll) RunnerConnect.lanAddress() else null
            InfoRowsDialog(
                title = stringResource(R.string.settings_rpc_info),
                summary = stringResource(R.string.settings_rpc_info_summary),
                rows =
                    listOfNotNull(
                        InfoRow(
                            stringResource(R.string.settings_rpc_local),
                            "http://127.0.0.1:${settings.rpcPort}/jsonrpc",
                        ),
                        lanAddress?.let {
                            InfoRow(
                                stringResource(R.string.settings_rpc_lan),
                                "$it:${settings.rpcPort}/jsonrpc",
                            )
                        },
                        InfoRow(stringResource(R.string.settings_rpc_secret), settings.rpcSecret),
                    ),
                show = showRpcInfo,
                onDismiss = { showRpcInfo = false },
            )
            ConfirmDialog(
                show = showRotateToken,
                title = stringResource(R.string.settings_connect_token_rotate),
                summary = stringResource(R.string.settings_connect_token_rotate_confirm),
                confirmText = stringResource(R.string.common_ok),
                onDismiss = { showRotateToken = false },
                onConfirm = {
                    showRotateToken = false
                    connectToken = connectStore.rotateToken()
                },
            )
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
                    singleLine = field != SettingField.Headers,
                    // Any text is a value here, including an empty one (which clears the option);
                    // the proxy fields and the port are the ones aria2 would refuse at startup.
                    isValid = { value -> isValidField(field, value) },
                )
            }
            DownloadDirDialog(
                show = choosingDir,
                current = currentDir,
                onDismiss = { choosingDir = false },
                onPick = { path ->
                    choosingDir = false
                    settings.setDownloadDir(path)
                    dirRevision++
                    onEngineSettingsChanged()
                    if (path.isNotBlank() && !allFilesAccess) requestAllFilesAccess(context)
                },
                onCustom = {
                    choosingDir = false
                    editingCustomDir = true
                },
            )
            NameDialog(
                title = stringResource(R.string.settings_download_dir),
                summary = stringResource(R.string.settings_download_dir_custom_summary),
                label = stringResource(R.string.settings_download_dir_custom_label),
                confirmText = stringResource(R.string.common_ok),
                initialName = if (editingCustomDir) settings.downloadDir else null,
                onDismiss = { editingCustomDir = false },
                onConfirm = { value ->
                    editingCustomDir = false
                    val path = DownloadDir.normalize(value)
                    settings.setDownloadDir(path)
                    dirRevision++
                    onEngineSettingsChanged()
                    if (path.isNotBlank() && !allFilesAccess) requestAllFilesAccess(context)
                },
                isValid = { value -> value.isBlank() || DownloadDir.isValidPath(value) },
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
                            summary = currentDir,
                            onClick = { choosingDir = true },
                        )
                    }
                    if (!allFilesAccess) {
                        item {
                            // Shared-storage folders need "all files access"; without it the engine
                            // falls back to the app's own folder (docs/PLAN.md §9.8 R3).
                            ArrowPreference(
                                title = stringResource(R.string.settings_all_files_access),
                                summary = stringResource(R.string.settings_all_files_access_summary),
                                onClick = { requestAllFilesAccess(context) },
                            )
                        }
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
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_sequential_queue),
                            summary = stringResource(R.string.settings_sequential_queue_summary),
                            checked = sequentialQueue,
                            onCheckedChange = { value ->
                                sequentialQueue = value
                                settings.setSequentialQueue(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_auto_retry),
                            summary = stringResource(R.string.settings_auto_retry_summary),
                            checked = autoRetry,
                            onCheckedChange = onAutoRetryChange,
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_same_file),
                            summary = stringResource(R.string.settings_same_file_summary),
                            items = sameFileLabels,
                            selectedIndex = SameFilePolicy.entries.indexOf(sameFilePolicy).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = SameFilePolicy.entries[index]
                                sameFilePolicy = value
                                settings.setSameFilePolicy(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_split),
                            summary = stringResource(R.string.settings_split_summary),
                            items = splitLabels,
                            selectedIndex = SPLIT_CHOICES.indexOf(split).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = SPLIT_CHOICES[index]
                                split = value
                                settings.setSplit(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_max_conn_per_server),
                            summary = stringResource(R.string.settings_max_conn_per_server_summary),
                            items = connPerServerLabels,
                            selectedIndex = CONN_PER_SERVER_CHOICES.indexOf(maxConnPerServer).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = CONN_PER_SERVER_CHOICES[index]
                                maxConnPerServer = value
                                settings.setMaxConnectionPerServer(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_min_split_size),
                            summary = stringResource(R.string.settings_min_split_size_summary),
                            items = minSplitLabels,
                            selectedIndex = MIN_SPLIT_CHOICES.indexOf(minSplitMb).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = MIN_SPLIT_CHOICES[index]
                                minSplitMb = value
                                settings.setMinSplitSizeMb(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_max_tries),
                            summary = stringResource(R.string.settings_max_tries_summary),
                            items = maxTriesLabels,
                            selectedIndex = MAX_TRIES_CHOICES.indexOf(maxTries).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = MAX_TRIES_CHOICES[index]
                                maxTries = value
                                settings.setMaxTries(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_retry_wait),
                            summary = stringResource(R.string.settings_retry_wait_summary),
                            items = retryWaitLabels,
                            selectedIndex = RETRY_WAIT_CHOICES.indexOf(retryWait).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = RETRY_WAIT_CHOICES[index]
                                retryWait = value
                                settings.setRetryWaitSeconds(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_connect_timeout),
                            summary = stringResource(R.string.settings_connect_timeout_summary),
                            items = timeoutLabels,
                            selectedIndex = TIMEOUT_CHOICES.indexOf(connectTimeout).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = TIMEOUT_CHOICES[index]
                                connectTimeout = value
                                settings.setConnectTimeoutSeconds(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_timeout),
                            summary = stringResource(R.string.settings_timeout_summary),
                            items = timeoutLabels,
                            selectedIndex = TIMEOUT_CHOICES.indexOf(timeout).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = TIMEOUT_CHOICES[index]
                                timeout = value
                                settings.setTimeoutSeconds(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_lowest_speed_limit),
                            summary = stringResource(R.string.settings_lowest_speed_limit_summary),
                            items = lowestSpeedLabels,
                            selectedIndex = LOWEST_SPEED_CHOICES.indexOf(lowestSpeed).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = LOWEST_SPEED_CHOICES[index]
                                lowestSpeed = value
                                settings.setLowestSpeedLimitKb(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_max_upload_limit),
                            summary = stringResource(R.string.settings_max_upload_limit_summary),
                            items = speedLabels,
                            selectedIndex = SpeedLimits.indexOf(maxUploadLimit),
                            onSelected = { index ->
                                val value = SpeedLimits.CHOICES_KB[index]
                                maxUploadLimit = value
                                settings.setMaxUploadLimitKb(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_disable_ipv6),
                            summary = stringResource(R.string.settings_disable_ipv6_summary),
                            checked = disableIpv6,
                            onCheckedChange = { value ->
                                disableIpv6 = value
                                settings.setDisableIpv6(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_conditional_get),
                            summary = stringResource(R.string.settings_conditional_get_summary),
                            checked = conditionalGet,
                            onCheckedChange = { value ->
                                conditionalGet = value
                                settings.setConditionalGet(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_remote_time),
                            summary = stringResource(R.string.settings_remote_time_summary),
                            checked = remoteTime,
                            onCheckedChange = { value ->
                                remoteTime = value
                                settings.setRemoteTime(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_accept_gzip),
                            summary = stringResource(R.string.settings_accept_gzip_summary),
                            checked = acceptGzip,
                            onCheckedChange = { value ->
                                acceptGzip = value
                                settings.setAcceptGzip(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_check_certificate),
                            summary = certificateSummary,
                            checked = checkCertificate,
                            onCheckedChange = { value ->
                                checkCertificate = value
                                settings.setCheckCertificate(value)
                                onEngineSettingsChanged()
                            },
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

        item(key = "appearance_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_appearance))
        }
        item(key = "appearance_card") {
            Card(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                CardListGroup {
                    item {
                        OverlayDropdownPreference(
                            items = colorModeLabels,
                            selectedIndex = AppPrefs.COLOR_MODES.indexOf(colorMode).coerceAtLeast(0),
                            title = stringResource(R.string.settings_color_mode),
                            summary = stringResource(R.string.settings_color_mode_summary),
                            onSelectedIndexChange = { index -> onColorModeChange(AppPrefs.COLOR_MODES[index]) },
                        )
                    }
                    item {
                        OverlayDropdownPreference(
                            items = densityLabels,
                            selectedIndex = if (listDensity == AppPrefs.DENSITY_COMPACT) 1 else 0,
                            title = stringResource(R.string.settings_list_density),
                            summary = stringResource(R.string.settings_list_density_summary),
                            onSelectedIndexChange = { index ->
                                onListDensityChange(
                                    if (index == 1) AppPrefs.DENSITY_COMPACT else AppPrefs.DENSITY_STANDARD,
                                )
                            },
                        )
                    }
                    item {
                        OverlayDropdownPreference(
                            items = darkStyleLabels,
                            selectedIndex = AppPrefs.DARK_STYLES.indexOf(darkStyle).coerceAtLeast(0),
                            title = stringResource(R.string.settings_dark_style),
                            summary = stringResource(R.string.settings_dark_style_summary),
                            onSelectedIndexChange = { index -> onDarkStyleChange(AppPrefs.DARK_STYLES[index]) },
                        )
                    }
                    item {
                        SwitchPreference(
                            title = stringResource(R.string.settings_animations),
                            summary = stringResource(R.string.settings_animations_summary),
                            checked = animations,
                            onCheckedChange = onAnimationsChange,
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
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_no_proxy),
                            summary = noProxy.ifBlank { notSet },
                            onClick = { editing = SettingField.NoProxy },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_http_proxy),
                            summary = httpProxy.ifBlank { notSet },
                            onClick = { editing = SettingField.HttpProxy },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_https_proxy),
                            summary = httpsProxy.ifBlank { notSet },
                            onClick = { editing = SettingField.HttpsProxy },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_ftp_proxy),
                            summary = ftpProxy.ifBlank { notSet },
                            onClick = { editing = SettingField.FtpProxy },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_headers),
                            summary = headers.lineSequence().firstOrNull { it.isNotBlank() } ?: notSet,
                            onClick = { editing = SettingField.Headers },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_http_user),
                            summary = httpUser.ifBlank { notSet },
                            onClick = { editing = SettingField.HttpUser },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_http_password),
                            summary = if (httpPassword.isBlank()) notSet else PASSWORD_MASK,
                            onClick = { editing = SettingField.HttpPassword },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_ftp_user),
                            summary = ftpUser.ifBlank { notSet },
                            onClick = { editing = SettingField.FtpUser },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_ftp_password),
                            summary = if (ftpPassword.isBlank()) notSet else PASSWORD_MASK,
                            onClick = { editing = SettingField.FtpPassword },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_rpc_listen_all),
                            summary = rpcListenSummary,
                            checked = rpcListenAll,
                            onCheckedChange = { value ->
                                rpcListenAll = value
                                settings.setRpcListenAll(value)
                                onEngineSettingsChanged()
                            },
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
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_seed_ratio),
                            summary = stringResource(R.string.settings_seed_ratio_summary),
                            items = seedRatioLabels,
                            selectedIndex = SEED_RATIO_CHOICES.indexOf(seedRatio).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = SEED_RATIO_CHOICES[index]
                                seedRatio = value
                                settings.setSeedRatio(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        EngineChoiceRow(
                            title = stringResource(R.string.settings_bt_max_peers),
                            summary = stringResource(R.string.settings_bt_max_peers_summary),
                            items = btMaxPeersLabels,
                            selectedIndex = BT_MAX_PEERS_CHOICES.indexOf(btMaxPeers).coerceAtLeast(0),
                            onSelected = { index ->
                                val value = BT_MAX_PEERS_CHOICES[index]
                                btMaxPeers = value
                                settings.setBtMaxPeers(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_bt_listen_port),
                            summary = btListenPort,
                            onClick = { editing = SettingField.BtListenPort },
                        )
                    }
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_bt_remove_unselected),
                            summary = stringResource(R.string.settings_bt_remove_unselected_summary),
                            checked = btRemoveUnselected,
                            onCheckedChange = { value ->
                                btRemoveUnselected = value
                                settings.setBtRemoveUnselectedFile(value)
                                onEngineSettingsChanged()
                            },
                        )
                    }
                }
            }
        }

        item(key = "connect_category") {
            PreferenceCategory(title = stringResource(R.string.settings_section_connect))
        }
        item(key = "connect_card") {
            Card(
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                CardListGroup {
                    item {
                        EngineSwitchRow(
                            title = stringResource(R.string.settings_connect_enabled),
                            summary = stringResource(R.string.settings_connect_enabled_summary),
                            checked = connectEnabled,
                            onCheckedChange = { value ->
                                connectEnabled = value
                                connectStore.setEnabled(value)
                                RunnerConnect.sync(context)
                                connectCode = RunnerConnect.connectionCode(context)
                            },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_connect_code),
                            summary = stringResource(R.string.settings_connect_code_summary),
                            onClick = { showConnectCode = true },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_connect_token_rotate),
                            summary = stringResource(R.string.settings_connect_token_rotate_summary),
                            onClick = { showRotateToken = true },
                        )
                    }
                    item {
                        ArrowPreference(
                            title = stringResource(R.string.settings_rpc_info),
                            summary = stringResource(R.string.settings_rpc_info_summary),
                            onClick = { showRpcInfo = true },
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

/**
 * Lets the user pick the download folder: the app's own folder, a shared-storage preset or a
 * typed path. Shared folders only take effect once "all files access" is granted.
 */
@Composable
private fun DownloadDirDialog(
    show: Boolean,
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    onCustom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = stringResource(R.string.settings_download_dir),
        summary = stringResource(R.string.settings_download_dir_info, current),
        onDismissRequest = onDismiss,
    ) {
        Column {
            TextButton(
                text = stringResource(R.string.settings_download_dir_app),
                onClick = { onPick("") },
            )
            DownloadDir.PRESETS.forEach { name ->
                val path = DownloadDir.presetPath(name)
                TextButton(text = path, onClick = { onPick(path) })
            }
            TextButton(
                text = stringResource(R.string.settings_download_dir_custom),
                onClick = onCustom,
            )
        }
        DialogButtonBar(
            negative =
                DialogButtonBarAction(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                ),
            positive = null,
        )
    }
}

/** Opens the system page where Runner can be granted "all files access" (shared download folders). */
private fun requestAllFilesAccess(context: Context) {
    val direct =
        Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.fromParts("package", context.packageName, null),
        )
    runCatching { context.startActivity(direct) }
        .onFailure { Log.w(TAG, "all files access page unavailable", it) }
        .recoverCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        .onFailure { Log.w(TAG, "manage all files access page unavailable", it) }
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
private enum class SettingField {
    Proxy,
    UserAgent,
    Referer,
    Cookie,
    Trackers,
    NoProxy,
    HttpProxy,
    HttpsProxy,
    FtpProxy,
    Headers,
    HttpUser,
    HttpPassword,
    FtpUser,
    FtpPassword,
    BtListenPort,
}

/** Shown instead of a saved password; the value itself is never rendered. */
private const val PASSWORD_MASK = "••••••••"

/** True when [value] is something aria2 accepts for [field]; an empty value clears the option. */
private fun isValidField(
    field: SettingField,
    value: String,
): Boolean =
    when (field) {
        SettingField.Proxy,
        SettingField.HttpProxy,
        SettingField.HttpsProxy,
        SettingField.FtpProxy,
        -> ProxyUrl.isValid(value)
        SettingField.BtListenPort -> value.isEmpty() || value.toIntOrNull()?.let { it in 0..65535 } == true
        else -> true
    }

/** One dropdown row that persists an aria2 option; [items] are the labels shown in the menu. */
@Composable
private fun EngineChoiceRow(
    title: String,
    summary: String,
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayDropdownPreference(
        items = items,
        selectedIndex = selectedIndex,
        title = title,
        summary = summary,
        onSelectedIndexChange = onSelected,
        modifier = modifier,
    )
}

/** One switch row that persists an aria2 option. */
@Composable
private fun EngineSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SwitchPreference(
        title = title,
        summary = summary,
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
    )
}

private fun fieldTitle(field: SettingField): Int =
    when (field) {
        SettingField.Proxy -> R.string.settings_proxy
        SettingField.UserAgent -> R.string.settings_user_agent
        SettingField.Referer -> R.string.settings_referer
        SettingField.Cookie -> R.string.settings_cookie
        SettingField.Trackers -> R.string.settings_trackers
        SettingField.NoProxy -> R.string.settings_no_proxy
        SettingField.HttpProxy -> R.string.settings_http_proxy
        SettingField.HttpsProxy -> R.string.settings_https_proxy
        SettingField.FtpProxy -> R.string.settings_ftp_proxy
        SettingField.Headers -> R.string.settings_headers
        SettingField.HttpUser -> R.string.settings_http_user
        SettingField.HttpPassword -> R.string.settings_http_password
        SettingField.FtpUser -> R.string.settings_ftp_user
        SettingField.FtpPassword -> R.string.settings_ftp_password
        SettingField.BtListenPort -> R.string.settings_bt_listen_port
    }

private fun fieldLabel(field: SettingField): Int = fieldTitle(field)

private fun fieldSummary(field: SettingField): Int =
    when (field) {
        SettingField.Proxy -> R.string.settings_proxy_summary
        SettingField.UserAgent -> R.string.settings_user_agent_summary
        SettingField.Referer -> R.string.settings_referer_summary
        SettingField.Cookie -> R.string.settings_cookie_summary
        SettingField.Trackers -> R.string.settings_trackers_summary
        SettingField.NoProxy -> R.string.settings_no_proxy_summary
        SettingField.HttpProxy -> R.string.settings_http_proxy_summary
        SettingField.HttpsProxy -> R.string.settings_https_proxy_summary
        SettingField.FtpProxy -> R.string.settings_ftp_proxy_summary
        SettingField.Headers -> R.string.settings_headers_summary
        SettingField.HttpUser -> R.string.settings_credentials_summary
        SettingField.HttpPassword -> R.string.settings_credentials_summary
        SettingField.FtpUser -> R.string.settings_credentials_summary
        SettingField.FtpPassword -> R.string.settings_credentials_summary
        SettingField.BtListenPort -> R.string.settings_bt_listen_port_summary
    }

/** The `seed-time` values offered, in minutes; 0 stops seeding when the data is complete. */
private val SEED_TIME_CHOICES = listOf(0, 5, 30, 60)

/** `split` choices: connections one download may open. */
private val SPLIT_CHOICES = listOf(1, 2, 4, 5, 8, 16)

/** `max-connection-per-server` choices. */
private val CONN_PER_SERVER_CHOICES = listOf(1, 2, 4, 8, 16)

/** `min-split-size` choices in MB. */
private val MIN_SPLIT_CHOICES = listOf(1, 2, 4, 8, 16, 32)

/** `max-tries` choices; 0 means unlimited. */
private val MAX_TRIES_CHOICES = listOf(0, 1, 3, 5, 10)

/** `retry-wait` choices in seconds. */
private val RETRY_WAIT_CHOICES = listOf(0, 5, 10, 30)

/** `connect-timeout` / `timeout` choices in seconds. */
private val TIMEOUT_CHOICES = listOf(10, 30, 60, 120, 300)

/** `lowest-speed-limit` choices in KB/s; 0 turns the check off. */
private val LOWEST_SPEED_CHOICES = listOf(0, 1, 10, 50, 100)

/** `seed-ratio` choices. */
private val SEED_RATIO_CHOICES = listOf(0.5, 1.0, 2.0, 5.0)

/** `bt-max-peers` choices. */
private val BT_MAX_PEERS_CHOICES = listOf(10, 20, 55, 100, 200)
