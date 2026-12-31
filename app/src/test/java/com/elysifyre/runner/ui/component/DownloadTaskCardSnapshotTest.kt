package com.elysifyre.runner.ui.component

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.ui.theme.RunnerTheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import org.junit.Rule
import org.junit.Test

/**
 * Paparazzi snapshots of the task card 2.0 (docs/DESIGN.md §5.1): the five states in both the
 * light and the dark scheme, so a layout or colour regression shows up as a diff.
 *
 * The first test doubles as the R2 spike that proved the toolchain (AGP 9.5.3 + Kotlin 2.4.10 +
 * Compose Multiplatform 1.11.1 + COUI 2.3.0) renders COUI components on the JVM.
 */
class DownloadTaskCardSnapshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private fun task(status: DownloadStatus): DownloadTask =
        DownloadTask(
            gid = status.name.lowercase(),
            name = "ubuntu-24.04-desktop-amd64.iso",
            status = status,
            totalLength = 3_400_000_000L,
            completedLength = if (status == DownloadStatus.Complete) 3_400_000_000L else 620_000_000L,
            downloadSpeed = if (status == DownloadStatus.Active) 4_200_000L else 0L,
            uploadSpeed = 0L,
            dir = "/storage/emulated/0/Download",
            uri = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso",
            errorMessage = if (status == DownloadStatus.Error) "Resource not found" else null,
        )

    private fun snapshot(
        mode: ColorSchemeMode,
        status: DownloadStatus,
        name: String,
    ) {
        paparazzi.snapshot(name = name) {
            RunnerTheme(darkMode = mode) {
                DownloadTaskCard(task = task(status), onRemove = {})
            }
        }
    }

    @Test
    fun activeLight() = snapshot(ColorSchemeMode.Light, DownloadStatus.Active, "active-light")

    @Test
    fun activeDark() = snapshot(ColorSchemeMode.Dark, DownloadStatus.Active, "active-dark")

    @Test
    fun waitingLight() = snapshot(ColorSchemeMode.Light, DownloadStatus.Waiting, "waiting-light")

    @Test
    fun pausedLight() = snapshot(ColorSchemeMode.Light, DownloadStatus.Paused, "paused-light")

    @Test
    fun errorLight() = snapshot(ColorSchemeMode.Light, DownloadStatus.Error, "error-light")

    @Test
    fun completeLight() = snapshot(ColorSchemeMode.Light, DownloadStatus.Complete, "complete-light")

    @Test
    fun completeDark() = snapshot(ColorSchemeMode.Dark, DownloadStatus.Complete, "complete-dark")

    @Test
    fun compactLight() {
        paparazzi.snapshot(name = "compact-light") {
            RunnerTheme(darkMode = ColorSchemeMode.Light) {
                DownloadTaskCard(task = task(DownloadStatus.Active), onRemove = {}, compact = true)
            }
        }
    }
}
