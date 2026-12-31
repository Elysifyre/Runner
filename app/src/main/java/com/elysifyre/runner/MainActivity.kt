package com.elysifyre.runner

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.elysifyre.runner.data.AppPrefs
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.Links
import com.elysifyre.runner.domain.RunnerLinks
import com.elysifyre.runner.ui.RunnerApp
import com.elysifyre.runner.ui.theme.RunnerTheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.DarkStyle

class MainActivity : ComponentActivity() {
    /** A link another app shared into Runner; cleared once the add dialog has taken it. */
    private val sharedUrl = mutableStateOf<String?>(null)

    /** .torrent / Metalink files another app shared or opened with Runner; cleared once queued. */
    private val sharedFiles = mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RunnerEngine.init(applicationContext)
        sharedUrl.value = sharedText(intent)
        sharedFiles.value = sharedStreams(intent)
        setContent {
            val prefs = remember { AppPrefs(this) }
            var blurEnabled by rememberSaveable { mutableStateOf(true) }
            var colorMode by rememberSaveable { mutableStateOf(prefs.colorMode) }
            var darkStyle by rememberSaveable { mutableStateOf(prefs.darkStyle) }
            RunnerTheme(
                darkMode = colorModeOf(colorMode),
                darkStyle = darkStyleOf(darkStyle),
                blurEnabled = blurEnabled,
            ) {
                RunnerApp(
                    modifier = Modifier.fillMaxSize(),
                    blurEnabled = blurEnabled,
                    onBlurEnabledChange = { blurEnabled = it },
                    colorMode = colorMode,
                    onColorModeChange = { mode ->
                        colorMode = mode
                        prefs.colorMode = mode
                    },
                    darkStyle = darkStyle,
                    onDarkStyleChange = { style ->
                        darkStyle = style
                        prefs.darkStyle = style
                    },
                    sharedUrl = sharedUrl.value,
                    onSharedUrlHandled = { sharedUrl.value = null },
                    sharedFiles = sharedFiles.value,
                    onSharedFilesHandled = { sharedFiles.value = emptyList() },
                )
            }
        }
    }

    // launchMode is singleTop, so a share while Runner is open arrives here.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedText(intent)?.let { sharedUrl.value = it }
        sharedStreams(intent).takeIf { it.isNotEmpty() }?.let { sharedFiles.value = it }
    }

    /**
     * The link out of a "Share → Runner" intent, or out of a `runner://add?url=…` deep link
     * (docs/PLAN.md §9.4 decision 29), if this intent is one.
     */
    private fun sharedText(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_VIEW) {
            return RunnerLinks.addLinks(intent.data?.toString()).firstOrNull()
        }
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        return if (text.isEmpty()) null else Links.firstLink(text)
    }

    /** Maps the stored colour mode name (AppPrefs.COLOR_*) to COUI's [ColorSchemeMode]. */
    private fun colorModeOf(mode: String): ColorSchemeMode =
        when (mode) {
            AppPrefs.COLOR_LIGHT -> ColorSchemeMode.Light
            AppPrefs.COLOR_DARK -> ColorSchemeMode.Dark
            AppPrefs.COLOR_MONET_SYSTEM -> ColorSchemeMode.MonetSystem
            AppPrefs.COLOR_MONET_LIGHT -> ColorSchemeMode.MonetLight
            AppPrefs.COLOR_MONET_DARK -> ColorSchemeMode.MonetDark
            else -> ColorSchemeMode.System
        }

    /** Maps the stored dark-style name (AppPrefs.DARK_STYLE_*) to COUI's [DarkStyle]; null follows the system. */
    private fun darkStyleOf(style: String): DarkStyle? =
        when (style) {
            AppPrefs.DARK_STYLE_ENHANCED -> DarkStyle.Enhanced
            AppPrefs.DARK_STYLE_MEDIUM -> DarkStyle.Medium
            AppPrefs.DARK_STYLE_GENTLE -> DarkStyle.Gentle
            else -> null
        }

    /**
     * The files out of a "Share → Runner" / "Share several → Runner" / "Open with Runner"
     * intent, if this intent is one. Only the types the manifest claims get here; a link share
     * carries no stream.
     */
    private fun sharedStreams(intent: Intent?): List<Uri> =
        when (intent?.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            else -> emptyList()
        }
}
