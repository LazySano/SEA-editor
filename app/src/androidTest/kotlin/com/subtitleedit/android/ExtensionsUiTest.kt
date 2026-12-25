package com.subtitleedit.android

import androidx.test.platform.app.InstrumentationRegistry
import com.subtitleedit.android.extensions.*
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.ui.editor.EditorViewModel
import io.github.peerless2012.ass.*
import org.junit.Assert.*
import org.junit.Test

class ExtensionsUiTest {
  @Test fun mediaSnapshot() = kotlinx.coroutines.runBlocking {
    val instrumentation=InstrumentationRegistry.getInstrumentation()
    val ctx=instrumentation.targetContext
    val video=java.io.File.createTempFile("studio-check",".mp4",ctx.cacheDir)
    try {
      instrumentation.context.assets.open("studio-check.mp4").use { input ->
        video.outputStream().use { input.copyTo(it) }
      }
      val (timestamps,keys)=com.subtitleedit.android.ui.editor.scanFrames(ctx,android.net.Uri.fromFile(video))
      assertTrue(timestamps.size>1 && keys.isNotEmpty() && timestamps.containsAll(keys))
      val ext=Extension(2,"qa.media",1,"QA","QA","QA","studio",
        listOf("ass.write","audio.read","frames.read","ocr.read"),"return {rows:input.rows}")
      val media=StudioMedia.read(ctx,ext,android.net.Uri.fromFile(video),0,null,null)
      val peaks=media.getValue("peaks") as kotlinx.serialization.json.JsonArray
      assertEquals(480,peaks.size)
      assertTrue(peaks.any { it.toString().toFloat()>0f })
      assertTrue(media.getValue("ocr").toString().contains("SEA"))
      val frames=media.getValue("frames") as kotlinx.serialization.json.JsonArray
      assertEquals(2,frames.size)
      val doc=SubtitleDocument(cues=listOf(SubtitleCue(1,1,500,3000,"A")))
      val preview=ExtensionRuntime.preview(ctx,ext,doc,null,emptyMap(),"",consent=true,session=StudioSession(media=media))
      assertEquals(0,preview.count)
    } finally { video.delete() }
  }

  @Test fun upstreamAutomationMacros() {
    val inst=InstrumentationRegistry.getInstrumentation()
    // Only the playback workflow stages the pinned upstream test assets.
    org.junit.Assume.assumeTrue(inst.context.assets.list("upstream")?.isNotEmpty()==true)
    val ctx=inst.targetContext
    val cue=SubtitleCue(1,1,1000,2000,"{\\k50}A{\\k50}B")
    val header=AssStyleConfig().toAssHeader()
    fun run(name:String,doc:SubtitleDocument=SubtitleDocument(assHeader=header,cues=listOf(cue)),
            templates:Boolean=false):SubtitleDocument {
      val source=inst.context.assets.open("upstream/$name.lua").use(ExtensionApi::bounded)
      val ext=Studio.importLua(ctx,source)
      return ExtensionRuntime.preview(ctx,ext,doc,null,emptyMap(),"",
        session=StudioSession(includeComments=templates)).applyToSource()
    }
    assertEquals("AB",run("strip-tags").cues.single().text)
    assertTrue(run("macro-1-edgeblur").cues.single().text.contains("\\be1"))
    assertTrue(run("macro-2-mkfullwitdh").cues.single().text.contains("Ａ"))
    assertTrue(run("cleantags-autoload").cues.single().text.contains("A"))
    val pair=SubtitleDocument(assHeader=header,cues=listOf(cue,cue.copy(id=2,index=2,startTimeMs=2200,endTimeMs=3200)))
    assertEquals(2000L,run("karaoke-auto-leadin",pair).cues.last().startTimeMs)
    val template="Comment: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,template syl,{\\pos(\$scenter,\$smiddle)\\bord!1+2!}"
    val doc=SubtitleDocument(assHeader=header+"\n"+template,cues=listOf(cue))
    val result=run("kara-templater",doc,true)
    assertTrue(result.cues.any { it.text.contains("\\bord3") && it.text.endsWith("B") })
    assertTrue(result.assHeader!!.contains(",karaoke,"))
    assertEquals(cue,doc.cues.single())
  }

  @Test fun luaArchiveKaraokeAndComments() {
    val ctx=InstrumentationRegistry.getInstrumentation().targetContext
    fun archive(name:String):LuaSource {
      val bytes=java.io.ByteArrayOutputStream()
      java.util.zip.ZipOutputStream(bytes).use { zip ->
        fun entry(path:String,text:String) {
          zip.putNextEntry(java.util.zip.ZipEntry(path))
          zip.write(text.toByteArray())
          zip.closeEntry()
        }
        entry(name,"return 'OK'")
        entry("project/main.lua","""include("karaskel.lua")
          local msg=require("tools.qa")
          aegisub.register_macro("Metrics","",function(subs,sel,active)
            local re=require("aegisub.re")
            assert(re.sub("x12","[0-9]+","!")=="x!")
            aegisub.log("queue %d",2)
            local meta,styles=karaskel.collect_head(subs,false)
            local line=subs[active]
            karaskel.preproc_line(subs,meta,styles,line)
            assert(line.width>0 and line.kara.n==2 and line.kara[1].duration==500)
            local template=subs[active-1]
            assert(template.comment)
            template.text=msg
            subs[active-1]=template
            line.text=line.text..msg
            subs[active]=line
          end)""")
      }
      return LuaArchive.read(bytes.toByteArray().inputStream())
    }
    assertTrue(runCatching { archive("../qa.lua") }.isFailure)
    val imported=archive("project/include/tools/qa.lua")
    val ext=Studio.importLua(ctx,imported.text,imported.libraries)
    val header=AssStyleConfig().toAssHeader()+"\nComment: 0,0:00:00.00,0:00:00.00,Default,,0,0,0,template syl,old"
    val doc=SubtitleDocument(assHeader=header,cues=listOf(SubtitleCue(1,1,1000,2000,"{\\k50}أ{\\kf50}ب")))
    var trace=""
    val preview=ExtensionRuntime.preview(ctx,ext,doc,null,emptyMap(),"",session=StudioSession(includeComments=true,report={trace=it}))
    assertTrue(trace.contains("queue 2"))
    val updated=preview.applyToSource()
    assertTrue(updated.cues.single().text.endsWith("OK"))
    assertTrue(updated.assHeader!!.contains("template syl,OK"))
    assertTrue(doc.assHeader!!.contains("template syl,old"))
  }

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
