package com.subtitleedit.android.subtitle

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32

data class MkvExistingTrack(
  val trackNumber: Int,
  val trackType: Long,
  val codecId: String,
  val language: String,
  val name: String,
  val isDefault: Boolean,
  val isForced: Boolean,
  val rawEntryBytes: ByteArray,
) {
  val isSubtitle: Boolean get() = trackType == 17L
  val typeLabel: String
    get() = when (trackType) {
      1L -> "Video"
      2L -> "Audio"
      17L -> "Subtitle"
      else -> "Other"
    }
}

data class MkvTrackPlan(
  val existingTrack: MkvExistingTrack? = null,
  val newSubtitleDoc: SubtitleDocument? = null,
  val language: String,
  val name: String,
  val isDefault: Boolean,
  val isForced: Boolean,
  val keep: Boolean = true,
) {
  val isNewSubtitle: Boolean get() = newSubtitleDoc != null
  val isAudio: Boolean get() = existingTrack?.trackType == 2L
  val isSubtitle: Boolean get() = isNewSubtitle || (existingTrack?.isSubtitle == true)
}

object MkvMuxer {
  private const val ID_EBML = 0x1A45DFA3L
  private const val ID_SEGMENT = 0x18538067L
  private const val ID_SEEK_HEAD = 0x114D9B74L
  private const val ID_INFO = 0x1549A966L
  private const val ID_TIMECODE_SCALE = 0x2AD7B1L
  private const val ID_TRACKS = 0x1654AE6BL
  private const val ID_TRACK_ENTRY = 0xAEL
  private const val ID_TRACK_NUMBER = 0xD7L
  private const val ID_TRACK_UID = 0x73C5L
  private const val ID_TRACK_TYPE = 0x83L
  private const val ID_FLAG_DEFAULT = 0x88L
  private const val ID_FLAG_FORCED = 0x55AAL
  private const val ID_CODEC_ID = 0x86L
  private const val ID_CODEC_PRIVATE = 0x63A2L
  private const val ID_LANGUAGE = 0x22B59CL
  private const val ID_NAME = 0x536EL
  private const val ID_ATTACHMENTS = 0x1941A469L
  private const val ID_ATTACHED_FILE = 0x61A7L
  private const val ID_FILE_NAME = 0x466EL
  private const val ID_FILE_MIME_TYPE = 0x4660L
  private const val ID_FILE_DATA = 0x465CL
  private const val ID_FILE_UID = 0x46AEL
  private const val ID_CUES = 0x1C53BB6BL
  private const val ID_CLUSTER = 0x1F43B675L
  private const val ID_CLUSTER_TIMECODE = 0xE7L
  private const val ID_BLOCK_GROUP = 0xA0L
  private const val ID_BLOCK = 0xA1L
  private const val ID_SIMPLE_BLOCK = 0xA3L
  private const val ID_BLOCK_DURATION = 0x9BL

  fun inspectTracks(inputMkv: InputStream): List<MkvExistingTrack> {
    val inStream = BufferedInputStream(inputMkv, 64 * 1024)
    while (true) {
      val id = readElementIdOrEof(inStream) ?: break
      val size = readDataSize(inStream)
      when (id) {
        ID_EBML -> if (size >= 0) skipElement(inStream, size)
        ID_SEGMENT -> {
          while (true) {
            val childId = readElementIdOrEof(inStream) ?: break
            val childSize = readDataSize(inStream)
            when (childId) {
              ID_TRACKS -> {
                val raw = readBytes(inStream, childSize.toInt())
                return parseExistingTracks(raw)
              }
              ID_CLUSTER -> return emptyList()
              else -> if (childSize >= 0) skipElement(inStream, childSize) else return emptyList()
            }
          }
        }
        else -> if (size >= 0) skipElement(inStream, size)
      }
    }
    return emptyList()
  }

  fun mux(
    inputMkv: InputStream,
    outputStream: OutputStream,
    subtitleDoc: SubtitleDocument,
    subtitleLanguage: String = "eng",
    subtitleTrackName: String = "Subtitles",
    fontFiles: List<File> = emptyList(),
  ) {
    val inBytes = inputMkv.readBytes()
    val existing = inspectTracks(inBytes.inputStream())
    val plans = existing.map {
      MkvTrackPlan(
        existingTrack = it,
        language = it.language,
        name = it.name,
        isDefault = it.isDefault,
        isForced = it.isForced,
        keep = true,
      )
    } + MkvTrackPlan(
      newSubtitleDoc = subtitleDoc,
      language = subtitleLanguage,
      name = subtitleTrackName,
      isDefault = true,
      isForced = false,
      keep = true,
    )
    muxWithPlans(inBytes.inputStream(), outputStream, plans, fontFiles)
  }

  fun muxWithPlans(
    inputMkv: InputStream,
    outputStream: OutputStream,
    trackPlans: List<MkvTrackPlan>,
    fontFiles: List<File> = emptyList(),
  ) {
    val inStream = BufferedInputStream(inputMkv, 64 * 1024)
    val out = BufferedOutputStream(outputStream, 64 * 1024)

    var ebmlHeaderBytes: ByteArray? = null
    var infoBytes: ByteArray? = null
    var maxTrackNum = 0
    var timecodeScaleNs = 1_000_000L

    var firstClusterId: Long? = null
    var firstClusterSize: Long = 0L

    while (true) {
      val id = readElementIdOrEof(inStream) ?: break
      val size = readDataSize(inStream)
      when (id) {
        ID_EBML -> ebmlHeaderBytes = readBytes(inStream, size.toInt())
        ID_SEGMENT -> {
          while (true) {
            val segChildId = readElementIdOrEof(inStream) ?: break
            val segChildSize = readDataSize(inStream)
            when (segChildId) {
              ID_SEEK_HEAD, ID_CUES, ID_ATTACHMENTS -> {
                if (segChildSize >= 0) skipElement(inStream, segChildSize)
              }
              ID_INFO -> {
                val raw = readBytes(inStream, segChildSize.toInt())
                infoBytes = raw
                timecodeScaleNs = extractTimecodeScale(raw)
              }
              ID_TRACKS -> {
                val raw = readBytes(inStream, segChildSize.toInt())
                maxTrackNum = findMaxTrackNumber(raw)
              }
              ID_CLUSTER -> {
                firstClusterId = segChildId
                firstClusterSize = segChildSize
                break
              }
              else -> if (segChildSize >= 0) skipElement(inStream, segChildSize)
            }
          }
          break
        }
        else -> if (size >= 0) skipElement(inStream, size)
      }
    }

    val keptPlans = trackPlans.filter { it.keep }
    val droppedTrackNumbers = trackPlans
      .filter { !it.keep && it.existingTrack != null }
      .map { it.existingTrack!!.trackNumber }
      .toSet()

    val newSubPlan = keptPlans.firstOrNull { it.isNewSubtitle }
    val newSubTrackNum = (maxTrackNum + 1).coerceAtLeast(1)

    if (ebmlHeaderBytes != null) {
      writeElement(out, ID_EBML, ebmlHeaderBytes)
    } else {
      writeElement(out, ID_EBML, defaultEbmlHeader())
    }

    out.write(encodeElementId(ID_SEGMENT))
    out.write(byteArrayOf(0x01, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))

    if (infoBytes != null) {
      writeElement(out, ID_INFO, infoBytes)
    } else {
      writeElement(out, ID_INFO, ebmlUIntElement(ID_TIMECODE_SCALE, timecodeScaleNs))
    }

    val tracksPayload = ByteArrayOutputStream()
    for (plan in keptPlans) {
      if (plan.existingTrack != null) {
        tracksPayload.write(
          rebuildTrackEntryWithFlags(
            rawEntry = plan.existingTrack.rawEntryBytes,
            language = plan.language,
            name = plan.name,
            isDefault = plan.isDefault,
            isForced = plan.isForced,
          ),
        )
      } else if (plan.newSubtitleDoc != null) {
        tracksPayload.write(
          buildSubtitleTrackEntry(
            trackNumber = newSubTrackNum,
            doc = plan.newSubtitleDoc,
            language = plan.language,
            name = plan.name,
            isDefault = plan.isDefault,
            isForced = plan.isForced,
          ),
        )
      }
    }
    writeElement(out, ID_TRACKS, tracksPayload.toByteArray())

    if (fontFiles.isNotEmpty()) {
      val attachmentsPayload = buildAttachmentsPayload(fontFiles)
      if (attachmentsPayload.isNotEmpty()) {
        writeElement(out, ID_ATTACHMENTS, attachmentsPayload)
      }
    }

    val sortedCues = newSubPlan?.newSubtitleDoc?.cues?.sortedBy { it.startTimeMs }.orEmpty()
    var cueCursor = 0
    val isAss = newSubPlan?.newSubtitleDoc?.format == SubtitleFormat.ASS

    var curClusterId = firstClusterId
    var curClusterSize = firstClusterSize

    while (curClusterId == ID_CLUSTER) {
      val rawClusterPayload = if (curClusterSize >= 0) {
        readBytes(inStream, curClusterSize.toInt())
      } else {
        inStream.readBytes()
      }
      val filteredClusterPayload = if (droppedTrackNumbers.isEmpty()) {
        rawClusterPayload
      } else {
        filterClusterBlocks(rawClusterPayload, droppedTrackNumbers)
      }

      val clusterTimecode = extractClusterTimecode(filteredClusterPayload)
      val clusterTimeMs = (clusterTimecode * timecodeScaleNs) / 1_000_000L

      val extraBlocks = ByteArrayOutputStream()
      while (cueCursor < sortedCues.size && sortedCues[cueCursor].startTimeMs <= clusterTimeMs + 10_000L) {
        val cue = sortedCues[cueCursor]
        val relTimeTicks = ((cue.startTimeMs * 1_000_000L) / timecodeScaleNs - clusterTimecode)
          .coerceIn(-32768L, 32767L)
        val durationTicks = ((cue.durationMs * 1_000_000L) / timecodeScaleNs).coerceAtLeast(1L)
        extraBlocks.write(
          buildSubtitleBlockGroup(
            trackNumber = newSubTrackNum,
            relTimeTicks = relTimeTicks.toInt(),
            durationTicks = durationTicks,
            cue = cue,
            isAss = isAss,
          ),
        )
        cueCursor++
      }

      writeElement(out, ID_CLUSTER, filteredClusterPayload + extraBlocks.toByteArray())

      curClusterId = null
      while (true) {
        val nextId = readElementIdOrEof(inStream) ?: break
        val nextSize = readDataSize(inStream)
        if (nextId == ID_CLUSTER) {
          curClusterId = nextId
          curClusterSize = nextSize
          break
        } else if (nextSize >= 0) {
          skipElement(inStream, nextSize)
        } else {
          break
        }
      }
    }

    if (cueCursor < sortedCues.size) {
      val baseMs = sortedCues[cueCursor].startTimeMs
      val baseTicks = (baseMs * 1_000_000L) / timecodeScaleNs
      val clusterOut = ByteArrayOutputStream()
      clusterOut.write(ebmlUIntElement(ID_CLUSTER_TIMECODE, baseTicks))
      while (cueCursor < sortedCues.size) {
        val cue = sortedCues[cueCursor]
        val relTicks = ((cue.startTimeMs * 1_000_000L) / timecodeScaleNs - baseTicks).coerceIn(-32768L, 32767L)
        val durTicks = ((cue.durationMs * 1_000_000L) / timecodeScaleNs).coerceAtLeast(1L)
        clusterOut.write(buildSubtitleBlockGroup(newSubTrackNum, relTicks.toInt(), durTicks, cue, isAss))
        cueCursor++
      }
      writeElement(out, ID_CLUSTER, clusterOut.toByteArray())
    }

    out.flush()
  }

  private fun parseExistingTracks(tracksPayload: ByteArray): List<MkvExistingTrack> {
    val result = mutableListOf<MkvExistingTrack>()
    val s = tracksPayload.inputStream()
    while (true) {
      val id = readElementIdOrEof(s) ?: break
      val size = readDataSize(s)
      if (id == ID_TRACK_ENTRY && size > 0) {
        val rawEntry = readBytes(s, size.toInt())
        var trackNum = -1
        var trackType = -1L
        var codecId = ""
        var language = "und"
        var name = ""
        var isDefault = true
        var isForced = false

        val es = rawEntry.inputStream()
        while (true) {
          val cid = readElementIdOrEof(es) ?: break
          val csize = readDataSize(es)
          if (csize < 0) break
          when (cid) {
            ID_TRACK_NUMBER -> trackNum = readUInt(es, csize.toInt()).toInt()
            ID_TRACK_TYPE -> trackType = readUInt(es, csize.toInt())
            ID_CODEC_ID -> codecId = readBytes(es, csize.toInt()).toString(Charsets.US_ASCII).trim('\u0000')
            ID_LANGUAGE -> language = readBytes(es, csize.toInt()).toString(Charsets.US_ASCII).trim('\u0000')
            ID_NAME -> name = readBytes(es, csize.toInt()).toString(Charsets.UTF_8).trim('\u0000')
            ID_FLAG_DEFAULT -> isDefault = readUInt(es, csize.toInt()) != 0L
            ID_FLAG_FORCED -> isForced = readUInt(es, csize.toInt()) != 0L
            else -> skipElement(es, csize)
          }
        }
        if (trackNum > 0) {
          result.add(
            MkvExistingTrack(
              trackNumber = trackNum,
              trackType = trackType,
              codecId = codecId,
              language = language.ifBlank { "und" },
              name = name,
              isDefault = isDefault,
              isForced = isForced,
              rawEntryBytes = rawEntry,
            ),
          )
        }
      } else if (size >= 0) {
        skipElement(s, size)
      } else break
    }
    return result
  }

  private fun rebuildTrackEntryWithFlags(
    rawEntry: ByteArray,
    language: String,
    name: String,
    isDefault: Boolean,
    isForced: Boolean,
  ): ByteArray {
    val out = ByteArrayOutputStream()
    val s = rawEntry.inputStream()
    while (true) {
      val id = readElementIdOrEof(s) ?: break
      val size = readDataSize(s)
      if (size < 0) break
      when (id) {
        ID_LANGUAGE, ID_NAME, ID_FLAG_DEFAULT, ID_FLAG_FORCED -> skipElement(s, size)
        else -> writeElement(out, id, readBytes(s, size.toInt()))
      }
    }
    out.write(ebmlUIntElement(ID_FLAG_DEFAULT, if (isDefault) 1L else 0L))
    out.write(ebmlUIntElement(ID_FLAG_FORCED, if (isForced) 1L else 0L))
    if (language.isNotBlank()) out.write(ebmlStringElement(ID_LANGUAGE, language.trim()))
    if (name.isNotBlank()) out.write(ebmlStringElement(ID_NAME, name.trim()))
    return wrapElement(ID_TRACK_ENTRY, out.toByteArray())
  }

  private fun filterClusterBlocks(clusterPayload: ByteArray, droppedTracks: Set<Int>): ByteArray {
    val out = ByteArrayOutputStream(clusterPayload.size)
    val s = clusterPayload.inputStream()
    while (true) {
      val id = readElementIdOrEof(s) ?: break
      val size = readDataSize(s)
      if (size < 0) break
      val payload = readBytes(s, size.toInt())
      when (id) {
        ID_SIMPLE_BLOCK -> {
          val trackNum = peekBlockTrackNumber(payload)
          if (trackNum !in droppedTracks) writeElement(out, id, payload)
        }
        ID_BLOCK_GROUP -> {
          val trackNum = peekBlockGroupTrackNumber(payload)
          if (trackNum !in droppedTracks) writeElement(out, id, payload)
        }
        else -> writeElement(out, id, payload)
      }
    }
    return out.toByteArray()
  }

  private fun peekBlockTrackNumber(blockPayload: ByteArray): Int {
    if (blockPayload.isEmpty()) return -1
    val s = blockPayload.inputStream()
    return readDataSize(s).toInt()
  }

  private fun peekBlockGroupTrackNumber(groupPayload: ByteArray): Int {
    val s = groupPayload.inputStream()
    while (true) {
      val id = readElementIdOrEof(s) ?: break
      val size = readDataSize(s)
      if (size < 0) break
      if (id == ID_BLOCK) {
        return peekBlockTrackNumber(readBytes(s, size.toInt()))
      } else {
        skipElement(s, size)
      }
    }
    return -1
  }

  private fun buildSubtitleTrackEntry(
    trackNumber: Int,
    doc: SubtitleDocument,
    language: String,
    name: String,
    isDefault: Boolean,
    isForced: Boolean,
  ): ByteArray {
    val codecId = when (doc.format) {
      SubtitleFormat.SRT -> "S_TEXT/UTF8"
      SubtitleFormat.VTT -> "S_TEXT/WEBVTT"
      SubtitleFormat.ASS -> "S_TEXT/ASS"
    }
    val buf = ByteArrayOutputStream()
    buf.write(ebmlUIntElement(ID_TRACK_NUMBER, trackNumber.toLong()))
    buf.write(ebmlUIntElement(ID_TRACK_UID, trackNumber.toLong() * 10007L))
    buf.write(ebmlUIntElement(ID_TRACK_TYPE, 17L))
    buf.write(ebmlUIntElement(ID_FLAG_DEFAULT, if (isDefault) 1L else 0L))
    buf.write(ebmlUIntElement(ID_FLAG_FORCED, if (isForced) 1L else 0L))
    buf.write(ebmlStringElement(ID_CODEC_ID, codecId))
    buf.write(ebmlStringElement(ID_LANGUAGE, language))
    buf.write(ebmlStringElement(ID_NAME, name))
    if (doc.format == SubtitleFormat.ASS) {
      val header = doc.assHeader ?: AssStyleConfig().toAssHeader()
      buf.write(ebmlBinaryElement(ID_CODEC_PRIVATE, header.toByteArray(Charsets.UTF_8)))
    }
    return wrapElement(ID_TRACK_ENTRY, buf.toByteArray())
  }

  private fun buildAttachmentsPayload(fontFiles: List<File>): ByteArray {
    val out = ByteArrayOutputStream()
    for (file in fontFiles) {
      if (!file.isFile || !file.canRead()) continue
      val mime = when (file.extension.lowercase()) {
        "otf" -> "application/vnd.ms-opentype"
        else -> "application/x-truetype-font"
      }
      val data = file.readBytes()
      val crc = CRC32().apply { update(data) }.value
      val entry = ByteArrayOutputStream()
      entry.write(ebmlStringElement(ID_FILE_NAME, file.name))
      entry.write(ebmlStringElement(ID_FILE_MIME_TYPE, mime))
      entry.write(ebmlBinaryElement(ID_FILE_DATA, data))
      entry.write(ebmlUIntElement(ID_FILE_UID, crc.coerceAtLeast(1L)))
      out.write(wrapElement(ID_ATTACHED_FILE, entry.toByteArray()))
    }
    return out.toByteArray()
  }

  private fun buildSubtitleBlockGroup(
    trackNumber: Int,
    relTimeTicks: Int,
    durationTicks: Long,
    cue: SubtitleCue,
    isAss: Boolean,
  ): ByteArray {
    val textPayload = if (isAss) {
      val body = cue.text.replace("\n", "\\N")
      "${cue.index},0,Default,,0,0,0,,$body"
    } else {
      cue.text
    }
    val blockOut = ByteArrayOutputStream()
    blockOut.write(encodeVintSize(trackNumber.toLong()))
    blockOut.write((relTimeTicks shr 8) and 0xFF)
    blockOut.write(relTimeTicks and 0xFF)
    blockOut.write(0x00)
    blockOut.write(textPayload.toByteArray(Charsets.UTF_8))

    val groupOut = ByteArrayOutputStream()
    groupOut.write(ebmlBinaryElement(ID_BLOCK, blockOut.toByteArray()))
    groupOut.write(ebmlUIntElement(ID_BLOCK_DURATION, durationTicks))
    return wrapElement(ID_BLOCK_GROUP, groupOut.toByteArray())
  }

  private fun extractTimecodeScale(infoPayload: ByteArray): Long {
    val s = infoPayload.inputStream()
    while (true) {
      val id = readElementIdOrEof(s) ?: break
      val size = readDataSize(s)
      if (id == ID_TIMECODE_SCALE && size in 1..8) {
        return readUInt(s, size.toInt())
      } else if (size >= 0) {
        skipElement(s, size)
      } else break
    }
    return 1_000_000L
  }

  private fun extractClusterTimecode(clusterPayload: ByteArray): Long {
    val s = clusterPayload.inputStream()
    while (true) {
      val id = readElementIdOrEof(s) ?: break
      val size = readDataSize(s)
      if (id == ID_CLUSTER_TIMECODE && size in 1..8) {
        return readUInt(s, size.toInt())
      } else if (size >= 0) {
        skipElement(s, size)
      } else break
    }
    return 0L
  }

  private fun findMaxTrackNumber(tracksPayload: ByteArray): Int {
    var maxNum = 0
    val s = tracksPayload.inputStream()
    while (true) {
      val id = readElementIdOrEof(s) ?: break
      val size = readDataSize(s)
      if (id == ID_TRACK_ENTRY && size > 0) {
        val entryBytes = readBytes(s, size.toInt())
        val es = entryBytes.inputStream()
        while (true) {
          val cid = readElementIdOrEof(es) ?: break
          val csize = readDataSize(es)
          if (cid == ID_TRACK_NUMBER && csize in 1..4) {
            val num = readUInt(es, csize.toInt()).toInt()
            if (num > maxNum) maxNum = num
          } else if (csize >= 0) {
            skipElement(es, csize)
          } else break
        }
      } else if (size >= 0) {
        skipElement(s, size)
      } else break
    }
    return maxNum
  }

  private fun defaultEbmlHeader(): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(ebmlUIntElement(0x4286L, 1L))
    out.write(ebmlUIntElement(0x42F7L, 1L))
    out.write(ebmlUIntElement(0x42F2L, 4L))
    out.write(ebmlUIntElement(0x42F3L, 8L))
    out.write(ebmlStringElement(0x4282L, "matroska"))
    out.write(ebmlUIntElement(0x4287L, 4L))
    out.write(ebmlUIntElement(0x4285L, 2L))
    return out.toByteArray()
  }

  private fun writeElement(out: OutputStream, id: Long, payload: ByteArray) {
    out.write(encodeElementId(id))
    out.write(encodeVintSize(payload.size.toLong()))
    out.write(payload)
  }

  private fun wrapElement(id: Long, payload: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    writeElement(out, id, payload)
    return out.toByteArray()
  }

  private fun ebmlUIntElement(id: Long, value: Long): ByteArray {
    val bytes = mutableListOf<Byte>()
    var v = value
    do {
      bytes.add(0, (v and 0xFF).toByte())
      v = v ushr 8
    } while (v > 0)
    return wrapElement(id, bytes.toByteArray())
  }

  private fun ebmlStringElement(id: Long, value: String): ByteArray =
    wrapElement(id, value.toByteArray(Charsets.UTF_8))

  private fun ebmlBinaryElement(id: Long, data: ByteArray): ByteArray =
    wrapElement(id, data)

  private fun encodeElementId(id: Long): ByteArray {
    val bytes = mutableListOf<Byte>()
    var v = id
    while (v > 0) {
      bytes.add(0, (v and 0xFF).toByte())
      v = v ushr 8
    }
    return if (bytes.isEmpty()) byteArrayOf(0) else bytes.toByteArray()
  }

  private fun encodeVintSize(size: Long): ByteArray {
    for (len in 1..8) {
      val maxVal = (1L shl (7 * len)) - 2L
      if (size <= maxVal) {
        val out = ByteArray(len)
        var v = size
        for (i in len - 1 downTo 0) {
          out[i] = (v and 0xFF).toByte()
          v = v ushr 8
        }
        out[0] = (out[0].toInt() or (1 shl (8 - len))).toByte()
        return out
      }
    }
    return byteArrayOf(0x01, 0, 0, 0, 0, 0, 0, 0)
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

  private fun readDataSize(stream: InputStream): Long {
    val first = readByteOrThrow(stream)
    val len = vintLength(first)
    val mask = (1 shl (8 - len)) - 1
    var value = (first and mask).toLong()
    for (i in 1 until len) {
      value = (value shl 8) or readByteOrThrow(stream).toLong()
    }
    val allOnes = (1L shl (7 * len)) - 1L
    return if (value == allOnes) -1L else value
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
