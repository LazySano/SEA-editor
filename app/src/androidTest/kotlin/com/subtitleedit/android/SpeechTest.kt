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
  @Test fun videoWithDelayedSpeech() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    val file = File(context.cacheDir, "delayed.mp4")
    instrumentation.context.assets.open("speech.mp4").use { src -> file.outputStream().use { src.copyTo(it) } }
    val uri = Uri.fromFile(file)
    val track = speechTracks(context, uri).single()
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
