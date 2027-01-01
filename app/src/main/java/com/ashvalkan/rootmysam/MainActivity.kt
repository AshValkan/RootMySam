package com.ashvalkan.rootmysam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashvalkan.rootmysam.ui.RootMySamApp
import com.ashvalkan.rootmysam.ui.theme.RootMySamTheme

class MainActivity : ComponentActivity() {
    private val viewModel: RootMySamViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val s = state.settings
            val dark = when (s.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            LaunchedEffect(dark) {
                runCatching {
                    val window = this@MainActivity.window
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
            }
            RootMySamTheme(
                themeMode = s.themeMode,
                monet = s.monet,
                keyColor = s.keyColor,
            ) {
                RootMySamApp(viewModel)
            }
        }
    }
}
