package com.subtitleedit.android.ui.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.ui.theme.tr

@Composable
internal fun ProjectHost(tabs: ProjectTabs, onOpenBatchConvert: () -> Unit) {
  when {
    tabs.loading -> Box(Modifier.fillMaxSize(),contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    tabs.ask -> AlertDialog(
      onDismissRequest = {},
      title = { Text(tr("Restore previous projects?", "استعادة المشاريع السابقة؟")) },
      text = { Text(tabs.message ?: tr(
        "Reopen your tabs with unsaved edits, selected lines and available videos. Starting fresh removes the local session.",
        "استعد التبويبات وتعديلاتك غير المصدّرة والسطور المحددة والفيديوهات المتاحة. البدء من جديد يحذف نسخة الجلسة المحلية.")) },
      confirmButton = { Button(onClick = { tabs.decide(true) },modifier = Modifier.testTag("restore-projects")) {
        Text(tr("Restore projects","استعادة المشاريع"))
      } },
      dismissButton = { TextButton(onClick = { tabs.decide(false) }) { Text(tr("Start fresh","البدء من جديد")) } })
    else -> key(tabs.active.id) {
      SubtitleEditorScreen(tabs, onOpenBatchConvert, tabs.active.editor)
    }
  }
}

@Composable
internal fun ProjectBar(tabs: ProjectTabs, add: () -> Unit, close: () -> Unit) {
  val scroll = rememberLazyListState()
  LaunchedEffect(tabs.active.id, tabs.all.size) { scroll.scrollToItem(tabs.all.indexOf(tabs.active).coerceAtLeast(0)) }
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    LazyRow(Modifier.weight(1f), state = scroll, horizontalArrangement = Arrangement.spacedBy(4.dp),
      contentPadding = PaddingValues(horizontal = 8.dp)) {
      itemsIndexed(tabs.all, key = { _, t -> t.id }) { i, tab ->
        val active = tab == tabs.active
        val state by tab.editor.uiState.collectAsState()
        val name = state.document.fileName
        Surface(selected = active, onClick = { tabs.select(tab) }, shape = MaterialTheme.shapes.medium,
          modifier = Modifier.testTag("project-$i"),
          color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
          Row(Modifier.height(44.dp).padding(start = 10.dp,end = 6.dp),verticalAlignment = Alignment.CenterVertically) {
            Text("${i+1}  " + (if (state.document.isDirty) "● " else "") + name,
              maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 164.dp),
              style = MaterialTheme.typography.labelLarge)
            if (active) IconButton(onClick = close, modifier = Modifier.size(40.dp)) {
              Icon(Icons.Default.Close, tr("Close project","إغلاق المشروع"), Modifier.size(18.dp))
            }
          }
        }
      }
    }
    IconButton(onClick = add) { Icon(Icons.Default.Add, tr("New tab","تبويب جديد")) }
  }
}
