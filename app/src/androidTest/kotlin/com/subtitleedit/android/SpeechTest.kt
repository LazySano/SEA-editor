package com.subtitleedit.android

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.subtitleedit.android.ui.editor.*
import com.subtitleedit.android.subtitle.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SpeechTest {
  @Test fun japaneseSpeechWithVideoOffset() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    val file = File(context.cacheDir, "japanese.mp4")
    instrumentation.context.assets.open(file.name).use { src -> file.outputStream().use { src.copyTo(it) } }
    val uri = Uri.fromFile(file)
    val track = speechTracks(context, uri).single()
    val lines = runBlocking { SeaSpeech.transcribe(context, uri, track, "ja", 1000L, 30000L) {} }
    val report = lines.joinToString { "${it.startTimeMs}-${it.endTimeMs}: ${it.text}" }
    android.util.Log.i("SeaSpeechTest", report)
    val text = lines.joinToString("") { it.text }.replace(" ", "")
    val keywords = listOf("こんにちは", "今日", "天気", "明日", "友達", "東京")
    assertTrue(report, keywords.count { it in text } >= 3)
    assertTrue(report, lines.first().startTimeMs in 1800L..3400L)
    assertTrue(report, lines.all { it.durationMs > 0 })
  }

  @Test fun videoWithDelayedSpeech() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    val file = File(context.cacheDir, "delayed.mp4")
    instrumentation.context.assets.open("speech.mp4").use { src -> file.outputStream().use { src.copyTo(it) } }
    val uri = Uri.fromFile(file)
    val track = speechTracks(context, uri).single()
    var first = Long.MAX_VALUE
    var last = 0L
    runBlocking {
      decodeAudio(context, uri, 6000L, 30000L, track.index) { us, _, _ ->
        first = minOf(first, us)
        last = maxOf(last, us)
      }
    }
    assertTrue("Preview starts at $first", first in 6000000L..6050000L)
    assertTrue("Preview ends at $last", last in 13500000L..14500000L)
    val lines = runBlocking { SeaSpeech.transcribe(context, uri, track, "en") {} }
    val text = lines.joinToString(" ") { it.text }.lowercase()
    val report = lines.joinToString { "${it.startTimeMs}-${it.endTimeMs}: ${it.text}" }
    android.util.Log.i("SeaSpeechTest", report)
    assertTrue(report, "country" in text && "ask" in text)
    assertTrue(report, lines.first().startTimeMs in 2600L..4500L)
    assertTrue(report, lines.last().endTimeMs in 11500L..14500L)
    assertTrue(lines.all { it.durationMs > 0 })
    assertTrue(lines.zipWithNext().all { (a,b) -> a.endTimeMs <= b.startTimeMs })
    val srt = SubtitleSerializer.serialize(SubtitleDocument(cues = lines), SubtitleFormat.SRT)
    val reopened = SubtitleParser.parse(srt, "speech.srt").cues
    assertEquals(lines.map { it.startTimeMs to it.endTimeMs }, reopened.map { it.startTimeMs to it.endTimeMs })
  }
}
