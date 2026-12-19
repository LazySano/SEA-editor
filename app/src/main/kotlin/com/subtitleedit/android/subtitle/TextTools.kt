package com.subtitleedit.android.subtitle



object TextTools {
  private val protected = Regex("""\{[^}]*\}|<[^>]+>|\\[Nnh]""")
  private val drawing = Regex("""\\p(\d+)""")
  private val marks = Regex("""[\u064B-\u065F\u0670]""")
  fun cleanup(text: String, diacritics: Boolean, kashida: Boolean, punctuation: Boolean): String {
    var isDrawing = false
    fun clean(part: String): String {
      if (isDrawing) return part
      var result = part
      if (diacritics) result = result.replace(marks,"")
      if (kashida) result = result.replace("ـ","")
      if (punctuation) result = result.replace('?', '؟').replace(';','؛')
        .replace(Regex("""(?<!\d),|,(?!\d)"""),"،")
      return result
    }
    return buildString {
      var next = 0
      protected.findAll(text).forEach { match ->
        append(clean(text.substring(next,match.range.first)))
        append(match.value)
        drawing.findAll(match.value).lastOrNull()?.let { isDrawing = it.groupValues[1] != "0" }
        next = match.range.last + 1
      }
      append(clean(text.substring(next)))
    }
  }

  fun replace(cues: List<SubtitleCue>, query: String, replacement: String, matchCase: Boolean,
              pattern: Boolean, wholeWord: Boolean): List<SubtitleCue> {
    if (query.isEmpty()) return cues
    val base = if (pattern) query else Regex.escape(query)
    val source = if (wholeWord) """(?<![\p{L}\p{M}\p{N}_])(?:$base)(?![\p{L}\p{M}\p{N}_])""" else base
    val regex = Regex(source, if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
    val to = if (pattern) replacement else Regex.escapeReplacement(replacement)
    return cues.map { cue ->
      val value = regex.replace(cue.text,to)
      if (value == cue.text) cue else cue.copy(text = value)
    }
  }

  fun sourceFor(cue: SubtitleCue, originals: List<SubtitleCue>): String? {
    if (originals.isEmpty()) return null
    val indexed = originals.getOrNull(cue.index - 1)
    if (indexed?.startTimeMs == cue.startTimeMs && indexed.endTimeMs == cue.endTimeMs) return indexed.text
    val best = originals.maxByOrNull {
      minOf(cue.endTimeMs,it.endTimeMs) - maxOf(cue.startTimeMs,it.startTimeMs)
    } ?: return null
    return if (best.startTimeMs < cue.endTimeMs && best.endTimeMs > cue.startTimeMs) best.text else indexed?.text
  }
}
