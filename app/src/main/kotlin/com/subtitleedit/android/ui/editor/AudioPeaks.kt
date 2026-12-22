package com.subtitleedit.android.ui.editor

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

// Decode just the selection window. Never hold a whole episode or PCM track in memory.
internal suspend fun audioPeaks(context: Context, uri: Uri, startMs: Long, spanMs: Long): FloatArray {
  val peaks = FloatArray(480)
  decodeAudio(context, uri, startMs, spanMs) { timeUs, _, peak ->
    val bin = ((timeUs - startMs * 1000) * peaks.size / (spanMs * 1000)).toInt()
    peaks[bin] = max(peaks[bin], peak)
  }
  return peaks
}

internal suspend fun decodeAudio(
  context: Context, uri: Uri, startMs: Long, spanMs: Long, trackIndex: Int? = null,
  sample: (Long, Float, Float) -> Unit
) {
  val extractor = MediaExtractor()
  try {
    extractor.setDataSource(context, uri, emptyMap())
    val track = trackIndex ?: (0 until extractor.trackCount).first {
      extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
    }
    val format = extractor.getTrackFormat(track)
    extractor.selectTrack(track)
    val first = startMs * 1000L
    val span = spanMs * 1000L
    if (first > 0L) extractor.seekTo(first, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
    val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
    try {
      codec.configure(format, null, null, 0)
      codec.start()
      var ended = false
      val info = MediaCodec.BufferInfo()
      var inputDone = false
      var idle = 0
      var samples = 0L
      while (idle++ < 180) {
        currentCoroutineContext().ensureActive()
        if (!inputDone) {
          val index = codec.dequeueInputBuffer(5000)
          if (index >= 0) {
            val pts = extractor.sampleTime
            // AAC priming packets can have negative timestamps. Only a missing
            // track index signals extractor EOF. Feed preroll to the decoder.
            val count = if (extractor.sampleTrackIndex < 0 || pts >= first + span) -1
              else extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
            inputDone = count < 0
            codec.queueInputBuffer(index, 0, max(0, count), pts.coerceAtLeast(0),
              if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
            if (!inputDone) extractor.advance()
          }
        }
        val out = codec.dequeueOutputBuffer(info, 8000)
        if (out < 0) continue
        idle = 0
        try {
          if (info.size > 0) {
            val output = codec.outputFormat
            val channels = output.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val rate = output.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val encoding = if (output.containsKey(MediaFormat.KEY_PCM_ENCODING))
              output.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
            require(encoding == AudioFormat.ENCODING_PCM_16BIT || encoding == AudioFormat.ENCODING_PCM_FLOAT)
            val floating = encoding == AudioFormat.ENCODING_PCM_FLOAT
            val data = codec.getOutputBuffer(out)!!.order(ByteOrder.nativeOrder())
            val frames = data.remaining() / channels / (if (floating) 4 else 2)
            for (i in 0 until frames) {
              val t = info.presentationTimeUs - first + i * 1000000L / rate
              var peak = 0f
              var sum = 0f
              repeat(channels) {
                val value = if (floating) data.float else data.short / 32768f
                sum += value
                peak = max(peak, abs(value))
              }
              if (t in 0 until span) {
                sample(t + first, sum / channels, peak)
                samples++
              }
            }
          }
        } finally { codec.releaseOutputBuffer(out, false) }
        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) { ended = true; break }
      }
      check(samples > 0 && ended) { "Audio window samples=$samples, ended=$ended" }
    } finally { codec.release() }
  } finally { extractor.release() }
}

internal suspend fun syncFrames(context: Context, uri: Uri, leftMs: Long, spanMs: Long): List<Long> {
  val extractor = MediaExtractor()
  try {
    extractor.setDataSource(context, uri, emptyMap())
    val video = (0 until extractor.trackCount).first {
      extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
    }
    extractor.selectTrack(video)
    val result = mutableListOf<Long>()
    var next = leftMs * 1000
    while (result.size < 64) {
      currentCoroutineContext().ensureActive()
      extractor.seekTo(next, MediaExtractor.SEEK_TO_NEXT_SYNC)
      val pts = extractor.sampleTime
      if (pts < next || pts > (leftMs + spanMs) * 1000L) break
      if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) result.add(pts/1000)
      next = pts + 1000
    }
    return result
  } finally { extractor.release() }
}
