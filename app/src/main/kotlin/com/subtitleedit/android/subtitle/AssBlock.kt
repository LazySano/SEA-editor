package com.subtitleedit.android.subtitle

internal object AssBlock {
  private val keys = listOf("layer", "style", "name", "marginl", "marginr", "marginv", "effect")

  fun decode(raw: String): Pair<String, Map<String, String>> {
    val parts = raw.split(',', limit = 9)
    val fields = if (parts.size == 9) keys.zip(parts.drop(1)).toMap() else emptyMap()
    val body = if (parts.size == 9) parts.last() else raw
    return body.replace("\\N", "\n").trimEnd('\u0000') to fields
  }

  fun encode(cue: SubtitleCue): String {
    val fields = keys.map { key ->
      when (key) {
        "style" -> cue.styleName.ifBlank { "Default" }
        "layer", "marginl", "marginr", "marginv" -> cue.assFields[key] ?: "0"
        else -> cue.assFields[key].orEmpty()
      }
    }
    return (listOf(cue.index.toString()) + fields + cue.text.replace("\n", "\\N")).joinToString(",")
  }
}
