package com.subtitleedit.android.subtitle

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer

internal object VideoSubtitles {
  fun tracks(context: Context, uri: Uri, name: String): List<MkvSubtitleTrack> {
    context.contentResolver.openInputStream(uri)?.buffered()?.use { input ->
      input.mark(8)
      val matroska = input.read() == 0x1a && input.read() == 0x45 && input.read() == 0xdf && input.read() == 0xa3
      input.reset()
      if (matroska) return MkvSubtitleExtractor.extractTracks(input, name).filter { it.document.cues.isNotEmpty() }
    }
    // Android exposes MP4 timed text on supported extractors. Empty samples clear the previous cue.
    val extractor = MediaExtractor()
    try {
      extractor.setDataSource(context, uri, emptyMap())
      return (0 until extractor.trackCount).mapNotNull { i ->
        val format = extractor.getTrackFormat(i)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return@mapNotNull null
        if (mime != "text/3gpp" && mime != "application/x-quicktime-tx3g") return@mapNotNull null
        extractor.selectTrack(i)
        extractor.seekTo(0,MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        val cues = mutableListOf<SubtitleCue>()
        val data = ByteBuffer.allocate(65538)
        while (extractor.sampleTrackIndex == i) {
          val start = extractor.sampleTime / 1000
          data.clear()
          val n = extractor.readSampleData(data, 0)
          if (n < 0) break
          val length = if (n >= 2) data.getShort(0).toInt() and 65535 else 0
          val next = if (extractor.advance()) extractor.sampleTime / 1000
            else if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION)/1000 else -1L
          if (length in 1..(n-2) && next > start) {
            val bytes = data.array()
            val encoding = if (length >= 2 && (data.getShort(2).toInt() and 65535) in listOf(0xfffe,0xfeff)) Charsets.UTF_16 else Charsets.UTF_8
            val text = String(bytes,2,length,encoding).trim()
            if (text.isNotEmpty()) cues.add(SubtitleCue(SubtitleParser.nextId(),cues.size+1,start,next,text))
          }
          if (extractor.sampleTrackIndex < 0) break
        }
        extractor.unselectTrack(i)
        if (cues.isEmpty()) return@mapNotNull null
        val doc = SubtitleDocument("${name.substringBeforeLast('.')}.${i+1}.srt",SubtitleFormat.SRT,cues)
        MkvSubtitleTrack(i+1,mime,format.getString(MediaFormat.KEY_LANGUAGE),null,doc.format,doc)
      }
    } finally { extractor.release() }
  }
}
