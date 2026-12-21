package com.subtitleedit.android.subtitle

import java.io.InputStream

object SubtitleInput {
  // SAF providers can report .ass as octet-stream, unknown, or even a vendor MIME.
  val types get() = arrayOf("text/*", "application/x-subrip", "application/srt", "application/x-srt",
    "application/x-ass", "application/x-ssa", "application/ass", "application/vtt",
    "application/octet-stream", "binary/octet-stream", "application/x-extension-ass", "application/bin", "application/x-binary", "application/unknown")

  fun open(input: InputStream, displayName: String): Pair<String,String> {
    val name = displayName.substringAfterLast('/').substringAfterLast('\\').trim()
    val known = SubtitleFormat.fromFileName(name)
    val ext = name.substringAfterLast('.', "").lowercase()
    require(known != null || ext in setOf("", "bin", "txt", "dat")) { "Unsupported subtitle" }
    val text = read(input, if (known == null) "probe.ass" else name)
    val trimmed = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
    val format = when {
      trimmed.startsWith("WEBVTT", true) -> SubtitleFormat.VTT
      trimmed.lineSequence().any { it.trim().equals("[Events]",true) || it.trim().equals("[Script Info]",true) } -> SubtitleFormat.ASS
      Regex("""(?m)^\s*(?:\d+:)?\d\d:\d\d[,.]\d{1,3}\s*-->\s*(?:\d+:)?\d\d:\d\d[,.]\d{1,3}""").containsMatchIn(trimmed) ->
        if (known == SubtitleFormat.VTT) known else SubtitleFormat.SRT
      else -> error("Unsupported subtitle")
    }
    val stem = if (known != null || ext.isNotEmpty()) name.substringBeforeLast('.') else name
    val file = when {
      known == format -> name
      SubtitleFormat.fromFileName(stem) == format -> stem
      else -> stem.ifBlank { "subtitle" } + "." + format.extension
    }
    return file to text
  }

  fun read(input: InputStream, name: String, limit: Int = 16 * 1024 * 1024): String {
    require(SubtitleFormat.fromFileName(name) != null) { "Choose ASS, SRT or VTT. For MKV use Load Video or Extract from MKV." }
    val reader = input.bufferedReader()
    val text = StringBuilder()
    val buffer = CharArray(8192)
    while (true) {
      val n = reader.read(buffer)
      if (n < 0) break
      require(n <= limit - text.length && (0 until n).none { buffer[it] == '\u0000' }) {
        "Invalid or oversized subtitle file"
      }
      text.append(buffer, 0, n)
    }
    return text.toString()
  }
}
