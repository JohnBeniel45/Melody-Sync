package com.smamove.melodysync

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Request highest supported refresh rate (90Hz / 120Hz) for silky-smooth animations
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val modes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    display?.supportedModes
                } else {
                    @Suppress("DEPRECATION")
                    windowManager.defaultDisplay?.supportedModes
                }
                val bestMode = modes?.maxByOrNull { it.refreshRate }
                if (bestMode != null) {
                    val params = window.attributes
                    params.preferredDisplayModeId = bestMode.modeId
                    window.attributes = params
                }
            }
        }

        TunaBrainEngine.configureCloudEndpoints(
            context = this,
            openAiCompatibleUrl = "http://10.0.2.2:11434/v1",
            openAiCompatibleApiKey = "ollama"
        )

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }
            var showSplash by rememberSaveable { mutableStateOf(true) }

            val context = LocalContext.current
            var isAuthenticated by remember {
                mutableStateOf(
                    !SessionManager.getUserEmail(context).isNullOrBlank() ||
                        SessionManager.isGuest(context)
                )
            }

            MelodySyncTheme(darkTheme = isDarkTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isAuthenticated) {
                        StudioScaffold(
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { isDarkTheme = !isDarkTheme },
                            onSignOut = { isAuthenticated = false }
                        )
                    } else {
                        AuthScreen(
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { isDarkTheme = !isDarkTheme },
                            onAuthenticated = { isAuthenticated = true }
                        )
                    }

                    AnimatedVisibility(
                        visible = showSplash,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        StartupSplash(onComplete = { showSplash = false })
                    }
                }
            }
        }
    }
}
