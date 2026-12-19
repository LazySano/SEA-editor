package com.subtitleedit.android.subtitle

import java.util.Locale

object TimeUtils {
  private val SRT_VTT_REGEX = Regex("""^\s*(\d{1,2}:)?(\d{1,2}):(\d{1,2})[.,](\d{1,3})\s*$""")
  private val ASS_REGEX = Regex("""^\s*(\d+):(\d{1,2}):(\d{1,2})\.(\d{1,2})\s*$""")

  fun formatSrt(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val hours = clamped / 3_600_000
    val minutes = (clamped % 3_600_000) / 60_000
    val seconds = (clamped % 60_000) / 1_000
    val millis = clamped % 1_000
    return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
  }

  fun formatVtt(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val hours = clamped / 3_600_000
    val minutes = (clamped % 3_600_000) / 60_000
    val seconds = (clamped % 60_000) / 1_000
    val millis = clamped % 1_000
    return String.format(Locale.US, "%02d:%02d:%02d.%03d", hours, minutes, seconds, millis)
  }

  fun formatAss(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val hours = clamped / 3_600_000
    val minutes = (clamped % 3_600_000) / 60_000
    val seconds = (clamped % 60_000) / 1_000
    val centis = (clamped % 1_000) / 10
    return String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
  }

  fun formatCompact(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val hours = clamped / 3_600_000
    val minutes = (clamped % 3_600_000) / 60_000
    val seconds = (clamped % 60_000) / 1_000
    val millis = clamped % 1_000
    return if (hours > 0) {
      String.format(Locale.US, "%d:%02d:%02d.%01d", hours, minutes, seconds, millis / 100)
    } else {
      String.format(Locale.US, "%02d:%02d.%01d", minutes, seconds, millis / 100)
    }
  }

  fun parseTimestamp(raw: String): Long? {
    val assMatch = ASS_REGEX.matchEntire(raw)
    if (assMatch != null) {
      val (h, m, s, cs) = assMatch.destructured
      return h.toLong() * 3_600_000L +
        m.toLong() * 60_000L +
        s.toLong() * 1_000L +
        cs.padEnd(2, '0').toLong() * 10L
    }

    val match = SRT_VTT_REGEX.matchEntire(raw) ?: return null
    val hoursGroup = match.groupValues[1].trimEnd(':')
    val hours = if (hoursGroup.isEmpty()) 0L else hoursGroup.toLong()
    val minutes = match.groupValues[2].toLong()
    val seconds = match.groupValues[3].toLong()
    val millis = match.groupValues[4].padEnd(3, '0').take(3).toLong()
    return hours * 3_600_000L + minutes * 60_000L + seconds * 1_000L + millis
  }
}
