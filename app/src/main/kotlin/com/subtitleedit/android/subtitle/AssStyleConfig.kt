package com.subtitleedit.android.subtitle

import java.util.Locale

@kotlinx.serialization.Serializable
data class AssStyleConfig(
  val name: String = "Default",
  val fontName: String = "Adobe Arabic",
  val fontSize: Float = 80f,
  val bold: Boolean = true,
  val italic: Boolean = false,
  val underline: Boolean = false,
  val alignment: Int = 2, // 1..9 numpad layout (2 = Bottom/center)
  val primaryColorArgb: Int = 0xFFFFFFFF.toInt(),
  val secondaryColorArgb: Int = 0xFFFFFF00.toInt(),
  val outlineColorArgb: Int = 0xFF000000.toInt(),
  val shadowColorArgb: Int = 0xFF000000.toInt(),
  val marginL: Int = 15,
  val marginR: Int = 15,
  val marginV: Int = 30,
  val opaqueBox: Boolean = false,
  val outlineWidth: Float = 2.0f,
  val shadowDepth: Float = 0.0f,
  val playResX: Int = 1920,
  val playResY: Int = 1080,
  val collisions: String = "Normal",
  val wrapStyle: Int = 2,
  val scaledBorderAndShadow: Boolean = true,
) {
  fun toV4StyleLine(): String {
    val boldFlag = if (bold) -1 else 0
    val italicFlag = if (italic) -1 else 0
    val underlineFlag = if (underline) -1 else 0
    val borderStyle = if (opaqueBox) 3 else 1
    val primary = argbToAssColor(primaryColorArgb)
    val secondary = argbToAssColor(secondaryColorArgb)
    val outline = argbToAssColor(outlineColorArgb)
    val back = argbToAssColor(shadowColorArgb)
    val fontSizeStr = String.format(Locale.US, "%.1f", fontSize)
    val outlineStr = String.format(Locale.US, "%.1f", outlineWidth)
    val shadowStr = String.format(Locale.US, "%.1f", shadowDepth)
    val safeName = name.replace(",", "_").ifBlank { "Default" }
    return "Style: $safeName,$fontName,$fontSizeStr,$primary,$secondary,$outline,$back,$boldFlag,$italicFlag,$underlineFlag,0,100,100,0,0,$borderStyle,$outlineStr,$shadowStr,$alignment,$marginL,$marginR,$marginV,1"
  }

  fun toAssHeader(allStyles: List<AssStyleConfig> = listOf(this)): String {
    val scaled = if (scaledBorderAndShadow) "yes" else "no"
    val styleLines = allStyles.ifEmpty { listOf(this) }.joinToString("\n") { it.toV4StyleLine() }

    return """[Script Info]
; This is an Advanced Sub Station Alpha v4+ script.
Title:
ScriptType: v4.00+
PlayDepth: 0
ScaledBorderAndShadow: $scaled
PlayResX: $playResX
PlayResY: $playResY
Collisions: $collisions
WrapStyle: $wrapStyle

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
$styleLines

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text"""
  }

  companion object {
    /** ASS uses &HAABBGGRR where AA=00 is opaque and AA=FF is transparent. */
    fun argbToAssColor(argb: Int): String {
      val a = 255 - ((argb ushr 24) and 0xFF)
      val r = (argb ushr 16) and 0xFF
      val g = (argb ushr 8) and 0xFF
      val b = argb and 0xFF
      return String.format(Locale.US, "&H%02X%02X%02X%02X", a, b, g, r)
    }

    fun assColorToArgb(raw: String, fallback: Int): Int {
      val cleaned = raw.trim().removePrefix("&H").removePrefix("&h").removeSuffix("&")
      val value = cleaned.toLongOrNull(16) ?: return fallback
      val aa = ((value shr 24) and 0xFF).toInt()
      val bb = ((value shr 16) and 0xFF).toInt()
      val gg = ((value shr 8) and 0xFF).toInt()
      val rr = (value and 0xFF).toInt()
      val alpha = if (cleaned.length <= 6) 255 else (255 - aa).coerceIn(0, 255)
      return (alpha shl 24) or (rr shl 16) or (gg shl 8) or bb
    }

    fun parseFromAssHeader(header: String): List<AssStyleConfig> {
      var playResX = 1920
      var playResY = 1080
      var collisions = "Normal"
      var wrapStyle = 2
      var scaled = true
      var styleFields: List<String> = emptyList()
      val styles = mutableListOf<AssStyleConfig>()

      for (line in header.lines()) {
        val trimmed = line.trim()
        when {
          trimmed.startsWith("PlayResX:", ignoreCase = true) ->
            playResX = trimmed.substringAfter(':').trim().toIntOrNull() ?: playResX
          trimmed.startsWith("PlayResY:", ignoreCase = true) ->
            playResY = trimmed.substringAfter(':').trim().toIntOrNull() ?: playResY
          trimmed.startsWith("Collisions:", ignoreCase = true) ->
            collisions = trimmed.substringAfter(':').trim().ifEmpty { collisions }
          trimmed.startsWith("WrapStyle:", ignoreCase = true) ->
            wrapStyle = trimmed.substringAfter(':').trim().toIntOrNull() ?: wrapStyle
          trimmed.startsWith("ScaledBorderAndShadow:", ignoreCase = true) ->
            scaled = !trimmed.substringAfter(':').trim().equals("no", ignoreCase = true)
          trimmed.startsWith("Format:", ignoreCase = true) && trimmed.contains("Fontname", ignoreCase = true) ->
            styleFields = trimmed.substringAfter(':').split(',').map { it.trim().lowercase() }
          trimmed.startsWith("Style:", ignoreCase = true) -> {
            val parts = trimmed.substringAfter(':').split(',').map { it.trim() }
            fun col(name: String, defaultIdx: Int): String? {
              val idx = styleFields.indexOf(name).takeIf { it >= 0 } ?: defaultIdx
              return parts.getOrNull(idx)
            }
            styles.add(
              AssStyleConfig(
                name = col("name", 0)?.ifEmpty { "Default" } ?: "Default",
                fontName = col("fontname", 1)?.ifEmpty { "Arial" } ?: "Arial",
                fontSize = col("fontsize", 2)?.toFloatOrNull() ?: 54f,
                primaryColorArgb = col("primarycolour", 3)?.let { assColorToArgb(it, 0xFFFFFFFF.toInt()) } ?: 0xFFFFFFFF.toInt(),
                secondaryColorArgb = col("secondarycolour", 4)?.let { assColorToArgb(it, 0xFFFFFF00.toInt()) } ?: 0xFFFFFF00.toInt(),
                outlineColorArgb = col("outlinecolour", 5)?.let { assColorToArgb(it, 0xFF000000.toInt()) } ?: 0xFF000000.toInt(),
                shadowColorArgb = col("backcolour", 6)?.let { assColorToArgb(it, 0xFF000000.toInt()) } ?: 0xFF000000.toInt(),
                bold = (col("bold", 7)?.toIntOrNull() ?: 0) != 0,
                italic = (col("italic", 8)?.toIntOrNull() ?: 0) != 0,
                underline = (col("underline", 9)?.toIntOrNull() ?: 0) != 0,
                opaqueBox = (col("borderstyle", 15)?.toIntOrNull() ?: 1) == 3,
                outlineWidth = col("outline", 16)?.toFloatOrNull() ?: 2f,
                shadowDepth = col("shadow", 17)?.toFloatOrNull() ?: 0f,
                alignment = (col("alignment", 18)?.toIntOrNull() ?: 2).coerceIn(1, 9),
                marginL = col("marginl", 19)?.toIntOrNull() ?: 15,
                marginR = col("marginr", 20)?.toIntOrNull() ?: 15,
                marginV = col("marginv", 21)?.toIntOrNull() ?: 30,
                playResX = playResX,
                playResY = playResY,
                collisions = collisions,
                wrapStyle = wrapStyle,
                scaledBorderAndShadow = scaled,
              ),
            )
          }
        }
      }
      return styles.ifEmpty { listOf(AssStyleConfig(playResX = playResX, playResY = playResY, collisions = collisions, wrapStyle = wrapStyle, scaledBorderAndShadow = scaled)) }
    }
  }
}
