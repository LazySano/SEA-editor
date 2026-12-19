package com.subtitleedit.android.subtitle

import org.junit.Assert.*
import org.junit.Test

class QualityCheckTest {
  @Test fun nestedOverlapsAndRepeats() {
    val cues = listOf(SubtitleCue(1, 1, 0, 8000, "A"), SubtitleCue(2, 2, 500, 1000, "B"),
      SubtitleCue(3, 3, 2000, 3000, "B"))
    val rows = QualityCheck.inspect(SubtitleDocument(cues = cues), 25)
    assertEquals(listOf(2, 3), rows.map { it.cue.index })
    assertTrue(rows.last().issues.containsAll(listOf("Overlap", "Repeated text")))
  }

  @Test fun ignoreTagsAndCountUnicode() {
    val cue = SubtitleCue(1, 1, 0, 1000, "{\\b1}🌊")
    assertTrue(QualityCheck.inspect(SubtitleDocument(cues = listOf(cue)), 1, 1).isEmpty())
  }
}
