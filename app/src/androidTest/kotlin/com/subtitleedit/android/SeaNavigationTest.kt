package com.subtitleedit.android

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

class SeaNavigationTest {
  @get:Rule val ui = createAndroidComposeRule<MainActivity>()

  private fun snapshot(name: String) {
    ui.waitForIdle()
    val image = ui.onRoot().captureToImage().asAndroidBitmap()
    val io = InstrumentationRegistry.getInstrumentation().uiAutomation
      .executeShellCommandRw("cat > /data/local/tmp/sea-$name.png")
    ParcelFileDescriptor.AutoCloseOutputStream(io[1]).use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
    ParcelFileDescriptor.AutoCloseInputStream(io[0]).use { it.readBytes() }
  }

  @Test fun switchLanguageAndEdit() {
    ui.onNodeWithText("Open").assertExists()
    snapshot("home")
    ui.onNodeWithText("Settings").performClick()
    ui.onNodeWithText("العربية").performClick()
    ui.onNodeWithText("لغة التطبيق").assertExists()
    snapshot("settings")
    ui.onNodeWithText("الرئيسية").performClick()
    snapshot("arabic")
    ui.onNodeWithText("جديد").performClick()
    ui.onNodeWithContentDescription("الرئيسية").assertExists()
    snapshot("editor")
    ui.onNodeWithContentDescription("الرئيسية").performClick()
    ui.onNodeWithText("الأدوات").performClick()
    ui.onNodeWithText("مراجعة الجودة").assertExists()
    snapshot("tools")
  }
}
