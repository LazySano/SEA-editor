package com.subtitleedit.android.subtitle

import kotlin.math.roundToInt

data class ScriptProperties(
  val title: String = "Default Aegisub file",
  val originalScript: String = "",
  val playResX: Int = 1920,
  val playResY: Int = 1080,
  val wrapStyle: Int = 0,
  val scaledBorderAndShadow: Boolean = true,
)

object AegisubTools {
  private val assTagBlockRegex = Regex("""\{[^}]*\}""")
  private val posRegex = Regex("""\\pos\(\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*\)""")
  private val moveRegex = Regex("""\\move\(\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)([^)]*)\)""")
  private val fsRegex = Regex("""\\fs(\d+(?:\.\d+)?)""")

  fun stripAssTagsForDisplay(text: String): String =
    assTagBlockRegex.replace(text, "").replace("\\N", "\n").replace("\\n", "\n")

  fun parseScriptProperties(assHeader: String?): ScriptProperties {
    if (assHeader.isNullOrBlank()) return ScriptProperties()
    var props = ScriptProperties()
    var inScriptInfo = false
    for (raw in assHeader.lines()) {
      val line = raw.trim()
      if (line.startsWith("[")) {
        inScriptInfo = line.equals("[Script Info]", ignoreCase = true)
        continue
      }
      if (!inScriptInfo || line.startsWith(";") || !line.contains(':')) continue
      val key = line.substringBefore(':').trim().lowercase()
      val value = line.substringAfter(':').trim()
      props = when (key) {
        "title" -> props.copy(title = value)
        "original script" -> props.copy(originalScript = value)
        "playresx" -> props.copy(playResX = value.toIntOrNull()?.coerceAtLeast(1) ?: props.playResX)
        "playresy" -> props.copy(playResY = value.toIntOrNull()?.coerceAtLeast(1) ?: props.playResY)
        "wrapstyle" -> props.copy(wrapStyle = value.toIntOrNull()?.coerceIn(0, 3) ?: props.wrapStyle)
        "scaledborderandshadow" -> props.copy(scaledBorderAndShadow = value.equals("yes", ignoreCase = true))
        else -> props
      }
    }
    return props
  }

  fun applyScriptProperties(assHeader: String?, props: ScriptProperties): String {
    val updates = linkedMapOf(
      "Title" to props.title,
      "Original Script" to props.originalScript,
      "PlayResX" to props.playResX.toString(),
      "PlayResY" to props.playResY.toString(),
      "WrapStyle" to props.wrapStyle.toString(),
      "ScaledBorderAndShadow" to if (props.scaledBorderAndShadow) "yes" else "no",
    )
    if (assHeader.isNullOrBlank()) {
      return buildString {
        appendLine("[Script Info]")
        appendLine("ScriptType: v4.00+")
        updates.forEach { (k, v) -> if (v.isNotBlank() || k != "Original Script") appendLine("$k: $v") }
      }.trimEnd()
    }
    val remaining = updates.toMutableMap()
    val out = mutableListOf<String>()
    var inScriptInfo = false
    var insertedRemaining = false
    for (raw in assHeader.lines()) {
      val trimmed = raw.trim()
      if (trimmed.startsWith("[")) {
        if (inScriptInfo && !insertedRemaining) {
          remaining.forEach { (k, v) -> if (v.isNotBlank() || k != "Original Script") out.add("$k: $v") }
          insertedRemaining = true
        }
        inScriptInfo = trimmed.equals("[Script Info]", ignoreCase = true)
        out.add(raw)
        continue
      }
      if (inScriptInfo && !trimmed.startsWith(";") && trimmed.contains(':')) {
        val key = trimmed.substringBefore(':').trim()
        val matched = remaining.keys.firstOrNull { it.equals(key, ignoreCase = true) }
        if (matched != null) {
          val v = remaining.remove(matched)!!
          if (v.isNotBlank() || matched != "Original Script") out.add("$matched: $v")
          continue
        }
      }
      out.add(raw)
    }
    if (inScriptInfo && !insertedRemaining) {
      remaining.forEach { (k, v) -> if (v.isNotBlank() || k != "Original Script") out.add("$k: $v") }
    }
    return out.joinToString("\n")
  }

  fun resampleDocument(doc: SubtitleDocument, fromX: Int, fromY: Int, toX: Int, toY: Int): SubtitleDocument {
    val sx = toX.toDouble() / fromX.coerceAtLeast(1)
    val sy = toY.toDouble() / fromY.coerceAtLeast(1)
    val props = parseScriptProperties(doc.assHeader).copy(playResX = toX, playResY = toY)
    val header = doc.assHeader ?: doc.styles.firstOrNull()?.toAssHeader(doc.styles)
    val updatedHeader = applyScriptProperties(header, props)
    val updatedStyles = doc.styles.map { st ->
      st.copy(
        fontSize = (st.fontSize * sy).roundToInt().coerceAtLeast(8).toFloat(),
        marginL = (st.marginL * sx).roundToInt().coerceAtLeast(0),
        marginR = (st.marginR * sx).roundToInt().coerceAtLeast(0),
        marginV = (st.marginV * sy).roundToInt().coerceAtLeast(0),
        outlineWidth = ((st.outlineWidth * sy) * 10.0).roundToInt() / 10.0f,
        shadowDepth = ((st.shadowDepth * sy) * 10.0).roundToInt() / 10.0f,
        playResX = toX,
        playResY = toY,
      )
    }
    // Preserve custom columns, colours and style attributes outside the resampling scope.
    var inStyles = false
    var columns = emptyList<String>()
    val scaledHeader = updatedHeader.lines().joinToString("\n") { line ->
      val raw = line.trimStart()
      if (raw.startsWith("[")) inStyles = raw.trim().equals("[V4+ Styles]", true)
      if (inStyles && raw.startsWith("Format:", true)) {
        columns = raw.substringAfter(':').split(',').map { it.trim().lowercase() }
      }
      if (!inStyles || !raw.startsWith("Style:", true)) return@joinToString line
      val values = raw.substringAfter(':').split(',')
      "Style: " + values.mapIndexed { i, value ->
        val number = value.trim().toDoubleOrNull()
        if (number == null || !number.isFinite()) value.trim() else when (columns.getOrNull(i)) {
          "fontsize" -> (number * sy).roundToInt().coerceAtLeast(8).toString()
          "marginl", "marginr" -> (number * sx).roundToInt().toString()
          "marginv" -> (number * sy).roundToInt().toString()
          "outline", "shadow" -> ((number * sy * 10).roundToInt() / 10.0).toString()
          else -> value.trim()
        }
      }.joinToString(",")
    }
    val updatedCues = doc.cues.map { cue ->
      var t = posRegex.replace(cue.text) { m ->
        val x = (m.groupValues[1].toDouble() * sx).roundToInt()
        val y = (m.groupValues[2].toDouble() * sy).roundToInt()
        "\\pos($x,$y)"
      }
      t = moveRegex.replace(t) { m ->
        val x1 = (m.groupValues[1].toDouble() * sx).roundToInt()
        val y1 = (m.groupValues[2].toDouble() * sy).roundToInt()
        val x2 = (m.groupValues[3].toDouble() * sx).roundToInt()
        val y2 = (m.groupValues[4].toDouble() * sy).roundToInt()
        "\\move($x1,$y1,$x2,$y2${m.groupValues[5]})"
      }
      t = fsRegex.replace(t) { m ->
        val fs = (m.groupValues[1].toDouble() * sy).roundToInt().coerceAtLeast(1)
        "\\fs$fs"
      }
      cue.copy(text = t)
    }
    return doc.copy(assHeader = scaledHeader, styles = updatedStyles, cues = updatedCues, isDirty = true)
  }

  fun timingPostProcess(
    cues: List<SubtitleCue>,
    leadInMs: Long,
    leadOutMs: Long,
    maxGapSnapMs: Long,
  ): List<SubtitleCue> {
    if (cues.isEmpty()) return cues
    val result = cues.toMutableList()
    for (i in result.indices) {
      val prevEnd = if (i > 0) result[i - 1].endTimeMs else 0L
      val nextStart = if (i < result.lastIndex) result[i + 1].startTimeMs else Long.MAX_VALUE
      val cur = result[i]
      // Preserve existing overlaps (especially layered karaoke and signs).
      if (prevEnd > cur.startTimeMs || nextStart < cur.endTimeMs) continue
      val newStart = (cur.startTimeMs - leadInMs.coerceAtLeast(0L)).coerceAtLeast(prevEnd)
      val newEnd = (cur.endTimeMs + leadOutMs.coerceAtLeast(0L)).coerceAtMost(nextStart)
      result[i] = cur.copy(startTimeMs = newStart, endTimeMs = maxOf(cur.endTimeMs, newEnd))
    }
    if (maxGapSnapMs > 0L) {
      for (i in 0 until result.lastIndex) {
        val cur = result[i]
        val next = result[i + 1]
        val gap = next.startTimeMs - cur.endTimeMs
        if (gap in 1..maxGapSnapMs) {
          result[i] = cur.copy(endTimeMs = next.startTimeMs)
        }
      }
    }
    return result
  }

  fun encodeAssFontBytes(bytes: ByteArray): String {
    if (bytes.isEmpty()) return ""
    val sb = StringBuilder((bytes.size * 4) / 3 + bytes.size / 60 + 8)
    var col = 0
    fun appendChar(v: Int) {
      sb.append(((v and 0x3F) + 33).toChar())
      col++
      if (col == 80) {
        sb.append('\n')
        col = 0
      }
    }
    var i = 0
    while (i + 3 <= bytes.size) {
      val v = ((bytes[i].toInt() and 0xFF) shl 16) or
        ((bytes[i + 1].toInt() and 0xFF) shl 8) or
        (bytes[i + 2].toInt() and 0xFF)
      appendChar(v ushr 18)
      appendChar(v ushr 12)
      appendChar(v ushr 6)
      appendChar(v)
      i += 3
    }
    val rem = bytes.size - i
    if (rem == 1) {
      val v = (bytes[i].toInt() and 0xFF) shl 16
      appendChar(v ushr 18)
      appendChar(v ushr 12)
    } else if (rem == 2) {
      val v = ((bytes[i].toInt() and 0xFF) shl 16) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
      appendChar(v ushr 18)
      appendChar(v ushr 12)
      appendChar(v ushr 6)
    }
    return sb.toString().trimEnd('\n')
  }

  fun decodeAssFontLines(encodedLines: List<String>): ByteArray {
    val clean = buildString {
      for (line in encodedLines) {
        for (ch in line) {
          if (ch.code in 33..96) append(ch)
        }
      }
    }
    if (clean.isEmpty()) return ByteArray(0)
    val out = java.io.ByteArrayOutputStream((clean.length * 3) / 4 + 4)
    var i = 0
    while (i + 4 <= clean.length) {
      val v = ((clean[i].code - 33) shl 18) or
        ((clean[i + 1].code - 33) shl 12) or
        ((clean[i + 2].code - 33) shl 6) or
        (clean[i + 3].code - 33)
      out.write((v ushr 16) and 0xFF)
      out.write((v ushr 8) and 0xFF)
      out.write(v and 0xFF)
      i += 4
    }
    val rem = clean.length - i
    if (rem == 2) {
      val v = ((clean[i].code - 33) shl 18) or ((clean[i + 1].code - 33) shl 12)
      out.write((v ushr 16) and 0xFF)
    } else if (rem == 3) {
      val v = ((clean[i].code - 33) shl 18) or
        ((clean[i + 1].code - 33) shl 12) or
        ((clean[i + 2].code - 33) shl 6)
      out.write((v ushr 16) and 0xFF)
      out.write((v ushr 8) and 0xFF)
    }
    return out.toByteArray()
  }
}
