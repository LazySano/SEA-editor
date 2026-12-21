package com.subtitleedit.android.extensions

import com.subtitleedit.android.subtitle.*
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class ExtensionTest {
  private val first = SubtitleCue(1,1,1000,2000,"{\\k20}Hello\\N<i>SEA</i>")
  private val doc = SubtitleDocument(cues = listOf(first,first.copy(id = 2,index = 2,text = "{\\p1}m 0 1 l 2 3")))
  private val manifest = """{"api":1,"id":"test.fixture","version":1,"name":"Fixture","author":"QA","description":"Unit test","engine":"javascript","permissions":["text.write"],"script":"return []"}"""
  @Test fun apiOneWireContract() {
    val line = ExtensionApi.lines(doc,null).single()
    val cue = Json.parseToJsonElement(Json.encodeToString(line)).jsonObject
    assertEquals(setOf("index","startMs","endMs","parts","style","layer","syllables"),cue.keys)
    assertEquals(1,cue.getValue("index").jsonPrimitive.int)
    assertEquals(1000L,cue.getValue("startMs").jsonPrimitive.long)
    val syllable = cue.getValue("syllables").jsonArray.first().jsonObject
    assertEquals(setOf("text","startMs","endMs","tag"),syllable.keys)
    assertEquals(1200L,syllable.getValue("endMs").jsonPrimitive.long)
    val project = Json.parseToJsonElement(Json.encodeToString(ProjectInfo("ASS",1920,1080,listOf("Default"),1500,1)))
    assertEquals(Json.parseToJsonElement("""{"api":1,"format":"ASS","width":1920,"height":1080,"styles":["Default"],"positionMs":1500}"""),project)
  }

  @Test fun rejectIncompatiblePackages() {
    assertEquals(1,ExtensionApi.parse(manifest).api)
    listOf(manifest.replace("\"api\":1","\"api\":2"),manifest.replace("text.write","files.read"),
      manifest.replace("test.fixture","../x"), manifest.replace("javascript","native"),
      manifest.replace("script\"","other\""),"x".repeat(131073)).forEach {
      assertTrue(runCatching { ExtensionApi.parse(it) }.isFailure)
    }
  }
  @Test fun preserveMarkupAndRejectBadResults() {
    val lines = ExtensionApi.lines(doc,null)
    assertEquals(listOf("Hello","SEA"),lines.single().parts)
    val diff = ExtensionApi.preview(doc,lines,listOf(listOf("مرحبًا","عالم")))
    assertEquals("{\\k20}مرحبًا\\N<i>عالم</i>",diff.changes[1L])
    assertEquals(1,diff.changes.size)
    assertTrue(runCatching { ExtensionApi.lines(doc,setOf(2L)) }.isFailure)
    for (bad in listOf(listOf("a"),listOf("","b"),listOf("{\\pos(0,0)}","b"),listOf("a","x\\Ny"),listOf("a","<b>"))) {
      assertTrue(runCatching { ExtensionApi.preview(doc,lines,listOf(bad)) }.isFailure)
    }
  }
  @Test fun validateLayersAndTiming() {
    val lines = ExtensionApi.lines(doc,null)
    val layer = """[{"source":1,"layer":3,"x":200,"y":120,"to":[240,120],"text":"QA","color":"#112233"}]"""
    val added = LayerApi.preview(doc,lines,layer).additions.single()
    assertEquals("3",added.assFields["layer"])
    assertTrue(added.text.contains("\\move(200,120,240,120)"))
    assertTrue(added.text.contains("\\1c&H332211&"))
    assertEquals(1200L,lines.first().syllables.first().endMs)
    for (bad in listOf(layer.replace("QA","{tag}"), layer.replace("200","99000"),layer.replace("source\":1","source\":2"))) {
      assertTrue(runCatching { LayerApi.preview(doc,lines,bad) }.isFailure)
    }
    val timing = """[{"startMs":510,"endMs":930}]"""
    val updated = LayerApi.timing(doc,lines,timing).applyToSource()
    assertEquals(510L,updated.cues.first().startTimeMs)
    assertEquals(first.text,updated.cues.first().text)
    assertTrue(runCatching { LayerApi.timing(doc,lines,timing.replace("930","100")) }.isFailure)
  }
  @Test fun networkNeedsExplicitGrant() {
    val connected = manifest.dropLast(1) + ""","endpoint":"https://example.org/data","request":"return {}"}"""
    assertTrue(runCatching { ExtensionApi.parse(connected) }.isFailure)
    val approved = connected.replace("\"text.write\"","\"text.write\",\"network.post\"")
    assertTrue(ExtensionApi.parse(approved).remote)
    assertTrue(runCatching { ExtensionApi.parse(approved.replace("https:","http:")) }.isFailure)
    assertFalse(NetworkBroker.allowed(byteArrayOf(127,0,0,1)))
    assertFalse(NetworkBroker.allowed(byteArrayOf(10,0,0,2)))
  }
}
