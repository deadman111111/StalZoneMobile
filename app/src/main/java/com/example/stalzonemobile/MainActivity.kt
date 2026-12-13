package com.example.stalzonemobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.stalzonemobile.domain.AppNameProvider
import com.example.stalzonemobile.presentation.StartScreen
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
            StalZoneMobileTheme {
                StartScreen(name)
            }
        }
    }
}
