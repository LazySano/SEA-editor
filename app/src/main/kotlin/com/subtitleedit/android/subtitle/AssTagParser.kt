package com.subtitleedit.android.subtitle

data class ParsedAssCue(
  val displayText: String,
  val alignmentOverride: Int? = null,
  val boldOverride: Boolean? = null,
  val italicOverride: Boolean? = null,
  val underlineOverride: Boolean? = null,
  val primaryColorOverride: Int? = null,
  val fontNameOverride: String? = null,
  val fontSizeOverride: Float? = null,
  val posOverride: Pair<Float, Float>? = null,
)

object AssTagParser {
  private val TAG_BLOCK_REGEX = Regex("""\{([^}]*)\}""")
  private val AN_REGEX = Regex("""\\an([1-9])""")
  private val A_LEGACY_REGEX = Regex("""\\a(\d{1,2})""")
  private val BOLD_REGEX = Regex("""\\b([01])""")
  private val ITALIC_REGEX = Regex("""\\i([01])""")
  private val UNDERLINE_REGEX = Regex("""\\u([01])""")
  private val COLOR_REGEX = Regex("""\\1?c&H([0-9A-Fa-f]{1,8})&?""")
  private val FONT_NAME_REGEX = Regex("""\\fn([^\\}]+)""")
  private val FONT_SIZE_REGEX = Regex("""\\fs(\d+(?:\.\d+)?)""")
  private val POS_REGEX = Regex("""\\pos\(\s*([+-]?\d+(?:\.\d+)?)\s*,\s*([+-]?\d+(?:\.\d+)?)\s*\)""")

  fun parse(rawText: String): ParsedAssCue {
    var alignment: Int? = null
    var bold: Boolean? = null
    var italic: Boolean? = null
    var underline: Boolean? = null
    var primaryColor: Int? = null
    var fontName: String? = null
    var fontSize: Float? = null
    var pos: Pair<Float, Float>? = null

    for (match in TAG_BLOCK_REGEX.findAll(rawText)) {
      val block = match.groupValues[1]
      AN_REGEX.find(block)?.let {
        alignment = it.groupValues[1].toIntOrNull()
      }
      if (alignment == null) {
        A_LEGACY_REGEX.find(block)?.let {
          alignment = legacyAtoAn(it.groupValues[1].toIntOrNull() ?: 2)
        }
      }
      BOLD_REGEX.find(block)?.let {
        bold = it.groupValues[1] == "1"
      }
      ITALIC_REGEX.find(block)?.let {
        italic = it.groupValues[1] == "1"
      }
      UNDERLINE_REGEX.find(block)?.let {
        underline = it.groupValues[1] == "1"
      }
      COLOR_REGEX.find(block)?.let {
        primaryColor = AssStyleConfig.assColorToArgb("&H${it.groupValues[1]}&", 0xFFFFFFFF.toInt())
      }
      FONT_NAME_REGEX.find(block)?.let {
        fontName = it.groupValues[1].trim().takeIf { n -> n.isNotEmpty() }
      }
      FONT_SIZE_REGEX.find(block)?.let {
        fontSize = it.groupValues[1].toFloatOrNull()
      }
      POS_REGEX.find(block)?.let {
        val x = it.groupValues[1].toFloatOrNull()
        val y = it.groupValues[2].toFloatOrNull()
        if (x != null && y != null) pos = x to y
      }
    }

    val cleanText = rawText
      .replace(TAG_BLOCK_REGEX, "")
      .replace("\\N", "\n")
      .replace("\\n", "\n")
      .replace("\\h", "\u00A0")
      .trim()

    return ParsedAssCue(
      displayText = cleanText,
      alignmentOverride = alignment,
      boldOverride = bold,
      italicOverride = italic,
      underlineOverride = underline,
      primaryColorOverride = primaryColor,
      fontNameOverride = fontName,
      fontSizeOverride = fontSize,
      posOverride = pos,
    )
  }

  private fun legacyAtoAn(a: Int): Int {
    return when (a) {
      1 -> 1
      2 -> 2
      3 -> 3
      5 -> 7
      6 -> 8
      7 -> 9
      9 -> 4
      10 -> 5
      11 -> 6
      else -> 2
    }
  }
}
