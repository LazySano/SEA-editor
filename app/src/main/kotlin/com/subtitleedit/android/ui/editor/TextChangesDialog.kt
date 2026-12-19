@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.subtitleedit.android.ui.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.*

@Composable
internal fun TextChangesDialog(doc: SubtitleDocument, cleanup: Boolean, dismiss: () -> Unit, apply: (List<SubtitleCue>) -> Unit) {
  var query by remember { mutableStateOf("") }
  var replacement by remember { mutableStateOf("") }
  var a by remember { mutableStateOf(false) }
  var b by remember { mutableStateOf(false) }
  var c by remember { mutableStateOf(false) }
  val input = remember(doc, query, replacement, a, b, c) { Any() }
  var rows by remember(input) { mutableStateOf<List<SubtitleCue>?>(null) }
  var invalid by remember(input) { mutableStateOf(false) }
  LaunchedEffect(input) {
    delay(180)
    try {
      rows = withContext(Dispatchers.Default) {
        if (cleanup) doc.cues.map { cue ->
          val text = TextTools.cleanup(cue.text,a,b,c)
          if (cue.text == text) cue else cue.copy(text = text)
        } else TextTools.replace(doc.cues,query,replacement,a,b,c)
      }
    } catch (e: CancellationException) { throw e }
    catch (e: Exception) { invalid = true }
  }
  val changed = remember(rows) { rows?.filterIndexed { i, row -> row !== doc.cues[i] }.orEmpty() }
  AlertDialog(onDismissRequest = dismiss,
    title = { Text(if (cleanup) tr("Arabic cleanup","تنظيف العربية") else tr("Find and replace","بحث واستبدال")) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!cleanup) {
          OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(tr("Find","بحث")) })
          OutlinedTextField(replacement, { replacement = it }, Modifier.fillMaxWidth(), label = { Text(tr("Replace with","استبدال بـ")) })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          FilterChip(a,{ a = !a }, { Text(if (cleanup) tr("Remove vowels","حذف التشكيل") else tr("Match case","مطابقة الحالة")) })
          FilterChip(b,{ b = !b }, { Text(if (cleanup) tr("Remove kashida","حذف التطويل") else tr("Regex","تعبير نمطي")) })
          FilterChip(c,{ c = !c }, { Text(if (cleanup) tr("Punctuation","الترقيم العربي") else tr("Whole words","كلمات كاملة")) })
        }
        when {
          invalid -> Text(tr("Invalid expression or replacement","التعبير أو الاستبدال غير صالح"),color = MaterialTheme.colorScheme.error)
          rows == null -> LinearProgressIndicator()
          else -> Text(tr("Lines affected","الأسطر المتأثرة") + " · " + changed.size)
        }
        changed.take(4).forEach { cue ->
          Text("#${cue.index}  ${cue.text}", maxLines = 3, style = MaterialTheme.typography.bodyMedium)
        }
      }
    }, confirmButton = {
      Button(enabled = changed.isNotEmpty(), onClick = { rows?.let(apply); dismiss() }) { Text(tr("Apply all","تطبيق الكل")) }
    }, dismissButton = { TextButton(onClick = dismiss) { Text(tr("Cancel","إلغاء")) } })
}
