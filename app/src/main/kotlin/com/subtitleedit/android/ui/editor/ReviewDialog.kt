@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.subtitleedit.android.ui.editor

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.ui.theme.tr

@Composable
internal fun Glossary() {
  val store = LocalContext.current.getSharedPreferences("terms", Context.MODE_PRIVATE)
  var terms by remember { mutableStateOf(store.all.toSortedMap()) }
  var source by remember { mutableStateOf("") }
  var target by remember { mutableStateOf("") }
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(tr("Glossary","قاموس المصطلحات"), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedTextField(source, { source = it }, Modifier.weight(1f), label = { Text(tr("Source","الأصل")) })
      OutlinedTextField(target, { target = it }, Modifier.weight(1f), label = { Text(tr("Translation","الترجمة")) })
    }
    FilledTonalButton(onClick = {
      store.edit().putString(source.trim(), target.trim()).apply()
      terms = store.all.toSortedMap()
      source = ""
      target = ""
    }, enabled = source.isNotBlank() && target.isNotBlank()) { Text(tr("Save term","حفظ المصطلح")) }
    terms.forEach { (key, value) ->
      Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        TextButton(modifier = Modifier.weight(1f), onClick = { source = key; target = value.toString() }) {
          Text("$key  ·  $value")
        }
        TextButton(onClick = { store.edit().remove(key).apply(); terms = store.all.toSortedMap() }) { Text(tr("Remove","إزالة")) }
      }
    }
  }
}

@Composable
internal fun ReviewDialog(state: EditorUiState, close: () -> Unit, select: (Long) -> Unit, update: (Long, String) -> Unit) {
  val context = LocalContext.current
  val store = context.getSharedPreferences("review", Context.MODE_PRIVATE)
  val doc = state.document
  val cues = doc.cues
  val cue = state.selectedCue ?: cues.firstOrNull()
  val names = listOf(tr("Unmarked","غير مصنّف"),tr("Translated","مترجم"),tr("Review","للمراجعة"),
    tr("Approved","مكتمل"),tr("Hold","معلّق"))
  fun key(line: SubtitleCue) = "${doc.fileName}|${line.index}|${line.startTimeMs}"
  var revision by remember { mutableIntStateOf(0) }
  val completed = remember(doc,revision) { cues.count { store.getInt(key(it),0) == 3 } }
  val total = cues.size
  val stats = remember(doc) {
    reviewWordCount(cues) to cues.count { it.text.isBlank() }
  }
  AlertDialog(onDismissRequest = close,
    title = { Text(tr("Project review","مراجعة المشروع")) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("$completed of $total approved","المكتمل $completed من $total"))
        LinearProgressIndicator(progress = { completed.toFloat()/total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
        Text(tr("${stats.first} words · ${stats.second} blank lines","الكلمات ${stats.first} · الأسطر الفارغة ${stats.second}"))
        if (cue != null) {
          val id = key(cue)
          val index = cue.index - 1
          val status = remember(id, revision) { store.getInt(id,0) }
          var note by remember(id) { mutableStateOf(store.getString("$id:note","").orEmpty()) }
          Text("#${cue.index}  ${cue.text}", maxLines = 4)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            names.forEachIndexed { n, label ->
              FilterChip(selected = status == n, onClick = { store.edit().putInt(id,n).apply(); revision++ }, label = { Text(label) })
            }
          }
          OutlinedTextField(note, { note = it; store.edit().putString("$id:note", it).apply() },
            Modifier.fillMaxWidth(), label = { Text(tr("Local note","ملاحظة محلية")) },maxLines = 4)
          val source = state.originalTextFor(cue.index) ?: cue.text
          val matches = remember(source) { context.getSharedPreferences("terms", 0).all.filterKeys { source.contains(it,true) } }
          matches.forEach { (term, meaning) -> Text("$term  ·  $meaning", color = MaterialTheme.colorScheme.primary) }
          val suggestion = remember(cue.id,state.originalCues,cues) {
            if (source.isBlank()) null else state.originalCues.asSequence()
              .filter { it.text == source && it.index != cue.index }
              .mapNotNull { src -> cues.getOrNull(src.index-1)?.text }
              .firstOrNull { it.isNotBlank() && it != source && it != cue.text }
          }
          if (suggestion != null) TextButton(onClick = { update(cue.id,suggestion) }) {
            Text(tr("Reuse translation","استخدام ترجمة سابقة") + " · " + suggestion)
          }
          Row {
            TextButton(enabled = index > 0, onClick = { select(cues[index-1].id) }) { Text(tr("Previous","السابق")) }
            TextButton(enabled = index < cues.lastIndex, onClick = { select(cues[index+1].id) }) { Text(tr("Next","التالي")) }
          }
          Text(tr("Notes and status stay on this device and use the filename, line number and start time.",
            "تُحفظ الملاحظات والحالات على الجهاز حسب اسم الملف ورقم السطر ووقت البداية."), style = MaterialTheme.typography.bodySmall)
        }
      }
    }, confirmButton = { TextButton(onClick = close) { Text(tr("Done","تم")) } })
}

internal fun reviewWordCount(cues: List<SubtitleCue>): Int {
  val tags = Regex("""\{[^}]*\}""")
  val spaces = Regex("""\s+""")
  return cues.sumOf { line -> line.text.replace(tags,"").split(spaces).count { it.isNotBlank() } }
}
