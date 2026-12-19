package com.subtitleedit.android.subtitle

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.util.zip.Inflater

data class MkvSubtitleTrack(
  val trackNumber: Int,
  val codecId: String,
  val language: String?,
  val name: String?,
  val format: SubtitleFormat,
  val document: SubtitleDocument,
)

object MkvSubtitleExtractor {
  private const val ID_EBML = 0x1A45DFA3L
  private const val ID_SEGMENT = 0x18538067L
  private const val ID_INFO = 0x1549A966L
  private const val ID_TIMECODE_SCALE = 0x2AD7B1L
  private const val ID_TRACKS = 0x1654AE6BL
  private const val ID_TRACK_ENTRY = 0xAEL
  private const val ID_TRACK_NUMBER = 0xD7L
  private const val ID_TRACK_TYPE = 0x83L
  private const val ID_CODEC_ID = 0x86L
  private const val ID_CODEC_PRIVATE = 0x63A2L
  private const val ID_LANGUAGE = 0x22B59CL
  private const val ID_NAME = 0x536EL
  private const val ID_CONTENT_ENCODINGS = 0x6D80L
  private const val ID_CONTENT_ENCODING = 0x6240L
  private const val ID_CONTENT_COMPRESSION = 0x5034L
  private const val ID_CONTENT_COMP_ALGO = 0x4254L
  private const val ID_CONTENT_COMP_SETTINGS = 0x4255L
  private const val ID_CLUSTER = 0x1F43B675L
  private const val ID_CLUSTER_TIMECODE = 0xE7L
  private const val ID_BLOCK_GROUP = 0xA0L
  private const val ID_BLOCK = 0xA1L
  private const val ID_SIMPLE_BLOCK = 0xA3L
  private const val ID_BLOCK_DURATION = 0x9BL

  private const val TRACK_TYPE_SUBTITLE = 17L

  private class TrackBuilder {
    var trackNumber: Int = -1
    var trackType: Long = -1L
    var codecId: String = ""
    var codecPrivate: ByteArray? = null
    var language: String? = null
    var name: String? = null
    var compAlgo: Long? = null
    var compSettings: ByteArray? = null
  }

  private data class RawCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val fields: Map<String, String>,
  )

  fun extractTracks(inputStream: InputStream, sourceFileName: String): List<MkvSubtitleTrack> {
    val stream = BufferedInputStream(inputStream, 64 * 1024)
    var timecodeScaleNs = 1_000_000L
    val fonts = mutableMapOf<String, ByteArray>()
    val tracks = mutableMapOf<Int, TrackBuilder>()
    val cuesByTrack = mutableMapOf<Int, MutableList<RawCue>>()

    while (true) {
      val id = readElementIdOrEof(stream) ?: break
      val size = readDataSize(stream)
      when (id) {
        ID_EBML -> skipElement(stream, size)
        ID_SEGMENT -> {
          val segEnd = if (size < 0) Long.MAX_VALUE else size
          parseSegment(stream, segEnd, tracks, cuesByTrack, fonts) { scale ->
            timecodeScaleNs = scale
          }
          break
        }
        else -> skipElement(stream, size)
      }
    }

    val baseName = sourceFileName.substringBeforeLast('.')
    return tracks.values
      .sortedBy { it.trackNumber }
      .mapNotNull { tb ->
        val fmt = codecToFormat(tb.codecId) ?: return@mapNotNull null
        val rawCues = cuesByTrack[tb.trackNumber].orEmpty().sortedBy { it.startMs }
        val subtitleCues = rawCues.mapIndexed { idx, rc ->
          SubtitleCue(
            id = SubtitleParser.nextId(),
            index = idx + 1,
            startTimeMs = rc.startMs,
            endTimeMs = rc.endMs,
            text = rc.text,
            styleName = rc.fields["style"].orEmpty().ifBlank { "Default" },
            assFields = rc.fields - "style",
          )
        }
        val assHeader = if (fmt == SubtitleFormat.ASS) {
          tb.codecPrivate?.toString(Charsets.UTF_8)?.let { header ->
            if (header.contains("[Events]", ignoreCase = true)) header
            else "$header\n[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text"
          }
        } else {
          null
        }
        val outFileName = "$baseName.track${tb.trackNumber}.${fmt.extension}"
        MkvSubtitleTrack(
          trackNumber = tb.trackNumber,
          codecId = tb.codecId,
          language = tb.language,
          name = tb.name,
          format = fmt,
          document = SubtitleDocument(
            fileName = outFileName,
            format = fmt,
            cues = subtitleCues,
            assHeader = assHeader,
            styles = assHeader?.let { AssStyleConfig.parseFromAssHeader(it) } ?: listOf(AssStyleConfig()),
            embeddedFonts = if (fmt == SubtitleFormat.ASS) fonts else emptyMap(),
          ),
        )
      }
  }

  private fun parseSegment(
    stream: InputStream,
    segmentSize: Long,
    tracks: MutableMap<Int, TrackBuilder>,
    cuesByTrack: MutableMap<Int, MutableList<RawCue>>,
    fonts: MutableMap<String, ByteArray>,
    onTimecodeScale: (Long) -> Unit,
  ) {
    var timecodeScaleNs = 1_000_000L
    var bytesRead = 0L
    while (bytesRead < segmentSize) {
      val idPos = readElementIdWithCount(stream) ?: break
      val (id, idBytes) = idPos
      val (size, sizeBytes) = readDataSizeWithCount(stream)
      bytesRead += idBytes + sizeBytes
      when (id) {
        ID_INFO -> {
          if (size >= 0) {
            timecodeScaleNs = parseInfo(stream, size)
            onTimecodeScale(timecodeScaleNs)
            bytesRead += size
          }
        }
        ID_TRACKS -> {
          if (size >= 0) {
            parseTracks(stream, size, tracks)
            bytesRead += size
          }
        }
        0x1941A469L -> {
          if (size < 0) break
          readAttachments(stream, size, fonts)
          bytesRead += size
        }
        ID_CLUSTER -> {
          parseCluster(stream, size, timecodeScaleNs, tracks, cuesByTrack)
          if (size >= 0) bytesRead += size else break
        }
        else -> {
          if (size < 0) break
          skipElement(stream, size)
          bytesRead += size
        }
      }
    }
  }

  private fun parseInfo(stream: InputStream, size: Long): Long {
    var scale = 1_000_000L
    var read = 0L
    while (read < size) {
      val (id, idBytes) = readElementIdWithCount(stream) ?: break
      val (elSize, sizeBytes) = readDataSizeWithCount(stream)
      read += idBytes + sizeBytes
      if (elSize < 0) break
      if (id == ID_TIMECODE_SCALE) {
        scale = readUInt(stream, elSize.toInt())
      } else {
        skipElement(stream, elSize)
      }
      read += elSize
    }
    return scale
  }

  private fun parseTracks(
    stream: InputStream,
    size: Long,
    tracks: MutableMap<Int, TrackBuilder>,
  ) {
    var read = 0L
    while (read < size) {
      val (id, idBytes) = readElementIdWithCount(stream) ?: break
      val (elSize, sizeBytes) = readDataSizeWithCount(stream)
      read += idBytes + sizeBytes
      if (elSize < 0) break
      if (id == ID_TRACK_ENTRY) {
        val tb = parseTrackEntry(stream, elSize)
        if (tb.trackType == TRACK_TYPE_SUBTITLE && tb.trackNumber > 0 && codecToFormat(tb.codecId) != null) {
          tracks[tb.trackNumber] = tb
        }
      } else {
        skipElement(stream, elSize)
      }
      read += elSize
    }
  }

  private fun parseTrackEntry(stream: InputStream, size: Long): TrackBuilder {
    val tb = TrackBuilder()
    var read = 0L
    while (read < size) {
      val (id, idBytes) = readElementIdWithCount(stream) ?: break
      val (elSize, sizeBytes) = readDataSizeWithCount(stream)
      read += idBytes + sizeBytes
      if (elSize < 0) break
      when (id) {
        ID_TRACK_NUMBER -> tb.trackNumber = readUInt(stream, elSize.toInt()).toInt()
        ID_TRACK_TYPE -> tb.trackType = readUInt(stream, elSize.toInt())
        ID_CODEC_ID -> tb.codecId = readBytes(stream, elSize.toInt()).toString(Charsets.US_ASCII).trim('\u0000')
        ID_CODEC_PRIVATE -> tb.codecPrivate = readBytes(stream, elSize.toInt())
        ID_LANGUAGE -> tb.language = readBytes(stream, elSize.toInt()).toString(Charsets.US_ASCII).trim('\u0000')
        ID_NAME -> tb.name = readBytes(stream, elSize.toInt()).toString(Charsets.UTF_8).trim('\u0000')
        ID_CONTENT_ENCODINGS -> parseContentEncodings(stream, elSize, tb)
        else -> skipElement(stream, elSize)
      }
      read += elSize
    }
    return tb
  }

  private fun parseContentEncodings(stream: InputStream, size: Long, tb: TrackBuilder) {
    var read = 0L
    while (read < size) {
      val (id, idBytes) = readElementIdWithCount(stream) ?: break
      val (elSize, sizeBytes) = readDataSizeWithCount(stream)
      read += idBytes + sizeBytes
      if (elSize < 0) break
      when (id) {
        ID_CONTENT_ENCODING, ID_CONTENT_COMPRESSION -> parseContentEncodings(stream, elSize, tb)
        ID_CONTENT_COMP_ALGO -> tb.compAlgo = readUInt(stream, elSize.toInt())
        ID_CONTENT_COMP_SETTINGS -> tb.compSettings = readBytes(stream, elSize.toInt())
        else -> skipElement(stream, elSize)
      }
      read += elSize
    }
  }

  private fun parseCluster(
    stream: InputStream,
    size: Long,
    timecodeScaleNs: Long,
    tracks: Map<Int, TrackBuilder>,
    cuesByTrack: MutableMap<Int, MutableList<RawCue>>,
  ) {
    var clusterTimecode = 0L
    var read = 0L
    val limit = if (size < 0) Long.MAX_VALUE else size
    while (read < limit) {
      val idPair = readElementIdWithCount(stream) ?: break
      val (id, idBytes) = idPair
      // If unknown cluster size and we hit next cluster or top-level element, stop?
      // Standard MKV clusters have known sizes; if unknown, EOF terminates.
      val (elSize, sizeBytes) = readDataSizeWithCount(stream)
      read += idBytes + sizeBytes
      if (elSize < 0) break
      when (id) {
        ID_CLUSTER_TIMECODE -> clusterTimecode = readUInt(stream, elSize.toInt())
        ID_SIMPLE_BLOCK -> {
          parseBlock(stream, elSize, clusterTimecode, timecodeScaleNs, tracks)?.let { (trackNum, cue) ->
            cuesByTrack.getOrPut(trackNum) { mutableListOf() }.add(cue)
          }
        }
        ID_BLOCK_GROUP -> parseBlockGroup(stream, elSize, clusterTimecode, timecodeScaleNs, tracks, cuesByTrack)
        else -> skipElement(stream, elSize)
      }
      read += elSize
    }
  }

  private fun parseBlockGroup(
    stream: InputStream,
    size: Long,
    clusterTimecode: Long,
    timecodeScaleNs: Long,
    tracks: Map<Int, TrackBuilder>,
    cuesByTrack: MutableMap<Int, MutableList<RawCue>>,
  ) {
    var blockTrackNum = -1
    var blockCue: RawCue? = null
    var durationUnits: Long? = null
    var read = 0L
    while (read < size) {
      val (id, idBytes) = readElementIdWithCount(stream) ?: break
      val (elSize, sizeBytes) = readDataSizeWithCount(stream)
      read += idBytes + sizeBytes
      if (elSize < 0) break
      when (id) {
        ID_BLOCK -> {
          val parsed = parseBlock(stream, elSize, clusterTimecode, timecodeScaleNs, tracks)
          if (parsed != null) {
            blockTrackNum = parsed.first
            blockCue = parsed.second
          }
        }
        ID_BLOCK_DURATION -> durationUnits = readUInt(stream, elSize.toInt())
        else -> skipElement(stream, elSize)
      }
      read += elSize
    }
    if (blockTrackNum > 0 && blockCue != null) {
      val finalCue = if (durationUnits != null) {
        val durMs = (durationUnits * timecodeScaleNs) / 1_000_000L
        blockCue.copy(endMs = (blockCue.startMs + durMs).coerceAtLeast(blockCue.startMs + 100L))
      } else {
        blockCue
      }
      cuesByTrack.getOrPut(blockTrackNum) { mutableListOf() }.add(finalCue)
    }
  }

  private fun parseBlock(
    stream: InputStream,
    size: Long,
    clusterTimecode: Long,
    timecodeScaleNs: Long,
    tracks: Map<Int, TrackBuilder>,
  ): Pair<Int, RawCue>? {
    if (size < 4) {
      skipElement(stream, size)
      return null
    }
    val (trackNumLong, trackVintBytes) = readDataSizeWithCount(stream)
    val trackNum = trackNumLong.toInt()
    val tb = tracks[trackNum]
    val remaining = size - trackVintBytes
    if (tb == null) {
      // Video/audio block: skip payload without allocating!
      skipElement(stream, remaining)
      return null
    }

    val relHi = readByteOrThrow(stream)
    val relLo = readByteOrThrow(stream)
    val relTime = ((relHi shl 8) or relLo).toShort().toLong()
    readByteOrThrow(stream) // flags

    val payloadLen = (remaining - 3).toInt().coerceAtLeast(0)
    var payload = readBytes(stream, payloadLen)
    if (tb.compAlgo == 0L) {
      payload = decompressZlib(payload)
    } else if (tb.compAlgo == 3L && tb.compSettings != null) {
      payload = tb.compSettings!! + payload
    }

    val rawText = payload.toString(Charsets.UTF_8).trimEnd('\u0000')
    val (cleanText, fields) = if (codecToFormat(tb.codecId) == SubtitleFormat.ASS) AssBlock.decode(rawText)
      else rawText.replace("\r\n", "\n").replace("\r", "\n").trimEnd() to emptyMap<String, String>()
    val startMs = (((clusterTimecode + relTime) * timecodeScaleNs) / 1_000_000L).coerceAtLeast(0L)
    return trackNum to RawCue(startMs = startMs, endMs = startMs + 2000L, text = cleanText, fields = fields)
  }

  private fun readAttachments(stream: InputStream, size: Long, fonts: MutableMap<String, ByteArray>) {
    var budget = 24 * 1024 * 1024 - fonts.values.sumOf { it.size }
    fun children(length: Long, visit: (Long, Long) -> Unit) {
      var left = length
      while (left > 0) {
        val (id, a) = readElementIdWithCount(stream) ?: throw EOFException()
        val (n, b) = readDataSizeWithCount(stream)
        left -= a + b
        require(n in 0..left)
        visit(id, n)
        left -= n
      }
    }
    children(size) { id, len ->
      if (id != 0x61A7L || budget <= 0) skipElement(stream, len)
      else {
        var name = ""
        var data: ByteArray? = null
        children(len) { field, n ->
          when {
            field == 0x466EL && n in 1..1024 -> name = readBytes(stream, n.toInt())
              .toString(Charsets.UTF_8).trimEnd('\u0000').substringAfterLast('/').substringAfterLast('\\')
            field == 0x465CL && n in 1..minOf(budget, 12 * 1024 * 1024) -> data = readBytes(stream, n.toInt())
            else -> skipElement(stream, n)
          }
        }
        val font = data
        if (font != null && name.substringAfterLast('.').lowercase() in setOf("ttf", "otf", "ttc")) {
          fonts[name] = font
          budget -= font.size
        }
      }
    }
  }
  private fun codecToFormat(codecId: String): SubtitleFormat? {
    return when (codecId.uppercase()) {
      "S_TEXT/UTF8" -> SubtitleFormat.SRT
      "S_TEXT/ASS", "S_TEXT/SSA" -> SubtitleFormat.ASS
      "S_TEXT/WEBVTT" -> SubtitleFormat.VTT
      else -> null
    }
  }

  private fun decompressZlib(data: ByteArray): ByteArray {
    val inflater = Inflater()
    return try {
      inflater.setInput(data)
      val out = ByteArrayOutputStream(data.size * 2)
      val buf = ByteArray(1024)
      while (!inflater.finished()) {
        val count = inflater.inflate(buf)
        if (count == 0) break
        if (out.size() + count > 16 * 1024 * 1024) return data
        out.write(buf, 0, count)
      }
      out.toByteArray()
    } catch (_: java.util.zip.DataFormatException) {
      data
    } finally {
      inflater.end()
    }
  }

  private fun readElementIdOrEof(stream: InputStream): Long? {
    val first = stream.read()
    if (first == -1) return null
    val len = vintLength(first)
    var value = first.toLong()
    for (i in 1 until len) {
      value = (value shl 8) or readByteOrThrow(stream).toLong()
    }
    return value
  }

  private fun readElementIdWithCount(stream: InputStream): Pair<Long, Int>? {
    val first = stream.read()
    if (first == -1) return null
    val len = vintLength(first)
    var value = first.toLong()
    for (i in 1 until len) {
      value = (value shl 8) or readByteOrThrow(stream).toLong()
    }
    return value to len
  }

  private fun readDataSize(stream: InputStream): Long = readDataSizeWithCount(stream).first

  private fun readDataSizeWithCount(stream: InputStream): Pair<Long, Int> {
    val first = readByteOrThrow(stream)
    val len = vintLength(first)
    val mask = (1 shl (8 - len)) - 1
    var value = (first and mask).toLong()
    for (i in 1 until len) {
      value = (value shl 8) or readByteOrThrow(stream).toLong()
    }
    val allOnes = (1L shl (7 * len)) - 1L
    return (if (value == allOnes) -1L else value) to len
  }

  private fun vintLength(firstByte: Int): Int {
    var mask = 0x80
    for (len in 1..8) {
      if ((firstByte and mask) != 0) return len
      mask = mask ushr 1
    }
    return 1
  }

  private fun readUInt(stream: InputStream, len: Int): Long {
    var value = 0L
    for (i in 0 until len) {
      value = (value shl 8) or readByteOrThrow(stream).toLong()
    }
    return value
  }

  private fun readBytes(stream: InputStream, len: Int): ByteArray {
    require(len in 0..(16 * 1024 * 1024)) { "Oversized MKV element" }
    val buf = ByteArray(len)
    var off = 0
    while (off < len) {
      val n = stream.read(buf, off, len - off)
      if (n <= 0) throw EOFException("Unexpected EOF")
      off += n
    }
    return buf
  }

  private fun readByteOrThrow(stream: InputStream): Int {
    val b = stream.read()
    if (b == -1) throw EOFException("Unexpected EOF")
    return b
  }

  private fun skipElement(stream: InputStream, count: Long) {
    var remaining = count
    while (remaining > 0) {
      val skipped = stream.skip(remaining)
      if (skipped > 0) {
        remaining -= skipped
      } else {
        if (stream.read() == -1) break
        remaining--
      }
    }
  }
}
