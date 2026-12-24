package com.elysifyre.runner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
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
            RunnerTheme {
                RunnerApp(modifier = Modifier.fillMaxSize())
            }
        }
    }
}
