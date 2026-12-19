package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.SubtitleFormat

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShiftTimingsDialog(
  hasSelectedCue: Boolean,
  onDismiss: () -> Unit,
  onApply: (deltaMs: Long, fromSelectedOnly: Boolean) -> Unit,
) {
  var deltaText by remember { mutableStateOf("500") }
  var fromSelectedOnly by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Shift / Sync Timings","إزاحة التوقيت ومزامنته")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = deltaText,
          onValueChange = { deltaText = it },
          label = { Text(tr("Offset in milliseconds (e.g. -500 or 1000)","الإزاحة بالمللي ثانية، مثل ‎-500 أو 1000")) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(-1000L, -500L, -100L, 100L, 500L, 1000L).forEach { preset ->
            val label = if (preset > 0) tr("+${preset}ms","+${preset} مللي ثانية") else tr("${preset}ms","${preset} مللي ثانية")
            FilterChip(
              selected = deltaText == preset.toString(),
              onClick = { deltaText = preset.toString() },
              label = { Text(label) },
            )
          }
        }
        if (hasSelectedCue) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = fromSelectedOnly,
              onCheckedChange = { fromSelectedOnly = it },
            )
            Text(tr("Apply from selected cue onward","التطبيق من السطر المحدد حتى النهاية"))
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val delta = deltaText.trim().toLongOrNull() ?: 0L
          if (delta != 0L) {
            onApply(delta, fromSelectedOnly)
          }
          onDismiss()
        },
      ) {
        Text(tr("Apply","تطبيق"))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel","إلغاء")) }
    },
  )
}

@Composable
fun FindReplaceDialog(
  onDismiss: () -> Unit,
  onReplaceAll: (query: String, replacement: String, matchCase: Boolean) -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var replacement by remember { mutableStateOf("") }
  var matchCase by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Find & Replace","بحث واستبدال")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text(tr("Find","بحث")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = replacement,
          onValueChange = { replacement = it },
          label = { Text(tr("Replace with","استبدال بـ")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = matchCase, onCheckedChange = { matchCase = it })
          Text(tr("Match case","مطابقة حالة الأحرف"))
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (query.isNotEmpty()) {
            onReplaceAll(query, replacement, matchCase)
          }
          onDismiss()
        },
      ) {
        Text(tr("Replace All","استبدال الكل"))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel","إلغاء")) }
    },
  )
}

@Composable
fun ExportFormatDialog(
  currentFormat: SubtitleFormat,
  onDismiss: () -> Unit,
  onSelectFormat: (SubtitleFormat) -> Unit,
) {
  var selected by remember { mutableStateOf(currentFormat) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Export Subtitles As","تصدير الترجمة بصيغة")) },
    text = {
      Column {
        SubtitleFormat.entries.forEach { format ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            RadioButton(
              selected = selected == format,
              onClick = { selected = format },
            )
            Text(format.displayName)
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onSelectFormat(selected)
          onDismiss()
        },
      ) {
        Text(tr("Save","حفظ"))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel","إلغاء")) }
    },
  )
}
