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
  internal var originalAss: String? = null

  fun previewScript(): String = originalAss ?: SubtitleSerializer.serialize(this, SubtitleFormat.ASS)

  fun styleFor(styleName: String): AssStyleConfig =
    styles.firstOrNull { it.name.equals(styleName, ignoreCase = true) } ?: styles.firstOrNull() ?: AssStyleConfig()
}
