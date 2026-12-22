package com.subtitleedit.android.ui.batch

import com.subtitleedit.android.ui.theme.tr

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun AdvancedColorPickerDialog(
  title: String,
  initialArgb: Int,
  onDismiss: () -> Unit,
  showAlpha: Boolean = true,
  onConfirm: (Int) -> Unit,
) {
  val initialHsv = remember(initialArgb) {
    FloatArray(3).also { AndroidColor.colorToHSV(initialArgb, it) }
  }
  var hue by remember { mutableFloatStateOf(initialHsv[0]) }       // 0..360
  var sat by remember { mutableFloatStateOf(initialHsv[1]) }       // 0..1
  var value by remember { mutableFloatStateOf(initialHsv[2]) }     // 0..1
  var alpha by remember { mutableIntStateOf((initialArgb ushr 24) and 0xFF) }

  fun currentArgb(): Int {
    val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
    return (alpha shl 24) or (rgb and 0x00FFFFFF)
  }

  val argb = currentArgb()
  val r = (argb ushr 16) and 0xFF
  val g = (argb ushr 8) and 0xFF
  val b = argb and 0xFF

  var hexText by remember(argb) {
    mutableStateOf(String.format(Locale.US, "#%02X%02X%02X", r, g, b))
  }
  var rText by remember(argb) { mutableStateOf(r.toString()) }
  var gText by remember(argb) { mutableStateOf(g.toString()) }
  var bText by remember(argb) { mutableStateOf(b.toString()) }

  fun updateFromRgb(newR: Int, newG: Int, newB: Int) {
    val hsv = FloatArray(3)
    AndroidColor.RGBToHSV(
      newR.coerceIn(0, 255),
      newG.coerceIn(0, 255),
      newB.coerceIn(0, 255),
      hsv,
    )
    hue = hsv[0]
    sat = hsv[1]
    value = hsv[2]
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // 2D Hue (horizontal) x Saturation (vertical) + Brightness (Value) bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Hue x Saturation canvas
          Canvas(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(RoundedCornerShape(8.dp))
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
              .pointerInput(Unit) {
                detectTapGestures { offset ->
                  hue = ((offset.x / size.width) * 360f).coerceIn(0f, 360f)
                  sat = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                }
              }
              .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                  change.consume()
                  hue = ((change.position.x / size.width) * 360f).coerceIn(0f, 360f)
                  sat = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                }
              },
          ) {
            val hueColors = listOf(
              Color.Red,
              Color.Yellow,
              Color.Green,
              Color.Cyan,
              Color.Blue,
              Color.Magenta,
              Color.Red,
            )
            drawRect(brush = Brush.horizontalGradient(hueColors))
            drawRect(
              brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.White),
              ),
            )
            val cx = (hue / 360f) * size.width
            val cy = (1f - sat) * size.height
            drawCircle(
              color = Color.Black,
              radius = 8.dp.toPx(),
              center = Offset(cx, cy),
              style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
              color = Color.White,
              radius = 6.dp.toPx(),
              center = Offset(cx, cy),
              style = Stroke(width = 1.5.dp.toPx()),
            )
          }

          // Vertical Value (Brightness) slider
          Canvas(
            modifier = Modifier
              .width(26.dp)
              .fillMaxHeight()
              .clip(RoundedCornerShape(8.dp))
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
              .pointerInput(Unit) {
                detectTapGestures { offset ->
                  value = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                }
              }
              .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                  change.consume()
                  value = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                }
              },
          ) {
            val fullColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, 1f)))
            drawRect(brush = Brush.verticalGradient(listOf(fullColor, Color.Black)))
            val cy = (1f - value) * size.height
            drawCircle(
              color = Color.White,
              radius = 6.dp.toPx(),
              center = Offset(size.width / 2f, cy),
              style = Stroke(width = 2.dp.toPx()),
            )
          }

          // Live preview swatch
          Box(
            modifier = Modifier
              .width(36.dp)
              .fillMaxHeight()
              .clip(RoundedCornerShape(8.dp))
              .background(Color(argb))
              .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
          )
        }

        // Hex input
        OutlinedTextField(
          value = hexText,
          onValueChange = { input ->
            hexText = input
            val cleaned = input.trim().removePrefix("#")
            if (cleaned.length == 6) {
              cleaned.toIntOrNull(16)?.let { rgb ->
                updateFromRgb((rgb ushr 16) and 0xFF, (rgb ushr 8) and 0xFF, rgb and 0xFF)
              }
            }
          },
          label = { Text(tr("Hex (#RRGGBB)","لون سداسي (#RRGGBB)")) },
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        // R / G / B numeric inputs
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = rText,
            onValueChange = {
              rText = it
              it.toIntOrNull()?.let { nr -> updateFromRgb(nr, g, b) }
            },
            label = { Text(tr("Red","أحمر")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = gText,
            onValueChange = {
              gText = it
              it.toIntOrNull()?.let { ng -> updateFromRgb(r, ng, b) }
            },
            label = { Text(tr("Green","أخضر")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = bText,
            onValueChange = {
              bText = it
              it.toIntOrNull()?.let { nb -> updateFromRgb(r, g, nb) }
            },
            label = { Text(tr("Blue","أزرق")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
        }

        // Opacity / Alpha slider
        if (showAlpha) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Text(tr("Alpha ($alpha)","الشفافية ($alpha)"), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(72.dp))
          Slider(
            value = alpha.toFloat(),
            onValueChange = { alpha = it.toInt().coerceIn(0, 255) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(currentArgb()) }) {
        Text(tr("OK","موافق"))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(tr("Cancel","إلغاء"))
      }
    },
  )
}
