package com.example.stalzonemobile.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

internal val supportsDynamicColor: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Оформляет [content] по режиму [darkTheme] с системными цветами при [dynamicColor]. */
@Composable
fun StalZoneMobileTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val brand = if (darkTheme) DarkColors else LightColors
    val colors =
        if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val context = LocalContext.current
            val system = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            system.copy(
                tertiary = brand.tertiary,
                onTertiary = brand.onTertiary,
                tertiaryContainer = brand.tertiaryContainer,
                onTertiaryContainer = brand.onTertiaryContainer,
            )
        } else {
            brand
        }
    MaterialTheme(colorScheme = colors, typography = Typography, shapes = AppShapes, content = content)
}
