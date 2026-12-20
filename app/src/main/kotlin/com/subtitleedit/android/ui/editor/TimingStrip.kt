package com.subtitleedit.android.ui.editor

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.subtitle.TimeUtils
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.*
import kotlin.math.*

internal fun slideInterval(start: Long, end: Long, delta: Long, mode: Int, limit: Long): Pair<Long, Long> {
  val min = minOf(10L, (end-start).coerceAtLeast(1))
  return when (mode) {
    -1 -> (start + delta).coerceIn(0L, (end - min).coerceAtLeast(0L)) to end
    1 -> start to (end + delta).coerceIn(start + min, maxOf(limit, start + min))
    else -> {
      val shift = delta.coerceIn(-start, maxOf(0L, limit - end))
      start + shift to end + shift
    }
  }
}

@Composable
internal fun TimingStrip(uri: Uri, cue: SubtitleCue, position: Long, seek: (Long) -> Unit,
                         panelHeight: Int? = null, apply: (Long, Long) -> Unit) {
  val ctx = LocalContext.current.applicationContext
  val colors = MaterialTheme.colorScheme
  var zoom by remember { mutableIntStateOf(1) }
  var snap by remember { mutableStateOf(false) }
  val start = cue.startTimeMs.coerceAtLeast(0L)
  val end = cue.endTimeMs.coerceAtLeast(start + 10)
  val margin = 2000L / zoom
  val span = end - start + 2 * margin
  val left = (start - margin).coerceAtLeast(0L)
  var draft by remember(cue.id, start, end) { mutableStateOf<Pair<Long,Long>?>(null) }
  val from = draft?.first ?: start
  val until = draft?.second ?: end
  var frames by remember(uri,left,span) { mutableStateOf(emptyList<Long>()) }
  LaunchedEffect(uri,left,span) {
    delay(320)
    try { frames = withContext(Dispatchers.IO) { syncFrames(ctx, uri, left, span) } }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { frames = emptyList() }
  }
  var peaks by remember(uri,left,span) { mutableStateOf<FloatArray?>(null) }
  var error by remember(uri,left,span) { mutableStateOf(false) }
  LaunchedEffect(uri,left,span) {
    if (span > 60000L) { error = true; return@LaunchedEffect }
    delay(220)
    try { peaks = withContext(Dispatchers.IO) { audioPeaks(ctx,uri,left,span) } }
    catch (e: CancellationException) { throw e }
    catch (e: Exception) { error = true }
  }
  val samples = peaks
  val gain = remember(samples) { max(0.02f, samples?.maxOrNull() ?: 1f) }
  fun snapped(ms: Long): Long {
    if (!snap || samples == null) return ms
    val nearest = samples.indices.filter { i ->
      i > 0 && abs(left + i * span / samples.size - ms) <= 140 &&
        (samples[i] < gain * 0.08f) != (samples[i-1] < gain * 0.08f)
    }.minByOrNull { abs(left + it * span / samples.size - ms) } ?: return ms
    return left + nearest * span / samples.size
  }
  Surface(color = colors.surfaceContainer, shape = MaterialTheme.shapes.medium,
    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(TimeUtils.formatCompact(from) + " — " + TimeUtils.formatCompact(until),
          Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        TextButton(onClick = { zoom = if (zoom == 4) 1 else zoom * 2 }) { Text("×$zoom") }
        FilterChip(selected = snap, enabled = samples != null, onClick = { snap = !snap },
          label = { Text(tr("Snap","محاذاة")) })
      }
      Canvas(Modifier.fillMaxWidth().height(if (panelHeight == null) 68.dp else (panelHeight - 90).coerceAtLeast(48).dp)
        .pointerInput(left, span) {
          detectTapGestures { point -> seek(left + (point.x / size.width * span).roundToLong()) }
        }
        .pointerInput(cue.id, start, end, zoom, samples, snap) {
          var mode = 0
          var pixels = 0f
          detectDragGestures(
            onDragStart = { pos ->
              pixels = 0f
              val a = (start-left).toFloat()/span * size.width
              val b = (end-left).toFloat()/span * size.width
              val range = min(22.dp.toPx(), (b-a)/3f)
              mode = when {
                pos.x <= a + range -> -1
                pos.x >= b - range -> 1
                else -> 0
              }
            },
            onDragCancel = { draft = null },
            onDragEnd = {
              draft?.let { if (it.first != start || it.second != end) apply(it.first,it.second) }
              draft = null
            }
          ) { change, drag ->
            change.consume()
            pixels += drag.x
            val anchor = if (mode == 1) end else start
            val delta = snapped(anchor + (pixels/size.width*span).roundToLong()) - anchor
            draft = slideInterval(start-left,end-left,delta,mode,span).let { it.first+left to it.second+left }
          }
        }) {
        fun x(ms: Long) = (ms-left).toFloat()/span * size.width
        val mid = size.height/2
        drawRect(colors.secondary.copy(alpha = 0.18f), Offset(x(from),0f),Size(x(until)-x(from),size.height))
        drawLine(colors.outlineVariant,Offset(0f,mid),Offset(size.width,mid))
        samples?.forEachIndexed { i, level ->
          val px = size.width*i/samples.size
          val dy = level/gain * mid
          drawLine(colors.primary, Offset(px,mid-dy),Offset(px,mid+dy), max(1f,size.width/samples.size*0.8f))
        }
        frames.forEach { ms ->
          drawLine(colors.tertiary, Offset(x(ms),0f),Offset(x(ms),12.dp.toPx()),3.dp.toPx())
        }
        for (p in listOf(x(from),x(until))) {
          drawLine(colors.secondary,Offset(p,0f),Offset(p,size.height),3.dp.toPx())
          drawLine(colors.secondary,Offset(p,mid-10.dp.toPx()),Offset(p,mid+10.dp.toPx()),9.dp.toPx(), StrokeCap.Round)
        }
        if (position in left..(left+span)) drawLine(colors.error,Offset(x(position),0f),Offset(x(position),size.height),2.dp.toPx())
      }
      Text(when {
        span > 60000 -> tr("Waveform limited to 60 seconds","عرض الموجة متاح لمقاطع حتى ٦٠ ثانية")
        error -> tr("Could not decode audio. Drag the handles to adjust timing.","تعذّر فك الصوت. يمكنك سحب الطرفين لضبط التوقيت.")
        samples == null -> tr("Reading audio…","جارٍ قراءة الصوت…")
        else -> tr("Drag edges to trim · Drag center to move · Tap to seek","اسحب الطرفين للضبط أو الوسط للنقل، واضغط للانتقال")
      }, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
  }
}
