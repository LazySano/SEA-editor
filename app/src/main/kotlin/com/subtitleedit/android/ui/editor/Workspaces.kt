package com.subtitleedit.android.ui.editor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.*
import kotlin.math.*

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.platform.testTag
import com.subtitleedit.android.extensions.*

internal enum class Desk(val en:String,val ar:String) {
  EDIT("Editing","التحرير"), SIGN("Typesetting","المحاكاة"), SONG("Karaoke","الكاريوكي"),
  TIME("Timing","التوقيت"), TRANSLATE("Translation","الترجمة")
}
internal enum class Craft(val en:String,val ar:String,val desk:Desk) {
  PLACE("Transform","التحريك والمنظور",Desk.SIGN), DRAW("Vector drawing","الرسم والأقنعة",Desk.SIGN),
  ANIMATE("Animation","الحركات",Desk.SIGN), TAGS("ASS tags","وسوم ASS",Desk.SIGN),
  KARA("Syllables","توقيت المقاطع",Desk.SONG), MATCH("Kanji timer","نقل توقيت المقاطع",Desk.SONG),
  SPECTRUM("Spectrum","الطيف الصوتي",Desk.TIME), KEYS("Keyframes","الإطارات المفتاحية",Desk.TIME),
  VFR("Timecodes","توقيت الإطارات",Desk.TIME), STYLE("Styling assistant","مساعد الأنماط",Desk.TRANSLATE),
  FONTS("Font collector","جمع الخطوط",Desk.SIGN), LUA("Lua editor","محرّر Lua",Desk.EDIT)
}
@Composable
internal fun Strip(content:@Composable RowScope.()->Unit) {
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp),
    verticalAlignment=Alignment.CenterVertically,content=content)
}
@Composable
internal fun DeskBar(mode:Desk,change:(Desk)->Unit,customize:()->Unit,open:(Craft)->Unit) {
  var expanded by remember { mutableStateOf(false) }
  Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
    Box {
      FilledTonalButton({expanded=true},Modifier.testTag("desk-menu"),contentPadding=PaddingValues(horizontal=10.dp)) {
        Text(tr(mode.en,mode.ar))
        Icon(Icons.Default.ArrowDropDown,null)
      }
      DropdownMenu(expanded,{expanded=false}) {
        Desk.entries.forEach { d ->
          DropdownMenuItem(text={Text(tr(d.en,d.ar))},onClick={change(d); expanded=false},
            trailingIcon={if(mode==d) Icon(Icons.Default.Check,null)})
        }
        HorizontalDivider()
        DropdownMenuItem(text={Text(tr("Customize layout","تخصيص التخطيط"))},onClick={customize(); expanded=false})
      }
    }
    key(mode) {
      Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
        Craft.entries.sortedBy { it.desk!=mode }.forEach { tool ->
          TextButton({open(tool)},Modifier.testTag("craft-"+tool.name)) { Text(tr(tool.en,tool.ar)) }
        }
      }
    }
  }
}

@Composable
internal fun CraftSheet(tool:Craft,vm:EditorViewModel,state:EditorUiState,seek:(Long)->Unit,close:()->Unit) {
  val cue=state.selectedCue
  val doc=state.document
  val ids=state.checkedCueIds.ifEmpty { setOfNotNull(cue?.id) }
  val ass=tool !in setOf(Craft.KEYS,Craft.VFR,Craft.SPECTRUM,Craft.LUA)
  val video=tool in setOf(Craft.SPECTRUM)
  fun commit(next:SubtitleDocument) {
    if(vm.uiState.value.document===doc && next!=doc) vm.commitCraft(next)
    close()
  }
  Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
    Surface(Modifier.fillMaxSize()) {
      Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
          IconButton(close,Modifier.testTag("craft-close")) { Icon(Icons.Default.Close,tr("Close","إغلاق")) }
          Text(tr(tool.en,tool.ar),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
          if(cue!=null) Text("#"+cue.index)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom=20.dp),
          verticalArrangement=Arrangement.spacedBy(10.dp)) {
          when {
            ass && doc.format!=SubtitleFormat.ASS -> Text(tr("Open an ASS project first.","افتح مشروع ASS أولًا."))
            video && state.videoUri==null -> Text(tr("Load a video first.","حمّل فيديو أولًا."))
            tool==Craft.LUA -> LuaDesk(vm,doc,ids,close)
            tool==Craft.FONTS -> FontDesk(doc,::commit) { vm.muxFonts=doc.fileName to it }
            cue==null -> Text(tr("Select a line first.","حدّد سطرًا أولًا."))
            tool==Craft.STYLE -> StyleDesk(vm,doc,cue,seek)
            tool==Craft.KARA || tool==Craft.MATCH -> SongDesk(tool,state,cue) { value ->
              commit(doc.copy(cues=doc.cues.map { if(it.id==cue.id) value else it }))
            }
            tool in setOf(Craft.KEYS,Craft.SPECTRUM,Craft.VFR) -> TimeDesk(vm.frames(state.videoUri),tool,state,cue,{seek(it);close()}) { a,b ->
              vm.updateCueTiming(cue.id,a,b);seek(a);close()
            }
            else -> VisualDesk(tool,state,cue,ids,::commit)
          }
        }
      }
    }
  }
}

@Composable
private fun StyleDesk(vm:EditorViewModel,doc:SubtitleDocument,cue:SubtitleCue,seek:(Long)->Unit) {
  val index=doc.cues.indexOfFirst { it.id==cue.id }
  var auto by remember { mutableStateOf(true) }
  fun go(i:Int) { doc.cues.getOrNull(i)?.let { vm.selectCue(it.id);seek(it.startTimeMs) } }
  Text(cue.text,style=MaterialTheme.typography.headlineSmall)
  Strip {
    TextButton({go(index-1)},enabled=index>0){Text(tr("Previous","السابق"))}
    TextButton({go(index+1)},enabled=index<doc.cues.lastIndex){Text(tr("Next","التالي"))}
    FilterChip(auto,{auto=!auto},{Text(tr("Auto advance","انتقال تلقائي"))})
  }
  stateAudio(cue,vm.uiState.value.videoUri)
  val context=LocalContext.current
  val prefs=remember { context.getSharedPreferences("style-shortcuts",0) }
  var pinned by remember { mutableStateOf(prefs.getStringSet("pinned",emptySet()).orEmpty().toSet()) }
  Text(tr("Star frequently used styles for quick access.","ضع نجمة بجانب الأنماط لتظهر أولًا."))
  doc.styles.sortedBy { it.name !in pinned }.forEach { style ->
    Row(verticalAlignment=Alignment.CenterVertically) {
      FilledTonalButton({
        vm.setCueStyle(cue.id,style.name)
        if(auto) go(index+1)
      },Modifier.weight(1f)){ Text((if(cue.styleName==style.name) "✓ " else "")+style.name) }
      IconButton({
        pinned=if(style.name in pinned) pinned-style.name else pinned+style.name
        prefs.edit().putStringSet("pinned",pinned).apply()
      }) { Text(if(style.name in pinned) "★" else "☆",style=MaterialTheme.typography.headlineMedium) }
    }
  }
}
