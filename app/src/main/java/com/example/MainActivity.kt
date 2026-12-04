package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ResonanceApp
import com.example.ui.WidgetLaunchRequest
import com.example.ui.theme.ResonanceTheme
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private var launchSequence = 0
    private val launchRequestFlow = MutableStateFlow(WidgetLaunchRequest())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLaunchIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val launchRequest by launchRequestFlow.collectAsStateWithLifecycle()
            ResonanceTheme {
                ResonanceApp(launchRequest = launchRequest)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val openNowPlaying = intent.getBooleanExtra(WidgetUpdater.EXTRA_OPEN_NOW_PLAYING, false)
        val openLyrics = intent.getBooleanExtra(WidgetUpdater.EXTRA_OPEN_LYRICS, false)
        if (openNowPlaying || openLyrics) {
            launchSequence += 1
            launchRequestFlow.value = WidgetLaunchRequest(
                openNowPlaying = openNowPlaying,
                openLyrics = openLyrics,
                sequence = launchSequence,
            )
            intent.removeExtra(WidgetUpdater.EXTRA_OPEN_NOW_PLAYING)
            intent.removeExtra(WidgetUpdater.EXTRA_OPEN_LYRICS)
        }
    }
}
