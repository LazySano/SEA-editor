package com.subtitleedit.android.subtitle

import java.io.InputStream

object SubtitleInput {
  val types get() = arrayOf("application/x-subrip", "text/srt", "text/vtt",
    "text/x-ssa", "text/x-ass", "application/x-ass", "application/x-ssa", "text/plain")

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
