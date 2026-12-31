package com.elysifyre.runner.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.elysifyre.runner.ui.LocalCouiBlurEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.DarkStyle
import io.github.suqi8.coui.kmp.theme.ThemeController

/**
 * The app theme: COUI's ColorOS 17 palette and text styles.
 *
 * Colours and text come from `COUITheme.colorScheme` / `COUITheme.textStyles`;
 * never hard-code a colour in a screen.
 */
@Composable
fun RunnerTheme(
    darkMode: ColorSchemeMode = ColorSchemeMode.System,
    darkStyle: DarkStyle? = null,
    blurEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val controller = remember(darkMode, darkStyle) { ThemeController(darkMode, darkStyle = darkStyle) }
    CompositionLocalProvider(LocalCouiBlurEnabled provides blurEnabled) {
        COUITheme(controller = controller, content = content)
    }
}
