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
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.layout.ContentScale
import android.media.MediaMetadataRetriever
import com.subtitleedit.android.extensions.LayerApi
import com.subtitleedit.android.ui.editor.CraftCore.decimal

internal suspend fun still(ctx:android.content.Context,uri:Uri,ms:Long,w:Int,h:Int)=withContext(Dispatchers.IO){
  val r=MediaMetadataRetriever()
  try {
    r.setDataSource(ctx,uri)
    if(android.os.Build.VERSION.SDK_INT>=27) r.getScaledFrameAtTime(ms*1000,MediaMetadataRetriever.OPTION_CLOSEST,w,h)
    else r.getFrameAtTime(ms*1000,MediaMetadataRetriever.OPTION_CLOSEST)?.let { android.graphics.Bitmap.createScaledBitmap(it,w,h,true) }
  } finally { r.release() }
}
@Composable
internal fun Stage(doc:SubtitleDocument,uri:Uri?,ms:Long,overlay:@Composable BoxScope.()->Unit={}) {
  val info=remember(doc){LayerApi.info(doc)}
  val ratio=(info.width.toFloat()/info.height.coerceAtLeast(1)).coerceIn(.5f,3f)
  val ctx=LocalContext.current
  var image by remember(uri){mutableStateOf<ImageBitmap?>(null)}
  LaunchedEffect(uri,ms){
    delay(110)
    if(uri!=null) image=runCatching { still(ctx,uri,ms,960,(960/ratio).toInt())?.asImageBitmap() }.getOrNull()
  }
  Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(Color.Black)) {
    image?.let { Image(it,null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds) }
    var stable by remember { mutableStateOf(doc) }
    LaunchedEffect(doc){delay(75);stable=doc}
    NativePreview(stable,ms,960,(960/ratio).toInt(),info.width,info.height,Modifier.fillMaxSize())
    overlay()
  }
}
@Composable
internal fun Dial(label:String,value:Float,range:ClosedFloatingPointRange<Float>,change:(Float)->Unit){
  Row(verticalAlignment=Alignment.CenterVertically) {
    Text(label+" "+decimal(value),Modifier.width(125.dp))
    Slider(value.coerceIn(range),change,Modifier.weight(1f),valueRange=range)
  }
}
internal class Ink(val color:Color,val lua:Boolean=false):VisualTransformation {
  override fun filter(text:AnnotatedString):TransformedText {
    val re=if(lua) Regex("""--[^\n]*|\b(function|end|local|return|if|then|else|do|for|while|require|aegisub)\b""") else Regex("""\\[1-4]?[a-zA-Z]+|[{}]""")
    return TransformedText(buildAnnotatedString {
      append(text)
      re.findAll(text.text).take(5000).forEach { addStyle(SpanStyle(color=color),it.range.first,it.range.last+1) }
    },OffsetMapping.Identity)
  }
}
@Composable
internal fun VisualDesk(tool:Craft,state:EditorUiState,cue:SubtitleCue,ids:Set<Long>,commit:(SubtitleDocument)->Unit) {
  val doc=state.document
  val info=remember(doc){ LayerApi.info(doc) }
  val w=info.width.toFloat().coerceAtLeast(1f)
  val h=info.height.toFloat().coerceAtLeast(1f)
  val duration=cue.durationMs.coerceAtLeast(1).toFloat()
  var at by remember { mutableFloatStateOf(duration/2) }
  val draw=tool==Craft.DRAW
  val anim=tool==Craft.ANIMATE
  val tags=tool==Craft.TAGS
  val positions=Regex("""\\(?:pos|move)\(([-.\d]+),\s*([-.\d]+)""")
  fun initial(c:SubtitleCue):Offset? {
    val v=positions.find(c.text)?.groupValues ?: return null
    return Offset(v[1].toFloatOrNull() ?: return null,v[2].toFloatOrNull() ?: return null)
  }
  val center=initial(cue) ?: Offset(w*.35f,h*.4f)
  var pts by remember { mutableStateOf(listOf(center,Offset(w*.65f,h*.6f),Offset(w*.5f,h*.2f),Offset(w*.6f,h*.8f))) }
  var sx by remember { mutableFloatStateOf(100f) }
  var sy by remember { mutableFloatStateOf(100f) }
  var rx by remember { mutableFloatStateOf(0f) }
  var ry by remember { mutableFloatStateOf(0f) }
  var rz by remember { mutableFloatStateOf(0f) }
  var ax by remember { mutableFloatStateOf(0f) }
  var ay by remember { mutableFloatStateOf(0f) }
  var easing by remember { mutableFloatStateOf(1f) }
  var fade by remember { mutableFloatStateOf(0f) }
  var alpha by remember { mutableFloatStateOf(0f) }
  var border by remember { mutableFloatStateOf(0f) }
  var move by remember { mutableStateOf(anim) }
  var gesture by remember { mutableStateOf(false) }
  var origin by remember { mutableStateOf(false) }
  var shape by remember { mutableIntStateOf(0) }
  var clip by remember { mutableIntStateOf(0) }
  var svg by remember { mutableStateOf("") }
  var color by remember { mutableStateOf("FFFFFF") }
  var field by remember { mutableStateOf(TextFieldValue(cue.text)) }
  var custom by remember { mutableStateOf("\\bord2") }
  var keys by remember { mutableStateOf(mapOf<Int,Pair<String,String>>()) }
  fun xy(p:Offset)=p.x.roundToInt().toString()+","+p.y.roundToInt()
  val a=pts.first()
  val b=pts.getOrElse(1){a}
  val left=min(a.x,b.x)
  val top=min(a.y,b.y)
  val right=max(a.x,b.x)
  val bottom=max(a.y,b.y)
  val path=runCatching {
    when(shape){
      0->"m $left $top l $right $top $right $bottom $left $bottom"
      1->(0..47).joinToString(" "){ i ->
        val t=i*PI/24
        (if(i==0)"m " else if(i==1)"l " else "")+xy(Offset(((left+right+cos(t)*(right-left))/2).toFloat(),((top+bottom+sin(t)*(bottom-top))/2).toFloat())).replace(',',' ')
      }
      2->"m "+xy(a)+" b "+xy(pts[2])+" "+xy(pts[3])+" "+xy(b)
      4->CraftCore.svg(svg)
      5->requireNotNull(Regex("""\\p1[^}]*\}([^{}]+)""").find(cue.text)).groupValues[1].trim().also { require(it.startsWith("m ")) }
      else->"m "+xy(a)+" l "+pts.drop(1).joinToString(" "){xy(it)}
    }.replace(',',' ').replace(".0 "," ").removeSuffix(".0")
  }.getOrDefault("")
  val valid=color.matches(Regex("[a-fA-F0-9]{6}"))
  val paint=if(valid)"\\1c&H$color&" else ""
  val transform="\\fscx"+decimal(sx)+"\\fscy"+decimal(sy)+"\\frx"+decimal(rx)+"\\fry"+decimal(ry)+"\\frz"+decimal(rz)+"\\fax"+decimal(ax)+"\\fay"+decimal(ay)
  val motion=buildString {
    var last=0
    for((end,pair) in keys.toSortedMap()){
      append("\\t($last,$end,"+pair.first+","+pair.second+")")
      last=end
    }
    if(fade>0) append("\\fad("+fade.toInt()+","+fade.toInt()+")")
  }
  val geometry=if(shape==0) xy(Offset(left,top))+","+xy(Offset(right,bottom)) else path
  val mask=if(clip==2)"\\iclip($geometry)" else "\\clip($geometry)"
  val drawing="{\\an7\\pos(0,0)\\p1$paint\\bord"+decimal(border)+"\\shad0\\alpha&H"+alpha.toInt().toString(16).padStart(2,'0')+"&}"+path+"{\\p0}"
  fun edit(c:SubtitleCue):SubtitleCue {
    if(tags) return c.copy(text=field.text)
    val diff=if(c.id==cue.id) Offset.Zero else (initial(c) ?: center)-center
    val dest=if(move)"\\move("+xy(a+diff)+","+xy(b+diff)+")" else "\\pos("+xy(a+diff)+")"
    val pivot=if(origin)"\\org("+xy(pts[2]+diff)+")" else ""
    return c.copy(text=CraftCore.override(c.text,when {
      draw->mask
      anim->dest+pivot+motion
      else->dest+pivot+transform
    }))
  }
  val add=draw && clip==0
  val selected=if(tags) setOf(cue.id) else ids+cue.id
  val layer=cue.copy(id=remember { SubtitleParser.nextId() },index=doc.cues.size+1,text=drawing)
  val preview=doc.copy(cues=if(add) listOf(layer) else doc.cues.filter { it.id in selected }.map(::edit))
  Stage(preview,state.videoUri,cue.startTimeMs+at.toLong()) {
    if(!tags && !(draw && shape>=4)) Canvas(Modifier.fillMaxSize().pointerInput(shape,move,origin,gesture) {
      if(gesture){
        detectTransformGestures { _,pan,zoom,rotation->
          sx=(sx*zoom).coerceIn(1f,400f)
          sy=(sy*zoom).coerceIn(1f,400f)
          rz=(rz-rotation).coerceIn(-360f,360f)
          pts=pts.map { it+Offset(pan.x*w/size.width,pan.y*h/size.height) }
        }
        return@pointerInput
      }
      var index=0
      fun pos(p:Offset)=Offset(p.x.coerceIn(0f,size.width.toFloat())*w/size.width,p.y.coerceIn(0f,size.height.toFloat())*h/size.height)
      detectDragGestures(onDragStart={ p->
        if(draw && shape==3) pts=listOf(pos(p))
        index=pts.indices.filter { it==0 || (it==1 && (move||draw)) || (it==2 && origin) || (draw && shape==2) }.minBy { (pts[it]-pos(p)).getDistance() }
      }) { change,_ ->
        change.consume()
        val p=pos(change.position)
        if(draw && shape==3){ if(pts.size<800) pts=pts+p }
        else pts=pts.toMutableList().apply { set(index,p) }
      }
    }){
      pts.forEachIndexed { i,p ->
        if(i==0 || i==1 && (move||draw) || i==2 && origin || draw && shape==2){
          val point=Offset(p.x*size.width/w,p.y*size.height/h)
          drawCircle(Color.Black,9.dp.toPx(),point)
          drawCircle(listOf(Color.Cyan,Color.Yellow,Color.Magenta,Color.Green)[i],6.dp.toPx(),point)
        }
      }
    }
  }
  Dial("ms",at,0f..duration){ at=it }
  Button({
    commit(doc.copy(cues=if(add) doc.cues+layer else doc.cues.map { if(it.id in selected) edit(it) else it }))
  },enabled=(!draw || path.isNotBlank() && (shape!=3 || pts.size>1)) && (tags || valid) && (!anim || keys.isNotEmpty() || move || fade>0)){
    Text(if(add)tr("Add drawing","إضافة رسم") else tr("Apply","تطبيق")+" × "+selected.size)
  }
  if(tags){
    val ctx=LocalContext.current
    val prefs=ctx.getSharedPreferences("tag-bank",0)
    OutlinedTextField(field,{field=it},Modifier.fillMaxWidth(),visualTransformation=Ink(MaterialTheme.colorScheme.primary))
    Text(tr("Select text to wrap it. A reset restores the line style after it.","حدّد نصًا لتنسيقه. يعود نمط السطر بعد التحديد."))
    val numeric=Regex("""^(\\(?:fs|blur|bord|shad|an|frz|fsp|fscx|fscy))(-?[\d.]+)$""").matchEntire(custom)
    if(numeric!=null){
      val tag=numeric.groupValues[1]
      val limits=when(tag){
        "\\an"->1f..9f
        "\\frz"->-360f..360f
        "\\fsp"->-20f..80f
        "\\fs","\\fscx","\\fscy"->1f..400f
        else->0f..30f
      }
      Dial(tag,numeric.groupValues[2].toFloatOrNull() ?: 1f,limits){
        custom=tag+if(tag=="\\an")it.roundToInt().toString() else decimal(it)
      }
      Text(when(tag){
        "\\an"->tr("Alignment · 1 bottom left, 9 top right","المحاذاة · ١ أسفل اليسار و٩ أعلى اليمين")
        "\\fs"->tr("Font size","حجم الخط")
        "\\bord"->tr("Outline thickness","سماكة الحدود")
        "\\shad"->tr("Shadow distance","مسافة الظل")
        "\\blur"->tr("Soft edges","تمويه الحواف")
        else->tr("Adjust the value then insert","اضبط القيمة ثم أدرج الوسم")
      })
    }
    OutlinedTextField(custom,{custom=it},label={Text(tr("Tag","الوسم"))})
    Strip {
      listOf("\\b1","\\i1","\\u1","\\fs40","\\bord2","\\shad1","\\blur2","\\an8","\\1c&HFFFFFF&","\\r").sortedBy { !it.startsWith(custom) }.forEach { t->
        AssistChip({custom=t},{Text(t)})
      }
    }
    Strip {
      TextButton({
        val l=field.selection.min
        val r=field.selection.max
        field=TextFieldValue(field.text.take(l)+"{$custom}"+field.text.substring(l,r)+(if(l<r)"{\\r}" else "")+field.text.drop(r))
      },enabled=custom.startsWith("\\") && custom.none { it=='{'||it=='}' }){Text(tr("Insert","إدراج"))}
      TextButton({prefs.edit().putString("tags",Regex("""\{([^{}]+)\}""").find(field.text)?.groupValues?.get(1) ?: custom).apply()}){Text(tr("Copy first block","نسخ أول مجموعة"))}
      TextButton({custom=prefs.getString("tags",custom) ?: custom}){Text(tr("Paste","لصق"))}
    }
    if(listOf("pos|move","clip|iclip","fad|fade","an").any { Regex("""\\(?:$it)""").findAll(field.text).count()>1 })
      Text(tr("Check duplicate positioning, clipping or fade tags.","راجع تكرار وسوم الموضع أو القص أو التلاشي."),color=MaterialTheme.colorScheme.error)
    return
  }
  Text(tr("Drag the cyan start and yellow end. Magenta marks the pivot or curve control.","اسحب البداية السماوية والنهاية الصفراء. البنفسجي لمركز الدوران أو للتحكم بالمنحنى."))
  if(draw){
    Strip {
      listOf(tr("Rectangle","مستطيل"),tr("Ellipse","بيضاوي"),tr("Bézier","بيزيه"),tr("Freehand","رسم حر"),"SVG",tr("From drawing","من الرسم")).forEachIndexed { i,s->
        FilterChip(shape==i,{shape=i;pts=listOf(center,Offset(.65f*w,.6f*h),Offset(.5f*w,.2f*h),Offset(.6f*w,.8f))},{Text(s)})
      }
    }
    Strip {
      listOf(tr("Drawing","رسم"),tr("Clip","قناع"),tr("Inverse","عكسي")).forEachIndexed { i,s-> FilterChip(clip==i,{clip=i},{Text(s)}) }
    }
    if(shape==4) OutlinedTextField(svg,{svg=it.take(32000)},label={Text("SVG d · M L H V C Z")},isError=path.isEmpty())
    if(shape==5 && path.isEmpty()) Text(tr("Select a p1 drawing.","اختر رسمًا بوسم p1."))
    Dial(tr("Outline","الحدود"),border,0f..20f){border=it}
    Dial(tr("Alpha","الشفافية"),alpha,0f..255f){alpha=it}
  } else {
    Strip {
      FilterChip(gesture,{gesture=!gesture},{Text(tr("Pinch and rotate","تكبير وتدوير بإصبعين"))})
      FilterChip(move,{move=!move},{Text("\\move")})
      FilterChip(origin,{origin=!origin},{Text("\\org")})
      Text(xy(a)+" → "+xy(b))
    }
    if(selected.size>1) Text(tr("Lines without explicit coordinates share the start point.","السطور دون إحداثيات صريحة تشترك في نقطة البداية."))
    if(anim){
      Dial(tr("Acceleration","التسارع"),easing,.1f..5f){easing=it}
      Dial(tr("Fade","التلاشي"),fade,0f..duration/2){fade=it}
      Button({keys=keys+(at.toInt() to (decimal(easing) to transform+paint))},enabled=at>=1 && valid){
        Text(tr("Record values here","تسجيل القيم هنا"))
      }
      Strip { keys.keys.sorted().forEach { t-> InputChip(false,{at=t.toFloat()},{Text("$t ms")},trailingIcon={TextButton({keys=keys-t}){Text("×")}}) } }
    }
    Dial("X %",sx,1f..400f){sx=it}
    Dial("Y %",sy,1f..400f){sy=it}
    Dial("X °",rx,-180f..180f){rx=it}
    Dial("Y °",ry,-180f..180f){ry=it}
    Dial("Z °",rz,-360f..360f){rz=it}
    Dial("fax",ax,-2f..2f){ax=it}
    Dial("fay",ay,-2f..2f){ay=it}
  }
  if(draw||anim) OutlinedTextField(color,{color=it.take(6)},isError=!valid,label={Text("ASS · BBGGRR")})
  Text(preview.cues.firstOrNull()?.text.orEmpty().take(900))
}
