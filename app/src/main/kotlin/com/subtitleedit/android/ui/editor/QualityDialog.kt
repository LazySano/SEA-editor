package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun QualityDialog(doc: SubtitleDocument, cps: Int, close: () -> Unit, select: (SubtitleCue) -> Unit) {
  var dialogue by remember { mutableStateOf(false) }
  var extra by remember { mutableStateOf(false) }
  val findings by produceState<List<Finding>?>(null, doc, cps, dialogue, extra) {
    value = withContext(Dispatchers.Default) { QualityCheck.inspect(doc, cps, dialogueOnly = dialogue, extraChecks = extra) }
  }
  AlertDialog(onDismissRequest = close, title = { Text(tr("Quality check","فحص الجودة")) },
    text = {
      val rows = findings
      if (rows == null) LinearProgressIndicator()
      else Column {
        FilterChip(selected = dialogue, onClick = { dialogue = !dialogue }, label = { Text(tr("Skip ASS effects","تجاهل مؤثرات ASS")) })
        FilterChip(selected = extra, onClick = { extra = !extra }, label = { Text(tr("Duration, gaps and spacing","المدد والفواصل والمسافات")) })
        Text(tr("Flagged lines  ${rows.size} / ${doc.cues.size}","أسطر تحتاج للمراجعة  ${rows.size} / ${doc.cues.size}"))
        LazyColumn(Modifier.heightIn(max = 400.dp)) {
          items(rows) { row ->
            ListItem(
              headlineContent = { Text("#${row.cue.index}  ${row.issues.joinToString(" · ") { com.subtitleedit.android.ui.theme.localized(it) }}") },
              supportingContent = { Text(row.cue.text, maxLines = 2) },
              modifier = Modifier.clickable { select(row.cue) }
            )
          }
        }
      }
    }, confirmButton = { TextButton(onClick = close) { Text(tr("Close","إغلاق")) } })
}
