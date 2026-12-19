package com.subtitleedit.android.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class SubtitleEngineTest {
  @Test
  fun parseAndSerializeSrtRoundTrip() {
    val srt = """
      1
      00:00:01,500 --> 00:00:04,000
      Hello world!

      2
      00:00:05,000 --> 00:00:07,250
      Line one
      Line two
    """.trimIndent()

    val doc = SubtitleParser.parse(srt, "movie.srt")
    assertEquals(SubtitleFormat.SRT, doc.format)
    assertEquals(2, doc.cues.size)
    assertEquals(1500L, doc.cues[0].startTimeMs)
    assertEquals(4000L, doc.cues[0].endTimeMs)
    assertEquals("Line one\nLine two", doc.cues[1].text)

    val out = SubtitleSerializer.serialize(doc)
    assertTrue(out.contains("00:00:01,500 --> 00:00:04,000"))
    assertTrue(out.contains("Line one\nLine two"))
  }

  @Test
  fun parseAndSerializeVtt() {
    val vtt = """
      WEBVTT

      00:01:02.300 --> 00:01:05.800
      WebVTT line
    """.trimIndent()

    val doc = SubtitleParser.parse(vtt, "captions.vtt")
    assertEquals(SubtitleFormat.VTT, doc.format)
    assertEquals(1, doc.cues.size)
    assertEquals(62_300L, doc.cues[0].startTimeMs)
    assertEquals(65_800L, doc.cues[0].endTimeMs)

    val out = SubtitleSerializer.serialize(doc)
    assertTrue(out.startsWith("WEBVTT"))
    assertTrue(out.contains("00:01:02.300 --> 00:01:05.800"))
  }

  @Test
  fun parseAndSerializeAss() {
    val ass = """
      [Script Info]
      Title: Test
      ScriptType: v4.00+

      [Events]
      Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
      Dialogue: 0,0:00:02.50,0:00:05.00,Default,,0,0,0,,First\NSecond
    """.trimIndent()

    val doc = SubtitleParser.parse(ass, "sub.ass")
    assertEquals(SubtitleFormat.ASS, doc.format)
    assertEquals(1, doc.cues.size)
    assertEquals(2500L, doc.cues[0].startTimeMs)
    assertEquals(5000L, doc.cues[0].endTimeMs)
    assertEquals("First\nSecond", doc.cues[0].text)

    val out = SubtitleSerializer.serialize(doc)
    assertTrue(out.contains("Dialogue: 0,0:00:02.50,0:00:05.00,Default,,0,0,0,,First\\NSecond"))
  }

  @Test
  fun shiftSplitMergeFixOverlapsAndReplace() {
    val sample = SubtitleOperations.sampleDocument()
    val shifted = SubtitleOperations.shiftTimings(sample.cues, 500L, fromIndex = 1)
    assertEquals(1000L, shifted[0].startTimeMs)
    assertEquals(5000L, shifted[1].startTimeMs)

    val split = SubtitleOperations.splitCue(sample.cues, sample.cues[1].id)
    assertEquals(sample.cues.size + 1, split.size)

    val merged = SubtitleOperations.mergeWithNext(split, split[1].id)
    assertEquals(sample.cues.size, merged.size)

    val overlapping = listOf(
      SubtitleCue(1L, 1, 1000L, 4000L, "A"),
      SubtitleCue(2L, 2, 3000L, 5000L, "B"),
    )
    val fixed = SubtitleOperations.fixOverlaps(overlapping, minGapMs = 50L)
    assertEquals(2950L, fixed[0].endTimeMs)

    val (replaced, count) = SubtitleOperations.replaceAll(sample.cues, "Subtitle", "Caption", matchCase = false)
    assertTrue(count >= 1)
    assertTrue(replaced[0].text.contains("Caption"))
  }

  @Test
  fun batchConvertToolsApplyOptions() {
    val raw = """
      1
      00:00:01,000 --> 00:00:03,000
      <i>[SIGHS]</i>  HELLO   WORLD  ...

      2
      00:00:03,100 --> 00:00:05,000
      {\an8}this is a very long subtitle line that should definitely be split into two balanced lines
    """.trimIndent()
    val doc = SubtitleParser.parse(raw, "test.srt")
    val converted = BatchConvertTools.applyOptions(
      document = doc,
      options = setOf(
        BatchConvertOption.REMOVE_FORMATTING_TAGS,
        BatchConvertOption.REMOVE_TEXT_FOR_HI,
        BatchConvertOption.FIX_COMMON_ERRORS,
        BatchConvertOption.REDO_CASING,
        BatchConvertOption.SPLIT_LONG_LINES,
        BatchConvertOption.BRIDGE_GAPS,
      ),
    )

    assertEquals(2, converted.cues.size)
    assertEquals("Hello world...", converted.cues[0].text)
    assertEquals(3100L, converted.cues[0].endTimeMs) // bridged 100ms gap
    assertTrue(converted.cues[1].text.contains("\n"))
  }

  @Test
  fun assStyleHeaderAndAdvancedBatchOptions() {
    val style = AssStyleConfig(
      fontName = "Roboto",
      fontSize = 64f,
      bold = true,
      alignment = 2,
      playResX = 1280,
      playResY = 720,
    )
    val header = style.toAssHeader()
    assertTrue(header.contains("PlayResX: 1280"))
    assertTrue(header.contains("PlayResY: 720"))
    assertTrue(header.contains("Style: Default,Roboto,64.0,"))

    val cues = listOf(
      SubtitleCue(1L, 1, 1000L, 1200L, "Same"),
      SubtitleCue(2L, 2, 1300L, 1500L, "Same"),
      SubtitleCue(3L, 3, 2000L, 15000L, "Line A\nLine B"),
    )
    val doc = SubtitleDocument("test.srt", SubtitleFormat.SRT, cues)
    val out = BatchConvertTools.applyOptions(
      document = doc,
      options = setOf(
        BatchConvertOption.MERGE_SAME_TEXT,
        BatchConvertOption.REMOVE_LINE_BREAKS,
        BatchConvertOption.APPLY_DURATION_LIMITS,
      ),
      params = BatchConvertParams(minDurationMs = 1000L, maxDurationMs = 5000L),
    )
    assertEquals(2, out.cues.size)
    assertEquals(2000L, out.cues[0].endTimeMs) // minDuration 1000ms applied to 1000..1500
    assertEquals("Line A Line B", out.cues[1].text)
    assertEquals(7000L, out.cues[1].endTimeMs) // maxDuration 5000ms applied to 2000..15000
  }

  @Test
  fun mkvMuxAndExtractRoundTrip() {
    val doc = SubtitleOperations.sampleDocument()
    val emptyMkvOut = ByteArrayOutputStream()
    // Build a minimal MKV by muxing onto an empty stream (MkvMuxer emits EBML+Segment+Tracks+Clusters)
    MkvMuxer.mux(
      inputMkv = ByteArray(0).inputStream(),
      outputStream = emptyMkvOut,
      subtitleDoc = doc,
      subtitleLanguage = "eng",
      subtitleTrackName = "Test Track",
    )
    val mkvBytes = emptyMkvOut.toByteArray()
    val tracks = MkvSubtitleExtractor.extractTracks(mkvBytes.inputStream(), "sample.mkv")
    assertEquals(1, tracks.size)
    assertEquals(doc.cues.size, tracks[0].document.cues.size)
    assertEquals(doc.cues[0].text, tracks[0].document.cues[0].text)
    assertEquals(doc.cues[0].startTimeMs, tracks[0].document.cues[0].startTimeMs)
  }

  @Test
  fun multiStyleAssRoundTrip() {
    val ass = """
      [Script Info]
      Title: MultiStyle
      PlayResX: 1920
      PlayResY: 1080

      [V4+ Styles]
      Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
      Style: Default,Arial,54,&H00FFFFFF,&H000000FF,&H00000000,&H64000000,0,0,0,0,100,100,0,0,1,2,1,2,20,20,30,1
      Style: Style 3,Adobe Arabic,80,&H00FFFFFF,&H0000FFFF,&H00000000,&H00000000,-1,0,0,0,100,100,0,0,1,2.0,0.0,2,15,15,30,1

      [Events]
      Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
      Dialogue: 0,0:00:01.00,0:00:03.00,Style 3,,0,0,0,,Styled line
    """.trimIndent()

    val doc = SubtitleParser.parse(ass, "multi.ass")
    assertEquals(2, doc.styles.size)
    assertEquals("Style 3", doc.styles[1].name)
    assertEquals("Adobe Arabic", doc.styles[1].fontName)
    assertEquals("Style 3", doc.cues[0].styleName)

    val out = SubtitleSerializer.serialize(doc)
    assertTrue(out.contains("Style: Style 3,Adobe Arabic,80"))
    assertTrue(out.contains("Dialogue: 0,0:00:01.00,0:00:03.00,Style 3,,0,0,0,,Styled line"))
  }

  @Test
  fun assTagParserStripsTagsAndAppliesOverrides() {
    val parsed = AssTagParser.parse("""{\an8\b1\i1\c&H0000FF&}Top Red Bold Italic""")
    assertEquals("Top Red Bold Italic", parsed.displayText)
    assertEquals(8, parsed.alignmentOverride)
    assertEquals(true, parsed.boldOverride)
    assertEquals(true, parsed.italicOverride)
    assertEquals(0xFFFF0000.toInt(), parsed.primaryColorOverride)

    val posParsed = AssTagParser.parse("""{\pos(960,120)}Sign Text\NLine 2""")
    assertEquals("Sign Text\nLine 2", posParsed.displayText)
    assertEquals(960f to 120f, posParsed.posOverride)
  }

  @Test
  fun autosaveFileNameUsesSecondarySuffix() {
    assertEquals("sample_autosave.ass", AutosaveManager.autosaveFileName("sample.ass", SubtitleFormat.ASS))
    assertEquals("sample_autosave.ass", AutosaveManager.autosaveFileName("sample_autosave.ass", SubtitleFormat.ASS))
    assertEquals("movie_autosave.srt", AutosaveManager.autosaveFileName("movie.srt", SubtitleFormat.SRT))
  }

  @Test
  fun mkvMuxWithPlansCanRemoveAndReorderTracks() {
    val firstDoc = SubtitleOperations.sampleDocument()
    val firstMkv = ByteArrayOutputStream()
    MkvMuxer.mux(ByteArray(0).inputStream(), firstMkv, firstDoc, "eng", "English")

    val existing = MkvMuxer.inspectTracks(firstMkv.toByteArray().inputStream())
    assertEquals(1, existing.size)
    assertEquals("eng", existing[0].language)

    val secondDoc = SubtitleDocument(
      fileName = "ara.ass",
      format = SubtitleFormat.ASS,
      cues = listOf(SubtitleCue(100L, 1, 500L, 2500L, "مرحبا")),
    )
    val plans = listOf(
      MkvTrackPlan(existingTrack = existing[0], language = "eng", name = "English", isDefault = false, isForced = false, keep = false),
      MkvTrackPlan(newSubtitleDoc = secondDoc, language = "ara", name = "Arabic", isDefault = true, isForced = false, keep = true),
    )
    val remuxed = ByteArrayOutputStream()
    MkvMuxer.muxWithPlans(firstMkv.toByteArray().inputStream(), remuxed, plans)

    val finalTracks = MkvMuxer.inspectTracks(remuxed.toByteArray().inputStream())
    assertEquals(1, finalTracks.size)
    assertEquals("ara", finalTracks[0].language)
    assertEquals("Arabic", finalTracks[0].name)
    assertTrue(finalTracks[0].isDefault)

    val extracted = MkvSubtitleExtractor.extractTracks(remuxed.toByteArray().inputStream(), "out.mkv")
    assertEquals(1, extracted.size)
    assertEquals("مرحبا", extracted[0].document.cues[0].text)
  }
}
