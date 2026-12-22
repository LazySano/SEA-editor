package com.subtitleedit.android.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.subtitleedit.android.extensions.LayerApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subtitleedit.android.extensions.*
import com.subtitleedit.android.ui.theme.SeaPreferences
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.*
import java.io.InputStream
import kotlinx.serialization.json.*

private fun Extension.title() = if (SeaPreferences.arabic) nameAr ?: name else name
private fun Extension.details() = if (SeaPreferences.arabic) descriptionAr ?: description else description

@Composable
private fun ExtensionCard(ext: Extension) {
  val colors = MaterialTheme.colorScheme
  Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(ext.title(),style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Text(ext.details(),style = MaterialTheme.typography.bodyMedium)
      Text("${ext.author} · v${ext.version} · API ${ext.api}",style = MaterialTheme.typography.labelMedium)
      Text(ext.id, style = MaterialTheme.typography.bodySmall)
      Text(if (ext.engine=="automation4") "Aegisub Automation 4 · Lua" else if (ext.remote) ext.endpoint.orEmpty() else tr("Local JavaScript","JavaScript محلي"),
        style = MaterialTheme.typography.labelLarge, color = if (ext.remote) colors.error else colors.primary)
    }
  }
}

@Composable
internal fun ExtensionsDialog(editor: EditorViewModel, dismiss: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val links = LocalUriHandler.current
  val store = remember { ExtensionStore(context) }
  val scope = rememberCoroutineScope()
  var installed by remember { mutableStateOf<List<Extension>>(emptyList()) }
  var disabled by remember { mutableStateOf(setOf<String>()) }
  var candidate by remember { mutableStateOf<Extension?>(null) }
  var selected by remember { mutableStateOf<Extension?>(null) }
  var preview by remember { mutableStateOf<Preview?>(null) }
  var remove by remember { mutableStateOf<Extension?>(null) }
  var all by remember { mutableStateOf(false) }
  var options by remember { mutableStateOf<Map<String,Int>>(emptyMap()) }
  var token by remember { mutableStateOf("") }
  var consent by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var macros by remember { mutableStateOf(emptyList<String>()) }
  var macro by remember { mutableIntStateOf(1) }
  var prompt by remember { mutableStateOf<JsonObject?>(null) }
  var includeComments by remember { mutableStateOf(false) }
  var answers by remember { mutableStateOf(emptyList<JsonObject>()) }
  var answer by remember { mutableStateOf<JsonObject?>(null) }
  var file by remember { mutableStateOf<android.net.Uri?>(null) }
  var model by remember { mutableStateOf<android.net.Uri?>(null) }
  val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file=it }
  val chooseModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { model=it }
  val state = editor.uiState.value
  val ids = state.checkedCueIds.ifEmpty { setOfNotNull(state.selectedCueId) }
  val current = selected
  val pending = candidate
  val result = preview
  val colors = MaterialTheme.colorScheme

  suspend fun reload() {
    installed = withContext(Dispatchers.IO) { store.installed() }
    disabled = installed.filterNot { store.enabled(it) }.map { it.id }.toSet()
  }
  LaunchedEffect(Unit) { reload() }

  fun task(action: suspend () -> Unit) {
    if (busy) return
    busy = true
    error = ""
    scope.launch {
      try { action() }
      catch (e: CancellationException) { throw e }
      catch (e: StudioPrompt) {
        if (selected!=null && answer==null && answers.size<8 && validPrompt(e.data)) prompt=e.data
        else error=tr("Unsupported form or dialog limit reached.","نموذج غير مدعوم أو تم بلوغ حدّ النوافذ.")
      }
      catch (e: ExtensionFailure) { error = tr(e.en,e.ar) }
      catch (e: java.util.concurrent.TimeoutException) { error = tr("Script timed out.","تجاوز السكربت الوقت المسموح.") }
      catch (e: Exception) { error = tr("Invalid package or result. Check the API and input size.",
        "تعذّر إكمال العملية. تحقّق من صيغة الإضافة والنتيجة وحجم النص.") }
      finally { busy = false }
    }
  }
  var luaSource by remember { mutableStateOf<String?>(null) }
  val libraries=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
    val source=luaSource
    if (source!=null && uris.isNotEmpty()) task {
      candidate=withContext(Dispatchers.IO) {
        require(uris.size<=12)
        val libs=mutableMapOf<String,String>()
        var size=source.toByteArray().size
        for (uri in uris) {
          val column=android.provider.OpenableColumns.DISPLAY_NAME
          val name=context.contentResolver.query(uri,arrayOf(column),null,null,null)?.use {
            require(it.moveToFirst())
            it.getString(0)
          } ?: error("name")
          require(name.endsWith(".lua") && name.matches(Regex("[A-Za-z0-9_.-]{1,100}")))
          val content=requireNotNull(context.contentResolver.openInputStream(uri)).use(ExtensionApi::bounded)
          size+=content.toByteArray().size
          require(size<=ExtensionApi.LIMIT && libs.put(name.dropLast(4),content)==null)
        }
        Studio.importLua(context,source,libs)
      }
      luaSource=null
    }
  }
  fun inspect(stream: () -> InputStream?) = task {
    luaSource=null
    val imported=withContext(Dispatchers.IO) { requireNotNull(stream()).use(LuaArchive::read) }
    val raw=imported.text
    if(!raw.trimStart().startsWith("{")) luaSource=raw
    candidate=withContext(Dispatchers.IO) {
      if(luaSource==null) ExtensionApi.parse(raw) else Studio.importLua(context,raw,imported.libraries)
    }
    luaSource=null
  }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) inspect { context.contentResolver.openInputStream(uri) }
  }
  fun back() {
    if (busy) return
    error = ""
    token = ""
    consent = false
    prompt=null
    answers=emptyList()
    answer=null
    when {
      result != null -> preview = null
      pending != null -> candidate = null
      current != null -> selected = null
      else -> dismiss()
    }
  }
  Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(modifier = Modifier.fillMaxSize().testTag("extension-page"), color = colors.surface) {
      Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(enabled = !busy,onClick = ::back,modifier = Modifier.testTag("extensions-back")) {
            Icon(Icons.Default.Close,tr("Close","إغلاق"))
          }
          Text(when {
            pending != null -> tr("Review installation","مراجعة التثبيت")
            result != null -> tr("Preview changes","معاينة التغييرات")
            current != null -> tr("Run extension","تشغيل الإضافة")
            else -> tr("Extensions","الإضافات")
          },Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
          IconButton(onClick = {
            val path = if (SeaPreferences.arabic) "README.ar.md" else "README.md"
            runCatching { links.openUri("https://github.com/LazySano/SEA-editor/blob/main/docs/extensions/$path") }
          }) { Icon(Icons.Default.MenuBook,tr("Developer guide","دليل المطوّر")) }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error,color = colors.error,modifier = Modifier.padding(vertical = 6.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(vertical = 12.dp)) {
          when {
            pending != null -> {
              item { ExtensionCard(pending) }
              val previous = installed.firstOrNull { it.id == pending.id }
              if (previous != null) item {
                Text(tr("Replaces ${previous.name} v${previous.version} by ${previous.author}. Verify its source.",
                  "ستستبدل ${previous.name} v${previous.version} من ${previous.author}. تحقّق من المصدر."),color = colors.error)
              }
              item {
                Text(tr("Requested access","الصلاحيات المطلوبة"),style = MaterialTheme.typography.titleMedium)
                Text(accessLabel(pending))
              }
              item { Text(if (pending.remote) tr("Requests may send the selected content to ${pending.endpoint} after approval.",
                "قد تُرسل بيانات النطاق المحدّد إلى ${pending.endpoint} بعد الموافقة.")
                else if(pending.api==2) tr("Offline. Only explicitly chosen inputs are shared.","محلي. يُسمح فقط بالمدخلات التي توافق عليها.")
                else tr("Runs locally without file or network access.","تعمل محليًا دون وصول للملفات أو الشبكة."),color = colors.primary) }
              item { Text(tr("Publisher details are self-declared. Install only from trusted sources.",
                "بيانات الناشر يكتبها المطوّر بنفسه. ثبّت من مصدر تثق به فقط."), style = MaterialTheme.typography.bodySmall) }
            }
            result != null -> {
              val changes = result.source.cues.filter { it.id in result.changes || it.id in result.retimed }
              item {
                Text(tr("${result.count} changes","${result.count} تغييرات"),
                  style = MaterialTheme.typography.titleMedium,color = colors.primary)
                Text(tr("Apply together and undo in one step.","طبّقها دفعة واحدة وتراجع عنها بخطوة واحدة."))
              }
              items(result.review) { Text(it,style=MaterialTheme.typography.bodyMedium) }
              if (result.additions.isNotEmpty()) {
                item { LayerPreview(result) }
                items(result.additions, key = { it.id }) { cue ->
                  Text("+ #${cue.index} · ${cue.startTimeMs}–${cue.endTimeMs} ms · ${cue.styleName}")
                  Text(cue.text,style = MaterialTheme.typography.bodySmall)
                }
              }
              items(changes, key = { it.id }) { cue ->
                val updated = result.retimed[cue.id]
                Surface(color = colors.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
                  Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("#${cue.index} · " + tr("Before","قبل"),style = MaterialTheme.typography.labelMedium)
                    Text(cue.text)
                    if (updated != null) Text(timingLabel(cue))
                    HorizontalDivider()
                    Text(tr("After","بعد"),style = MaterialTheme.typography.labelMedium,color = colors.primary)
                    Text(if (updated == null) result.changes.getValue(cue.id) else timingLabel(updated), color = colors.primary)
                  }
                }
              }
            }
            current != null -> {
              item { ExtensionCard(current) }
              item {
                Text(tr("Scope","نطاق التشغيل"),style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  FilterChip(!all, { all = false; consent = false; answers=emptyList() }, { Text(tr("Selected","المحدّد") + " (${ids.size})") }, enabled = !busy)
                  FilterChip(all, { all = true; consent = false; answers=emptyList() }, { Text(tr("All","الكل") + " (${state.document.cues.size})") }, enabled = !busy)
                }
                Text(accessLabel(current),style = MaterialTheme.typography.bodySmall)
              }
              if(current.engine=="automation4") item {
                Row(verticalAlignment=Alignment.CenterVertically) {
                  Checkbox(includeComments,{ includeComments=it; answers=emptyList() },enabled=!busy)
                  Text(tr("Include all ASS comments and templates","تضمين كل تعليقات ASS والقوالب"))
                }
                Text(tr("Templates can run code. Use trusted projects only. Changes may affect comments outside the selection.",
                  "قد تنفّذ القوالب شيفرة. استخدم مشاريع موثوقة فقط. قد تتغيّر تعليقات خارج التحديد."),style=MaterialTheme.typography.bodySmall)
              }
              items(macros.size) { i ->
                TextButton(enabled=!busy,onClick={ macro=i+1; answer=null; answers=emptyList() }) {
                  Text((if(macro==i+1) "✓ " else "")+macros[i])
                }
              }
              if ("file.read" in current.permissions) item {
                OutlinedButton(onClick={ chooseFile.launch(arrayOf("*/*")) }) {
                  Text(tr("Choose UTF-8 file","اختر ملف نص UTF-8") + if(file!=null) " ✓" else "")
                }
              }
              if ("model.read" in current.permissions) item {
                OutlinedButton(onClick={ chooseModel.launch(arrayOf("*/*")) }) {
                  Text(tr("Choose local model JSON","اختر نموذج JSON محليًا") + if(model!=null) " ✓" else "")
                }
              }
              if(current.permissions.size>1 && current.api==2) item {
                Row(verticalAlignment=Alignment.CenterVertically) {
                  Checkbox(consent,{consent=it},enabled=!busy)
                  Text(tr("Share listed inputs for this preview","السماح بقراءة المدخلات المذكورة لهذه المعاينة"))
                }
              }
              items(current.controls) { control ->
                val value = options.getValue(control.key)
                Text((if (SeaPreferences.arabic) control.labelAr ?: control.label else control.label) + " · " + value)
                Slider(value = value.toFloat(), valueRange = control.min.toFloat()..control.max.toFloat(),
                  enabled = !busy, onValueChange = {
                    options = options + (control.key to Math.round(it))
                    consent = false
                  })
              }
              if (current.remote) item {
                OutlinedTextField(token,{ token = it.take(256) },modifier = Modifier.fillMaxWidth(),singleLine = true,
                  enabled = !busy,label = { Text(tr("Bearer token (optional)","رمز Bearer اختياري")) },visualTransformation = PasswordVisualTransformation(),
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                Text(tr("The key is not saved. Preview sends text and may consume your quota.",
                  "لا يُحفظ المفتاح. طلب المعاينة يرسل النص وقد يستهلك رصيدك."),color = colors.error)
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Checkbox(consent,{ consent = it },enabled = !busy)
                  Text(tr("Send this scope to ${current.endpoint}","أوافق على إرسال بيانات هذا النطاق إلى ${current.endpoint}"))
                }
              }
            }
            else -> {
              item {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
                  Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Extension,null)
                    Text(tr("Add a tool","أضف أداة"), style = MaterialTheme.typography.titleLarge)
                    Text(tr("Choose .sea.json, .lua or a Lua ZIP. Import checks registration in isolation.","اختر ملف ‎.sea.json أو سكربت Aegisub ‎.lua أو ZIP موثوقًا. يُفحص تسجيل الأوامر في بيئة معزولة."))
                    Button(onClick = { picker.launch(arrayOf("*/*")) },enabled = !busy) {
                      Text(tr("Import extension","استيراد إضافة"))
                    }
                    if(luaSource!=null && !busy) {
                      Text(tr("Missing Lua modules? Select trusted library files together and retry.",
                        "إذا كانت هناك مكتبات ناقصة، اختر ملفات Lua الموثوقة معًا وأعد الفحص."))
                      OutlinedButton(onClick={libraries.launch(arrayOf("*/*"))}) {
                        Text(tr("Add Lua libraries","إضافة مكتبات Lua"))
                      }
                    }
                  }
                }
              }
              item { Text(tr("Installed","المثبّتة") + " · ${installed.size}",style = MaterialTheme.typography.titleMedium) }
              items(installed,key = { it.id }) { ext ->
                Column {
                  ExtensionCard(ext)
                  Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                    Switch(ext.id !in disabled,{ on -> store.toggle(ext,on); disabled = if (on) disabled - ext.id else disabled + ext.id })
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { remove = ext }) { Icon(Icons.Default.DeleteOutline,tr("Remove","إزالة")) }
                    FilledTonalButton(onClick = { task {
                        macros=if(ext.engine=="automation4") withContext(Dispatchers.IO){Studio.macros(context,ext)} else emptyList()
                        macro=1; includeComments=false; answers=emptyList(); file=null; model=null; answer=null; consent=false
                        options = ext.controls.associate { it.key to it.initial }; selected = ext; all = false; error = ""
                      } },
                      enabled = !busy && ext.id !in disabled, modifier = Modifier.testTag("run-"+ext.id)) {
                      Text(tr("Run","تشغيل"))
                    }
                  }
                }
              }
            }
          }
        }
        if (pending != null || current != null) Button(
          enabled = !busy && when {
            result != null -> result.count > 0
            current != null -> (all || ids.isNotEmpty()) && (!(current.remote || (current.api==2 && current.permissions.size>1)) || consent)
            else -> true
          },
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("extension-confirm"),
          onClick = {
            when {
              pending != null -> task {
                withContext(Dispatchers.IO) { store.install(pending) }
                reload()
                candidate = null
              }
              result != null -> {
                if (editor.applyExtension(result)) dismiss()
                else error = tr("Project changed. Preview again.","تغيّر المشروع. أعد المعاينة.")
              }
              current != null -> task {
                val doc = state.document
                val scopeIds = if (all) null else ids
                val approved = consent
                val key = token
                token = ""
                consent = false
                val diff = withContext(Dispatchers.IO) {
                  val media=if(current.api==2 && approved)
                    StudioMedia.read(context,current,state.videoUri,state.playbackPositionMs,file,model) else JsonObject(emptyMap())
                  ExtensionRuntime.preview(context,current,doc,scopeIds,options,key,state.playbackPositionMs,approved,
                    StudioSession(macro,answer,media,includeComments,answers,state.selectedCueId))
                }
                answers=emptyList()
                answer=null
                if (diff.count == 0) error = tr("No changes.","لا توجد تغييرات.") else preview = diff
              }
            }
          }) {
          Text(when {
            pending != null -> tr("Install","تثبيت")
            result != null -> tr("Apply changes","تطبيق التغييرات")
            current?.remote == true -> tr("Send and preview","إرسال ومعاينة")
            else -> tr("Preview","معاينة")
          })
        }
      }
    }
    prompt?.let { data -> StudioForm(data,{prompt=null; answers=emptyList()},{ if(current?.engine=="automation4") answers=answers+it else answer=it; prompt=null }) }
    remove?.let { ext ->
      AlertDialog(onDismissRequest = { remove = null }, title = { Text(tr("Remove extension?","إزالة الإضافة؟")) },
        text = { Text(ext.title()) },confirmButton = { TextButton(onClick = {
          remove = null
          task { withContext(Dispatchers.IO) { store.remove(ext) }; reload() }
        }) { Text(tr("Remove","إزالة")) } },dismissButton = { TextButton(onClick = { remove = null }) { Text(tr("Cancel","إلغاء")) } })
    }
  }
}

private fun accessLabel(ext: Extension) = when {
  ext.api==2 -> tr("Edit selected raw ASS lines and global styles. Other lines using a style may change.",
    "تعديل سطور ASS المحددة بوسومها والأنماط العامة. قد تتأثر سطور أخرى تستخدم النمط نفسه.") +
    ext.permissions.drop(1).joinToString("") { "\n• "+when(it) {
      "frames.read" -> tr("Video frame pixels","بكسلات إطارات الفيديو")
      "audio.read" -> tr("Audio waveform","الموجة الصوتية")
      "ocr.read" -> tr("Text recognized in video","النص المستخرج من الفيديو")
      "file.read" -> tr("Selected text file","ملف نص تختاره")
      else -> tr("Selected model","نموذج تختاره")
    } }
  ext.layers -> tr("Read dialogue and add ASS layers.", "قراءة الحوار وإضافة طبقات ASS.")
  ext.timing -> tr("Read dialogue and change timing, styles and layers.", "قراءة الحوار وتغيير التوقيت والأنماط والطبقات.")
  else -> tr("Read dialogue and edit text only.", "قراءة الحوار وتعديل النص فقط.")
}

private fun timingLabel(cue: com.subtitleedit.android.subtitle.SubtitleCue) =
  "${cue.startTimeMs}–${cue.endTimeMs} ms · ${cue.styleName} · " + (cue.assFields["layer"] ?: "0")

@Composable
private fun LayerPreview(result: Preview) {
  val doc = remember(result) { result.source.copy(cues = result.additions) }
  val info = remember(doc) { LayerApi.info(doc) }
  val from = result.additions.minOf { it.startTimeMs }
  val to = result.additions.maxOf { it.endTimeMs }
  var time by remember(result) { mutableLongStateOf(result.additions.first().let { (it.startTimeMs + it.endTimeMs)/2 }) }
  var size by remember { mutableStateOf(IntSize.Zero) }
  Text(tr("New layers · libass","الطبقات الجديدة · libass"))
  Box(Modifier.fillMaxWidth().aspectRatio((info.width.toFloat()/info.height).coerceIn(0.6f,3f))
    .background(androidx.compose.ui.graphics.Color(0xFF243448)).onSizeChanged { size = it }) {
    NativePreview(doc,time,size.width,size.height,info.width,info.height,Modifier.fillMaxSize())
  }
  Slider((time-from).toFloat(),{ time = from + it.toLong() },valueRange = 0f..(to-from-1).toFloat())
  Text("$time ms")
}
