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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.elysifyre.runner.data.RunnerEngine
import com.elysifyre.runner.domain.Links
import com.elysifyre.runner.ui.RunnerApp
import com.elysifyre.runner.ui.theme.RunnerTheme

class MainActivity : ComponentActivity() {
    /** A link another app shared into Runner; cleared once the add dialog has taken it. */
    private val sharedUrl = mutableStateOf<String?>(null)

    /** A .torrent / Metalink file another app shared or opened with Runner; cleared once queued. */
    private val sharedFile = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RunnerEngine.init(applicationContext)
        sharedUrl.value = sharedText(intent)
        sharedFile.value = sharedStream(intent)
        setContent {
            var blurEnabled by rememberSaveable { mutableStateOf(true) }
            RunnerTheme(blurEnabled = blurEnabled) {
                RunnerApp(
                    modifier = Modifier.fillMaxSize(),
                    blurEnabled = blurEnabled,
                    onBlurEnabledChange = { blurEnabled = it },
                    sharedUrl = sharedUrl.value,
                    onSharedUrlHandled = { sharedUrl.value = null },
                    sharedFile = sharedFile.value,
                    onSharedFileHandled = { sharedFile.value = null },
                )
            }
        }
    }

    // launchMode is singleTop, so a share while Runner is open arrives here.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedText(intent)?.let { sharedUrl.value = it }
        sharedStream(intent)?.let { sharedFile.value = it }
    }

    /** The link out of a "Share → Runner" intent, if this intent is one. */
    private fun sharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        return if (text.isEmpty()) null else Links.firstLink(text)
    }

    /**
     * The file out of a "Share → Runner" or "Open with Runner" intent, if this intent is one.
     * Only the two types the manifest claims get here; a link share carries no stream.
     */
    private fun sharedStream(intent: Intent?): Uri? =
        when (intent?.action) {
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
}
