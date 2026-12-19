package com.subtitleedit.android.subtitle

import org.junit.Assert.*
import org.junit.Test

class SeaToolsTest {
  @Test fun arabicCleanupProtectsAss() {
    val tags = """{\pos(200,300)\fnسَلام}"""
    assertEquals(tags + "مرحبا، كيف حالك؟ 1,000", TextTools.cleanup(tags + "مَرْحَـبًا, كيف حالك? 1,000", true,true,true))
  }
  @Test fun matchOriginalAfterLineDeletion() {
    val first = SubtitleCue(1,1,0,800,"A")
    val second = SubtitleCue(2,2,1200,1800,"B")
    assertEquals("B",TextTools.sourceFor(second.copy(index=1),listOf(first,second)))
  }
  @Test fun wholeWordAndCaptureGroups() {
    val line = SubtitleCue(1,1,0,800,"كل الكل كل")
    assertEquals("تم الكل تم",TextTools.replace(listOf(line),"كل","تم",true,false,true).first().text)
    assertEquals("[كل] ال[كل] [كل]",TextTools.replace(listOf(line),"(كل)","[$1]",true,true,false).first().text)
  }
  @Test fun comparePreviewBuilds() {
    assertTrue(UpdateChecker.isNewerVersion("v0.17.0-alpha.10","0.17.0-alpha.2"))
    assertTrue(UpdateChecker.isNewerVersion("0.17.0","0.17.0-alpha.4"))
    assertFalse(UpdateChecker.isNewerVersion("0.17.0-alpha.4","0.17.0"))
  }
}
