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

import android.media.MediaExtractor
import android.media.MediaFormat
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.ui.layout.ContentScale

internal class FrameBank {
  var frames by mutableStateOf<List<Long>>(emptyList())
  var keys by mutableStateOf<List<Long>>(emptyList())
}

internal suspend fun scanFrames(ctx:android.content.Context,uri:Uri):Pair<List<Long>,List<Long>> = withContext(Dispatchers.IO){
  val e=MediaExtractor()
  try {
    e.setDataSource(ctx,uri,emptyMap())
    e.selectTrack((0 until e.trackCount).first { e.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/")==true })
    val all=ArrayList<Long>()
    val keys=ArrayList<Long>()
    while(e.sampleTime>=0){
      ensureActive()
      require(all.size<500000)
      val t=e.sampleTime/1000
      all.add(t)
      if(e.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC!=0) keys.add(t)
      if(!e.advance()) break
    }
    require(all.isNotEmpty())
    all.distinct().sorted() to keys.distinct().sorted()
  } finally {e.release()}
}

internal suspend fun spectrum(ctx:android.content.Context,uri:Uri,start:Long,span:Long):Pair<FloatArray,FloatArray> {
  require(span in 250..8000)
  val pcm=FloatArray((span*8).toInt())
  val count=IntArray(pcm.size)
  val wave=FloatArray(288)
  decodeAudio(ctx,uri,start,span){time,v,p->
    val i=((time-start*1000)/125).toInt()
    if(i in pcm.indices){
      pcm[i]+=v
      count[i]++
      val j=i*wave.size/pcm.size
      wave[j]=max(wave[j],p)
    }
  }
  require(count.any { it>0 })
  for(i in pcm.indices) pcm[i]/=max(1,count[i]).toFloat()
  val bins=FloatArray(128*wave.size)
  val hann=DoubleArray(256){ .5-.5*cos(2*PI*it/255) }
  for(k in 0..127){
    currentCoroutineContext().ensureActive()
    val real=DoubleArray(256){ hann[it]*cos(2*PI*k*it/256) }
    val imag=DoubleArray(256){ hann[it]*sin(2*PI*k*it/256) }
    for(x in wave.indices){
      val off=x*pcm.size/wave.size-128
      var a=0.0
      var b=0.0
      for(i in 0..255){
        if(i+off !in pcm.indices)continue
        a+=real[i]*pcm[i+off]
        b+=imag[i]*pcm[i+off]
      }
      bins[(127-k)*wave.size+x]=(10*log10(1e-12+(a*a+b*b)/4096)).toFloat()
    }
  }
  return bins to wave
}

@Composable
internal fun TimeDesk(bank:FrameBank,tool:Craft,state:EditorUiState,cue:SubtitleCue,seek:(Long)->Unit,apply:(Long,Long)->Unit){
  val ctx=LocalContext.current
  val uri=state.videoUri
  val scope=rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var msg by remember { mutableStateOf("") }
  var cursor by remember { mutableLongStateOf(state.playbackPositionMs.coerceAtLeast(0L)) }
  var a by remember { mutableLongStateOf(cue.startTimeMs) }
  var b by remember { mutableLongStateOf(cue.endTimeMs) }
  fun task(block:suspend ()->Unit){
    if(busy)return
    busy=true
    msg=""
    scope.launch {
      try { block();msg=tr("Done","تم") }
      catch(e:Exception){msg=tr("Check media, format and limits.","تحقق من الوسائط والتنسيق والحدود.")}
      finally {busy=false}
    }
  }
  val keys=tool==Craft.KEYS
  val list=if(keys) bank.keys else bank.frames
  val i=CraftCore.frame(list,cursor)
  Text("$cursor ms  ·  #$i / "+list.size,style=MaterialTheme.typography.titleLarge)
  if(uri!=null && tool!=Craft.SPECTRUM) Stage(state.document.copy(cues=listOf(cue)),uri,cursor)
  if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
  if(msg.isNotEmpty())Text(msg)
  if(tool==Craft.SPECTRUM){
    var span by remember { mutableLongStateOf(4000L) }
    var start by remember { mutableLongStateOf((a-300).coerceAtLeast(0)) }
    var gain by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var overlay by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<Pair<FloatArray,FloatArray>?>(null) }
    LaunchedEffect(start,span,uri){
      data=null
      busy=true
      msg=""
      delay(100)
      try { data=withContext(Dispatchers.Default){spectrum(ctx,requireNotNull(uri),start,span)} }
      catch(e:CancellationException){throw e}
      catch(e:Exception){msg=tr("Cannot decode audio","تعذّر فك الصوت")}
      finally {busy=false}
    }
    Text("4000 Hz · $start → "+(start+span)+" ms")
    Box(Modifier.fillMaxWidth().height(190.dp).background(Color.Black).pointerInput(start,span){
      detectTapGestures { cursor=start+(it.x/size.width*span).toLong() }
    }){
      data?.let { (bins,wave)->
        val image=remember(bins,gain,contrast){
          val colors=IntArray(bins.size){
            val t=(((bins[it]+gain+45f)/90f)*contrast+.5f).coerceIn(0f,1f)
            android.graphics.Color.HSVToColor(floatArrayOf(255f-220*t,.85f,t))
          }
          Bitmap.createBitmap(colors,wave.size,128,Bitmap.Config.ARGB_8888).asImageBitmap()
        }
        Image(image,null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
        Canvas(Modifier.fillMaxSize()){
          if(overlay) wave.forEachIndexed { j,v->
            val x=j*size.width/wave.size
            drawLine(Color.White.copy(alpha=.5f),Offset(x,center.y*(1-v)),Offset(x,center.y*(1+v)),2f)
          }
          for(t in listOf(a,b,cursor)){
            val x=(t-start)*size.width/span
            drawLine(if(t==cursor)Color.Yellow else Color.Cyan,Offset(x,0f),Offset(x,size.height),3f)
          }
        }
      }
    }
    Strip {
      TextButton({start=(start-span/2).coerceAtLeast(0)}){Text("− ms")}
      TextButton({span=max(250L,span/2)}){Text("+")}
      TextButton({span=min(8000L,span*2)}){Text("−")}
      TextButton({start+=span/2}){Text("+ ms")}
      FilterChip(overlay,{overlay=!overlay},{Text(tr("Wave","الموجة"))})
    }
    Dial("dB",gain,-40f..50f){gain=it}
    Dial(tr("Contrast","التباين"),contrast,.2f..3f){contrast=it}
  } else {
    val load=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ file->
      if(file!=null)task {
        val values=withContext(Dispatchers.IO){
          val raw=ctx.contentResolver.openInputStream(file)!!.bufferedReader().use { r->
            buildString { val buf=CharArray(8192);while(true){val n=r.read(buf);if(n<0)break;append(buf,0,n);require(length<=10000000)} }
          }
          if(keys && raw.trimStart().startsWith("# keyframe format v1")){
            require(bank.frames.isNotEmpty())
            raw.lineSequence().mapNotNull { it.trim().toIntOrNull() }.map { bank.frames[it] }.distinct().sorted().toList().also { require(it.isNotEmpty()) }
          } else CraftCore.times(raw,bank.frames.lastIndex)
        }
        if(keys)bank.keys=values else bank.frames=values
      }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){ file->
      if(file!=null) task { withContext(Dispatchers.IO){
        ctx.contentResolver.openOutputStream(file,"wt")!!.bufferedWriter().use { w->
          w.write(if(keys)"# SEA keyframes ms\n" else "# timecode format v2\n")
          list.forEach { w.write("$it\n") }
        }
      } }
    }
    Strip {
      Button({task {
        val pair=scanFrames(ctx,requireNotNull(uri))
        bank.frames=pair.first
        bank.keys=pair.second
      }},enabled=uri!=null && !busy){Text(tr("Scan video","فحص الفيديو"))}
      TextButton({load.launch(arrayOf("*/*"))},enabled=!busy){Text(tr("Import","استيراد"))}
      TextButton({save.launch(if(keys)"keys-ms.txt" else "timecodes.txt")},enabled=list.isNotEmpty() && !busy){Text(tr("Export","تصدير"))}
    }
    Text(if(keys)tr("Milliseconds or keyframe v1 after scanning. Scanning replaces both lists.","مللي ثانية أو keyframe v1 بعد الفحص. الفحص يستبدل القائمتين.") else tr("Timecodes v1/v2 · scan first for full v1 duration. Export v2.","توقيت v1/v2 · افحص أولًا لكامل مدة v1. التصدير v2."))
    var number by remember { mutableStateOf("") }
    OutlinedTextField(number,{number=it.filter(Char::isDigit).take(6)},label={Text(tr("Index from 0","الرقم من صفر"))})
    Strip {
      TextButton({list.getOrNull(if(list[i]>=cursor)i-1 else i)?.let { cursor=it }},enabled=list.isNotEmpty()){Text(tr("Previous","السابق"))}
      TextButton({cursor=list[number.toInt()]},enabled=(number.toIntOrNull() ?: -1) in list.indices){Text(tr("Go","انتقل"))}
      TextButton({list.getOrNull(if(list[i]>cursor)i else i+1)?.let { cursor=it }},enabled=list.isNotEmpty()){Text(tr("Next","التالي"))}
    }
    var radius by remember { mutableFloatStateOf(150f) }
    Dial("± ms",radius,0f..1000f){radius=it}
    FilledTonalButton({a=CraftCore.nearest(list,a,radius.toLong());b=CraftCore.nearest(list,b,radius.toLong())},enabled=list.isNotEmpty()){
      Text(tr("Snap both ends","محاذاة الطرفين"))
    }
    if(keys){
      var scenes by remember { mutableStateOf(listOf<Long>()) }
      TextButton({ task {
        scenes=withContext(Dispatchers.IO){
          val out=mutableListOf<Long>()
          var prev:IntArray?=null
          for(t in max(0L,cursor-1500)..cursor+1500 step 125L){
            val frame=requireNotNull(still(ctx,requireNotNull(uri),t,32,18))
            val pixels=IntArray(144){android.graphics.Color.green(frame.getPixel(it%16*frame.width/16,it/16*frame.height/9))}
            prev?.let { old->if(pixels.indices.sumOf { abs(pixels[it]-old[it]) }>144*42) out.add(t) }
            prev=pixels
          }
          out
        }
      } },enabled=!busy && uri!=null){Text(tr("Estimate scene cuts ±1.5 s","تقدير انتقالات المشاهد ±١٫٥ ثانية"))}
      Strip { scenes.forEach { t->AssistChip({cursor=t},{Text("$t ms")}) } }
    }
  }
  Strip {
    TextButton({a=cursor}){Text(tr("Start","البداية")+" $a")}
    TextButton({b=cursor}){Text(tr("End","النهاية")+" $b")}
    TextButton({seek(cursor)}){Text(tr("Seek","عرض"))}
    Button({apply(a,b)},enabled=b>a){Text(tr("Apply","تطبيق"))}
  }
}
