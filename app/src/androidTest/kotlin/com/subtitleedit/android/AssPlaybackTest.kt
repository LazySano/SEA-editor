package com.subtitleedit.android

import com.subtitleedit.android.subtitle.SubtitleParser
import com.subtitleedit.android.ui.editor.previewImages
import io.github.peerless2012.ass.Ass
import io.github.peerless2012.ass.AssTexType
import org.junit.Assert.*
import org.junit.Test

class AssPlaybackTest {
  @Test fun previewContinuesAcrossEmptyIntervalsAndSeeks() {
    val doc = SubtitleParser.parse("""
      1
      00:00:47,090 --> 00:00:48,130
      First

      2
      00:00:49,380 --> 00:00:51,390
      Second
    """.trimIndent(), "gap.srt")
    val lib = Ass()
    try {
      val track = lib.createTrack()
      try {
        track.readBuffer(doc.previewScript().toByteArray())
        val renderer = lib.createRender()
        try {
          renderer.setTrack(track)
          renderer.setStorageSize(1280, 720)
          renderer.setFrameSize(640, 360)
          var images = renderer.previewImages(0L, null)
          assertNull(images)
          fun checkPosition(ms: Long, visible: Boolean) {
            images = renderer.previewImages(ms, images)
            assertEquals("visibility at $ms ms", visible, images?.any { it.bitmap != null } == true)
          }
          checkPosition(47500, true)
          checkPosition(47540, true)
          checkPosition(48500, false)
          checkPosition(49000, false)
          checkPosition(49500, true)
          checkPosition(48500, false)
          checkPosition(47500, true)
          checkPosition(52000, false)
        } finally { renderer.release() }
      } finally { track.release() }
    } finally { lib.release() }
  }

  @Test fun textFormatsRenderThroughLibassWithoutChangingExport() {
    for (ext in listOf("srt", "vtt")) {
      val input = if (ext == "srt") "1\n00:00:00,000 --> 00:00:03,000\n"
        else "WEBVTT\n\n00:00:00.000 --> 00:00:03.000\n"
      val doc = SubtitleParser.parse(input + "<i>مرحبا</i> SEA\n", "test.$ext")
      val before = com.subtitleedit.android.subtitle.SubtitleSerializer.serialize(doc)
      val lib = Ass()
      try {
        val track = lib.createTrack()
        try {
          val script = doc.previewScript()
          assertTrue(script.contains("""{\i1}مرحبا{\i0} SEA"""))
          track.readBuffer(script.toByteArray())
          val renderer = lib.createRender()
          try {
            renderer.setTrack(track)
            renderer.setStorageSize(1280, 720)
            renderer.setFrameSize(640, 360)
            val images = renderer.renderFrame(1000L, AssTexType.BITMAP_RGBA)?.images
            assertTrue(ext, images?.any { it.bitmap != null } == true)
          } finally { renderer.release() }
        } finally { track.release() }
      } finally { lib.release() }
      assertEquals(before, com.subtitleedit.android.subtitle.SubtitleSerializer.serialize(doc))
    }
  }

  @Test fun dialogueAndKaraokeShareOneScript() {
    val script = """
      [Script Info]
      ScriptType: v4.00+
      PlayResX: 640
      PlayResY: 360
      [V4+ Styles]
      Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
      Style: Default,Roboto,30,&H00FFFFFF,&H000000FF,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,2,10,10,10,1
      Style: Opening,Roboto,40,&H000000FF,&H00FF0000,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,8,10,10,10,1
      [Events]
      Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
      Dialogue: 0,0:00:00.00,0:00:04.00,Default,,0,0,0,,Dialogue
      Dialogue: 1,0:00:00.00,0:00:04.00,Opening,,0,0,0,,{\kf200}KARAOKE
    """.trimIndent() + "\n"
    val doc = SubtitleParser.parse(script, "episode.ass")
    assertEquals(script, doc.previewScript())
    val lib = Ass()
    try {
      val track = lib.createTrack()
      try {
        track.readBuffer(doc.previewScript().toByteArray())
        val render = lib.createRender()
        try {
          render.setTrack(track)
          render.setStorageSize(640, 360)
          render.setFrameSize(640, 360)
          fun redPixels(time: Long): Int {
            val images = render.renderFrame(time, AssTexType.BITMAP_RGBA)!!.images!!
            assertTrue(images.any { it.y > 180 && it.bitmap != null })
            var red = 0
            for (part in images.filter { it.y < 180 }) {
              val bitmap = part.bitmap ?: continue
              val pixels = IntArray(bitmap.width * bitmap.height)
              bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
              red += pixels.count { android.graphics.Color.red(it) > android.graphics.Color.blue(it) }
            }
            return red
          }
          val early = redPixels(250L)
          val late = redPixels(1750L)
          assertTrue("Karaoke red pixels $early -> $late", late > early)
        } finally { render.release() }
      } finally { track.release() }
    } finally { lib.release() }
  }
}
