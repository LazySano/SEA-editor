package com.subtitleedit.android

import androidx.test.platform.app.InstrumentationRegistry
import com.subtitleedit.android.extensions.*
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.ui.editor.EditorViewModel
import io.github.peerless2012.ass.*
import org.junit.Assert.*
import org.junit.Test

class ExtensionsUiTest {
  @Test fun luaRoundTrip() {
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext
    val ext=Studio.importLua(ctx,"""aegisub.register_macro("Test","",function(s,sel)
      local i=sel[1] local line=s[i] line.text=line.text.."!" s[i]=line
      local style=s[1] style.fontsize=45 s[1]=style
    end)""")
    val doc=SubtitleDocument(cues=listOf(SubtitleCue(1,1,500,3000,"عربي"),SubtitleCue(2,2,3000,4000,"B")))
    val preview=ExtensionRuntime.preview(ctx,ext,doc,setOf(1L),emptyMap(),"")
    val next=preview.applyToSource()
    assertEquals("عربي!",next.cues.first().text)
    assertEquals("B",next.cues.last().text)
    assertEquals(45f,next.styles.first().fontSize,0.01f)
    assertEquals("عربي",doc.cues.first().text)
  }

  @Test fun isolationTransactionsAndRendering() {
    val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    val store = ExtensionStore(ctx)
    val metadata = """{"api":1,"id":"test.fixture","version":1,"name":"Fixture","author":"QA","description":"Contract test","engine":"javascript","permissions":["text.write"],"script":"return [['QA']]"}"""
    val ext = ExtensionApi.parse(metadata)
    store.install(ext)
    try {
      assertTrue(runCatching { store.install(ext) }.isFailure)
      val vm = EditorViewModel(ctx.applicationContext as android.app.Application)
      vm.newEmptyDocument()
      val source = "{\\an8}Test"
      vm.updateCueText(vm.uiState.value.selectedCueId!!,source)
      val doc = vm.uiState.value.document
      val diff = ExtensionRuntime.preview(ctx,ext,doc,null,emptyMap(),"")
      assertEquals(source,vm.uiState.value.selectedCue?.text)
      assertTrue(vm.applyExtension(diff))
      assertEquals("{\\an8}QA",vm.uiState.value.selectedCue?.text)
      assertFalse(vm.applyExtension(diff))
      vm.undo()
      assertEquals(source,vm.uiState.value.selectedCue?.text)
      val layer = ext.copy(engine = "ass-layers",permissions = listOf("ass.generate"),
        script = "return [{source:cues[0].index,layer:2,x:100,y:200,polygon:[[0,0],[100,0],[100,100]],color:sea.rgb(5,12,140)}];")
      val addition = ExtensionRuntime.preview(ctx,layer,doc,null,emptyMap(),"")
      val lib = Ass()
      try {
        val track = lib.createTrack()
        try {
          track.readBuffer(doc.copy(cues = addition.additions).previewScript().toByteArray())
          val renderer = lib.createRender()
          try {
            renderer.setTrack(track)
            renderer.setStorageSize(1920,1080)
            renderer.setFrameSize(640,360)
            assertTrue(renderer.renderFrame(1000L,AssTexType.BITMAP_RGBA)?.images?.any { it.bitmap != null } == true)
          } finally { renderer.release() }
        } finally { track.release() }
      } finally { lib.release() }
      store.toggle(ext,false)
      assertFalse(store.enabled(ext))
    } finally { store.remove(ext) }
  }
}
