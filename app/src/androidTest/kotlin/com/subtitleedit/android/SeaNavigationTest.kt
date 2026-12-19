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
      .executeShellCommandRw("dd of=/data/local/tmp/sea-$name.png")
    ParcelFileDescriptor.AutoCloseOutputStream(io[1]).use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
    ParcelFileDescriptor.AutoCloseInputStream(io[0]).use { it.readBytes() }
  }

  @Test fun dragTimingEdgesAndMoveCue() {
    fun slide(delta: Long, mode: Int) = com.subtitleedit.android.ui.editor.slideInterval(1000L, 2000L, delta, mode, 4000L)
    org.junit.Assert.assertEquals(1200L to 2000L, slide(200L,-1))
    org.junit.Assert.assertEquals(1000L to 1600L, slide(-400L,1))
    org.junit.Assert.assertEquals(3000L to 4000L, slide(2400L,0))
    org.junit.Assert.assertEquals(0L to 1000L, slide(-3000L,0))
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
