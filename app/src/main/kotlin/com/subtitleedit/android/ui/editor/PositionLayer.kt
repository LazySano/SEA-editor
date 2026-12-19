package com.subtitleedit.android.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.AssStyleConfig
import kotlin.math.roundToInt

internal fun positionTag(text: String, x: Int, y: Int): String {
  val tag = "\\pos($x,$y)"
  val existing = Regex("""\\pos\s*\([^)]*\)""")
  return if (existing.containsMatchIn(text)) existing.replace(text) { tag } else "{$tag}$text"
}

@Composable
internal fun PositionLayer(modifier: Modifier, style: AssStyleConfig, apply: (Int,Int) -> Unit) {
  var point by remember { mutableStateOf<Offset?>(null) }
  val commit by rememberUpdatedState(apply)
  Canvas(modifier.pointerInput(style) {
    detectTapGestures { p ->
      commit((p.x / size.width * style.playResX).roundToInt(), (p.y / size.height * style.playResY).roundToInt())
    }
  }.pointerInput(style) {
    detectDragGestures(onDragStart = { point = it }, onDragEnd = {
      point?.let { p -> commit((p.x / size.width * style.playResX).roundToInt(), (p.y / size.height * style.playResY).roundToInt()) }
      point = null
    }, onDragCancel = { point = null }) { change, _ ->
      change.consume()
      point = Offset(change.position.x.coerceIn(0f,size.width.toFloat()),change.position.y.coerceIn(0f,size.height.toFloat()))
    }
  }) {
    for (n in 1..2) {
      val x = size.width*n/3f
      val y = size.height*n/3f
      drawLine(Color.White.copy(alpha=0.35f),Offset(x,0f),Offset(x,size.height),1.dp.toPx())
      drawLine(Color.White.copy(alpha=0.35f),Offset(0f,y),Offset(size.width,y),1.dp.toPx())
    }
    point?.let { p ->
      drawCircle(Color.Black,8.dp.toPx(),p)
      drawCircle(Color(0xff62f4db),5.dp.toPx(),p)
    }
  }
}
