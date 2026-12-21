package com.subtitleedit.android.ui.editor

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.subtitle.SubtitleParser
import java.io.File
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

internal data class SpeechTrack(val index: Int, val language: String, val durationMs: Long)

internal fun speechTracks(context: Context, uri: Uri): List<SpeechTrack> {
  val extractor = MediaExtractor()
  try {
    extractor.setDataSource(context, uri, emptyMap())
    return (0 until extractor.trackCount).mapNotNull { i ->
      val f = extractor.getTrackFormat(i)
      if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") != true) return@mapNotNull null
      SpeechTrack(i, f.getString(MediaFormat.KEY_LANGUAGE).orEmpty(),
        if (f.containsKey(MediaFormat.KEY_DURATION)) f.getLong(MediaFormat.KEY_DURATION) / 1000 else 0L)
    }
  } finally { extractor.release() }
}

internal object SeaSpeech {
  private val gate = Mutex()
  private external fun open(file: String): Long
  private external fun close(handle: Long)
  private external fun decode(handle: Long, pcm: FloatArray, count: Int, language: String): ByteArray?

  suspend fun transcribe(context: Context, uri: Uri, track: SpeechTrack, language: String,
                         fromMs: Long = 0, spanMs: Long = Long.MAX_VALUE / 1000,
                         progress: (Long) -> Unit): List<SubtitleCue> = gate.withLock {
    System.loadLibrary("seaspeech")
    val model = File(context.noBackupFilesDir, "tiny-81871056.bin")
    if (!model.exists()) {
      val temp = File(model.path + ".part")
      context.assets.open("whisper-tiny.bin").use { src -> temp.outputStream().use { src.copyTo(it) } }
      check(temp.renameTo(model))
    }
    val job = currentCoroutineContext()
    job.ensureActive()
    val handle = open(model.path)
    check(handle != 0L)
    try {
      val cues = mutableListOf<SubtitleCue>()
      val pcm = FloatArray(16000 * 28)
      var base = 0L
      var size = 0
      var quiet = 0
      var voiced = 0
      fun flush() {
        job.ensureActive()
        if (voiced > 240 && size >= 1600) {
          val raw = checkNotNull(decode(handle, pcm, size, language)).decodeToString()
          job.ensureActive()
          for (line in raw.lineSequence()) {
            val parts = line.split('|', limit = 3)
            if (parts.size != 3) continue
            val text = parts[2].trim()
            val start = maxOf(base + parts[0].toLong(), cues.lastOrNull()?.endTimeMs ?: 0L)
            val end = minOf(base + parts[1].toLong(), base + size / 16)
            if (text.isNotBlank() && end > start) {
              cues.add(SubtitleCue(SubtitleParser.nextId(), cues.size + 1, start, end, text))
            }
          }
        }
        progress(base + size / 16 - fromMs)
        size = 0
        voiced = 0
        quiet = 0
      }
      fun append(value: Float, index: Long) {
        if (size == 0) base = index / 16
        pcm[size++] = value
        if (abs(value) > 0.008f) { quiet = 0; voiced++ } else quiet++
        if (size == pcm.size || (size >= 16000 * 12 && quiet >= 6400)) flush()
      }
      // Bin by actual media PTS, including initial offsets and discontinuities.
      var previous = -1L
      var sum = 0f
      var count = 0
      decodeAudio(context, uri, fromMs, spanMs, track.index) { us, mono, _ ->
        val index = us * 16 / 1000
        if (index >= previous) {
          if (index != previous) {
            if (previous >= 0) {
              append(sum / count, previous)
              if (index - previous > 16000) flush()
              else for (gap in previous + 1 until index) append(0f, gap)
            }
            previous = index
            count = 0
            sum = 0f
            if (index % 16000 == 0L) progress(index / 16 - fromMs)
          }
          sum += mono
          count++
        }
      }
      if (count > 0) append(sum / count, previous)
      flush()
      cues
    } finally { close(handle) }
  }
}
