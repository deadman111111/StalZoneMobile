package com.example.stalzonemobile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Проверки запуска приложения на устройстве. */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** Проверяет идентификатор и название на экране. */
    @Test
    fun showsApplicationName() {
        val activity = compose.activity
        assertEquals("com.example.stalzonemobile", activity.packageName)
        compose.onNodeWithText(activity.getString(R.string.app_name)).assertIsDisplayed()
    }
}
