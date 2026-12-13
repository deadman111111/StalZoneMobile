package com.example.stalzonemobile.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Отступы и размеры компонентов StalZone. */
internal object Dimensions {
    val tiny = 4.dp
    val small = 8.dp
    val medium = 12.dp
    val normal = 16.dp
    val section = 24.dp
    val large = 32.dp
    val icon = 24.dp
    val avatar = 40.dp
    val touch = 48.dp
    val field = 56.dp
    val topBar = 64.dp
    val navigation = 80.dp
    val tablet = 600.dp
}

internal val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
