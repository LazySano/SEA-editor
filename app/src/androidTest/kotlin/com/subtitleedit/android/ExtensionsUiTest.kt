package com.subtitleedit.android

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.subtitleedit.android.extensions.*
import com.subtitleedit.android.ui.editor.ProjectTabs
import com.subtitleedit.android.ui.theme.SeaPreferences
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ExtensionsUiTest {
  @get:Rule val ui = createAndroidComposeRule<MainActivity>()
  private val io = InstrumentationRegistry.getInstrumentation()
  private fun shot(name: String) {
    ui.waitForIdle()
    android.os.SystemClock.sleep(450)
    val image = io.uiAutomation.takeScreenshot()
    val pipes = io.uiAutomation.executeShellCommandRw("dd of=/data/local/tmp/sea-ext-$name.png")
    ParcelFileDescriptor.AutoCloseOutputStream(pipes[1]).use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
    ParcelFileDescriptor.AutoCloseInputStream(pipes[0]).use { it.readBytes() }
  }
  private fun waitText(value: String) {
    ui.waitUntil(18000) { ui.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty() }
  }
  @Test fun installPreviewUndo() {
    val activity = ui.activity
    val tabs = ui.runOnIdle { ViewModelProvider(activity)[ProjectTabs::class.java] }
    ui.runOnIdle { SeaPreferences.chooseLanguage("ar") }
    waitText("جديد")
    ui.onNodeWithText("جديد").performClick()
    val vm = ui.runOnIdle { tabs.active.editor }
    val source = "{\\an8}مرحبًا, كيف حالك?"
    ui.runOnIdle { vm.updateCueText(vm.uiState.value.selectedCueId!!,source) }
    ui.onNodeWithContentDescription("الأدوات").performClick()
    waitText("الإضافات")
    shot("menu")
    ui.onNodeWithText("الإضافات").performClick()
    waitText("استيراد إضافة")
    shot("library")
    ui.onNodeWithTag("sample-extension").performClick()
    waitText("تثبيت")
    shot("install")
    ui.onNodeWithTag("extension-confirm").performClick()
    waitText("تشغيل")
    val ext = ExtensionStore(activity).installed().single()
    assertTrue(runCatching { ExtensionStore(activity).install(ext) }.isFailure)
    ui.onNodeWithText("تشغيل").performScrollTo().performClick()
    waitText("معاينة")
    shot("scope")
    ui.onNodeWithTag("extension-confirm").performClick()
    try { waitText("تطبيق التغييرات") } catch (e: Throwable) {
      shot("error")
      ui.onNodeWithTag("extension-page").printToLog("ExtensionTrace")
      throw e
    }
    shot("diff")
    assertEquals(source,vm.uiState.value.selectedCue?.text)
    ui.onNodeWithTag("extension-confirm").performClick()
    ui.waitForIdle()
    assertEquals("{\\an8}مرحبًا، كيف حالك؟",vm.uiState.value.selectedCue?.text)
    val doc = vm.uiState.value.document
    val stale = ExtensionApi.preview(doc,ExtensionApi.lines(doc,null),listOf(listOf("قديم")))
    ui.runOnIdle {
      vm.undo()
      assertEquals(source,vm.uiState.value.selectedCue?.text)
      assertFalse(vm.applyExtension(stale))
      tabs.close(tabs.active)
      SeaPreferences.chooseLanguage("en")
    }
    val store = ExtensionStore(activity)
    store.toggle(ext,false)
    assertFalse(store.enabled(ext))
    store.remove(ext)
    assertTrue(store.installed().isEmpty())
  }
}
