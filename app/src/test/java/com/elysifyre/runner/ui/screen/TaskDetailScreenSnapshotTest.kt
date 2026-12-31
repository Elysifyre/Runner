package com.elysifyre.runner.ui.screen

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.ui.theme.RunnerTheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import org.junit.Rule
import org.junit.Test

/** Snapshots of the full-screen task detail page (docs/DESIGN.md §5.3) in light and dark. */
class TaskDetailScreenSnapshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private val task =
        DownloadTask(
            gid = "detail",
            name = "ubuntu-24.04-desktop-amd64.iso",
            status = DownloadStatus.Active,
            totalLength = 3_400_000_000L,
            completedLength = 620_000_000L,
            downloadSpeed = 4_200_000L,
            uploadSpeed = 0L,
            dir = "/storage/emulated/0/Download",
            uri = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso",
            numConnections = 8,
            checksum = "sha-256=ab12cd34",
        )

    private val speedHistory = listOf(0L, 1_000_000L, 3_000_000L, 4_200_000L, 2_500_000L, 4_200_000L, 3_600_000L)

    private fun snapshot(
        mode: ColorSchemeMode,
        name: String,
    ) {
        paparazzi.snapshot(name = name) {
            RunnerTheme(darkMode = mode) {
                TaskDetailScreen(
                    task = task,
                    tag = "工作",
                    onBack = {},
                    speedHistory = speedHistory,
                    onPause = {},
                    onCopyLink = {},
                )
            }
        }
    }

    @Test
    fun detailLight() = snapshot(ColorSchemeMode.Light, "detail-light")

    @Test
    fun detailDark() = snapshot(ColorSchemeMode.Dark, "detail-dark")
}
