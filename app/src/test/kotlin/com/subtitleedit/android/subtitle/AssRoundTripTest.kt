package com.subtitleedit.android.subtitle

import org.junit.Assert.*
import org.junit.Test

class AssRoundTripTest {
  @Test fun preserveDialogueLayoutAndEffects() {
    val source = """
      [Script Info]
      ScriptType: v4.00+
      [Events]
      Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
      Comment: 0,0:00:00.00,0:00:01.00,Default,,0,0,0,,note
      Dialogue: 3,0:00:01.00,0:00:02.00,Default,Sea,10,20,30,Banner;20,{\pos(12,34)}أهلاً, world
    """.trimIndent()
    val parsed = SubtitleParser.parse(source, "input.ass")
    val output = SubtitleSerializer.serialize(parsed)
    assertTrue(output.contains("Comment: 0,"))
    assertTrue(output.contains("Dialogue: 3,"))
    assertTrue(output.contains(",Default,Sea,10,20,30,Banner;20,"))
    val restored = SubtitleParser.parse(output).cues.single()
    assertEquals(parsed.cues.single().assFields, restored.assFields)
    assertEquals(parsed.cues.single().text, restored.text)
  }

  @Test fun resampleAndReopenArabicScript() {
    val style = AssStyleConfig(fontSize = 40f, playResX = 640, playResY = 360)
    val cue = SubtitleCue(1L, 1, 0L, 1000L, """{\pos(50,25)\fs40\k20}مرحبا""")
    val doc = SubtitleDocument(assHeader = style.toAssHeader(), styles = listOf(style), cues = listOf(cue))
    val scaled = AegisubTools.resampleDocument(doc, 640, 360, 1280, 720)
    val restored = SubtitleParser.parse(SubtitleSerializer.serialize(scaled), "arabic.ass")
    assertEquals(1280, AegisubTools.parseScriptProperties(restored.assHeader).playResX)
    assertEquals(80f, restored.styles.first().fontSize, 0.01f)
    assertEquals("""{\pos(100,50)\fs80\k20}مرحبا""", restored.cues.single().text)
  }

  @Test fun timingPreservesLayersAndClosesSmallGaps() {
    val first = SubtitleCue(1L, 1, 0L, 1000L, "أ")
    val second = first.copy(id = 2L, index = 2, startTimeMs = 1030L, endTimeMs = 2000L)
    assertEquals(1030L, AegisubTools.timingPostProcess(listOf(first, second), 0, 0, 40).first().endTimeMs)
    val layers = listOf(first, second.copy(startTimeMs = 500L))
    assertEquals(layers, AegisubTools.timingPostProcess(layers, 100, 100, 40))
  }

  @Test fun assFontsSectionRoundTrip() {
    val sampleBytes = byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x00, 0x10, 0x41, 0x42, 0x43, 0x7F, -1)
    val doc = SubtitleDocument(
      fileName = "test.ass",
      format = SubtitleFormat.ASS,
      cues = listOf(SubtitleCue(1L, 1, 0L, 1000L, "Hello")),
      embeddedFonts = mapOf("SampleFont.ttf" to sampleBytes),
    )
    val serialized = SubtitleSerializer.serialize(doc)
    assertTrue(serialized.contains("[Fonts]"))
    assertTrue(serialized.contains("fontname: SampleFont.ttf"))
    val reparsed = SubtitleParser.parse(serialized, "test.ass")
    assertArrayEquals(sampleBytes, reparsed.embeddedFonts["SampleFont.ttf"])
  }
}
