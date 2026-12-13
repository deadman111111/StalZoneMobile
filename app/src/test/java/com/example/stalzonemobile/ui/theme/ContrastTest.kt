package com.example.stalzonemobile.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Проверка контраста фирменных палитр по WCAG AA. */
class ContrastTest {
    /** Проверяет пары цветов из таблицы 2 дизайн-системы. */
    @Test
    fun brandColorsMeetContrastThresholds() {
        for (scheme in listOf(LightColors, DarkColors)) {
            with(scheme) {
                checkContrast(onSurface, surface)
                checkContrast(onSurfaceVariant, surface)
                checkContrast(onSurface, surfaceContainer)
                checkContrast(onSurfaceVariant, surfaceContainer)
                checkContrast(onPrimary, primary)
                checkContrast(primary, surface)
                checkContrast(onPrimaryContainer, primaryContainer)
                checkContrast(onSecondaryContainer, secondaryContainer)
                checkContrast(error, surface)
                checkContrast(onErrorContainer, errorContainer)
                checkContrast(tertiary, surface)
                checkContrast(inverseOnSurface, inverseSurface)
                checkContrast(outline, surface, 3f)
            }
        }
    }

    private fun checkContrast(
        text: Color,
        background: Color,
        minimum: Float = 4.5f,
    ) {
        val first = text.luminance()
        val second = background.luminance()
        val ratio = (maxOf(first, second) + 0.05f) / (minOf(first, second) + 0.05f)
        assertTrue("$text / $background = $ratio < $minimum", ratio >= minimum)
    }
}
