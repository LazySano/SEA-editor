package com.subtitleedit.android

import android.graphics.Bitmap
import com.subtitleedit.android.subtitle.QualityCheck
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.subtitle.SubtitleDocument
import com.subtitleedit.android.subtitle.TextTools
import com.subtitleedit.android.ui.editor.reviewWordCount
import com.subtitleedit.android.subtitle.UpdateChecker
import com.subtitleedit.android.subtitle.UpdateSource
import com.subtitleedit.android.subtitle.ReleaseAlerts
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

  @Test fun waveformTracksSilenceAndTone() {
    val context = ui.activity.applicationContext
    val file = java.io.File(context.cacheDir,"test-tone.wav")
    val pcm = java.nio.ByteBuffer.allocate(44+32000).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    pcm.put("RIFF".toByteArray()).putInt(32036).put("WAVEfmt ".toByteArray())
      .putInt(16).putShort(1).putShort(1).putInt(16000).putInt(32000).putShort(2).putShort(16)
      .put("data".toByteArray()).putInt(32000)
    repeat(16000) { n ->
      val sample = if (n < 8000) 0 else (16000 * Math.sin(2 * Math.PI * 440 * n / 16000)).toInt()
      pcm.putShort(sample.toShort())
    }
    try {
      file.writeBytes(pcm.array())
      val peaks = kotlinx.coroutines.runBlocking {
        com.subtitleedit.android.ui.editor.audioPeaks(context,android.net.Uri.fromFile(file),0,1000)
      }
      val bins = kotlinx.coroutines.runBlocking {
        com.subtitleedit.android.ui.editor.spectrum(context,android.net.Uri.fromFile(file),0,1000).first
      }
      val loudest=(0..127).maxBy { bins[(127-it)*288+220] }
      org.junit.Assert.assertEquals(14,loudest)
      org.junit.Assert.assertTrue(peaks.take(200).all { it < 0.01f })
      org.junit.Assert.assertTrue(peaks.takeLast(160).any { it > 0.25f })
    } finally { file.delete() }
  }

  @Test fun dragTimingEdgesAndMoveCue() {
    fun slide(delta: Long, mode: Int) = com.subtitleedit.android.ui.editor.slideInterval(1000L, 2000L, delta, mode, 4000L)
    org.junit.Assert.assertEquals(1200L to 2000L, slide(200L,-1))
    org.junit.Assert.assertEquals(1000L to 1600L, slide(-400L,1))
    org.junit.Assert.assertEquals(3000L to 4000L, slide(2400L,0))
    org.junit.Assert.assertEquals(0L to 1000L, slide(-3000L,0))
  }

  @Test fun assTagsWorkWithAndroidRegex() {
    val core=com.subtitleedit.android.ui.editor.CraftCore
    org.junit.Assert.assertEquals(2,core.parts("{\\k20}يا{\\kf15}هلا",35).size)
    org.junit.Assert.assertEquals("{\\pos(1,2)}A",core.override("{\\move(1,2,3,4)}A","\\pos(1,2)"))
    val tag = """{\fnArabic Font\k20}"""
    val cue = SubtitleCue(1L, 1, 0L, 2000L, tag + "هل تعمل?")
    val doc = SubtitleDocument(cues = listOf(cue))
    org.junit.Assert.assertTrue(QualityCheck.inspect(doc, cps = 20, cpl = 8).isEmpty())
    org.junit.Assert.assertEquals(tag + "هل تعمل؟", TextTools.cleanup(cue.text, false, false, true))
    org.junit.Assert.assertEquals(2, reviewWordCount(doc.cues))
  }

  @Test fun foregroundUpdateAndTyping(){
    val ctx=ui.activity
    val url=UpdateSource.SEA.url+"/releases/download/v98.0/SEA-Editor-v98.0.apk"
    val release=UpdateChecker.parseReleases("""[{"tag_name":"v98.0","assets":[{"browser_download_url":"$url"}]}]""","1.0",UpdateSource.SEA)
    val prefs=ctx.getSharedPreferences("sea",0)
    prefs.edit().remove("dismissedRelease").putBoolean("releaseAlerts",true).commit()
    try {
      ui.runOnUiThread {
        val view=androidx.compose.ui.platform.ComposeView(ctx)
        view.setContent { com.subtitleedit.android.ui.editor.ReleasePrompt { release } }
        ctx.addContentView(view,android.view.ViewGroup.LayoutParams(1,1))
      }
      ui.waitUntil(5000) { ui.onAllNodesWithText("v98.0",substring=true).fetchSemanticsNodes().isNotEmpty() }
      ui.onNodeWithText("v98.0",substring=true).assertIsDisplayed()
      prefs.edit().putBoolean("releaseAlerts",false).commit()
      ui.waitForIdle()
      ui.onNodeWithText("v98.0",substring=true).assertDoesNotExist()
    } finally { prefs.edit().remove("releaseAlerts").commit() }
    val vm=com.subtitleedit.android.ui.editor.EditorViewModel(ctx.application)
    vm.newEmptyDocument()
    val id=vm.uiState.value.selectedCue!!.id
    fun checkText(value:String)=org.junit.Assert.assertEquals(value,vm.uiState.value.selectedCue!!.text)
    vm.typeCue(id,"س",0L)
    vm.typeCue(id,"سل",100L)
    vm.typeCue(id,"سلا",200L)
    vm.typeCue(id,"سلام",300L)
    vm.typeCue(id,"سلام",400L)
    vm.undo()
    checkText("")
    vm.redo()
    checkText("سلام")
    vm.typeCue(id,"سلام!",450L)
    vm.typeCue(id,"سلام! هنا",500L)
    vm.undo()
    checkText("سلام!")
    vm.undo()
    checkText("سلام")
    vm.typeCue(id,"سلام؟",600L)
    org.junit.Assert.assertFalse(vm.uiState.value.canRedo)
    vm.typeCue(id,"سلام؟؟",1700L)
    vm.undo()
    checkText("سلام؟")
  }

  @Test fun releasesStayInTheirRepository() {
    val url = "${UpdateSource.SEA.url}/releases/download/v2.0/SEA-editor.apk"
    val body = """[{"tag_name":"v3.0","draft":true},{"tag_name":"v2.0","assets":[{"browser_download_url":"$url"}]}]"""
    val original = UpdateChecker.parseReleases(body, "1.0", UpdateSource.ORIGINAL).single()
    org.junit.Assert.assertFalse(original.isNewer)
    org.junit.Assert.assertNull(original.apkDownloadUrl)
    org.junit.Assert.assertEquals("${UpdateSource.ORIGINAL.url}/releases/tag/v2.0", original.htmlUrl)
    fun sea(version: String, data: String = body) = UpdateChecker.parseReleases(data, version, UpdateSource.SEA).single()
    org.junit.Assert.assertEquals(url, sea("1.0").apkDownloadUrl)
    for(name in listOf("SEA-editor-debug.apk","SEA-editor-unsigned.apk","other.apk","../SEA-editor.apk")){
      org.junit.Assert.assertNull(sea("1.0",body.replace("SEA-editor.apk",name)).apkDownloadUrl)
    }
    val frames=listOf(0L,42L,84L)
    org.junit.Assert.assertEquals(84L,com.subtitleedit.android.ui.editor.parseEntry("٢",frames,true))
    org.junit.Assert.assertNull(com.subtitleedit.android.ui.editor.parseEntry("3",frames,true))
    org.junit.Assert.assertEquals(83450L,com.subtitleedit.android.ui.editor.parseEntry("٠:٠١:٢٣٫٤٥",frames,false))
    org.junit.Assert.assertNull(com.subtitleedit.android.ui.editor.parseEntry("00:61:23,450",frames,false))
    org.junit.Assert.assertNull(ReleaseAlerts.candidate(listOf(original,sea("2.0")),null))
    org.junit.Assert.assertNull(ReleaseAlerts.candidate(listOf(original.copy(isNewer=true,apkDownloadUrl=url)),null) )
    org.junit.Assert.assertNull(ReleaseAlerts.candidate(listOf(sea("1.0")),"2.0"))
    org.junit.Assert.assertNull(ReleaseAlerts.candidate(listOf(sea("1.0")),"2.1"))
    org.junit.Assert.assertEquals("2.0",ReleaseAlerts.candidate(listOf(sea("1.0")),"1.9")?.versionName)
    org.junit.Assert.assertNull(sea("2.0").apkDownloadUrl)
    org.junit.Assert.assertNull(sea("1.0", body.replace("LazySano", "other")).apkDownloadUrl)
  }

  @Test fun switchLanguageAndEdit() {
    ui.onNodeWithText("Open").assertExists()
    snapshot("home")
    ui.onNodeWithText("Settings").performClick()
    ui.onNodeWithText("العربية").performClick()
    ui.onNodeWithText("لغة التطبيق").assertExists()
    snapshot("settings")
    ui.onNode(hasText("النسخ الاحتياطي والاستعادة") and !hasAnyAncestor(hasTestTag("release-highlights"))).performScrollTo().performClick()
    ui.onNodeWithText("تخصيص محتوى النسخة الاحتياطية").performScrollTo().assertIsDisplayed()
    ui.onNodeWithContentDescription("إغلاق").performClick()
    ui.onNodeWithTag("release-highlights").performScrollTo()
    snapshot("whats-new")
    ui.onNodeWithTag("release-topic-3").performScrollTo().performClick()
    ui.onNodeWithText("ملفات ZIP غير مشفّرة",substring=true).performScrollTo().assertIsDisplayed()
    ui.onNodeWithTag("release-topic-3").performScrollTo().performClick()
    ui.onNodeWithText("ملفات ZIP غير مشفّرة",substring=true).assertDoesNotExist()
    ui.onNodeWithText("بنفسجي").performScrollTo().performClick().assertIsSelected()
    ui.onNodeWithText("مخصّص").performScrollTo().performClick()
    ui.onNodeWithText("لون المظهر المخصّص").assertExists()
    ui.onNodeWithText("موافق").performClick()
    ui.onNodeWithText("مخصّص").assertIsSelected()
    ui.onNodeWithText("محيطي").performScrollTo().performClick().assertIsSelected()
    org.junit.Assert.assertEquals("narutojawad/SEA-Editor", UpdateSource.ORIGINAL.slug)
    ui.onNodeWithText("ليلي · ألفا\nLazySano").assertIsSelected()
    ui.onNodeWithText("الرئيسي · مستقر\nnarutojawad").performScrollTo().performClick()
    ui.onNodeWithText("فتح المستودع الأصلي").performScrollTo().assertIsDisplayed()
    ui.onNodeWithText("قد يفشل التحديث", substring = true).assertExists()
    ui.onNodeWithText("ليلي · ألفا\nLazySano").performScrollTo().performClick()
    ui.onNodeWithText("فتح المستودع الأصلي").assertDoesNotExist()
    ui.onNodeWithText("الرئيسية").performClick()
    snapshot("arabic")
    ui.onNodeWithText("جديد").performClick()
    ui.onNodeWithContentDescription("الرئيسية").assertExists()
    snapshot("editor")
    ui.onNodeWithText("البداية 00:00.0").performClick()
    ui.onNodeWithTag("time-entry").performTextReplacement("00:00:05,000")
    ui.onNodeWithText("تطبيق").assertIsNotEnabled()
    ui.onNodeWithTag("time-entry").performTextReplacement("0:00:00.50")
    ui.onNodeWithText("تطبيق").performClick()
    ui.onNodeWithText("البداية 00:00.5").assertExists()
    ui.onNodeWithTag("desk-menu").performClick()
    ui.onNodeWithText("المحاكاة").performClick()
    for (tool in com.subtitleedit.android.ui.editor.Craft.entries) {
      ui.onNodeWithTag("craft-"+tool.name).performScrollTo().performClick()
      ui.onNodeWithTag("craft-close").assertIsDisplayed().performClick()
    }
    ui.onNodeWithTag("desk-menu").performClick()
    ui.onNodeWithText("التحرير").performClick()
    ui.onNodeWithContentDescription("الأدوات").performClick()
    ui.onNodeWithText("تخصيص التخطيط").performClick()
    val wave = ui.onNodeWithTag("layout-WAVE")
    val video = ui.onNodeWithTag("layout-VIDEO")
    val distance = video.fetchSemanticsNode().boundsInRoot.top - wave.fetchSemanticsNode().boundsInRoot.center.y
    wave.performTouchInput { swipe(center, center + androidx.compose.ui.geometry.Offset(0f, distance + 5f), 550) }
    org.junit.Assert.assertTrue(wave.fetchSemanticsNode().boundsInRoot.top < video.fetchSemanticsNode().boundsInRoot.top)
    ui.onNodeWithText("تطبيق").performClick()
    ui.onNodeWithTag("workspace-LINES").assertExists()
    snapshot("layout")
    ui.onNodeWithContentDescription("الرئيسية").performClick()
    ui.onNodeWithText("الأدوات").performClick()
    ui.onNodeWithText("مراجعة الجودة").assertExists()
    snapshot("tools")
  }
}
