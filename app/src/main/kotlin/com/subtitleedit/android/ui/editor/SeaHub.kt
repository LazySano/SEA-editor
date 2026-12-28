package com.subtitleedit.android.ui.editor

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier


import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.BuildConfig
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.ui.theme.SeaPreferences
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

internal enum class Page { Home, Editor, Tools, Library, Settings }
internal enum class Action { New, Open, Video, Extract, Mux, Sync, Shift, Quality, Replace, Batch, Styles, Preferences, Sample, Translate, Timing, Cleanup, Review, Extensions }
internal data class Recent(val name: String, val uri: Uri)

internal object Projects {
  private fun loadList(context: Context, key: String): List<Recent> = runCatching {
    val rows = JSONArray(context.getSharedPreferences("sea", 0).getString(key, "[]"))
    List(rows.length()) { i ->
      val row = rows.getJSONObject(i)
      Recent(row.getString("title"), Uri.parse(row.getString("uri")))
    }
  }.getOrDefault(emptyList())

  private fun saveItem(context: Context, key: String, name: String, uri: Uri) {
    if (!rememberFile(context, uri)) return
    val prefs = context.getSharedPreferences("sea", 0)
    val all = listOf(Recent(name, uri)) + loadList(context, key).filterNot { it.uri == uri }
    val rows = JSONArray()
    all.filterIndexed { i, item -> i < 12 || prefs.getBoolean(pinKey(item.uri), false) }
      .forEach { rows.put(JSONObject().put("title", it.name).put("uri", it.uri.toString())) }
    prefs.edit().putString(key, rows.toString()).apply()
  }

  fun recent(context: Context): List<Recent> = loadList(context, "recent")
  fun recentVideos(context: Context): List<Recent> = loadList(context, "recent_videos")

  fun pinKey(uri: Uri) = "pin:$uri"
  fun rememberFile(context: Context, uri: Uri): Boolean = runCatching {
    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }.isSuccess

  fun record(context: Context, name: String, uri: Uri) = saveItem(context, "recent", name, uri)
  fun recordVideo(context: Context, name: String, uri: Uri) = saveItem(context, "recent_videos", name, uri)
}

@Composable
private fun Section(text: String) {
  Text(text, Modifier.padding(top = 14.dp, bottom = 4.dp, start = 6.dp),
    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun Tile(icon: ImageVector, title: String, detail: String = "", onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = colors.surfaceContainerLow) {
    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.size(44.dp).background(colors.primaryContainer, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center) { Icon(icon, null, tint = colors.onPrimaryContainer) }
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
      }
      Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
    }
  }
}

@Composable
private fun Hero(state: EditorUiState, open: () -> Unit) {
  val doc = state.document
  val total = doc.cues.size
  val done = remember(doc) { doc.cues.count { it.text.isNotBlank() } }
  Surface(onClick = open, shape = RoundedCornerShape(32.dp), color = Color(0xff003f55), contentColor = Color.White) {
    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF06394E), Color(0xFF006E77))))) {
      Canvas(Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height
        for (i in 0..2) {
          val y = h * (0.71f + i * 0.11f)
          val wave = Path().apply {
            moveTo(0f,y)
            cubicTo(w*0.35f, y-h*0.4f, w*0.58f, y+h*0.36f, w, y-h*0.13f)
            lineTo(w,h); lineTo(0f,h); close()
          }
          drawPath(wave, Color(0xFF5CE6CE).copy(alpha = 0.08f + i*0.04f))
        }
      }
      Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Subtitles, null, tint = Color(0xFF9AF5E1))
          Text(if (total == 0) tr("New project","مشروع جديد") else tr("Continue editing","متابعة التحرير"), style = MaterialTheme.typography.labelLarge)
          Spacer(Modifier.weight(1f))
          Text(doc.format.name, color = Color(0xFFAEF8E9), fontWeight = FontWeight.Bold)
        }
        Text(if (total == 0) tr("Start a subtitle file","أنشئ ملف ترجمة") else doc.fileName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
          maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (total == 0) Text("ASS   •   SRT   •   VTT", color = Color(0xFF9AF5E1))
        else Text(tr("$done of $total lines contain text","$done من $total سطرًا تحتوي على نص"), style = MaterialTheme.typography.bodyMedium)
        if (total > 0) LinearProgressIndicator(progress = { done.toFloat()/total },
          modifier = Modifier.fillMaxWidth().height(7.dp), color = Color(0xFF8DF6D9), trackColor = Color.White.copy(alpha = 0.2f))
      }
    }
  }
}

@Composable
internal fun SeaHub(tabs:ProjectTabs, page: Page, state: EditorUiState, navigate: (Page) -> Unit,
                    action: (Action) -> Unit, reopen: (Uri) -> Unit, reopenVideo: (Uri) -> Unit,
                    restore: (AutosaveEntry) -> Unit) {
  val labels = listOf(tr("Home","الرئيسية"), tr("Editor","المحرر"), tr("Tools","الأدوات"), tr("Library","المكتبة"), tr("Settings","الإعدادات"))
  val icons = listOf(Icons.Default.Home, Icons.Default.Edit, Icons.Default.Build, Icons.Default.CollectionsBookmark, Icons.Default.Settings)
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colors = MaterialTheme.colorScheme
  val preferences = remember(context) { context.getSharedPreferences("sea",0) }
  val history = remember(context) { context.getSharedPreferences("history", 0) }
  var pinRevision by remember { mutableIntStateOf(0) }
  val recents = remember(page,pinRevision) { Projects.recent(context).sortedByDescending { preferences.getBoolean(Projects.pinKey(it.uri),false) } }
  val recentVideos = remember(page, pinRevision) { Projects.recentVideos(context).sortedByDescending { preferences.getBoolean(Projects.pinKey(it.uri), false) } }
  var fonts by remember { mutableStateOf<List<AppFontEntry>>(emptyList()) }
  var saves by remember { mutableStateOf<List<AutosaveEntry>>(emptyList()) }
  var fontStatus by remember { mutableStateOf("") }
  LaunchedEffect(page) {
    if (page == Page.Home) saves = withContext(Dispatchers.IO) { AutosaveManager.listAutosaves(context) }
    if (page == Page.Library) fonts = withContext(Dispatchers.IO) { FontManager.listAppFonts(context) }
  }
  val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
    if (files.isNotEmpty()) scope.launch {
      val count = withContext(Dispatchers.IO) {
        files.count { uri -> runCatching { FontManager.importFont(context, uri) }.getOrNull() != null }
      }
      fonts = withContext(Dispatchers.IO) { FontManager.listAppFonts(context) }
      fontStatus = tr("Imported $count / ${files.size}","تم استيراد $count من ${files.size}")
    }
  }
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val wide = maxWidth >= 720.dp
    Row(Modifier.fillMaxSize()) {
      if (wide) NavigationRail {
        Page.entries.forEachIndexed { i, dest ->
          NavigationRailItem(page == dest, { navigate(dest) }, { Icon(icons[i], null) }, label = { Text(labels[i]) })
        }
      }
      Scaffold(bottomBar = {
        if (!wide) NavigationBar(containerColor = colors.surfaceContainerLow) {
          Page.entries.forEachIndexed { i, dest ->
            NavigationBarItem(page == dest, { navigate(dest) }, { Icon(icons[i],null) },
              label = { Text(labels[i], maxLines = 1, style = MaterialTheme.typography.labelSmall) })
          }
        }
      }) { inset ->
        key(page) {
          LazyColumn(Modifier.padding(inset).hubWidth(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            item {
              Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (page == Page.Home) "SEA Editor" else labels[page.ordinal], Modifier.weight(1f),
                  style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                if (page != Page.Settings) FilledTonalIconButton(onClick = { navigate(Page.Settings) }) {
                  Icon(Icons.Default.Settings, labels.last())
                }
              }
            }
            when (page) {
              Page.Home -> {
                item { Hero(state) { if (state.document.cues.isEmpty()) action(Action.New) else navigate(Page.Editor) } }
                item {
                  Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button({ action(Action.New) }, Modifier.weight(1f).heightIn(min = 56.dp)) {
                      Icon(Icons.Default.Add,null); Spacer(Modifier.width(6.dp)); Text(tr("New","جديد"))
                    }
                    FilledTonalButton({ action(Action.Open) }, Modifier.weight(1f).heightIn(min = 56.dp)) {
                      Icon(Icons.Default.FolderOpen,null); Spacer(Modifier.width(6.dp)); Text(tr("Open","فتح ملف"))
                    }
                  }
                }
                item { Tile(Icons.Default.Movie, tr("Open an MKV track","فتح مسار من MKV"),tr("Extract subtitles for editing","استخرج الترجمة لتحريرها")) { action(Action.Extract) } }
                item { ReleaseAlertSettings(home=true) }
                item { Section(tr("Recent projects","المشاريع الأخيرة")) }
                if (recents.isEmpty() && recentVideos.isEmpty()) item { Tile(Icons.Default.Description,tr("Try a sample","جرّب ملفًا نموذجيًا"),tr("Explore the editor","تعرّف على أدوات التحرير")) { action(Action.Sample) } }
                items(recents, key = { "sub:${it.uri}" }) { recent ->
                  val pin = Projects.pinKey(recent.uri)
                  val pinned = preferences.getBoolean(pin,false)
                  val linkedVideoName = history.getString("videoName:${recent.uri}", null)
                  val hasLinkedVideo = history.getString("video:${recent.uri}", null) != null
                  val detail = when {
                    !linkedVideoName.isNullOrBlank() -> tr("With video: $linkedVideoName","مع الفيديو: $linkedVideoName")
                    hasLinkedVideo -> tr("Subtitle + video","ترجمة + فيديو")
                    else -> tr("Subtitle project","مشروع ترجمة")
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                      Tile(Icons.Default.Description, recent.name, detail) { reopen(recent.uri) }
                    }
                    IconButton(onClick = {
                      preferences.edit().putBoolean(pin,!pinned).apply()
                      pinRevision++
                    }) {
                      Icon(if (pinned) Icons.Default.Star else Icons.Default.StarBorder,
                        if (pinned) tr("Unpin","إلغاء التثبيت") else tr("Pin","تثبيت"),
                        tint = if (pinned) colors.primary else colors.onSurfaceVariant)
                    }
                  }
                }
                items(recentVideos, key = { "vid:${it.uri}" }) { video ->
                  val pin = Projects.pinKey(video.uri)
                  val pinned = preferences.getBoolean(pin, false)
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                      Tile(Icons.Default.VideoFile, video.name, tr("Opened video","فيديو مفتوح")) { reopenVideo(video.uri) }
                    }
                    IconButton(onClick = {
                      preferences.edit().putBoolean(pin, !pinned).apply()
                      pinRevision++
                    }) {
                      Icon(if (pinned) Icons.Default.Star else Icons.Default.StarBorder,
                        if (pinned) tr("Unpin","إلغاء التثبيت") else tr("Pin","تثبيت"),
                        tint = if (pinned) colors.primary else colors.onSurfaceVariant)
                    }
                  }
                }
                if (saves.isNotEmpty()) item { Section(tr("Autosaved copies","نسخ الحفظ التلقائي")) }
                items(saves.take(6)) { backup ->
                  Tile(Icons.Default.Restore,backup.fileName,java.text.DateFormat.getDateTimeInstance().format(java.util.Date(backup.lastModifiedMs))) { restore(backup) }
                }
              }
              Page.Tools -> {
                item { Section(tr("Editing modes","أوضاع التحرير")) }
                item { Tile(Icons.Default.Translate,tr("Translate","ترجمة"),tr("Original and translation","النص الأصلي والترجمة")) { action(Action.Translate) } }
                item { Tile(Icons.Default.Timer,tr("Timing","توقيت")) { action(Action.Timing) } }
                item { Tile(Icons.Default.Extension,tr("Extensions","الإضافات"),tr("Install and run scripts","تثبيت السكربتات وتشغيلها")) { action(Action.Extensions) } }
                item { Tile(Icons.Default.FactCheck,tr("Quality review","مراجعة الجودة")) { action(Action.Quality) } }
                item { Tile(Icons.Default.Assignment,tr("Review notes and progress","ملاحظات المراجعة والتقدّم")) { action(Action.Review) } }
                item { Section(tr("Video and timing","الفيديو والتوقيت")) }
                item { Tile(Icons.Default.VideoFile,tr("Load video","تحميل فيديو")) { action(Action.Video) } }
                item { Tile(Icons.Default.Sync,tr("Visual sync","مزامنة بصرية")) { action(Action.Sync) } }
                item { Tile(Icons.Default.Schedule,tr("Shift timings","إزاحة التوقيت")) { action(Action.Shift) } }
                item { Section(tr("Files and text","الملفات والنصوص")) }
                item { Tile(Icons.Default.Movie,tr("Extract MKV subtitles","استخراج الترجمة من MKV")) { action(Action.Extract) } }
                item { Tile(Icons.Default.VideoLibrary,tr("Mux MKV","دمج مسارات MKV")) { action(Action.Mux) } }
                item { Tile(Icons.Default.Spellcheck,tr("Arabic cleanup","تنظيف العربية"),tr("Vowels, kashida and punctuation","التشكيل والتطويل وعلامات الترقيم")) { action(Action.Cleanup) } }
                item { Tile(Icons.Default.FindReplace,tr("Find and replace","بحث واستبدال")) { action(Action.Replace) } }
                item { Tile(Icons.Default.Layers,tr("Batch conversion","تحويل جماعي")) { action(Action.Batch) } }
              }
              Page.Library -> {
                item { Tile(Icons.Default.Palette,tr("Manage ASS styles","إدارة أنماط ASS"),state.document.fileName) { action(Action.Styles) } }
                item { Section(tr("Document styles","أنماط الملف")) }
                items(state.document.styles) { style ->
                  Tile(Icons.Default.FormatColorText,style.name,"${style.fontName} · ${style.fontSize.toInt()}") { action(Action.Styles) }
                }
                item { Glossary() }
                item { Section(tr("Local fonts","الخطوط المحلية")) }
                item { Tile(Icons.Default.Add,tr("Import fonts","استيراد خطوط"),"TTF · OTF · TTC") { importer.launch(arrayOf("*/*")) } }
                if (fontStatus.isNotBlank()) item { Text(fontStatus) }
                items(fonts) { font ->
                  val family = remember(font) { runCatching { FontManager.loadComposeFontFamily(context,font.name) }.getOrNull() }
                  Column(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, MaterialTheme.shapes.medium).padding(16.dp)) {
                    Text(font.name, style = MaterialTheme.typography.labelMedium, color = colors.primary)
                    Text("أبجد هوز  •  SEA 0123", fontFamily = family, style = MaterialTheme.typography.titleLarge)
                  }
                }
              }
              Page.Settings -> item { SettingsContent(tabs,state) { action(Action.Preferences) } }
              Page.Editor -> Unit
            }
          }
        }
      }
    }
  }
}

private fun Modifier.hubWidth() = fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 760.dp)

@Composable
private fun Choice(title: String, options: List<Pair<String,String>>, selected: String, change: (String) -> Unit) {
  Section(title)
  options.chunked(3).forEach { group ->
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      group.forEachIndexed { index, (value, label) ->
        val active = value == selected
        val edge = 26.dp
        val shape = if (active) RoundedCornerShape(edge) else RoundedCornerShape(
          topStart = if (index == 0) edge else 7.dp, bottomStart = if (index == 0) edge else 7.dp,
          topEnd = if (index == group.lastIndex) edge else 7.dp, bottomEnd = if (index == group.lastIndex) edge else 7.dp)
        Surface(selected = active, onClick = { change(value) }, shape = shape, modifier = Modifier.weight(1f),
          color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh) {
          Box(Modifier.heightIn(min = 52.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsContent(tabs:ProjectTabs, state: EditorUiState, preferences: () -> Unit) {
  val links = LocalUriHandler.current
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val repo = "https://github.com/" + UpdateChecker.DEFAULT_GITHUB_REPO
  val version = BuildConfig.VERSION_NAME
  var showCustomColorPicker by remember { mutableStateOf(false) }
  var backups by remember { mutableStateOf(false) }
  var source by remember { mutableStateOf(UpdateSource.SEA) }
  var progress by remember { mutableStateOf<Float?>(null) }
  val system = "system" to tr("System","النظام")
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
      Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.subtitleedit.android.R.drawable.ic_launcher_foreground), null, Modifier.size(62.dp).background(Color(0xFF073D62),MaterialTheme.shapes.medium))
        Column {
          Text("SEA Editor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
          Text("v$version · ${BuildConfig.VERSION_CODE}", style = MaterialTheme.typography.bodyMedium)
          Text(tr("Subtitle editor for Android","محرّر ترجمة لأندرويد"), style = MaterialTheme.typography.bodySmall)
        }
      }
    }
    Choice(tr("App language","لغة التطبيق"), listOf(system, "ar" to "العربية","en" to "English"),
      SeaPreferences.language, SeaPreferences::chooseLanguage)
    Choice(tr("Appearance","المظهر"), listOf(system,"light" to tr("Light","فاتح"),"dark" to tr("Dark","داكن")),
      SeaPreferences.appearance, SeaPreferences::chooseTheme)
    Choice(tr("Theme color","لون المظهر"), listOf(
      "ocean" to tr("Ocean","محيطي"), "emerald" to tr("Emerald","زمردي"),
      "violet" to tr("Violet","بنفسجي"), "rose" to tr("Rose","وردي"),
      "amber" to tr("Amber","كهرماني"), "custom" to tr("Custom","مخصّص")
    ), SeaPreferences.themeAccent) { code ->
      if (code == "custom") showCustomColorPicker = true else SeaPreferences.chooseThemeAccent(code)
    }
    if (showCustomColorPicker) {
      com.subtitleedit.android.ui.batch.AdvancedColorPickerDialog(
        title = tr("Custom theme color","لون المظهر المخصّص"),
        initialArgb = SeaPreferences.customColorArgb,
        onDismiss = { showCustomColorPicker = false },
        onConfirm = { SeaPreferences.chooseCustomColor(it); showCustomColorPicker = false },
        showAlpha = false
      )
    }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
      Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val pct = kotlin.math.round(SeaPreferences.uiScale * 100).toInt()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
          Text(tr("Display scale (DPI)","مقياس العرض (DPI)"), style = MaterialTheme.typography.titleMedium)
          Text("$pct%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
          value = SeaPreferences.uiScale,
          onValueChange = { SeaPreferences.chooseUiScale(it) },
          valueRange = 0.70f..1.40f,
          steps = 13,
        )
        Strip {
          listOf(0.75f to "75%", 0.85f to "85%", 1.0f to "100%", 1.15f to "115%", 1.30f to "130%").forEach { (scale, label) ->
            FilterChip(
              selected = kotlin.math.abs(SeaPreferences.uiScale - scale) < 0.03f,
              onClick = { SeaPreferences.chooseUiScale(scale) },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }
    }
    Section(tr("Editing","التحرير"))
    Tile(Icons.Default.Tune,tr("Editor and backups","المحرّر والنسخ الاحتياطية"),
      tr("Reading speed, seeking and autosave","سرعة القراءة والتنقل والحفظ التلقائي"),preferences)
    Tile(Icons.Default.CloudUpload,tr("Backup and restore","النسخ الاحتياطي والاستعادة"),
      tr("Local ZIP, Drive, Dropbox and WebDAV","ملف ZIP محلي وDrive وDropbox وWebDAV")) { backups=true }
    if(backups) BackupScreen(tabs,state){backups=false}
    ReleaseAlertSettings()
    Choice(tr("Update source","مصدر التحديثات"),
      listOf("SEA" to tr("Nightly · Alpha\nLazySano","ليلي · ألفا\nLazySano"),
        "ORIGINAL" to tr("Main · Stable\nnarutojawad","الرئيسي · مستقر\nnarutojawad")), source.name) {
      if (progress == null) source = UpdateSource.valueOf(it)
    }
    androidx.compose.runtime.key(source) {
      val original = source == UpdateSource.ORIGINAL
      var checking by remember { mutableStateOf(false) }
      var failed by remember { mutableStateOf(false) }
      var result by remember { mutableStateOf<List<AppReleaseInfo>?>(null) }
      var selected by remember { mutableStateOf(0) }
      var expanded by remember { mutableStateOf(false) }
      if (original) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.tertiaryContainer) {
          Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Before installing the narutojawad build","قبل تثبيت نسخة narutojawad"), style = MaterialTheme.typography.titleMedium)
            Text(tr("A different signing key can prevent installation over this app. Back up your projects before switching. Some features may be older, newer or not fully tested. Updating over SEA Editor may fail or cause problems. We recommend installing the original app directly from its repository.",
              "قد يمنع اختلاف مفتاح التوقيع التثبيت فوق نسختك. انسخ مشاريعك احتياطيًا قبل الانتقال. قد تكون بعض الميزات أقدم أو أحدث من ميزات SEA Editor، وقد لا تكون اختُبرت بما يكفي. قد يفشل التحديث فوق النسخة الحالية أو يسبّب مشاكل. ننصح بتثبيت التطبيق الأصلي مباشرةً من مستودعه."))
            Button(onClick = { links.openUri(source.url) }) {
              Text(tr("Open original repository","فتح المستودع الأصلي"))
            }
          }
        }
      }
      Tile(Icons.Default.SystemUpdate, if (checking) tr("Checking…","جارٍ التحقق…") else if (original) tr("Browse releases","تصفّح الإصدارات") else tr("Check for updates","التحقق من التحديثات"),
        tr("Includes preview releases","يشمل الإصدارات التجريبية")) {
        if (!checking && progress == null) scope.launch {
          checking = true
          failed = false
          result = null
          selected = 0
          try { result = withContext(Dispatchers.IO) { UpdateChecker.fetchReleases(version, source) } }
          catch (e: CancellationException) { throw e }
          catch (e: Exception) { failed = true }
          finally { checking = false }
        }
      }
      if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
      if (failed) Text(tr("Could not complete the update. Check your connection or open Releases.",
        "تعذّر إكمال التحديث. تحقق من الاتصال أو افتح صفحة الإصدارات."), color = MaterialTheme.colorScheme.error)
      result?.let { releases ->
        if (releases.isEmpty()) Text(tr("No releases found","لا توجد إصدارات"))
        releases.getOrNull(selected)?.let { release ->
          val labels = releases.map { it.tagName + " · " + if (it.preview) tr("Preview","تجريبي") else tr("Stable","مستقر") }
          Box {
            OutlinedButton(enabled = progress == null, onClick = { expanded = true }) {
              Text(tr("Version","الإصدار") + "  " + labels[selected] + " ▾")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
              labels.forEachIndexed { index, label ->
                DropdownMenuItem(text = { Text(label) }, onClick = {
                  selected = index
                  failed = false
                  expanded = false
                })
              }
            }
          }
          if (!original) Text(when {
            release.isNewer -> tr("Newer version","إصدار أحدث")
            release.versionName == version -> tr("Installed","مثبّت حاليًا")
            else -> tr("Older version","إصدار أقدم")
          }, color = MaterialTheme.colorScheme.primary)
          val parts = release.releaseNotes.split("## English")
          val notes = if (SeaPreferences.arabic && parts.first().isNotBlank()) parts.first() else parts.last()
          if (notes.isNotBlank()) Text(
            notes.replace("<div dir=\"rtl\">", "").replace("</div>", "").replace("## العربية", "").replace("### ", "").trim(),
            maxLines = 8,
            overflow = TextOverflow.Ellipsis,
          )
          TextButton(onClick = { links.openUri(release.htmlUrl) }) {
            Text(tr("View release on GitHub","عرض الإصدار على GitHub"))
          }
          val url = release.apkDownloadUrl
          if (url != null && url.startsWith("$repo/releases/download/")) {
            Button(enabled = progress == null, onClick = {
              scope.launch {
                failed = false
                progress = 0f
                try {
                  val apk = withContext(Dispatchers.IO) {
                    UpdateChecker.downloadApk(context, url, release.apkName ?: "SEA-editor.apk") { progress = it }
                  }
                  UpdateChecker.launchApkInstaller(context, apk)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { failed = true }
                finally { progress = null }
              }
            }) { Text(tr("Download update","تنزيل التحديث")) }
            progress?.let { value -> LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth()) }
          }
        }
      }
    }
    ReleaseHighlights(version,repo)
    Tile(Icons.Default.History,tr("All SEA Editor releases","كل إصدارات SEA Editor")) { links.openUri("$repo/releases") }
    Tile(Icons.Default.Code,tr("Source and contributors","المصدر والمساهمون"),UpdateChecker.DEFAULT_GITHUB_REPO) { links.openUri(repo) }
  }
}

@Composable
private fun CloudSyncSetupDialog(
  state: CloudSyncState,
  onDismiss: () -> Unit,
  onStatus: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var tab by remember {
    mutableStateOf(
      if (state.activeProvider != CloudProvider.NONE) state.activeProvider else CloudProvider.WEBDAV
    )
  }
  var googleId by remember(state.googleClientId) { mutableStateOf(state.googleClientId) }
  var dropboxKey by remember(state.dropboxAppKey) { mutableStateOf(state.dropboxAppKey) }
  var webDavUrl by remember(state.webDavUrl) { mutableStateOf(state.webDavUrl) }
  var webDavUser by remember(state.webDavUser) { mutableStateOf(state.webDavUser) }
  var webDavPass by remember { mutableStateOf("") }
  var dialogMsg by remember { mutableStateOf("") }
  var showGuide by remember { mutableStateOf(false) }
  var testing by remember { mutableStateOf(false) }
  val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Cloud Account Setup","إعداد الحساب السحابي")) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Strip {
          listOf(
            CloudProvider.GOOGLE_DRIVE to "Drive",
            CloudProvider.DROPBOX to "Dropbox",
            CloudProvider.WEBDAV to "WebDAV",
          ).forEach { (provider, label) ->
            FilterChip(
              selected = tab == provider,
              onClick = { tab = provider; dialogMsg = "" },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        when (tab) {
          CloudProvider.GOOGLE_DRIVE -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                tr("Redirect URI: ${CloudSyncManager.GOOGLE_REDIRECT_URI}", "رابط إعادة التوجيه: ${CloudSyncManager.GOOGLE_REDIRECT_URI}"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(CloudSyncManager.GOOGLE_REDIRECT_URI))
                dialogMsg = tr("Redirect URI copied","تم نسخ رابط إعادة التوجيه")
              }) { Text(tr("Copy","نسخ")) }
            }
            TextButton(onClick = { showGuide = !showGuide }) {
              Text(if (showGuide) tr("Hide setup guide","إخفاء دليل الإعداد") else tr("How to get Google OAuth Client ID?","كيف تحصل على معرّف Google OAuth؟"))
            }
            if (showGuide) {
              Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(
                  tr(
                    "1. Open console.cloud.google.com → Enable Google Drive API.\n" +
                      "2. Google Auth Platform: External → add your email as Test user; add scopes drive.file, userinfo.email, openid.\n" +
                      "3. Clients → Create OAuth client ID (Android: com.subtitleedit.android + SHA-1).\n" +
                      "4. Open client → Advanced settings → check Enable custom URI scheme → Save (wait ~5 min).\n" +
                      "5. Paste Client ID below & tap Sign in with Google.",
                    "1. افتح console.cloud.google.com وفعّل Google Drive API.\n" +
                      "2. في Google Auth Platform اختر External وأضف بريدك ضمن Test users، وأضف نطاقات drive.file و userinfo.email و openid.\n" +
                      "3. من Clients أنشئ OAuth client ID (Android: الحزمة com.subtitleedit.android + SHA-1).\n" +
                      "4. افتح العميل ← Advanced settings ← فعّل Enable custom URI scheme ← Save (انتظر ~5 دقائق).\n" +
                      "5. الصق Client ID أدناه واضغط تسجيل الدخول عبر Google."
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
            OutlinedTextField(
              value = googleId,
              onValueChange = { googleId = it },
              label = { Text(tr("Google OAuth Client ID","معرّف عميل Google OAuth")) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            if (state.googleConnected) {
              Text(tr("Connected: ${state.googleEmail.ifBlank { "Google Drive" }}","متصل: ${state.googleEmail.ifBlank { "Google Drive" }}"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { CloudSyncManager.signOut(context, CloudProvider.GOOGLE_DRIVE) }) {
                  Text(tr("Sign Out","تسجيل الخروج"))
                }
                if (state.activeProvider != CloudProvider.GOOGLE_DRIVE) {
                  Button(onClick = { CloudSyncManager.setActiveProvider(context, CloudProvider.GOOGLE_DRIVE); onDismiss() }) {
                    Text(tr("Use Drive","استخدام Drive"))
                  }
                }
              }
            } else {
              Button(
                enabled = googleId.isNotBlank(),
                onClick = {
                  runCatching { CloudSyncManager.startOAuthLogin(context, CloudProvider.GOOGLE_DRIVE, googleId) }
                    .onFailure { dialogMsg = it.message ?: "Failed" }
                },
                modifier = Modifier.fillMaxWidth(),
              ) { Text(tr("Sign in with Google","تسجيل الدخول عبر Google")) }
            }
          }
          CloudProvider.DROPBOX -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                tr("Redirect URI: ${CloudSyncManager.REDIRECT_URI}", "رابط إعادة التوجيه: ${CloudSyncManager.REDIRECT_URI}"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(CloudSyncManager.REDIRECT_URI))
                dialogMsg = tr("Redirect URI copied","تم نسخ رابط إعادة التوجيه")
              }) { Text(tr("Copy","نسخ")) }
            }
            TextButton(onClick = { showGuide = !showGuide }) {
              Text(if (showGuide) tr("Hide setup guide","إخفاء دليل الإعداد") else tr("How to get Dropbox App Key?","كيف تحصل على مفتاح Dropbox؟"))
            }
            if (showGuide) {
              Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(
                  tr(
                    "1. Open dropbox.com/developers/apps → Create app.\n" +
                      "2. Choose Scoped access → App folder → name it SEA Editor Backup.\n" +
                      "3. Permissions tab: enable account_info.read, files.content.write, files.content.read → Submit.\n" +
                      "4. Settings tab → OAuth 2: add Redirect URI com.subtitleedit.android://oauth2redirect & enable Allow public clients.\n" +
                      "5. Copy App key below and tap Sign in with Dropbox.",
                    "1. افتح dropbox.com/developers/apps ← Create app.\n" +
                      "2. اختر Scoped access ← App folder باسم SEA Editor Backup.\n" +
                      "3. من تبويب Permissions فعّل account_info.read و files.content.write و files.content.read ثم Submit.\n" +
                      "4. في Settings ← OAuth 2 أضف com.subtitleedit.android://oauth2redirect وتأكد من تفعيل Allow public clients.\n" +
                      "5. انسخ App key أدناه واضغط تسجيل الدخول عبر Dropbox."
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
            OutlinedTextField(
              value = dropboxKey,
              onValueChange = { dropboxKey = it },
              label = { Text(tr("Dropbox App Key","مفتاح تطبيق Dropbox")) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            if (state.dropboxConnected) {
              Text(tr("Connected: ${state.dropboxEmail.ifBlank { "Dropbox" }}","متصل: ${state.dropboxEmail.ifBlank { "Dropbox" }}"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { CloudSyncManager.signOut(context, CloudProvider.DROPBOX) }) {
                  Text(tr("Sign Out","تسجيل الخروج"))
                }
                if (state.activeProvider != CloudProvider.DROPBOX) {
                  Button(onClick = { CloudSyncManager.setActiveProvider(context, CloudProvider.DROPBOX); onDismiss() }) {
                    Text(tr("Use Dropbox","استخدام Dropbox"))
                  }
                }
              }
            } else {
              Button(
                enabled = dropboxKey.isNotBlank(),
                onClick = {
                  runCatching { CloudSyncManager.startOAuthLogin(context, CloudProvider.DROPBOX, dropboxKey) }
                    .onFailure { dialogMsg = it.message ?: "Failed" }
                },
                modifier = Modifier.fillMaxWidth(),
              ) { Text(tr("Sign in with Dropbox","تسجيل الدخول عبر Dropbox")) }
            }
          }
          CloudProvider.WEBDAV -> {
            OutlinedTextField(
              value = webDavUrl,
              onValueChange = { webDavUrl = it },
              label = { Text(tr("WebDAV Server URL","رابط خادم WebDAV")) },
              placeholder = { Text("https://cloud.example.com/remote.php/dav/files/user") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = webDavUser,
              onValueChange = { webDavUser = it },
              label = { Text(tr("Username","اسم المستخدم")) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = webDavPass,
              onValueChange = { webDavPass = it },
              label = { Text(tr("Password / App Password","كلمة المرور")) },
              singleLine = true,
              visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
              modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (state.webDavConnected) {
                OutlinedButton(onClick = { CloudSyncManager.signOut(context, CloudProvider.WEBDAV) }) {
                  Text(tr("Disconnect","قطع الاتصال"))
                }
              }
              Button(
                enabled = !testing && webDavUrl.isNotBlank() && webDavUser.isNotBlank(),
                onClick = {
                  scope.launch {
                    testing = true
                    val res = CloudSyncManager.testAndSaveWebDav(context, webDavUrl, webDavUser, webDavPass)
                    testing = false
                    res.onSuccess {
                      onStatus(it)
                      onDismiss()
                    }.onFailure {
                      dialogMsg = tr("Check HTTPS address and credentials","تحقق من عنوان HTTPS وبيانات الدخول")
                    }
                  }
                },
                modifier = Modifier.weight(1f),
              ) { Text(if (testing) tr("Testing...","جارٍ الاختبار...") else tr("Test & Connect","اختبار واتصال")) }
            }
          }
          CloudProvider.NONE -> Unit
        }
        if (dialogMsg.isNotBlank()) {
          Text(dialogMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close","إغلاق")) } },
  )
}

@Composable
private fun BackupCustomizeDialog(
  options: BackupOptions,
  onDismiss: () -> Unit,
  onSave: (BackupOptions) -> Unit,
) {
  var current by remember(options) { mutableStateOf(options) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Customize Backup","تخصيص النسخة الاحتياطية")) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val items = listOf(
          Triple(
            current.includeProjects,
            tr("Open projects & active subtitle","المشاريع المفتوحة والترجمة الحالية"),
          ) { v: Boolean -> current = current.copy(includeProjects = v) },
          Triple(
            current.includeAutosaves,
            tr("Autosaves","النسخ التلقائية"),
          ) { v: Boolean -> current = current.copy(includeAutosaves = v) },
          Triple(
            current.includeFonts,
            tr("Imported fonts","الخطوط المستوردة"),
          ) { v: Boolean -> current = current.copy(includeFonts = v) },
          Triple(
            current.includeExtensions,
            tr("External Lua scripts & extensions","سكربتات Lua والإضافات الخارجية"),
          ) { v: Boolean -> current = current.copy(includeExtensions = v) },
          Triple(
            current.includePrefs,
            tr("Settings, glossary, tags & layouts","الإعدادات والقاموس والوسوم والتخطيطات"),
          ) { v: Boolean -> current = current.copy(includePrefs = v) },
        )
        items.forEach { (checked, label, onToggle) ->
          Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Checkbox(checked = checked, onCheckedChange = onToggle)
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = current.selectedCount() > 0,
        onClick = { onSave(current) },
      ) { Text(tr("Save","حفظ")) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel","إلغاء")) }
    },
  )
}

@Composable
private fun BackupScreen(tabs:ProjectTabs,state:EditorUiState,close:()->Unit){
  val context=LocalContext.current
  val scope=rememberCoroutineScope()
  var showCloudSetup by remember { mutableStateOf(false) }
  var showBackupCustomize by remember { mutableStateOf(false) }
  var backupOptions by remember { mutableStateOf(CloudBackupManager.getBackupOptions(context)) }
  var cloudBusy by remember { mutableStateOf(false) }
  val syncState by CloudSyncManager.state.collectAsState()
  LaunchedEffect(Unit) { CloudSyncManager.refreshState(context) }
  var backupStatus by remember { mutableStateOf("") }
  val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
    if (uri != null) scope.launch {
      backupStatus = runCatching {
        if(backupOptions.includeProjects) tabs.prepareBackup()
        val count = withContext(Dispatchers.IO) {
          CloudBackupManager.exportBackupZip(context, uri, state.document, state.encoding, state.assStyleConfig)
        }
        tr("Backed up $count file(s) to ZIP", "تم نسخ $count ملفًا احتياطيًا")
      }.getOrElse { tr("Backup failed", "تعذّر النسخ الاحتياطي") }
    }
  }
  var pendingRestore by remember { mutableStateOf<(() -> Unit)?>(null) }
  if(pendingRestore!=null) AlertDialog(
    onDismissRequest={pendingRestore=null},
    title={Text(tr("Restore backup?","استعادة النسخة الاحتياطية؟"))},
    text={Text(tr("Use only a trusted backup. Matching files and preferences will be overwritten. Save open work first. Projects open in separate tabs. Relink videos manually.",
      "استخدم نسخة موثوقة فقط. ستُستبدل الملفات والإعدادات المطابقة. احفظ عملك أولًا وستُفتح المشاريع في تبويبات مستقلة. أعد ربط الفيديو يدويًا."))},
    confirmButton={TextButton({val run=pendingRestore;pendingRestore=null;run?.invoke()}){Text(tr("Restore","استعادة"))}},
    dismissButton={TextButton({pendingRestore=null}){Text(tr("Cancel","إلغاء"))}})
  val backupRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) pendingRestore = { scope.launch {
      backupStatus = runCatching {
        val res = withContext(Dispatchers.IO) { CloudBackupManager.restoreBackupZip(context, uri) }
        tabs.importProjects(res.tabs)
        tr("Restored ${res.projectsRestored} project(s), ${res.autosavesRestored} backup(s), ${res.fontsRestored} font(s), ${res.extensionsRestored} script(s), ${res.prefsRestored} settings file(s)",
          "تمت استعادة ${res.projectsRestored} مشروع و${res.autosavesRestored} نسخة و${res.fontsRestored} خط و${res.extensionsRestored} سكربت و${res.prefsRestored} ملف إعدادات")
      }.getOrElse { tr("Restore failed", "تعذّرت الاستعادة") }
    } }
  }

  androidx.compose.ui.window.Dialog(onDismissRequest={if(!cloudBusy)close()},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)){
    Surface(Modifier.fillMaxSize()){
      Column(Modifier.safeDrawingPadding().padding(horizontal=16.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
          IconButton(onClick=close,enabled=!cloudBusy){Icon(Icons.Default.Close,tr("Close","إغلاق"))}
          Text(tr("Backup and restore","النسخ الاحتياطي والاستعادة"),style=MaterialTheme.typography.titleLarge)
        }
        if(backupStatus.isNotBlank()) Text(backupStatus, style=MaterialTheme.typography.bodySmall,maxLines=3)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
    Section(tr("Contents and local files","المحتويات والملفات المحلية"))
    Text(tr("ZIP files are not encrypted. Review the selected contents before sharing. Use your own OAuth client for Drive or Dropbox, or share a ZIP without linking an account.",
      "ملفات ZIP غير مشفّرة. راجع المحتويات قبل المشاركة. استخدم معرّف عميلك لربط Drive أو Dropbox أو شارك ملف ZIP دون ربط حساب."),style=MaterialTheme.typography.bodySmall)
    Tile(
      Icons.Default.Checklist,
      tr("Customize backup contents","تخصيص محتوى النسخة الاحتياطية"),
      tr("${backupOptions.selectedCount()} / 5 categories selected (applies to cloud & local backups)",
        "تم تحديد ${backupOptions.selectedCount()} من 5 فئات (ينطبق على النسخ السحابي والمحلي)"),
    ) {
      showBackupCustomize = true
    }
    Tile(
      Icons.Default.CloudUpload,
      tr("Share ZIP","مشاركة ملف ZIP"),
      tr("Send selected contents to another app, including Drive or OneDrive","أرسل المحتويات المحددة إلى تطبيق آخر مثل Drive أو OneDrive"),
    ) {
      scope.launch {
        backupStatus = runCatching {
          if(backupOptions.includeProjects) tabs.prepareBackup()
          val (zipFile, count) = withContext(Dispatchers.IO) {
            CloudBackupManager.exportBackupZipToCache(context, state.document, state.encoding, state.assStyleConfig)
          }
          val shareUri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            zipFile,
          )
          val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(android.content.Intent.EXTRA_STREAM, shareUri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, zipFile.name)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
          context.startActivity(
            android.content.Intent.createChooser(
              sendIntent,
              tr("Upload Backup to Cloud", "رفع النسخة الاحتياطية إلى السحابة"),
            ),
          )
          tr("Ready to upload $count file(s) (${zipFile.name})", "جاهز لرفع $count ملفًا (${zipFile.name})")
        }.getOrElse { tr("Backup failed", "تعذّر النسخ الاحتياطي") }
      }
    }
    Tile(
      Icons.Default.SaveAlt,
      tr("Save Backup to Local Storage (.zip)","حفظ النسخة في وحدة التخزين المحلية (.zip)"),
      tr("Save a manual .zip backup to Downloads or any local folder","حفظ نسخة يدوية بصيغة ‎.zip في التنزيلات أو أي مجلد محلي"),
    ) {
      backupExportLauncher.launch(CloudBackupManager.defaultBackupFileName())
    }
    Tile(
      Icons.Default.CloudDownload,
      tr("Restore from Backup (.zip)","استعادة من نسخة احتياطية (.zip)"),
      tr("Import autosaves, fonts, and settings from a backup ZIP","استيراد النسخ التلقائية والخطوط والإعدادات من ملف ZIP"),
    ) {
      backupRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
    }
    Section(tr("Connected storage","التخزين المتصل"))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
      Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val providerLabel = when (syncState.activeProvider) {
          CloudProvider.GOOGLE_DRIVE -> "Google Drive" + if (syncState.googleEmail.isNotBlank()) " · ${syncState.googleEmail}" else ""
          CloudProvider.DROPBOX -> "Dropbox" + if (syncState.dropboxEmail.isNotBlank()) " · ${syncState.dropboxEmail}" else ""
          CloudProvider.WEBDAV -> "WebDAV" + if (syncState.webDavUrl.isNotBlank()) " · ${syncState.webDavUrl}" else ""
          CloudProvider.NONE -> tr("Not connected","غير متصل")
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Default.CloudSync, null, tint = MaterialTheme.colorScheme.primary)
          Column(Modifier.weight(1f)) {
            Text(providerLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val remotePath = when (syncState.activeProvider) {
              CloudProvider.GOOGLE_DRIVE -> "My Drive/SEA-Editor-Backup.zip"
              CloudProvider.DROPBOX -> tr("Apps/<app name>/SEA-Editor-Backup.zip","Apps/<اسم التطبيق>/SEA-Editor-Backup.zip")
              CloudProvider.WEBDAV -> "${syncState.webDavUrl.trimEnd('/')}/SEA-Editor/SEA-Editor-Backup.zip"
              CloudProvider.NONE -> ""
            }
            if (remotePath.isNotBlank()) {
              Text(
                tr("Saved to: $remotePath", "يُحفظ في: $remotePath"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (syncState.lastBackupStatus.isNotBlank()) {
              Text(syncState.lastBackupStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { showCloudSetup = true }, modifier = Modifier.weight(1f)) {
            Text(tr("Cloud Login","تسجيل الدخول السحابي"), maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          Button(
            enabled = !cloudBusy && syncState.activeProvider != CloudProvider.NONE,
            onClick = {
              scope.launch {
                cloudBusy = true
                backupStatus = runCatching {
                  if(backupOptions.includeProjects) tabs.prepareBackup()
                  val (zipFile, _) = withContext(Dispatchers.IO) {
                    CloudBackupManager.exportBackupZipToCache(context, state.document, state.encoding, state.assStyleConfig)
                  }
                  try { CloudSyncManager.uploadBackupFile(context, zipFile).getOrThrow() } finally { zipFile.delete() }
                }.getOrElse { tr("Check connection, account and backup size.","تحقّق من الاتصال والحساب وحجم النسخة.") }
                cloudBusy = false
              }
            },
            modifier = Modifier.weight(1f),
          ) {
            Text(if (cloudBusy) tr("Syncing...","جارٍ المزامنة...") else tr("Backup Now","نسخ الآن"), maxLines = 1)
          }
        }
        if (syncState.activeProvider != CloudProvider.NONE) {
          FilledTonalButton(
            enabled = !cloudBusy,
            onClick = { pendingRestore = {
              scope.launch {
                cloudBusy = true
                backupStatus = runCatching {
                  val file = CloudSyncManager.downloadLatestBackupToCache(context).getOrThrow()
                  val res = withContext(Dispatchers.IO) { try { CloudBackupManager.restoreBackupZipFromFile(context, file) } finally { file.delete() } }
                  tabs.importProjects(res.tabs)
                  tr("Restored ${res.projectsRestored} project(s), ${res.autosavesRestored} backup(s), ${res.fontsRestored} font(s), ${res.extensionsRestored} script(s), ${res.prefsRestored} settings file(s)",
                    "تمت استعادة ${res.projectsRestored} مشروع و${res.autosavesRestored} نسخة و${res.fontsRestored} خط و${res.extensionsRestored} سكربت و${res.prefsRestored} ملف إعدادات")
                }.getOrElse { tr("Cloud restore failed","فشلت الاستعادة السحابية") }
                cloudBusy = false
              } }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.CloudDownload, null)
            Spacer(Modifier.width(8.dp))
            Text(tr("Restore Latest from Cloud","استعادة أحدث نسخة من السحابة"))
          }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
          Column(Modifier.weight(1f)) {
            Text(tr("Automatic scheduled backups","نسخ احتياطي تلقائي مجدول"), style = MaterialTheme.typography.titleSmall)
            Text(tr("Uploads selected categories. Switching accounts turns scheduling off.","يرفع الفئات المحددة فقط. عند تغيير الحساب تتوقف الجدولة حتى تعيد تفعيلها."),
              style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = syncState.autoBackupEnabled,
            enabled = syncState.activeProvider != CloudProvider.NONE,
            onCheckedChange = { enabled ->
              CloudSyncManager.setAutoBackup(context, enabled, syncState.autoBackupIntervalHours, syncState.autoBackupWifiOnly)
            },
          )
        }
        if (syncState.autoBackupEnabled) {
          Strip {
            listOf(6, 12, 24).forEach { hrs ->
              FilterChip(
                selected = syncState.autoBackupIntervalHours == hrs,
                onClick = { CloudSyncManager.setAutoBackup(context, true, hrs, syncState.autoBackupWifiOnly) },
                label = { Text(tr("${hrs}h","$hrs س")) },
              )
            }
            FilterChip(
              selected = syncState.autoBackupWifiOnly,
              onClick = { CloudSyncManager.setAutoBackup(context, true, syncState.autoBackupIntervalHours, !syncState.autoBackupWifiOnly) },
              label = { Text(tr("Unmetered network only","شبكة غير محدودة فقط")) },
            )
          }
        }
      }
    }
    if (showCloudSetup) {
      CloudSyncSetupDialog(
        state = syncState,
        onDismiss = { showCloudSetup = false },
        onStatus = { backupStatus = it },
      )
    }
    if (showBackupCustomize) {
      BackupCustomizeDialog(
        options = backupOptions,
        onDismiss = { showBackupCustomize = false },
        onSave = { updated ->
          backupOptions = updated
          CloudBackupManager.saveBackupOptions(context, updated)
          showBackupCustomize = false
        },
      )
    }


        }
      }
    }
  }
}
