package com.subtitleedit.android.subtitle

data class Finding(val cue: SubtitleCue, val issues: List<String>)

object QualityCheck {
  private val tags = Regex("""\{\\[^}]*}""")

  fun inspect(doc: SubtitleDocument, cps: Int, cpl: Int = 42): List<Finding> {
    var end = Long.MIN_VALUE
    var previous = ""
    val styles = doc.styles.map { it.name.lowercase() }.toSet()
    return doc.cues.sortedBy { it.startTimeMs }.mapNotNull { cue ->
      val plain = cue.text.replace(tags, "").replace("\\N", "\n").trim()
      val count = plain.filterNot { it == '\n' }.let { it.codePointCount(0, it.length) }
      val issues = buildList {
        if (cue.hasTimingError) add("Invalid timing")
        if (cue.startTimeMs < end) add("Overlap")
        if (plain.isBlank()) add("Empty")
        if (plain.isNotBlank() && plain == previous) add("Repeated text")
        if (plain.lines().any { it.codePointCount(0, it.length) > cpl }) add("Over $cpl CPL")
        if (cue.durationMs > 0 && count * 1000.0 / cue.durationMs > cps) add("Over $cps CPS")
        if (doc.format == SubtitleFormat.ASS && cue.styleName.lowercase() !in styles) add("Missing style")
      }
      if (!cue.hasTimingError) end = maxOf(end, cue.endTimeMs)
      previous = plain
      if (issues.isEmpty()) null else Finding(cue, issues)
    }
  }
}
