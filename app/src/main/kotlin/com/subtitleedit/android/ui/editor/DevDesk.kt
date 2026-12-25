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

import com.subtitleedit.android.extensions.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import android.graphics.Typeface
import android.graphics.Paint
import androidx.compose.ui.text.font.FontFamily

private fun familyKey(name:String)=name.lowercase().filter(Char::isLetterOrDigit)

@Composable
internal fun FontDesk(doc:SubtitleDocument,commit:(SubtitleDocument)->Unit,mux:(Set<String>)->Unit){
  val ctx=LocalContext.current
  val scope=rememberCoroutineScope()
  val fonts=remember { FontManager.listAppFonts(ctx) }
  val refs=remember(doc){
    val usage=linkedMapOf<String,StringBuilder>()
    val pattern=Regex("""\\fn([^\\}]+)""")
    for(c in doc.cues){
      val style=doc.styles.firstOrNull { it.name==c.styleName } ?: doc.styles.firstOrNull()
      val names=listOfNotNull(style?.fontName)+pattern.findAll(c.text).map { it.groupValues[1].trim() }.toList()
      for(name in names){
        val buf=usage.getOrPut(name){StringBuilder()}
        if(buf.length<4000) buf.append(c.text.replace(Regex("""\{[^{}]*\}"""),"").take(4000))
      }
    }
    usage
  }
  val files=fonts.map { it.file.name }+doc.embeddedFonts.keys
  fun matches(name:String)=files.distinct().filter {
    val key=familyKey(it.substringBeforeLast('.'))
    val family=familyKey(name)
    family.isNotEmpty() && key.startsWith(family) && key.removePrefix(family) in listOf("","regular","bold","italic","bolditalic","medium","light","black")
  }
  var chosen by remember { mutableStateOf(refs.keys.flatMap(::matches).toSet()) }
  var message by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  fun export(uri:Uri?){
    busy=true
    val selection=chosen
    scope.launch {
      try {
        val result=withContext(Dispatchers.IO){
          var total=0L
          val result=selection.associateWith { name->
            require(name.isNotBlank() && name.none { it in "\\/:" } && name!=".." && name!=".")
            val file=fonts.firstOrNull { it.file.name==name }?.file
            val bytes=doc.embeddedFonts[name]
            total+=bytes?.size?.toLong() ?: requireNotNull(file).length()
            require(total<=24*1024*1024)
            bytes ?: requireNotNull(file).readBytes()
          }
          if(uri!=null)ZipOutputStream(ctx.contentResolver.openOutputStream(uri,"wt")!!).use { out->
            result.forEach { (name,data)->out.putNextEntry(ZipEntry(name));out.write(data);out.closeEntry() }
          }
          result
        }
        message=tr("Collected","تم الجمع")+" × "+result.size
        if(uri==null)commit(doc.copy(embeddedFonts=doc.embeddedFonts+result))
      }catch(e:Exception){message=tr("Check files and 24 MB limit","تحقق من الملفات وحد ٢٤ ميغابايت")}
      finally {busy=false}
    }
  }
  val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){if(it!=null)export(it)}
  Text(tr("Style and fn references · approximate filename matching. Glyph sampling may use Android fallback. Check font licenses before sharing.","الأنماط ووسوم fn · مطابقة تقريبية بأسماء الملفات. فحص عينة المحارف قد يستخدم خط النظام البديل. راجع تراخيص الخطوط قبل مشاركتها."))
  Strip {
    FilledTonalButton({
      val names=fonts.filter { it.file.name in chosen }.map { it.name }.toSet()
      mux(names)
      message=tr("Selected app fonts for MKV","خطوط التطبيق المحددة لدمج MKV")+" × "+names.size
    },enabled=!busy && fonts.any { it.file.name in chosen }){Text("MKV")}
    Button({save.launch("SEA-fonts.zip")},enabled=chosen.isNotEmpty()&&!busy){Text("ZIP")}
    FilledTonalButton({export(null)},enabled=chosen.isNotEmpty()&&!busy){Text(tr("Attach to ASS","إرفاق بملف ASS"))}
  }
  Text(message)
  refs.forEach { (name,sample)->
    val names=matches(name)
    val styles=doc.styles.filter { it.fontName==name }
    Text(name+" "+(if(styles.any { it.bold })"B " else "")+(if(styles.any { it.italic })"I" else ""),style=MaterialTheme.typography.titleMedium)
    Text(names.joinToString().ifEmpty { tr("No match · select a file below","لا توجد مطابقة · اختر ملفًا أدناه") })
    var missing by remember(name){ mutableStateOf("") }
    LaunchedEffect(name){
      missing=withContext(Dispatchers.Default){
        runCatching {
          val font=fonts.firstOrNull { it.file.name in names } ?: return@runCatching ""
          val paint=Paint().apply { typeface=Typeface.createFromFile(font.file) }
          sample.toString().codePoints().distinct().limit(512).toArray().map { String(Character.toChars(it)) }.filterNot { it.isBlank() || paint.hasGlyph(it) }.joinToString("")
        }.getOrDefault("")
      }
    }
    if(missing.isNotEmpty())Text(tr("Missing","مفقود")+" · "+missing)
  }
  files.distinct().forEach { name->
    FilterChip(name in chosen,{chosen=if(name in chosen)chosen-name else chosen+name},{Text(name)})
  }
}

@Composable
internal fun LuaDesk(vm:EditorViewModel,doc:SubtitleDocument,ids:Set<Long>,close:()->Unit){
  val ctx=LocalContext.current
  val scope=rememberCoroutineScope()
  var source by remember { mutableStateOf(LuaSource("")) }
  var file by remember { mutableStateOf<Uri?>(null) }
  var log by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var names by remember { mutableStateOf(emptyList<String>()) }
  var macro by remember { mutableIntStateOf(1) }
  var chain by remember { mutableStateOf(listOf<Pair<LuaSource,Int>>()) }
  var result by remember { mutableStateOf<SubtitleDocument?>(null) }
  fun work(action:suspend ()->Unit){
    busy=true
    result=null
    log=""
    scope.launch {
      val start=android.os.SystemClock.elapsedRealtime()
      try { action() }
      catch(e:ExtensionFailure){log=tr(e.en,e.ar)}
      catch(e:StudioPrompt){log=tr("Interactive macro · use Extensions","ماكرو تفاعلي · استخدم الإضافات")}
      catch(e:Exception){log=tr("Check script, dependencies and file access.","تحقق من السكربت والمكتبات والوصول للملف.")+" "+e.message.orEmpty().take(250)}
      finally {
        busy=false
        log+="\n"+(android.os.SystemClock.elapsedRealtime()-start)+" ms"
      }
    }
  }
  fun load(uri:Uri)=work {
    source=withContext(Dispatchers.IO){ctx.contentResolver.openInputStream(uri)!!.use { LuaArchive.read(it) }}
    file=uri
    names=emptyList()
    macro=1
    log=source.libraries.keys.joinToString()
  }
  val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){ if(it!=null) load(it) }
  val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
    if(uri!=null)work {withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri,"wt")!!.bufferedWriter().use { it.write(source.text) }}}
  }
  Text(tr("Local sandbox · Lua or ZIP. Save exports the main file only. MoonScript and native modules are unsupported.","بيئة معزولة محلية · Lua أو ZIP. الحفظ للملف الرئيسي فقط. لا يُدعم MoonScript أو الوحدات الأصلية."))
  Strip {
    TextButton({open.launch(arrayOf("*/*"))},enabled=!busy){Text(tr("Open","فتح"))}
    TextButton({file?.let(::load)},enabled=file!=null&&!busy){Text(tr("Reload","إعادة تحميل"))}
    TextButton({save.launch("macro.lua")},enabled=!busy){Text(tr("Save copy","حفظ نسخة"))}
  }
  OutlinedTextField(source.text,{
    if(it.length<=131072){
      source=source.copy(text=it)
      names=emptyList()
      result=null
      macro=1
    }
  },Modifier.fillMaxWidth().height(260.dp),enabled=!busy,textStyle=MaterialTheme.typography.bodySmall.copy(fontFamily=FontFamily.Monospace),
    visualTransformation=Ink(MaterialTheme.colorScheme.primary,true),label={Text("Lua · "+source.text.lines().size)})
  Strip {
    FilledTonalButton({work {
      names=withContext(Dispatchers.Default){Studio.macros(ctx,Studio.importLua(ctx,source.text,source.libraries))}
      log=names.joinToString("\n")
    }},enabled=!busy){Text(tr("Check","فحص"))}
    names.forEachIndexed { i,s-> FilterChip(macro==i+1,{macro=i+1;result=null},{Text(s)},enabled=!busy) }
  }
  fun runSteps(steps:List<Pair<LuaSource,Int>>)=work {
    val trace=StringBuilder()
    val next=withContext(Dispatchers.Default){
      var current=doc
      for((src,n) in steps){
        val ext=Studio.importLua(ctx,src.text,src.libraries)
        trace.appendLine(ext.name+" #"+n)
        current=ExtensionRuntime.preview(ctx,ext,current,ids,emptyMap(),"",session=StudioSession(macro=n,report={trace.appendLine(it)})).applyToSource()
      }
      current
    }
    result=next
    log=trace.toString()+tr("Lines","السطور")+" "+doc.cues.size+" → "+next.cues.size+"\n"+
      next.cues.filterIndexed { i,c->c!=doc.cues.getOrNull(i) }.take(5).joinToString("\n"){it.text.take(150)}
  }
  Strip {
    Button({runSteps(listOf(source to macro))},enabled=!busy && source.text.isNotBlank()){Text(tr("Preview","معاينة"))}
    TextButton({chain=chain+(source to macro);result=null},enabled=!busy && names.isNotEmpty() && chain.size<8){Text(tr("Queue","أضف للسلسلة")+" +")}
    TextButton({runSteps(chain)},enabled=!busy && chain.isNotEmpty()){Text(tr("Run chain","تشغيل السلسلة")+" × "+chain.size)}
    TextButton({chain=emptyList();result=null},enabled=!busy){Text(tr("Clear","مسح"))}
  }
  if(busy) LinearProgressIndicator()
  Text(log)
  result?.let { next->
    Button({if(vm.uiState.value.document===doc)vm.commitCraft(next);close()},enabled=next!=doc){Text(tr("Apply preview","تطبيق المعاينة"))}
  }
}
