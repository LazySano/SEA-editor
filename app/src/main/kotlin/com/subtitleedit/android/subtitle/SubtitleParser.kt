package com.subtitleedit.android.subtitle

import java.util.concurrent.atomic.AtomicLong

object SubtitleParser {
  private val idGen = AtomicLong(1L)

  fun nextId(): Long = idGen.getAndIncrement()

  fun detectFormat(content: String, fileName: String? = null): SubtitleFormat {
    val trimmed = content.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
    if (trimmed.startsWith("WEBVTT", ignoreCase = true)) return SubtitleFormat.VTT
    if (trimmed.contains("[Script Info]", ignoreCase = true) ||
      trimmed.contains("[Events]", ignoreCase = true)
    ) {
      return SubtitleFormat.ASS
    }
    if (fileName != null) {
      SubtitleFormat.fromFileName(fileName)?.let { return it }
    }
    return SubtitleFormat.SRT
  }

  fun parse(content: String, fileName: String = "untitled.srt"): SubtitleDocument {
    val clean = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
    val format = detectFormat(clean, fileName)
    return when (format) {
      SubtitleFormat.SRT -> parseSrt(clean, fileName)
      SubtitleFormat.VTT -> parseVtt(clean, fileName)
      SubtitleFormat.ASS -> parseAss(clean, fileName)
    }
  }

  private fun parseSrt(content: String, fileName: String): SubtitleDocument {
    val blocks = content.trim().split(Regex("""\n{2,}"""))
    val cues = mutableListOf<SubtitleCue>()
    for (block in blocks) {
      val lines = block.lines().dropWhile { it.isBlank() }
      if (lines.isEmpty()) continue
      val timingLineIdx = lines.indexOfFirst { it.contains("-->") }
      if (timingLineIdx == -1) continue
      val parts = lines[timingLineIdx].split("-->")
      if (parts.size < 2) continue
      val start = TimeUtils.parseTimestamp(parts[0].trim()) ?: continue
      val endToken = parts[1].trim().split(Regex("""\s+""")).firstOrNull() ?: continue
      val end = TimeUtils.parseTimestamp(endToken) ?: continue
      val text = lines.drop(timingLineIdx + 1).joinToString("\n").trimEnd()
      cues.add(
        SubtitleCue(
          id = nextId(),
          index = cues.size + 1,
          startTimeMs = start,
          endTimeMs = end,
          text = text,
        )
      )
    }
    return SubtitleDocument(fileName = fileName, format = SubtitleFormat.SRT, cues = cues)
  }

  private fun parseVtt(content: String, fileName: String): SubtitleDocument {
    val blocks = content.trim().split(Regex("""\n{2,}"""))
    val cues = mutableListOf<SubtitleCue>()
    for (block in blocks) {
      val lines = block.lines().dropWhile { it.isBlank() }
      if (lines.isEmpty()) continue
      if (lines.first().startsWith("WEBVTT", ignoreCase = true) ||
        lines.first().startsWith("NOTE", ignoreCase = true) ||
        lines.first().startsWith("STYLE", ignoreCase = true)
      ) {
        continue
      }
      val timingLineIdx = lines.indexOfFirst { it.contains("-->") }
      if (timingLineIdx == -1) continue
      val parts = lines[timingLineIdx].split("-->")
      if (parts.size < 2) continue
      val start = TimeUtils.parseTimestamp(parts[0].trim()) ?: continue
      val endToken = parts[1].trim().split(Regex("""\s+""")).firstOrNull() ?: continue
      val end = TimeUtils.parseTimestamp(endToken) ?: continue
      val text = lines.drop(timingLineIdx + 1).joinToString("\n").trimEnd()
      cues.add(
        SubtitleCue(
          id = nextId(),
          index = cues.size + 1,
          startTimeMs = start,
          endTimeMs = end,
          text = text,
        )
      )
    }
    return SubtitleDocument(fileName = fileName, format = SubtitleFormat.VTT, cues = cues)
  }

  internal val eventFields = listOf("layer", "start", "end", "style", "name", "marginl", "marginr", "marginv", "effect", "text")

  private fun parseAss(content: String, fileName: String): SubtitleDocument {
    val lines = content.lines()
    val headerLines = mutableListOf<String>()
    val cues = mutableListOf<SubtitleCue>()
    val embeddedFonts = linkedMapOf<String, ByteArray>()
    var inEvents = false
    var inFonts = false
    var currentFontName: String? = null
    val currentFontLines = mutableListOf<String>()
    var formatFields: List<String> = emptyList()

    fun flushFont() {
      val fname = currentFontName
      if (!fname.isNullOrBlank() && currentFontLines.isNotEmpty()) {
        val bytes = AegisubTools.decodeAssFontLines(currentFontLines)
        if (bytes.isNotEmpty()) embeddedFonts[fname] = bytes
      }
      currentFontName = null
      currentFontLines.clear()
    }

    for (line in lines) {
      val trimmed = line.trim()
      if (trimmed.equals("[Fonts]", ignoreCase = true)) {
        inFonts = true
        inEvents = false
        continue
      }
      if (inFonts) {
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && (trimmed.any { it.isLowerCase() } ||
            trimmed in setOf("[EVENTS]", "[GRAPHICS]", "[V4+ STYLES]", "[SCRIPT INFO]"))) {
          flushFont()
          inFonts = false
        } else if (trimmed.startsWith("fontname:", ignoreCase = true)) {
          flushFont()
          currentFontName = trimmed.substringAfter(':').trim()
          continue
        } else {
          if (trimmed.isNotEmpty()) currentFontLines.add(trimmed)
          continue
        }
      }
      if (trimmed.equals("[Events]", ignoreCase = true)) {
        inEvents = true
        headerLines.add(line)
        continue
      }
      if (!inEvents) {
        headerLines.add(line)
        continue
      }
      if (trimmed.startsWith("Format:", ignoreCase = true)) {
        headerLines.add(line)
        formatFields =
          trimmed.substringAfter(':').split(',').map { it.trim().lowercase() }
        continue
      }
      if (trimmed.startsWith("Comment:", ignoreCase = true)) headerLines.add(line)
      if (trimmed.startsWith("Dialogue:", ignoreCase = true)) {
        val payload = line.substringAfter(':')
        val fieldCount = if (formatFields.isNotEmpty()) formatFields.size else 10
        val parts = payload.split(',', limit = fieldCount).map { it.trim() }
        val startIdx = formatFields.indexOf("start").takeIf { it >= 0 } ?: 1
        val endIdx = formatFields.indexOf("end").takeIf { it >= 0 } ?: 2
        val styleIdx = formatFields.indexOf("style").takeIf { it >= 0 } ?: 3
        val textIdx = formatFields.indexOf("text").takeIf { it >= 0 } ?: 9
        if (parts.size > maxOf(textIdx, startIdx, endIdx)) {
          val start = TimeUtils.parseTimestamp(parts[startIdx]) ?: continue
          val end = TimeUtils.parseTimestamp(parts[endIdx]) ?: continue
          val styleName = parts.getOrNull(styleIdx)?.ifBlank { "Default" } ?: "Default"
          val text = parts[textIdx].replace("\\N", "\n").replace("\\n", "\n")
          cues.add(
            SubtitleCue(
              id = nextId(),
              index = cues.size + 1,
              startTimeMs = start,
              endTimeMs = end,
              text = text,
              styleName = styleName,
              assFields = formatFields.ifEmpty { eventFields }.zip(parts).toMap()
                .minus(listOf("start", "end", "style", "text")),
            )
          )
        }
      }
    }

    flushFont()
    val headerText = headerLines.joinToString("\n")
    val parsedStyles = AssStyleConfig.parseFromAssHeader(headerText)
    return SubtitleDocument(
      fileName = fileName,
      format = SubtitleFormat.ASS,
      cues = cues,
      assHeader = headerText,
      embeddedFonts = embeddedFonts,
      styles = parsedStyles,
    ).also { it.originalAss = content }
  }
}
