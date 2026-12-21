package com.subtitleedit.android.ui.editor

internal enum class Panel(val initial: Int, val min: Int, val max: Int) {
  TOOLS(60, 60, 96), VIDEO(330, 230, 880), WAVE(154, 130, 460),
  LINES(230, 100, 960), TEXT(245, 180, 720)
}

internal data class PanelPlan(
  val lanes: List<List<Panel>>,
  val sizes: List<Int> = Panel.entries.map { it.initial },
  val split: Int = 50,
  val wave: Boolean = true,
) {
  fun size(panel: Panel) = sizes[panel.ordinal]
  fun resize(panel: Panel, height: Int) = copy(sizes = sizes.toMutableList().apply {
    this[panel.ordinal] = height.coerceIn(panel.min, panel.max)
  })

  // Only the standard list or video stretches. Explicit user heights take priority.
  fun heights(panels: List<Panel>, height: Int, hasVideo: Boolean): Map<Panel, Int> {
    val heights = panels.associateWith { if (it == Panel.VIDEO && !hasVideo) 90 else size(it) }.toMutableMap()
    val free = height - heights.values.sum()
    val flexible = listOf(Panel.LINES, Panel.VIDEO).firstOrNull {
      it in panels && size(it) == it.initial && (it != Panel.VIDEO || hasVideo)
    }
    if (flexible != null) heights[flexible] = (size(flexible) + free).coerceIn(flexible.min, flexible.max)
    return heights
  }

  fun move(panel: Panel, lane: Int, insertion: Int): PanelPlan {
    val oldIndex = lanes[lane].indexOf(panel)
    val target = insertion - if (oldIndex in 0 until insertion) 1 else 0
    val result = lanes.map { it.filterNot { item -> item == panel }.toMutableList() }
    result[lane].add(target.coerceIn(0, result[lane].size), panel)
    return copy(lanes = result)
  }

  fun columns(two: Boolean): PanelPlan {
    if (two == (lanes.size == 2)) return this
    val order = lanes.flatten()
    return copy(lanes = if (two) listOf(order.take(3), order.drop(3)) else listOf(order))
  }

  fun encode() = listOf(lanes.joinToString("/") { it.joinToString(",") },
    sizes.joinToString(","), split, wave).joinToString("|")

  companion object {
    fun initial(wide: Boolean) = PanelPlan(listOf(Panel.entries.toList())).columns(wide)
    fun restore(raw: String?, wide: Boolean): PanelPlan? = runCatching {
      val fields = requireNotNull(raw).split('|')
      val lanes = fields[0].split('/').map { lane -> lane.split(',').map { Panel.valueOf(it) } }
      require(lanes.size in 1..(if (wide) 2 else 1) && lanes.flatten().sortedBy { it.ordinal } == Panel.entries)
      val sizes = fields[1].split(',').map { it.toInt() }
      require(sizes.size == Panel.entries.size)
      require(Panel.entries.all { sizes[it.ordinal] in it.min..it.max })
      PanelPlan(lanes, sizes, fields[2].toInt().coerceIn(25,75), fields[3].toBooleanStrict())
    }.getOrNull()
  }
}
