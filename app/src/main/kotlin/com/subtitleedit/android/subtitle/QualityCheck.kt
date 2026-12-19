package com.subtitleedit.android.subtitle

data class Finding(val cue: SubtitleCue, val issues: List<String>)

object QualityCheck {
  private val tags = Regex("""\{\\[^}]*\}""")

  private val drawing = Regex("""\\p[1-9]""")
  private val motion = Regex("""\\(?:move|pos|clip|iclip|kf|ko|k|K|t\()""")
  private val spacing = Regex("""[ \t]{2,}|[ \t]+[،؛؟!?]""")

  fun inspect(doc: SubtitleDocument, cps: Int, cpl: Int = 42, dialogueOnly: Boolean = false,
              extraChecks: Boolean = false): List<Finding> {
    var end = Long.MIN_VALUE
    var previous = ""
    val styles = doc.styles.map { it.name.lowercase() }.toSet()
    return doc.cues.sortedBy { it.startTimeMs }.mapNotNull { cue ->
      if (dialogueOnly && doc.format == SubtitleFormat.ASS &&
        (drawing.containsMatchIn(cue.text) || motion.containsMatchIn(cue.text))) return@mapNotNull null
      val plain = cue.text.replace(tags, "").replace("\\N", "\n").trim()
      val count = plain.filterNot { it == '\n' }.let { it.codePointCount(0, it.length) }
      val issues = buildList {
        if (extraChecks) {
          if (cue.durationMs in 1..499) add("Short duration")
          if (cue.durationMs > 8000L) add("Long duration")
          if (end >= 0 && cue.startTimeMs - end in 1..79) add("Short gap")
          if (spacing.containsMatchIn(plain)) add("Spacing")
          if (doc.format == SubtitleFormat.ASS && cue.text.count { it == '{' } != cue.text.count { it == '}' })
            add("Unbalanced braces")
          if (plain.lines().size > 2) add("More than two lines")
        }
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
