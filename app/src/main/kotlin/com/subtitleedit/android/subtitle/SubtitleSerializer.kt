package com.subtitleedit.android.subtitle

object SubtitleSerializer {
  private const val DEFAULT_ASS_HEADER =
    """[Script Info]
Title: Subtitle Edit Android Export
ScriptType: v4.00+
Collisions: Normal
PlayResX: 1920
PlayResY: 1080

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Default,Arial,54,&H00FFFFFF,&H000000FF,&H00000000,&H64000000,0,0,0,0,100,100,0,0,1,2,1,2,20,20,30,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text"""

  fun serialize(
    document: SubtitleDocument,
    targetFormat: SubtitleFormat = document.format,
    assStyleOverride: AssStyleConfig? = null,
  ): String {
    return when (targetFormat) {
      SubtitleFormat.SRT -> serializeSrt(document.cues)
      SubtitleFormat.VTT -> serializeVtt(document.cues)
      SubtitleFormat.ASS -> serializeAss(document.cues, document.assHeader, document.styles, assStyleOverride, document.embeddedFonts)
    }
  }

  private fun serializeSrt(cues: List<SubtitleCue>): String {
    return cues.mapIndexed { idx, cue ->
      buildString {
        append(idx + 1)
        append('\n')
        append(TimeUtils.formatSrt(cue.startTimeMs))
        append(" --> ")
        append(TimeUtils.formatSrt(cue.endTimeMs))
        append('\n')
        append(cue.text)
      }
    }.joinToString("\n\n") + if (cues.isNotEmpty()) "\n" else ""
  }

  private fun serializeVtt(cues: List<SubtitleCue>): String {
    val body = cues.joinToString("\n\n") { cue ->
      buildString {
        append(TimeUtils.formatVtt(cue.startTimeMs))
        append(" --> ")
        append(TimeUtils.formatVtt(cue.endTimeMs))
        append('\n')
        append(cue.text)
      }
    }
    return if (body.isEmpty()) "WEBVTT\n" else "WEBVTT\n\n$body\n"
  }

  private fun serializeAss(
    cues: List<SubtitleCue>,
    existingHeader: String?,
    styles: List<AssStyleConfig> = listOf(AssStyleConfig()),
    assStyleOverride: AssStyleConfig? = null,
    embeddedFonts: Map<String, ByteArray> = emptyMap(),
  ): String {
    val header = assStyleOverride?.toAssHeader(listOf(assStyleOverride))
      ?: existingHeader?.takeIf { it.contains("[Events]", ignoreCase = true) }
      ?: styles.firstOrNull()?.toAssHeader(styles)
      ?: DEFAULT_ASS_HEADER
    val fields = header.lines().dropWhile { !it.trim().equals("[Events]", true) }
      .lastOrNull { it.trimStart().startsWith("Format:", true) }
      ?.substringAfter(':')?.split(',')?.map { it.trim().lowercase() }
      ?: SubtitleParser.eventFields
    val lines = cues.joinToString("\n") { cue ->
      val start = TimeUtils.formatAss(cue.startTimeMs)
      val end = TimeUtils.formatAss(cue.endTimeMs)
      val style = cue.styleName.ifBlank { "Default" }
      val text = cue.text.replace("\n", "\\N")
      fields.joinToString(",", prefix = "Dialogue: ") { key ->
        when (key) {
          "start" -> start
          "end" -> end
          "style" -> style
          "text" -> text
          "layer", "marginl", "marginr", "marginv" -> cue.assFields[key] ?: "0"
          else -> cue.assFields[key].orEmpty()
        }
      }
    }
    val fontsSection = if (embeddedFonts.isNotEmpty()) {
      buildString {
        appendLine()
        appendLine("[Fonts]")
        embeddedFonts.forEach { (name, bytes) ->
          if (bytes.isNotEmpty()) {
            appendLine("fontname: $name")
            appendLine(AegisubTools.encodeAssFontBytes(bytes))
          }
        }
      }
    } else ""
    return "$header\n$lines\n$fontsSection"
  }
}
