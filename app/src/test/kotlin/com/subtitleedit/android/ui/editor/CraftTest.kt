package com.subtitleedit.android.ui.editor
import org.junit.Assert.*
import org.junit.Test
class CraftTest {
  @Test fun boundaries(){
    val s="{\\kf15}يا {\\ko20}أهلًا"
    val parts=CraftCore.parts(s,35)
    assertEquals(s,CraftCore.render(parts))
    assertEquals(listOf(34,1),CraftCore.boundary(parts,0,99).map { it.cs })
    assertEquals(100,CraftCore.parts("歌 يا هلا",100).sumOf { it.cs })
  }
  @Test fun frames(){
    val t=CraftCore.times("Assume 25\n1,2,50",3)
    assertEquals(listOf(0L,40L,60L,80L),t)
    assertEquals(t,CraftCore.times("# timecode format v2\n0\n40\n60\n80",0))
    assertEquals(60L,CraftCore.nearest(t,57,3))
    assertEquals(57L,CraftCore.nearest(t,57,2))
    assertTrue(runCatching { CraftCore.times("100\n99",0) }.isFailure)
  }
  @Test fun paths(){
    assertEquals("m 1 2 l 4 2 l 4 7 l 1 2",CraftCore.svg("M1 2h3v5z"))
    assertTrue(runCatching { CraftCore.svg("M1 2 A5 6") }.isFailure)
    assertEquals("{\\b1}{\\pos(1,2)}A",CraftCore.override("{\\b1\\move(1,2,3,4)}A","\\pos(1,2)"))
  }
}
