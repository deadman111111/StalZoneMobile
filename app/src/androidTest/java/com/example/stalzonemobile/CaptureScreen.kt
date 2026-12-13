package com.example.stalzonemobile

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

internal fun ComposeTestRule.captureScreen(name: String): Bitmap {
    waitForIdle()
    mainClock.advanceTimeBy(600)
    val bitmap = onRoot().captureToImage().asAndroidBitmap()
    InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { dir ->
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    return bitmap
}
