package com.subtitleedit.android.subtitle

import kotlin.math.roundToLong

object SubtitleOperations {
  fun renumber(cues: List<SubtitleCue>): List<SubtitleCue> =
    cues.mapIndexed { idx, cue -> cue.copy(index = idx + 1) }

  fun shiftTimings(
    cues: List<SubtitleCue>,
    deltaMs: Long,
    fromIndex: Int = 0,
  ): List<SubtitleCue> {
    return cues.mapIndexed { idx, cue ->
      if (idx < fromIndex) {
        cue
      } else {
        val newStart = (cue.startTimeMs + deltaMs).coerceAtLeast(0L)
        val newEnd = (cue.endTimeMs + deltaMs).coerceAtLeast(newStart + 100L)
        cue.copy(startTimeMs = newStart, endTimeMs = newEnd)
      }
    }
  }

  fun scaleTimings(cues: List<SubtitleCue>, factor: Double): List<SubtitleCue> {
    if (factor <= 0.0) return cues
    return cues.map { cue ->
      val newStart = (cue.startTimeMs * factor).roundToLong().coerceAtLeast(0L)
      val newEnd = (cue.endTimeMs * factor).roundToLong().coerceAtLeast(newStart + 100L)
      cue.copy(startTimeMs = newStart, endTimeMs = newEnd)
    }
  }

  fun fixOverlaps(cues: List<SubtitleCue>, minGapMs: Long = 40L): List<SubtitleCue> {
    if (cues.size < 2) return cues
    val sorted = cues.sortedBy { it.startTimeMs }.toMutableList()
    for (i in 0 until sorted.lastIndex) {
      val current = sorted[i]
      val next = sorted[i + 1]
      val maxEnd = (next.startTimeMs - minGapMs).coerceAtLeast(current.startTimeMs + 100L)
      if (current.endTimeMs > maxEnd) {
        sorted[i] = current.copy(endTimeMs = maxEnd)
      }
    }
    return renumber(sorted)
  }

  fun splitCue(cues: List<SubtitleCue>, cueId: Long, splitAtMs: Long? = null): List<SubtitleCue> {
    val idx = cues.indexOfFirst { it.id == cueId }
    if (idx == -1) return cues
    val target = cues[idx]
    val mid = splitAtMs?.takeIf { it > target.startTimeMs + 50 && it < target.endTimeMs - 50 }
      ?: ((target.startTimeMs + target.endTimeMs) / 2)

    val lines = target.text.lines()
    val (firstText, secondText) = if (lines.size >= 2) {
      val half = lines.size / 2
      lines.take(half).joinToString("\n") to lines.drop(half).joinToString("\n")
    } else {
      val words = target.text.split(' ')
      if (words.size >= 2) {
        val half = words.size / 2
        words.take(half).joinToString(" ") to words.drop(half).joinToString(" ")
      } else {
        target.text to ""
      }
    }

    val first = target.copy(endTimeMs = mid, text = firstText)
    val second = SubtitleCue(
      id = SubtitleParser.nextId(),
      index = target.index + 1,
      startTimeMs = mid,
      endTimeMs = target.endTimeMs.coerceAtLeast(mid + 100L),
      text = secondText,
    )
    val result = cues.toMutableList()
    result[idx] = first
    result.add(idx + 1, second)
    return renumber(result)
  }

  fun mergeWithNext(cues: List<SubtitleCue>, cueId: Long): List<SubtitleCue> {
    val idx = cues.indexOfFirst { it.id == cueId }
    if (idx == -1 || idx >= cues.lastIndex) return cues
    val first = cues[idx]
    val second = cues[idx + 1]
    val mergedText = listOf(first.text, second.text)
      .filter { it.isNotBlank() }
      .joinToString("\n")
    val merged = first.copy(
      endTimeMs = maxOf(first.endTimeMs, second.endTimeMs),
      text = mergedText,
    )
    val result = cues.toMutableList()
    result[idx] = merged
    result.removeAt(idx + 1)
    return renumber(result)
  }

  fun replaceAll(
    cues: List<SubtitleCue>,
    query: String,
    replacement: String,
    matchCase: Boolean,
  ): Pair<List<SubtitleCue>, Int> {
    if (query.isEmpty()) return cues to 0
    var count = 0
    val regex = Regex(Regex.escape(query), if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
    val updated = cues.map { cue ->
      val matches = regex.findAll(cue.text).count()
      if (matches > 0) {
        count += matches
        cue.copy(text = regex.replace(cue.text, Regex.escapeReplacement(replacement)))
      } else {
        cue
      }
    }
    return updated to count
  }

  fun sampleDocument(): SubtitleDocument {
    val sampleSrt = """
      1
      00:00:01,000 --> 00:00:04,200
      Welcome to Subtitle Edit for Android!

      2
      00:00:04,500 --> 00:00:08,100
      Open any .srt, .vtt, or .ass file
      or load a video to sync timings live.

      3
      00:00:08,500 --> 00:00:12,000
      Tap any subtitle line to edit its text,
      nudge timestamps, split, or merge.
    """.trimIndent()
    return SubtitleParser.parse(sampleSrt, "sample.srt").copy(
      fileName = "sample.ass",
      format = SubtitleFormat.ASS,
      assHeader = AssStyleConfig().toAssHeader(),
    )
  }
}
