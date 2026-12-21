package com.subtitleedit.android.subtitle

import org.junit.Assert.*
import org.junit.Test

class SubtitleInputTest {
  @Test fun genericMimeDoesNotHideAss() {
    assertTrue("application/octet-stream" in SubtitleInput.types)
    assertFalse("video/*" in SubtitleInput.types)
    val ass = "\uFEFF[Script Info]\n[Events]\n"
    for (file in listOf("episode.ass", "episode.ass.bin", "episode.bin")) {
      assertEquals("episode.ass", SubtitleInput.open(ass.byteInputStream(),file).first)
    }
    assertEquals("s.srt", SubtitleInput.open("1\n00:00:01,000 --> 00:00:02,000\nhello".byteInputStream(),"s.bin").first)
    assertEquals("s.vtt", SubtitleInput.open("WEBVTT\n".byteInputStream(),"s.bin").first)
    assertTrue(runCatching { SubtitleInput.open("text".byteInputStream(),"data.bin") }.isFailure)
    assertTrue(runCatching { SubtitleInput.open("[Events]\u0000".byteInputStream(),"bad.ass") }.isFailure)
    assertTrue(runCatching { SubtitleInput.open(ass.byteInputStream(),"movie.mkv") }.isFailure)
  }
}
