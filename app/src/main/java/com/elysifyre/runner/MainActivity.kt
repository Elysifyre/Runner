package com.elysifyre.runner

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
import com.elysifyre.runner.ui.RunnerApp
import com.elysifyre.runner.ui.theme.RunnerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RunnerEngine.init(applicationContext)
        setContent {
            var blurEnabled by rememberSaveable { mutableStateOf(true) }
            RunnerTheme(blurEnabled = blurEnabled) {
                RunnerApp(
                    modifier = Modifier.fillMaxSize(),
                    blurEnabled = blurEnabled,
                    onBlurEnabledChange = { blurEnabled = it },
                )
            }
        }
    }
}

