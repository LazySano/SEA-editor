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
}
