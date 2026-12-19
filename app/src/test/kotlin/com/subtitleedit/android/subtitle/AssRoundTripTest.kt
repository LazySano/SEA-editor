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
