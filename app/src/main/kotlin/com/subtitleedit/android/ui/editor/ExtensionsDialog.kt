package com.subtitleedit.android.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
      Text(if (ext.remote) "DeepL API Free · ${ext.target}" else tr("Local JavaScript","JavaScript محلي"),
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
  var token by remember { mutableStateOf("") }
  var consent by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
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
      catch (e: ExtensionFailure) { error = tr(e.en,e.ar) }
      catch (e: java.util.concurrent.TimeoutException) { error = tr("Script timed out.","تجاوز السكربت الوقت المسموح.") }
      catch (e: Exception) { error = tr("Invalid package or result. Check the API and input size.",
        "تعذّر إكمال العملية. تحقّق من صيغة الإضافة والنتيجة وحجم النص.") }
      finally { busy = false }
    }
  }
  fun inspect(stream: () -> InputStream?) = task {
    candidate = withContext(Dispatchers.IO) {
      requireNotNull(stream()).use { ExtensionApi.parse(ExtensionApi.bounded(it)) }
    }
  }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) inspect { context.contentResolver.openInputStream(uri) }
  }
  fun back() {
    if (busy) return
    error = ""
    token = ""
    consent = false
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
                Text(tr("Read dialogue and propose text edits. You review every change before applying.",
                  "قراءة الحوار واقتراح تعديلات نصية. تراجع التغييرات قبل تطبيقها."))
              }
              item { Text(if (pending.remote) tr("Sends text to api-free.deepl.com only with your consent. Usage may count against your quota.",
                "يُرسل النص إلى api-free.deepl.com بموافقتك فقط. قد يُحتسب من رصيدك.")
                else tr("Runs locally without file or network access.","تعمل محليًا دون وصول للملفات أو الشبكة."),color = colors.primary) }
              item { Text(tr("Publisher details are self-declared. Install only from trusted sources.",
                "بيانات الناشر يكتبها المطوّر بنفسه. ثبّت من مصدر تثق به فقط."), style = MaterialTheme.typography.bodySmall) }
            }
            result != null -> {
              val changes = result.source.cues.filter { it.id in result.changes }
              item {
                Text(tr("${changes.size} changes · Text only","${changes.size} تغييرات · النص فقط"),
                  style = MaterialTheme.typography.titleMedium,color = colors.primary)
                Text(tr("Apply together and undo in one step.","طبّقها دفعة واحدة وتراجع عنها بخطوة واحدة."))
              }
              items(changes, key = { it.id }) { cue ->
                Surface(color = colors.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
                  Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("#${cue.index} · " + tr("Before","قبل"),style = MaterialTheme.typography.labelMedium)
                    Text(cue.text)
                    HorizontalDivider()
                    Text(tr("After","بعد"),style = MaterialTheme.typography.labelMedium,color = colors.primary)
                    Text(result.changes.getValue(cue.id), color = colors.primary)
                  }
                }
              }
            }
            current != null -> {
              item { ExtensionCard(current) }
              item {
                Text(tr("Scope","نطاق التشغيل"),style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  FilterChip(!all, { all = false; consent = false }, { Text(tr("Selected","المحدّد") + " (${ids.size})") }, enabled = !busy)
                  FilterChip(all, { all = true; consent = false }, { Text(tr("All","الكل") + " (${state.document.cues.size})") }, enabled = !busy)
                }
                Text(tr("Timing and formatting are protected. Drawing lines are skipped.",
                  "التوقيت ووسوم التنسيق محفوظة. تُستثنى سطور الرسم."),style = MaterialTheme.typography.bodySmall)
              }
              if (current.remote) item {
                OutlinedTextField(token,{ token = it.take(256) },modifier = Modifier.fillMaxWidth(),singleLine = true,
                  enabled = !busy,label = { Text("DeepL API Free") },visualTransformation = PasswordVisualTransformation(),
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                Text(tr("The key is not saved. Preview sends text and may consume your quota.",
                  "لا يُحفظ المفتاح. طلب المعاينة يرسل النص وقد يستهلك رصيدك."),color = colors.error)
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Checkbox(consent,{ consent = it },enabled = !busy)
                  Text(tr("Send this scope to api-free.deepl.com","أوافق على إرسال هذا النطاق إلى api-free.deepl.com"))
                }
              }
            }
            else -> {
              item {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.primaryContainer) {
                  Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Extension,null)
                    Text(tr("Add a tool","أضف أداة"), style = MaterialTheme.typography.titleLarge)
                    Text(tr("Choose a .sea.json file or try the included example.","اختر ملف ‎.sea.json أو جرّب المثال المرفق."))
                    Button(onClick = { picker.launch(arrayOf("*/*")) },enabled = !busy) {
                      Text(tr("Import extension","استيراد إضافة"))
                    }
                    if (installed.none { it.id == "org.sea.arabic-punctuation" })
                      OutlinedButton(onClick = { inspect { context.assets.open("extensions/arabic.sea.json") } },
                        enabled = !busy,modifier = Modifier.testTag("sample-extension")) {
                        Text(tr("Try Arabic punctuation","جرّب الترقيم العربي"))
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
                    FilledTonalButton(onClick = { selected = ext; all = false; error = "" },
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
            result != null -> result.changes.isNotEmpty()
            current != null -> (all || ids.isNotEmpty()) && (!current.remote || (consent && token.isNotBlank()))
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
                val key = token
                token = ""
                consent = false
                val diff = withContext(Dispatchers.IO) {
                  val lines = ExtensionApi.lines(doc,scopeIds)
                  val out = if (current.remote) ExtensionRuntime.translate(current,lines,key)
                    else ExtensionRuntime.local(context,current,lines)
                  ExtensionApi.preview(doc,lines,out)
                }
                if (diff.changes.isEmpty()) error = tr("No changes.","لا توجد تغييرات.") else preview = diff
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
    remove?.let { ext ->
      AlertDialog(onDismissRequest = { remove = null }, title = { Text(tr("Remove extension?","إزالة الإضافة؟")) },
        text = { Text(ext.title()) },confirmButton = { TextButton(onClick = {
          remove = null
          task { withContext(Dispatchers.IO) { store.remove(ext) }; reload() }
        }) { Text(tr("Remove","إزالة")) } },dismissButton = { TextButton(onClick = { remove = null }) { Text(tr("Cancel","إلغاء")) } })
    }
  }
}
