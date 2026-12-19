package com.subtitleedit.android.subtitle

import org.junit.Assert.*
import org.junit.Test

class KaraokeTest {
  @Test fun preserveKaraoke() {
    val raw = """7,2,Opening,Singer,10,20,30,fx,{\pos(32,64)\kf50}ها{\k20}ي, هنا\Nنص"""
    val (text, fields) = AssBlock.decode(raw)
    val cue = SubtitleCue(1, 7, 500, 1500, text, fields.getValue("style"), fields - "style")
    assertEquals(raw, AssBlock.encode(cue))
    val serialized = SubtitleSerializer.serialize(SubtitleDocument(cues = listOf(cue)))
    assertTrue(serialized.contains(raw.substringAfter("7,2,")))
    assertTrue(serialized.contains("Dialogue: 2,"))
  }

  @Test fun skipVideoBeforeReading() {
    val stream = byteArrayOf(1, 2, 3).inputStream()
    assertTrue(runCatching { SubtitleInput.read(stream, "episode.MKV") }.isFailure)
    assertEquals(3, stream.available())
    assertTrue(runCatching { SubtitleInput.read("binary\u0000".byteInputStream(), "x.srt") }.isFailure)
    assertTrue(runCatching { SubtitleInput.read("1234".byteInputStream(), "x.ass", 3) }.isFailure)
    assertEquals("مرحبا", SubtitleInput.read("مرحبا".byteInputStream(), "x.ASS"))
  }
}
