package com.example.stalzonemobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.example.stalzonemobile.domain.AppNameProvider
import com.example.stalzonemobile.presentation.StartScreen
import com.example.stalzonemobile.presentation.ThemeMode
import com.example.stalzonemobile.ui.theme.StalZoneMobileTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Точка входа в интерфейс приложения. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var appNameProvider: AppNameProvider

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val name = appNameProvider.appName()
        setContent {
            var mode by rememberSaveable { mutableStateOf(ThemeMode.System) }
            var dynamic by rememberSaveable { mutableStateOf(false) }
            val dark =
                when (mode) {
                    ThemeMode.System -> isSystemInDarkTheme()
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            StalZoneMobileTheme(darkTheme = dark, dynamicColor = dynamic) {
                StartScreen(
                    appName = name,
                    mode = mode,
                    onModeChange = { mode = it },
                    dynamicColor = dynamic,
                    onDynamicChange = { dynamic = it },
                )
            }
        }
    }
}
