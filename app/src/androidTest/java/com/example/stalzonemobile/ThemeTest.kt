package com.example.stalzonemobile

import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.stalzonemobile.ui.theme.DarkColors
import com.example.stalzonemobile.ui.theme.LightColors
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Проверки оформления стартового экрана. */
class ThemeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** Проверяет выбор темы и возврат к фирменной палитре. */
    @Test
    fun switchesThemeAndRestoresBrandColors() {
        option(R.string.theme_system).assertIsSelected()
        option(R.string.theme_light).performClick().assertIsSelected()
        checkSurface("light", LightColors.surface)
        option(R.string.theme_dark).performClick().assertIsSelected()
        checkSurface("dark", DarkColors.surface)
        val dynamic = option(R.string.dynamic_colors)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamic.assertIsOff().performClick().assertIsOn()
            checkSurface("dynamic", dynamicDarkColorScheme(compose.activity).surface)
            compose.activityRule.scenario.recreate()
            option(R.string.theme_dark).assertIsSelected()
            dynamic.assertIsOn()
            dynamic.performClick().assertIsOff()
            checkSurface("restored", DarkColors.surface)
        } else {
            dynamic.assertDoesNotExist()
        }
        option(R.string.theme_system).performClick().assertIsSelected()
    }

    private fun option(id: Int) = compose.onNodeWithText(compose.activity.getString(id))

    private fun checkSurface(
        name: String,
        expected: Color,
    ) {
        val bitmap = compose.captureScreen(name)
        assertEquals(expected.toArgb(), bitmap.getPixel(1, bitmap.height / 2))
    }
}
