package com.subtitleedit.android.ui.editor

import org.junit.Assert.*
import org.junit.Test

class PanelPlanTest {
  @Test fun compactWaveformAndPersistence() {
    val plan = PanelPlan.initial(false).move(Panel.WAVE,0,1)
    assertEquals(listOf(Panel.TOOLS, Panel.WAVE, Panel.VIDEO, Panel.LINES, Panel.TEXT), plan.lanes.single())
    assertEquals(plan,PanelPlan.restore(plan.encode(),false))
    assertEquals(PanelPlan.initial(false),plan.move(Panel.WAVE,0,3))
    assertNull(PanelPlan.restore("broken",false))
    assertNull(PanelPlan.restore(PanelPlan.initial(true).encode(),false))
  }
  @Test fun compactLayoutUsesFreeSpaceButHonorsUserHeights() {
    val panels = Panel.entries.filterNot { it == Panel.WAVE }
    val plan = PanelPlan.initial(false)
    assertEquals(530,plan.heights(panels,530,false).values.sum())
    assertEquals(350,plan.resize(Panel.LINES,350).heights(panels,530,false)[Panel.LINES])
    assertEquals(Panel.LINES.min,plan.heights(panels,200,true)[Panel.LINES])
  }
  @Test fun allMovesPreserveEveryPanelAndSizeLimits() {
    val source = PanelPlan.initial(true)
    for (panel in Panel.entries) for (lane in source.lanes.indices) {
      for (position in 0..source.lanes[lane].size) {
        val moved = source.move(panel,lane,position)
        assertEquals(moved, PanelPlan.restore(moved.encode(),true))
        assertEquals(panel.min, moved.resize(panel,-1).size(panel))
        assertEquals(panel.max, moved.resize(panel,9999).size(panel))
      }
    }
  }
}
