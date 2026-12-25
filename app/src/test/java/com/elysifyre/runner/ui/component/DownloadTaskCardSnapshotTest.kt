package com.elysifyre.runner.ui.component

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.ui.theme.RunnerTheme
import org.junit.Rule
import org.junit.Test

/**
 * R2 spike: can Paparazzi render a COUI component on the JVM?
 *
 * Records one snapshot of the current task card so the toolchain (AGP 9.5.3 + Kotlin 2.4.10 +
 * Compose Multiplatform 1.11.1 + COUI 2.3.0) is proven before v0.9 relies on it.
 */
class DownloadTaskCardSnapshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    @Test
    fun activeCard() {
        paparazzi.snapshot {
            RunnerTheme {
                DownloadTaskCard(
                    task =
                        DownloadTask(
                            gid = "spike",
                            name = "ubuntu-24.04-desktop-amd64.iso",
                            status = DownloadStatus.Active,
                            totalLength = 3_400_000_000L,
                            completedLength = 620_000_000L,
                            downloadSpeed = 4_200_000L,
                            uploadSpeed = 0L,
                            dir = "/storage/emulated/0/Download",
                            uri = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso",
                        ),
                    onRemove = {},
                )
            }
        }
    }
}
