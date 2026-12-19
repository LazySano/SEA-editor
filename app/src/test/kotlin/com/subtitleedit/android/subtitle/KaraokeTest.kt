package com.subtitleedit.android.subtitle

import org.junit.Assert.*
import org.junit.Test

class KaraokeTest {
  @Test fun keepShortMkvAnimationFrames() {
    fun element(id: String, data: ByteArray): ByteArray {
      require(data.size < 127)
      return id.chunked(2).map { it.toInt(16).toByte() }.toByteArray() +
        (128 + data.size).toByte() + data
    }
    val entry = element("D7", byteArrayOf(1)) + element("83", byteArrayOf(17)) +
      element("86", "S_TEXT/ASS".toByteArray())
    val tracks = element("1654AE6B", element("AE", entry))
    val packet = byteArrayOf(0x81.toByte(), 0, 0, 0) + "0,2,Opening,,0,0,0,,test".toByteArray()
    val group = element("A0", element("A1", packet) + element("9B", byteArrayOf(40)))
    val cluster = element("1F43B675", element("E7", byteArrayOf(0)) + group)
    val input = element("18538067", tracks + cluster).inputStream()
    val cue = MkvSubtitleExtractor.extractTracks(input, "test.mkv").single().document.cues.single()
    assertEquals(40L, cue.durationMs)
    assertEquals("Opening", cue.styleName)
  }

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
