package com.subtitleedit.android.subtitle

import java.nio.charset.Charset
import kotlin.math.abs
import kotlin.math.roundToLong

enum class BatchConvertOption(private val english: String) {
  REMOVE_FORMATTING_TAGS("Remove formatting tags"),
  REMOVE_TEXT_FOR_HI("Remove text for HI"),
  CONVERT_COLORS_TO_DIALOG("Convert colors to dialog"),
  REDO_CASING("Redo casing"),
  BRIDGE_GAPS("Bridge gaps"),
  FIX_COMMON_ERRORS("Fix common errors"),
  FIX_RTL("Fix RTL"),
  SPLIT_LONG_LINES("Split long lines"),
  AUTO_BALANCE_LINES("Auto balance lines"),
  APPLY_MIN_GAP("Apply minimum gap between subtitles"),
  MERGE_SHORT_LINES("Merge short lines"),
  REMOVE_LINE_BREAKS("Remove line-breaks"),
  MERGE_SAME_TEXT("Merge lines with same text"),
  MERGE_SAME_TIMECODES("Merge lines with same time codes"),
  CHANGE_FRAME_RATE("Change frame rate"),
  OFFSET_TIMECODES("Offset time codes"),
  ADJUST_SPEED("Adjust speed"),
  ADJUST_DURATIONS("Adjust durations"),
  APPLY_DURATION_LIMITS("Apply duration limits"),
  DELETE_LINES("Delete lines"),
  CHANGE_ASS_RESOLUTION("Change ASSA script resolution"),
  SORT_BY("Sort by"),
  BEAUTIFY_TIMECODES("Beautify time codes");
  val label: String get() = com.subtitleedit.android.ui.theme.localized(english)
}

enum class BatchSortBy(private val english: String) {
  START_TIME("Start time"),
  END_TIME("End time"),
  DURATION("Duration"),
  TEXT("Text (A-Z)");
  val label: String get() = com.subtitleedit.android.ui.theme.localized(english)
}

data class BatchConvertParams(
  val replaceRules: List<Pair<String, String>> = emptyList(),
  val shiftMs: Long = 0L,
  val fromFps: Double = 23.976,
  val toFps: Double = 25.0,
  val speedPercent: Double = 100.0,
  val durationDeltaMs: Long = 0L,
  val minDurationMs: Long = 1000L,
  val maxDurationMs: Long = 7000L,
  val deleteMatchingText: String = "",
  val sortBy: BatchSortBy = BatchSortBy.START_TIME,
  val assResX: Int = 1920,
  val assResY: Int = 1080,
)

enum class TextEncodingOption(private val english: String, val charset: Charset, val writeBom: Boolean) {
  UTF8("UTF-8", Charsets.UTF_8, false),
  UTF8_BOM("UTF-8 with BOM", Charsets.UTF_8, true),
  UTF16_LE("UTF-16 LE", Charsets.UTF_16LE, true),
  ISO_8859_1("ISO-8859-1", Charsets.ISO_8859_1, false);
  val label: String get() = com.subtitleedit.android.ui.theme.localized(english)
}

object BatchConvertTools {
  private val HTML_TAG_REGEX = Regex("""</?(?:i|b|u|s|font|span|c)[^>]*>""", RegexOption.IGNORE_CASE)
  private val FONT_COLOR_TAG_REGEX = Regex("""<font\s+color=[^>]*>(.*?)</font>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val ASS_TAG_REGEX = Regex("""\{\\[^}]*\}""")
  private val HI_BRACKET_REGEX = Regex("""\[[^\]\n]*\]|\([^)\n]*\)""")
  private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
  private val RTL_CHAR_REGEX = Regex("""[\u0590-\u05FF\u0600-\u06FF\u0750-\u077F\u08A0-\u08FF]""")

  fun applyOptions(
    document: SubtitleDocument,
    options: Set<BatchConvertOption>,
    params: BatchConvertParams = BatchConvertParams(),
  ): SubtitleDocument {
    var cues = document.cues
    var assHeader = document.assHeader

    if (options.contains(BatchConvertOption.DELETE_LINES)) {
      val needle = params.deleteMatchingText.trim()
      cues = cues.filterNot { cue ->
        if (needle.isEmpty()) cue.text.isBlank()
        else cue.text.contains(needle, ignoreCase = true)
      }
    }

    if (options.contains(BatchConvertOption.CONVERT_COLORS_TO_DIALOG)) {
      cues = cues.map { cue ->
        val converted = FONT_COLOR_TAG_REGEX.replace(cue.text) { match ->
          val inner = match.groupValues[1].trim()
          if (inner.startsWith("-")) inner else "- $inner"
        }
        cue.copy(text = converted)
      }
    }

    if (options.contains(BatchConvertOption.REMOVE_FORMATTING_TAGS)) {
      cues = cues.map { cue ->
        val cleaned = cue.text
          .replace(HTML_TAG_REGEX, "")
          .replace(ASS_TAG_REGEX, "")
          .trim()
        cue.copy(text = cleaned)
      }
    }

    if (options.contains(BatchConvertOption.REMOVE_TEXT_FOR_HI)) {
      cues = cues.mapNotNull { cue ->
        val cleaned = cue.text
          .replace(HI_BRACKET_REGEX, "")
          .lines()
          .map { it.replace(MULTI_SPACE_REGEX, " ").trim() }
          .filter { it.isNotEmpty() && it != "-" && it != ":" }
          .joinToString("\n")
        if (cleaned.isBlank()) null else cue.copy(text = cleaned)
      }
    }

    if (params.replaceRules.isNotEmpty()) {
      for ((find, replace) in params.replaceRules) {
        if (find.isNotEmpty()) {
          cues = SubtitleOperations.replaceAll(cues, find, replace, matchCase = false).first
        }
      }
    }

    if (options.contains(BatchConvertOption.FIX_COMMON_ERRORS)) {
      cues = cues.mapNotNull { cue ->
        val cleaned = cue.text
          .lines()
          .map { line ->
            line.trim()
              .replace(MULTI_SPACE_REGEX, " ")
              .replace("…", "...")
              .replace(" ,", ",")
              .replace(" .", ".")
              .replace(" !", "!")
              .replace(" ?", "?")
          }
          .filter { it.isNotEmpty() }
          .joinToString("\n")
        if (cleaned.isBlank()) null else cue.copy(text = cleaned)
      }
    }

    if (options.contains(BatchConvertOption.REMOVE_LINE_BREAKS)) {
      cues = cues.map { cue ->
        val flat = cue.text.replace("\n", " ").replace(MULTI_SPACE_REGEX, " ").trim()
        cue.copy(text = flat)
      }
    }

    if (options.contains(BatchConvertOption.REDO_CASING)) {
      cues = cues.map { cue ->
        cue.copy(text = sentenceCase(cue.text))
      }
    }

    if (options.contains(BatchConvertOption.SPLIT_LONG_LINES)) {
      cues = cues.map { cue ->
        cue.copy(text = splitLongLines(cue.text, maxCharsPerLine = 42))
      }
    }

    if (options.contains(BatchConvertOption.AUTO_BALANCE_LINES)) {
      cues = cues.map { cue ->
        cue.copy(text = autoBalanceLines(cue.text))
      }
    }

    if (options.contains(BatchConvertOption.FIX_RTL)) {
      cues = cues.map { cue ->
        val fixed = cue.text.lines().joinToString("\n") { line ->
          if (RTL_CHAR_REGEX.containsMatchIn(line) && !line.startsWith("\u202B")) {
            "\u202B$line\u202C"
          } else {
            line
          }
        }
        cue.copy(text = fixed)
      }
    }

    if (options.contains(BatchConvertOption.MERGE_SAME_TEXT)) {
      cues = mergeSameText(cues)
    }

    if (options.contains(BatchConvertOption.MERGE_SAME_TIMECODES)) {
      cues = mergeSameTimecodes(cues)
    }

    if (options.contains(BatchConvertOption.MERGE_SHORT_LINES)) {
      cues = mergeShortLines(cues, maxGapMs = 300L, maxCombinedChars = 42)
    }

    if (options.contains(BatchConvertOption.CHANGE_FRAME_RATE) && params.fromFps > 0.0 && params.toFps > 0.0) {
      cues = SubtitleOperations.scaleTimings(cues, params.fromFps / params.toFps)
    }

    if (options.contains(BatchConvertOption.ADJUST_SPEED) && params.speedPercent > 0.0 && params.speedPercent != 100.0) {
      cues = SubtitleOperations.scaleTimings(cues, 100.0 / params.speedPercent)
    }

    if (options.contains(BatchConvertOption.ADJUST_DURATIONS) && params.durationDeltaMs != 0L) {
      cues = cues.map { cue ->
        val newEnd = (cue.endTimeMs + params.durationDeltaMs).coerceAtLeast(cue.startTimeMs + 100L)
        cue.copy(endTimeMs = newEnd)
      }
    }

    if (options.contains(BatchConvertOption.APPLY_DURATION_LIMITS)) {
      val minD = params.minDurationMs.coerceAtLeast(100L)
      val maxD = params.maxDurationMs.coerceAtLeast(minD)
      cues = cues.map { cue ->
        val dur = cue.durationMs.coerceIn(minD, maxD)
        cue.copy(endTimeMs = cue.startTimeMs + dur)
      }
    }

    if (options.contains(BatchConvertOption.OFFSET_TIMECODES) || params.shiftMs != 0L) {
      if (params.shiftMs != 0L) {
        cues = SubtitleOperations.shiftTimings(cues, params.shiftMs)
      }
    }

    if (options.contains(BatchConvertOption.BEAUTIFY_TIMECODES)) {
      cues = cues.map { cue ->
        val s = ((cue.startTimeMs + 20L) / 40L) * 40L
        val e = (((cue.endTimeMs + 20L) / 40L) * 40L).coerceAtLeast(s + 120L)
        cue.copy(startTimeMs = s, endTimeMs = e)
      }
    }

    if (options.contains(BatchConvertOption.BRIDGE_GAPS)) {
      cues = bridgeGaps(cues, maxGapMs = 150L)
    }

    if (options.contains(BatchConvertOption.APPLY_MIN_GAP)) {
      cues = SubtitleOperations.fixOverlaps(cues, minGapMs = 40L)
    }

    if (options.contains(BatchConvertOption.SORT_BY)) {
      cues = when (params.sortBy) {
        BatchSortBy.START_TIME -> cues.sortedBy { it.startTimeMs }
        BatchSortBy.END_TIME -> cues.sortedBy { it.endTimeMs }
        BatchSortBy.DURATION -> cues.sortedBy { it.durationMs }
        BatchSortBy.TEXT -> cues.sortedBy { it.text.lowercase() }
      }
    }

    if (options.contains(BatchConvertOption.CHANGE_ASS_RESOLUTION) && assHeader != null) {
      assHeader = assHeader
        .replace(Regex("""PlayResX:\s*\d+""", RegexOption.IGNORE_CASE), "PlayResX: ${params.assResX}")
        .replace(Regex("""PlayResY:\s*\d+""", RegexOption.IGNORE_CASE), "PlayResY: ${params.assResY}")
    }

    return document.copy(cues = SubtitleOperations.renumber(cues), assHeader = assHeader)
  }

  fun encodeText(text: String, encoding: TextEncodingOption): ByteArray {
    val body = text.toByteArray(encoding.charset)
    if (!encoding.writeBom) return body
    val bom = when (encoding) {
      TextEncodingOption.UTF8_BOM -> byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
      TextEncodingOption.UTF16_LE -> byteArrayOf(0xFF.toByte(), 0xFE.toByte())
      else -> byteArrayOf()
    }
    return bom + body
  }

  private fun sentenceCase(text: String): String {
    val lower = text.lowercase()
    val sb = StringBuilder(lower.length)
    var capNext = true
    for (ch in lower) {
      if (capNext && ch.isLetter()) {
        sb.append(ch.uppercaseChar())
        capNext = false
      } else {
        sb.append(ch)
        if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') {
          capNext = true
        }
      }
    }
    return sb.toString()
  }

  private fun splitLongLines(text: String, maxCharsPerLine: Int): String {
    val flat = text.replace("\n", " ").replace(MULTI_SPACE_REGEX, " ").trim()
    if (flat.length <= maxCharsPerLine) return text
    return wrapBalanced(flat)
  }

  private fun autoBalanceLines(text: String): String {
    val lines = text.lines()
    if (lines.size != 2) return text
    val flat = lines.joinToString(" ").replace(MULTI_SPACE_REGEX, " ").trim()
    if (flat.length < 12) return text
    return wrapBalanced(flat)
  }

  private fun wrapBalanced(flat: String): String {
    val words = flat.split(' ')
    if (words.size < 2) return flat
    val mid = flat.length / 2
    var bestIdx = 1
    var bestDiff = Int.MAX_VALUE
    var currentLen = 0
    for (i in 0 until words.lastIndex) {
      currentLen += words[i].length + (if (i > 0) 1 else 0)
      val diff = abs(currentLen - mid)
      if (diff < bestDiff) {
        bestDiff = diff
        bestIdx = i + 1
      }
    }
    val first = words.take(bestIdx).joinToString(" ")
    val second = words.drop(bestIdx).joinToString(" ")
    return "$first\n$second"
  }

  private fun bridgeGaps(cues: List<SubtitleCue>, maxGapMs: Long): List<SubtitleCue> {
    if (cues.size < 2) return cues
    val result = cues.toMutableList()
    for (i in 0 until result.lastIndex) {
      val current = result[i]
      val next = result[i + 1]
      val gap = next.startTimeMs - current.endTimeMs
      if (gap in 1..maxGapMs) {
        result[i] = current.copy(endTimeMs = next.startTimeMs)
      }
    }
    return result
  }

  private fun mergeSameText(cues: List<SubtitleCue>): List<SubtitleCue> {
    if (cues.size < 2) return cues
    val result = mutableListOf<SubtitleCue>()
    for (cue in cues) {
      val prev = result.lastOrNull()
      if (prev != null && prev.text == cue.text && cue.startTimeMs - prev.endTimeMs <= 500L) {
        result[result.lastIndex] = prev.copy(endTimeMs = maxOf(prev.endTimeMs, cue.endTimeMs))
      } else {
        result.add(cue)
      }
    }
    return result
  }

  private fun mergeSameTimecodes(cues: List<SubtitleCue>): List<SubtitleCue> {
    if (cues.size < 2) return cues
    val result = mutableListOf<SubtitleCue>()
    for (cue in cues) {
      val prev = result.lastOrNull()
      if (prev != null &&
        abs(prev.startTimeMs - cue.startTimeMs) <= 20L &&
        abs(prev.endTimeMs - cue.endTimeMs) <= 20L
      ) {
        val mergedText = listOf(prev.text, cue.text).filter { it.isNotBlank() }.joinToString("\n")
        result[result.lastIndex] = prev.copy(text = mergedText)
      } else {
        result.add(cue)
      }
    }
    return result
  }

  private fun mergeShortLines(
    cues: List<SubtitleCue>,
    maxGapMs: Long,
    maxCombinedChars: Int,
  ): List<SubtitleCue> {
    if (cues.size < 2) return cues
    val result = mutableListOf<SubtitleCue>()
    var i = 0
    while (i < cues.size) {
      val current = cues[i]
      val next = cues.getOrNull(i + 1)
      if (next != null &&
        !current.text.contains('\n') &&
        !next.text.contains('\n') &&
        (next.startTimeMs - current.endTimeMs) in 0..maxGapMs &&
        (current.text.length + next.text.length + 1) <= maxCombinedChars
      ) {
        result.add(
          current.copy(
            endTimeMs = next.endTimeMs,
            text = "${current.text}\n${next.text}",
          ),
        )
        i += 2
      } else {
        result.add(current)
        i += 1
      }
    }
    return result
  }
}
