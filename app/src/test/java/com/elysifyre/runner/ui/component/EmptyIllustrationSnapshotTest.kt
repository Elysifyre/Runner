package com.elysifyre.runner.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.elysifyre.runner.ui.theme.RunnerTheme
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import org.junit.Rule
import org.junit.Test

/** Snapshots of the four empty-state illustrations (docs/DESIGN.md 搂5.8) in light and dark. */
class EmptyIllustrationSnapshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun snapshot(
        mode: ColorSchemeMode,
        kind: EmptyKind,
        name: String,
    ) {
        paparazzi.snapshot(name = name) {
            RunnerTheme(darkMode = mode) {
                Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyIllustration(kind, Modifier.size(160.dp))
                    Text(text = kind.name, style = COUITheme.textStyles.bodyM)
                }
            }
        }
    }

    @Test
    fun downloadsLight() = snapshot(ColorSchemeMode.Light, EmptyKind.Downloads, "downloads-light")

    @Test
    fun completedLight() = snapshot(ColorSchemeMode.Light, EmptyKind.Completed, "completed-light")

    @Test
    fun searchLight() = snapshot(ColorSchemeMode.Light, EmptyKind.Search, "search-light")

    @Test
    fun historyDark() = snapshot(ColorSchemeMode.Dark, EmptyKind.History, "history-dark")
}
