package com.subtitleedit.android

import com.subtitleedit.android.subtitle.*
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.subtitleedit.android.ui.editor.ProjectTabs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class ProjectTest {
  @get:Rule val ui = createEmptyComposeRule()
  private val io = InstrumentationRegistry.getInstrumentation()
  private val ctx = io.targetContext
  private fun waitTag(tag: String) {
    ui.waitUntil(20000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
  }
  private fun tabs(activity: MainActivity) = ViewModelProvider(activity)[ProjectTabs::class.java]

  @Test fun settingsRoundTripAndInvalidArchive() {
    val prefs=ctx.getSharedPreferences("sea",0)
    val previous=prefs.all["uiScale"] as? Float
    val cloud=ctx.getSharedPreferences("cloud_sync",0)
    val bad=File.createTempFile("bad-archive",".zip",ctx.cacheDir)
    try {
      cloud.edit().putString("test_value","not-exported").commit()
      prefs.edit().putFloat("uiScale",1.15f).commit()
      val archive=CloudBackupManager.exportBackupZipToCache(ctx,options=BackupOptions(false,false,false,false,true)).first
      try {
        java.util.zip.ZipFile(archive).use { zip ->
          assertNull(zip.getEntry("prefs/cloud_sync.xml"))
          assertNotNull(zip.getEntry("prefs/sea.xml"))
        }
        prefs.edit().putFloat("uiScale",1f).commit()
        CloudBackupManager.restoreBackupZipFromFile(ctx,archive)
        assertEquals(1.15f,prefs.getFloat("uiScale",0f),0.001f)
      }finally {archive.delete()}
      java.util.zip.ZipOutputStream(bad.outputStream()).use { out ->
        out.putNextEntry(java.util.zip.ZipEntry("autosave/test-incomplete.srt"))
        out.write("test".toByteArray())
        out.closeEntry()
        out.putNextEntry(java.util.zip.ZipEntry("../invalid"))
        out.closeEntry()
      }
      assertTrue(runCatching { CloudBackupManager.restoreBackupZipFromFile(ctx,bad) }.isFailure)
      assertFalse(File(AutosaveManager.getAutosaveDir(ctx),"test-incomplete.srt").exists())
    }finally {
      bad.delete()
      cloud.edit().remove("test_value").commit()
      if(previous==null)prefs.edit().remove("uiScale").commit() else prefs.edit().putFloat("uiScale",previous).commit()
      io.runOnMainSync { com.subtitleedit.android.ui.theme.SeaPreferences.initialize(ctx) }
    }
  }

  @Test fun externalOpenTrackEditsAndColdRestore() {
    val resolver = ctx.contentResolver
    val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME,"episode.ass")
      put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream")
    }))
    try {
      resolver.openOutputStream(uri)!!.bufferedWriter().use {
        it.write("[Script Info]\n[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,Hello")
      }
      val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/octet-stream")
        .setPackage(ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
      for (mime in listOf("application/octet-stream","text/x-ass","application/x-subrip","text/vtt")) {
        assertNotNull(Intent(view).setDataAndType(uri,mime).resolveActivity(ctx.packageManager))
      }
      val video = File(ctx.cacheDir,"timed.mkv")
      io.context.assets.open(video.name).use { input -> video.outputStream().use { input.copyTo(it) } }
      // Resolve the implicit file manager request before launching so ActivityScenario
      // can match the exact target component across lifecycle callbacks.
      view.component = requireNotNull(view.resolveActivity(ctx.packageManager))
      ActivityScenario.launch<MainActivity>(view).use { scene ->
        android.util.Log.i("ProjectTest","external launch")
        ui.waitUntil(20000) { ui.onAllNodesWithContentDescription("Tools").fetchSemanticsNodes().isNotEmpty() }
        scene.onActivity { activity ->
          val vm = tabs(activity).active.editor
          val cue = vm.uiState.value.document.cues.single()
          assertEquals("Hello",cue.text)
          vm.updateCueText(cue.id,"أول مشروع")
          vm.setVideoUri(Uri.fromFile(video))
        }
        ui.onNodeWithContentDescription("Tools").performClick()
        ui.onNodeWithText("Open subtitles from current video").performClick()
        ui.waitUntil(20000) { ui.onAllNodesWithText("Track #", substring = true).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Track #", substring = true).performClick()
        waitTag("project-1")
        android.util.Log.i("ProjectTest","track opened")
        scene.onActivity { activity ->
          val vm = tabs(activity).active.editor
          val cue = vm.uiState.value.document.cues.single()
          assertEquals(1250L, cue.startTimeMs)
          assertEquals(3500L, cue.endTimeMs)
          vm.updateCueText(cue.id,"ثاني مشروع")
        }
        // ActivityScenario attaches CLEAR_TASK to its startup intent. A second file
        // open must not clear the task or destroy the editor that owns the tabs.
        val again = Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/octet-stream")
          .setClass(ctx, MainActivity::class.java)
          .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        scene.onActivity { it.startActivity(again) }
        ui.waitUntil(10000) {
          var firstActive = false
          scene.onActivity { firstActive = tabs(it).all.size == 2 && tabs(it).active == tabs(it).all.first() }
          firstActive
        }
        scene.onActivity { assertEquals("أول مشروع", tabs(it).active.editor.uiState.value.selectedCue?.text) }
      }
      ActivityScenario.launch(MainActivity::class.java).use { scene ->
        android.util.Log.i("ProjectTest","fresh launch")
        waitTag("restore-projects")
        ui.onNodeWithTag("restore-projects").performClick()
        waitTag("project-1")
        scene.onActivity { activity ->
          val tabs = tabs(activity)
          assertEquals(tabs.all.first(), tabs.active)
          assertEquals(listOf("أول مشروع","ثاني مشروع"),tabs.all.map { it.editor.uiState.value.selectedCue?.text })
          assertTrue(tabs.all.all { it.editor.uiState.value.document.isDirty })
          assertTrue(tabs.all.all { it.editor.uiState.value.videoUri == Uri.fromFile(video) })

        }
        val archive=CloudBackupManager.exportBackupZipToCache(ctx, options=BackupOptions(true,false,false,false,false)).first
        try {
          java.util.zip.ZipFile(archive).use { f ->
            assertTrue(f.entries().asSequence().all { it.name.startsWith("projects-v1/") })
          }
          val restored=CloudBackupManager.restoreBackupZipFromFile(ctx,archive)
          assertEquals(listOf("أول مشروع","ثاني مشروع"),restored.tabs.map { it.selectedCue?.text })
          assertTrue(restored.tabs.all { it.videoUri==null })
          scene.onActivity {
            val projects=tabs(it)
            val current=projects.active
            projects.importProjects(restored.tabs)
            assertEquals(4,projects.all.size)
            assertEquals(current,projects.active)
            assertEquals(4,projects.all.map { tab->tab.id }.distinct().size)
          }
        } finally { archive.delete() }
        scene.onActivity { val t=tabs(it); t.all.toList().forEach(t::close) }
      }
    } finally { resolver.delete(uri,null,null) }
  }
}
