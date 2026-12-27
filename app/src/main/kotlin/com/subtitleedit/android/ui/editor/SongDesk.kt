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

import androidx.compose.foundation.Canvas
import android.media.MediaPlayer
import com.subtitleedit.android.ui.editor.CraftCore.Part

@Composable
internal fun stateAudio(cue:SubtitleCue,uri:Uri?){
  if(uri==null) return
  val ctx=LocalContext.current
  var run by remember(cue,uri){mutableStateOf(false)}
  var loop by remember { mutableStateOf(false) }
  var bad by remember(uri){mutableStateOf(false)}
  DisposableEffect(cue,uri,run){
    val player=if(run)MediaPlayer() else null
    val handler=android.os.Handler(android.os.Looper.getMainLooper())
    if(player!=null) runCatching {
      player.setDataSource(ctx,uri)
      player.setOnErrorListener { _,_,_-> bad=true;run=false;true }
      player.setOnPreparedListener { it.seekTo(cue.startTimeMs,MediaPlayer.SEEK_CLOSEST) }
      player.setOnCompletionListener { run=false }
      player.setOnSeekCompleteListener {
        it.start()
        handler.postDelayed({
          player.pause()
          if(loop) player.seekTo(cue.startTimeMs,MediaPlayer.SEEK_CLOSEST) else run=false
        },cue.durationMs.coerceAtLeast(1))
      }
      player.prepareAsync()
    }.onFailure { bad=true;run=false }
    onDispose { handler.removeCallbacksAndMessages(null);player?.release() }
  }
  Strip {
    FilledTonalButton({bad=false;run=!run}){Text(if(run)tr("Stop","إيقاف") else tr("Listen","استماع"))}
    FilterChip(loop,{loop=!loop},{Text(tr("Repeat","تكرار"))})
    if(bad) Text(tr("Audio unavailable","تعذّر تشغيل الصوت"))
  }
}

@Composable
internal fun SongDesk(tool:Craft,state:EditorUiState,cue:SubtitleCue,apply:(SubtitleCue)->Unit){
  val ctx=LocalContext.current
  val doc=state.document
  val match=tool==Craft.MATCH
  val sources=remember(doc,cue.id){doc.cues.filter { it.id!=cue.id && Regex("""\\(?:k[fo]?|K)\d""").containsMatchIn(it.text) }}
  var source by remember { mutableStateOf(if(match) sources.minByOrNull { abs(it.startTimeMs-cue.startTimeMs) } ?: cue else cue) }
  val total=(source.durationMs/10).toInt().coerceAtLeast(1)
  var parts by remember(source){mutableStateOf(CraftCore.parts(source.text,total))}
  var index by remember(source){mutableIntStateOf(0)}
  val current=parts[index]
  val offset=parts.take(index).sumOf {it.cs.toLong()}*10
  val start=source.startTimeMs+offset
  var at by remember(start){mutableFloatStateOf(offset.toFloat())}
  var peaks by remember(source){mutableStateOf<FloatArray?>(null)}
  val uri=state.videoUri
  LaunchedEffect(source,uri) {
    if(uri!=null && source.durationMs in 1..60000) peaks=withContext(Dispatchers.IO){runCatching { audioPeaks(ctx,uri,source.startTimeMs,source.durationMs) }.getOrNull()}
  }
  if(match){
    Text(tr("Choose the timed source. Merge groups, then replace their text. The target takes the source times.","اختر المصدر الموقّت وادمج المقاطع ثم استبدل نصوصها. يرث السطر الهدف توقيت المصدر."))
    var query by remember { mutableStateOf("") }
    OutlinedTextField(query,{query=it},label={Text(tr("Source number","رقم المصدر"))})
    Strip {
      (listOf(cue)+sources).filter { it.index.toString().contains(query) }.take(30).forEach { s->
        FilterChip(source==s,{source=s},{Text("#"+s.index+" "+s.text.take(16))})
      }
    }
    Text(tr("Target","الهدف")+" · "+cue.text)
  }
  val output=CraftCore.render(parts)
  val edited=cue.copy(text=output,startTimeMs=source.startTimeMs,endTimeMs=source.endTimeMs)
  Stage(doc.copy(cues=listOf(edited)),uri,source.startTimeMs+at.toLong())
  Dial("ms",at,0f..(total*10f)){at=it}
  val accent=MaterialTheme.colorScheme.primary
  Canvas(Modifier.fillMaxWidth().height(110.dp).background(MaterialTheme.colorScheme.surfaceVariant).pointerInput(source,parts.size){
    var i=-1
    var prior=0
    detectDragGestures(onDragStart={ p->
      val cs=p.x/size.width*total
      val ends=parts.runningFold(0){s,v->s+v.cs}
      i=(0 until parts.lastIndex).minByOrNull { abs(ends[it+1]-cs) } ?: -1
      if(i>=0){ index=i;prior=ends[i] }
    }){change,_->
      change.consume()
      if(i>=0) parts=CraftCore.boundary(parts,i,(change.position.x/size.width*total).roundToInt()-prior)
    }
  }){
    peaks?.forEachIndexed { i,f->
      val x=size.width*i/480
      drawLine(accent,Offset(x,center.y*(1-f)),Offset(x,center.y*(1+f)),2f)
    }
    var x=0f
    parts.forEachIndexed { i,p->
      val span=p.cs.toFloat()/total*size.width
      drawRect(accent.copy(alpha=if(index==i).38f else if(i%2==0).15f else .04f),Offset(x,0f),androidx.compose.ui.geometry.Size(span,size.height))
      x+=span
      drawLine(accent,Offset(x,0f),Offset(x,size.height),3f)
    }
  }
  if(peaks==null) Text(tr("Timing only · waveform needs decodable audio and a line up to 60 s","توقيت فقط · تحتاج الموجة صوتًا قابلًا للفك وسطرًا لا يتجاوز دقيقة"))
  Strip {
    parts.forEachIndexed { i,p-> FilterChip(i==index,{index=i},{Text(p.text.take(24)+" · "+p.cs)}) }
  }
  stateAudio(source.copy(startTimeMs=start,endTimeMs=start+current.cs*10L),uri)
  fun change(p:Part){ parts=parts.toMutableList().apply { set(index,p) } }
  OutlinedTextField(current.text,{change(current.copy(text=it))},label={Text(tr("Segment","المقطع"))})
  Strip {
    listOf("k","K","kf","ko").forEach { t-> FilterChip(current.type==t,{change(current.copy(type=t))},{Text("\\$t")}) }
  }
  val cuts=remember(current.text){
    val it=android.icu.text.BreakIterator.getCharacterInstance()
    it.setText(current.text)
    generateSequence { it.next().takeIf { v->v>0 && v<current.text.length } }.toList()
  }
  var cut by remember(current.text){ mutableIntStateOf(0) }
  if(cuts.isNotEmpty() && '{' !in current.text && '\\' !in current.text && current.cs>1){
    if(cuts.size>1) Slider(cut.toFloat(),{cut=it.roundToInt()},valueRange=0f..cuts.lastIndex.toFloat())
    val n=cuts[cut]
    TextButton({
      val d=current.cs/2
      parts=parts.take(index)+current.copy(text=current.text.take(n),cs=d)+current.copy(text=current.text.drop(n),cs=current.cs-d)+parts.drop(index+1)
    }){Text(tr("Split","فصل")+" · "+current.text.take(n)+" | "+current.text.drop(n))}
  }
  TextButton({
    val next=parts[index+1]
    parts=parts.take(index)+current.copy(text=current.text+next.text,cs=current.cs+next.cs)+parts.drop(index+2)
  },enabled=index<parts.lastIndex && current.cs.toLong()+(parts.getOrNull(index+1)?.cs ?: 0)<=35999999){Text(tr("Merge with next","دمج مع التالي"))}
  Text(output)
  Text(""+parts.sumOf { it.cs.toLong() }+" / $total cs")
  Button({apply(edited)}){Text(tr("Apply","تطبيق"))}
}
