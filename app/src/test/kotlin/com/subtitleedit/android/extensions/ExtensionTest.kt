package com.subtitleedit.android.extensions

import com.subtitleedit.android.subtitle.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ExtensionTest {
  private val first = SubtitleCue(1,1,1000,2000,"{\\k20}Hello\\N<i>SEA</i>")
  private val doc = SubtitleDocument(cues = listOf(first,first.copy(id = 2,index = 2,text = "{\\p1}m 0 1 l 2 3")))
  private val manifest = File("src/main/assets/extensions/arabic.sea.json").readText()
  @Test fun rejectIncompatiblePackages() {
    assertEquals(1,ExtensionApi.parse(manifest).api)
    listOf(manifest.replace("\"api\": 1","\"api\": 2"),manifest.replace("text.write","files.read"),
      manifest.replace("org.sea.arabic-punctuation","../x"), manifest.replace("javascript","native"),
      manifest.replace("script\"","other\""),"x".repeat(131073)).forEach {
      assertTrue(runCatching { ExtensionApi.parse(it) }.isFailure)
    }
    assertTrue(ExtensionApi.parse(File("../examples/extensions/deepl-ar.sea.json").readText()).remote)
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
  @Test fun mockTranslation() {
    val lines = ExtensionApi.lines(doc,null)
    val translated = ExtensionRuntime.translated(lines,"""{"translations":[{"text":"أهلاً"},{"text":"بك"}]}""")
    assertEquals(listOf("أهلاً","بك"),translated.single())
    assertTrue(runCatching { ExtensionRuntime.translated(lines,"""{"translations":[]}""") }.isFailure)
  }
}
