package com.subtitleedit.android.ui.editor

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subtitleedit.android.ui.theme.tr
import kotlin.math.roundToInt

private fun Panel.title() = when (this) {
  Panel.VIDEO -> tr("Video", "الفيديو")
  Panel.WAVE -> tr("Waveform", "الموجة الصوتية")
  Panel.LINES -> tr("Dialogue", "الحوارات")
  Panel.TEXT -> tr("Text editor", "محرّر النص")
  Panel.TOOLS -> tr("Toolbar", "شريط الأدوات")
}

private fun Panel.icon() = when (this) {
  Panel.VIDEO -> Icons.Default.Movie
  Panel.WAVE -> Icons.Default.GraphicEq
  Panel.LINES -> Icons.Default.Subtitles
  Panel.TEXT -> Icons.Default.Edit
  Panel.TOOLS -> Icons.Default.Tune
}

private data class Drop(val lane: Int, val insertion: Int)

@Composable
internal fun LayoutDesigner(initial: PanelPlan?, wide: Boolean, dismiss: () -> Unit, save: (PanelPlan?) -> Unit) {
  var draft by remember(wide) { mutableStateOf(initial ?: PanelPlan.initial(wide)) }
  var selected by remember { mutableStateOf(Panel.VIDEO) }
  var moving by remember { mutableStateOf<Panel?>(null) }
  var pointer by remember { mutableStateOf(Offset.Zero) }
  var drop by remember { mutableStateOf<Drop?>(null) }
  val bounds = remember { mutableMapOf<Panel,Rect>() }
  val lanes = remember { mutableMapOf<Int,Rect>() }
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  var reset by remember { mutableStateOf(false) }
  Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
      Column(Modifier.safeDrawingPadding().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = dismiss) { Icon(Icons.Default.Close, tr("Cancel","إلغاء")) }
          Text(tr("Customize layout","تخصيص التخطيط"), Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Button(enabled = draft.lanes.none { it.isEmpty() }, onClick = { save(draft) }) {
            Text(tr("Apply","تطبيق"))
          }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (wide) FilterChip(selected = draft.lanes.size == 2,
            onClick = { draft = draft.columns(draft.lanes.size == 1) },
            label = { Text(tr("Two columns","عمودان")) })
          FilterChip(selected = draft.wave, onClick = { draft = draft.copy(wave = !draft.wave) },
            label = { Text(tr("Show waveform","إظهار الموجة")) },
            leadingIcon = { if (draft.wave) Icon(Icons.Default.Check, null) })
          TextButton(onClick = { reset = true }) { Text(tr("Restore default","استعادة الافتراضي")) }
        }
        Text(tr("Drag a panel to an edge. Select it to adjust height.",
          "اسحب اللوحة إلى الحافة المطلوبة. حدّدها لتغيير ارتفاعها."),
          style = MaterialTheme.typography.bodySmall)
        val colors = MaterialTheme.colorScheme
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp)) {
          var board by remember { mutableStateOf(Rect.Zero) }
          val available = maxHeight
          val minSplit = (32000f / (maxWidth.value - 32f).coerceAtLeast(1f)).roundToInt().coerceIn(25,50)
          val density = LocalDensity.current
          val pixels = with(density) { (maxWidth - 32.dp).toPx().coerceAtLeast(1f) }
          Row(Modifier.fillMaxWidth().onGloballyPositioned { board = it.boundsInRoot() }.verticalScroll(rememberScrollState())
            .height(maxOf(available, 58.dp * draft.lanes.maxOf { it.size }))) {
            draft.lanes.forEachIndexed { lane, items ->
              if (lane == 1) {
                Box(Modifier.width(32.dp).fillMaxHeight().testTag("layout-divider")
                  .pointerInput(rtl,pixels) {
                    var fraction = 0f
                    detectDragGestures(onDragStart = { fraction = draft.split.toFloat() }) { change, delta ->
                      change.consume()
                      fraction = (fraction + delta.x * (if (rtl) -100 else 100) / pixels).coerceIn(minSplit.toFloat(),100f - minSplit)
                      draft = draft.copy(split = fraction.roundToInt())
                    }
                  }, contentAlignment = Alignment.Center) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${draft.split}%", style = MaterialTheme.typography.labelSmall)
                    Icon(Icons.Default.DragIndicator, tr("Column width","عرض العمود"))
                  }
                }
              }
              Column(Modifier.weight(if (lane == 0) draft.split.toFloat() else 100f - draft.split)
                .fillMaxHeight().onGloballyPositioned { lanes[lane] = it.boundsInRoot() }
                .background(colors.surfaceContainerLow, MaterialTheme.shapes.large)) {
                if (items.isEmpty()) Box(Modifier.fillMaxSize().background(
                  if (drop?.lane == lane) colors.primaryContainer else colors.surfaceContainer),
                  contentAlignment = Alignment.Center) { Text(tr("Drop here","أفلت هنا")) }
                items.forEachIndexed { index, panel ->
                  key(panel) {
                    val active = selected == panel
                    val before = drop == Drop(lane,index)
                    val after = index == items.lastIndex && drop == Drop(lane,index+1)
                    val weight = 1f + draft.size(panel) / 460f
                    Box(Modifier.weight(weight).fillMaxWidth().onGloballyPositioned { bounds[panel] = it.boundsInRoot() }) {
                      Surface(onClick = { selected = panel }, shape = MaterialTheme.shapes.large,
                        color = when {
                          moving == panel -> colors.tertiaryContainer
                          active -> colors.primaryContainer
                          else -> colors.surfaceContainerHighest
                        },
                        modifier = Modifier.padding(vertical = 3.dp).fillMaxSize().testTag("layout-${panel.name}")
                          .pointerInput(panel, wide) {
                            var cursor = Offset.Zero
                            detectDragGestures(onDragStart = { pos ->
                              selected = panel
                              moving = panel
                              cursor = bounds.getValue(panel).topLeft + pos
                              pointer = cursor
                            }, onDragCancel = { moving = null; drop = null }, onDragEnd = {
                              drop?.let { draft = draft.move(panel, it.lane, it.insertion) }
                              moving = null
                              drop = null
                            }) { change, delta ->
                              change.consume()
                              cursor += delta
                              pointer = cursor
                              val dest = draft.lanes.indices.minBy { kotlin.math.abs(lanes.getValue(it).center.x - cursor.x) }
                              drop = Drop(dest, draft.lanes[dest].count { cursor.y > bounds.getValue(it).center.y })
                            }
                          }) {
                        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                          Icon(panel.icon(), null)
                          Text(panel.title(), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                          Icon(Icons.Default.DragHandle, tr("Move","نقل"))
                        }
                      }
                      if (before || after) Box(Modifier.align(if (before) Alignment.TopCenter else Alignment.BottomCenter)
                        .fillMaxWidth().height(4.dp).background(colors.primary))
                    }
                  }
                }
              }
            }
          }
          moving?.let { panel ->
            Surface(shape = MaterialTheme.shapes.medium, color = colors.inverseSurface,
              modifier = Modifier.absoluteOffset {
                androidx.compose.ui.unit.IntOffset(
                  (pointer.x - board.left - 60.dp.toPx()).roundToInt().coerceIn(0,(board.width - 120.dp.toPx()).toInt().coerceAtLeast(0)),
                  (pointer.y - board.top - 44.dp.toPx()).roundToInt().coerceIn(0,(board.height - 38.dp.toPx()).toInt().coerceAtLeast(0)))
              }) {
              Text(panel.title(), modifier = Modifier.padding(horizontal = 12.dp,vertical = 6.dp))
            }
          }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Text(selected.title(), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Slider(value = draft.size(selected).toFloat(), onValueChange = {
            draft = draft.resize(selected, it.roundToInt())
          }, valueRange = selected.min.toFloat()..selected.max.toFloat(),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp).testTag("panel-height"))
          Text(if (selected in listOf(Panel.VIDEO,Panel.LINES) && draft.size(selected) == selected.initial)
            tr("Auto","تلقائي") else "${draft.size(selected)} dp", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
    if (reset) AlertDialog(onDismissRequest = { reset = false },
      title = { Text(tr("Restore this screen’s layout?", "استعادة التخطيط الافتراضي لهذا المقاس؟")) },
      confirmButton = { TextButton(onClick = { save(null) }) { Text(tr("Restore","استعادة")) } },
      dismissButton = { TextButton(onClick = { reset = false }) { Text(tr("Cancel","إلغاء")) } })
  }
}

@Composable
internal fun CustomWorkspace(plan: PanelPlan, visible: Set<Panel>, ime: Boolean, hasVideo: Boolean,
                             render: @Composable (Panel, Int) -> Unit) {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val height = maxHeight.value.toInt()
    val lanes = plan.lanes.map { it.filter(visible::contains) }
    val minShare = (320f / maxWidth.value.coerceAtLeast(1f)).coerceAtMost(.5f)
    val share = (plan.split / 100f).coerceIn(minShare, 1f - minShare)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      lanes.forEachIndexed { i, panels ->
        key(i) {
          if (panels.isNotEmpty()) {
            val heights = plan.heights(panels, height, hasVideo)
            Column(Modifier.weight(if (i == 0) share else 1f - share).fillMaxHeight()
              .verticalScroll(rememberScrollState())) {
              panels.forEach { panel ->
                key(panel) {
                  val h = if (ime && panel == Panel.TEXT) maxOf(height, plan.size(panel))
                    else heights.getValue(panel)
                  Box(Modifier.fillMaxWidth().height(h.dp).clipToBounds().testTag("workspace-${panel.name}")) {
                    render(panel,h)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
