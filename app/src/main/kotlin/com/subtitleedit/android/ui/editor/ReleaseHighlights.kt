package com.subtitleedit.android.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.ui.theme.SeaPreferences
import com.subtitleedit.android.ui.theme.tr

private data class Highlight(val title:String, val points:List<String>)

@Composable
internal fun ReleaseHighlights(version:String, repo:String) {
  val context = LocalContext.current
  val links = LocalUriHandler.current
  val ar = SeaPreferences.arabic
  val sections = remember(ar) {
    val notes = context.assets.open("changes.md").bufferedReader().use { it.readText() }
    val local = if (ar) notes.substringBefore("## English") else notes.substringAfter("## English")
    local.split("### ").drop(1).map { block ->
      Highlight(block.substringBefore('\n').trim(), block.lines().filter { it.startsWith("- ") }.map { it.drop(2) })
    }
  }
  var open by rememberSaveable(version) { mutableIntStateOf(-1) }
  val colors = MaterialTheme.colorScheme
  val icons = listOf(Icons.Default.MusicNote,Icons.Default.FolderOpen,Icons.Default.CheckCircle,Icons.Default.Info)
  Column(Modifier.fillMaxWidth().testTag("release-highlights"),verticalArrangement=Arrangement.spacedBy(4.dp)) {
    Surface(shape=MaterialTheme.shapes.extraLarge, color=colors.primaryContainer) {
      Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Surface(shape=MaterialTheme.shapes.large,color=colors.primary) {
          Icon(Icons.Default.AutoAwesome,null,Modifier.padding(12.dp).size(26.dp))
        }
        Column(Modifier.weight(1f)) {
          Text(tr("What’s new","الجديد في هذا الإصدار"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
          Text("v$version",style=MaterialTheme.typography.labelLarge)
        }
      }
    }
    sections.forEachIndexed { index, item ->
      val active = open == index
      val angle by animateFloatAsState(if (active) 180f else 0f,label="Chevron")
      val state = if(active) tr("Expanded","مفتوح") else tr("Collapsed","مطوي")
      Surface(shape=MaterialTheme.shapes.large,color=if(active) colors.secondaryContainer else colors.surfaceContainerLow) {
        Column {
          Surface(onClick={ open=if(active) -1 else index }, color=androidx.compose.ui.graphics.Color.Transparent,
            modifier=Modifier.fillMaxWidth().testTag("release-topic-$index").semantics { stateDescription=state }) {
            Row(Modifier.heightIn(min=58.dp).padding(horizontal=16.dp,vertical=10.dp),
              horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
              Icon(icons.getOrElse(index) { Icons.Default.Info },null,tint=if(active) colors.onSecondaryContainer else colors.primary)
              Text(item.title,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
              Icon(Icons.Default.ExpandMore,null,Modifier.rotate(angle))
            }
          }
          AnimatedVisibility(active) {
            Column(Modifier.padding(start=16.dp,end=16.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
              item.points.forEach { point ->
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                  Text("•")
                  Text(point,style=MaterialTheme.typography.bodyMedium)
                }
              }
            }
          }
        }
      }
    }
    FilledTonalButton(onClick={
      val guide=if(ar) "STUDIO.ar.md" else "STUDIO.md"
      links.openUri("$repo/blob/main/docs/extensions/$guide")
    },modifier=Modifier.fillMaxWidth()) {
      Icon(Icons.Default.MenuBook,null,Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text(tr("Illustrated Lua guide","دليل Lua بالصور"))
    }
  }
}
