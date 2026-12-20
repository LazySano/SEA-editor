package com.subtitleedit.android

import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.subtitleedit.android.ui.editor.*
import com.subtitleedit.android.ui.theme.SubtitleEditTheme
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WorkspaceTest {
  @get:Rule val ui = createAndroidComposeRule<MainActivity>()

  @Test fun dragResizeAndRestore() {
    val activity = ui.activity
    val io = InstrumentationRegistry.getInstrumentation()
    val video = File(activity.cacheDir,"speech.mp4")
    io.context.assets.open(video.name).use { input -> video.outputStream().use { input.copyTo(it) } }
    ui.runOnUiThread {
      val vm = androidx.lifecycle.ViewModelProvider(activity)[EditorViewModel::class.java]
      activity.setContent { SubtitleEditTheme { SubtitleEditorScreen(viewModel = vm) } }
      vm.setVideoUri(Uri.fromFile(video))
    }
    ui.onNodeWithText("New").performClick()
    fun open() {
      ui.onNodeWithContentDescription("Tools").performClick()
      ui.onNodeWithText("Customize layout").performClick()
    }
    open()
    val divider = ui.onNodeWithTag("layout-divider")
    divider.performTouchInput { swipe(center, center + Offset(100f,0f), 450) }
    val text = ui.onNodeWithTag("layout-TEXT")
    val target = ui.onNodeWithTag("layout-TOOLS")
    val delta = target.fetchSemanticsNode().boundsInRoot.center - text.fetchSemanticsNode().boundsInRoot.center
    text.performTouchInput { swipe(center, center + delta, 650) }
    assertTrue(text.fetchSemanticsNode().boundsInRoot.left < divider.fetchSemanticsNode().boundsInRoot.left)
    ui.onNodeWithTag("panel-height").performTouchInput { click(center) }
    ui.onNodeWithText("Apply").performClick()
    val prefs = activity.getSharedPreferences("workspace_layout_v1",0)
    ui.waitForIdle()
    val plan = requireNotNull(PanelPlan.restore(prefs.getString("expanded",null),true))
    assertTrue(plan.size(Panel.TEXT) > 245)
    assertTrue(plan.split > 50)
    assertTrue(Panel.TEXT in plan.lanes.first())
    open()
    val lines = ui.onNodeWithTag("layout-LINES")
    val back = lines.fetchSemanticsNode().boundsInRoot.center - text.fetchSemanticsNode().boundsInRoot.center
    text.performTouchInput { swipe(center, center + back + Offset(0f,60f), 650) }
    ui.onNodeWithTag("panel-height").performTouchInput { click(Offset(width * 0.15f,center.y)) }
    val wave = ui.onNodeWithTag("layout-WAVE")
    val above = ui.onNodeWithTag("layout-VIDEO").fetchSemanticsNode().boundsInRoot.top - wave.fetchSemanticsNode().boundsInRoot.center.y
    wave.performTouchInput { swipe(center, center + Offset(0f, above + 6f), 600) }
    ui.onNodeWithText("Apply").performClick()
    val boxes = Panel.entries.map { ui.onNodeWithTag("workspace-${it.name}").fetchSemanticsNode().boundsInRoot }
    assertTrue(boxes[Panel.WAVE.ordinal].bottom <= boxes[Panel.VIDEO.ordinal].top)
    boxes.forEachIndexed { i, box ->
      assertTrue(box.width > 0 && box.height > 0)
      boxes.drop(i+1).forEach { assertFalse(box.overlaps(it)) }
    }
    val image = ui.onRoot().captureToImage().asAndroidBitmap()
    val fd = io.uiAutomation.executeShellCommandRw("dd of=/data/local/tmp/sea-tablet.png")
    ParcelFileDescriptor.AutoCloseOutputStream(fd[1]).use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
    ParcelFileDescriptor.AutoCloseInputStream(fd[0]).use { it.readBytes() }
    open()
    ui.onNodeWithText("Restore default").performClick()
    ui.onNodeWithText("Restore").performClick()
    ui.waitForIdle()
    assertFalse(prefs.contains("expanded"))
  }
}
