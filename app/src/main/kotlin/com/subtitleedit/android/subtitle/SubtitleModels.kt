package com.subtitleedit.android.subtitle

import kotlin.math.roundToInt

enum class SubtitleFormat(val extension: String, val displayName: String, val mimeType: String) {
  SRT("srt", "SubRip (.srt)", "application/x-subrip"),
  VTT("vtt", "WebVTT (.vtt)", "text/vtt"),
  ASS("ass", "SubStation Alpha (.ass)", "text/x-ssa");

  companion object {
    fun fromFileName(fileName: String): SubtitleFormat? {
      val ext = fileName.substringAfterLast('.', "").lowercase()
      return entries.firstOrNull { it.extension == ext }
    }
  }
}

@kotlinx.serialization.Serializable
data class SubtitleCue(
  val id: Long,
  val index: Int,
  val startTimeMs: Long,
  val endTimeMs: Long,
  val text: String,
  val styleName: String = "Default",
  val assFields: Map<String, String> = emptyMap(),
) {
  val durationMs: Long
    get() = (endTimeMs - startTimeMs).coerceAtLeast(0L)

  val charsPerSecond: Int
    get() {
      val seconds = durationMs / 1000.0
      if (seconds <= 0.0) return 0
      val charCount = text.replace("\n", "").length
      return (charCount / seconds).roundToInt()
    }

  val hasTimingError: Boolean
    get() = endTimeMs <= startTimeMs || startTimeMs < 0L

  val isHighCps: Boolean
    get() = charsPerSecond > 25
}

@kotlinx.serialization.Serializable
data class SubtitleDocument(
  val fileName: String = "untitled.ass",
  val format: SubtitleFormat = SubtitleFormat.ASS,
  val cues: List<SubtitleCue> = emptyList(),
  val isDirty: Boolean = false,
  val assHeader: String? = null,
  val embeddedFonts: Map<String, ByteArray> = emptyMap(),
  val styles: List<AssStyleConfig> = listOf(AssStyleConfig()),
) {
  // A data-class copy after any edit deliberately discards the source snapshot.
  @kotlinx.serialization.Transient internal var originalAss: String? = null

  fun previewScript(): String {
    if (format == SubtitleFormat.ASS) return originalAss ?: SubtitleSerializer.serialize(this)
    val preview = copy(cues = cues.map { it.copy(text = previewMarkup(it.text)) })
    return SubtitleSerializer.serialize(preview, SubtitleFormat.ASS)
  }

  fun styleFor(styleName: String): AssStyleConfig =
    styles.firstOrNull { it.name.equals(styleName, ignoreCase = true) } ?: styles.firstOrNull() ?: AssStyleConfig()
}

private val inlineTag = Regex("""<(/?)([bius])>""", RegexOption.IGNORE_CASE)
private val breakTag = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val metadataTag = Regex("""</?(?:v|lang|c|font)(?:[. ][^>]*)?>|<\d{2}:(?:\d{2}:)?\d{2}\.\d{3}>""", RegexOption.IGNORE_CASE)

private fun previewMarkup(text: String): String {
  val plain = text.replace(breakTag, "\n").replace(metadataTag, "")
  return inlineTag.replace(plain) {
    val tag = it.groupValues[2].lowercase()
    val value = if (it.groupValues[1].isEmpty()) 1 else 0
    "{\\$tag$value}"
  }.replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", "\u00a0").replace("&amp;", "&")
}
