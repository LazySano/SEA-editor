package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import com.subtitleedit.android.subtitle.SubtitleInput
import android.content.Context
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.FormatTextdirectionRToL
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CodeOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material.icons.filled.Home
import androidx.activity.compose.BackHandler
import com.subtitleedit.android.subtitle.AssStyleConfig
import com.subtitleedit.android.subtitle.BatchConvertOption
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.subtitle.SubtitleFormat
import com.subtitleedit.android.subtitle.TextEncodingOption
import com.subtitleedit.android.subtitle.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubtitleEditorScreen(
  tabs: ProjectTabs,
  onOpenBatchConvert: () -> Unit,
  viewModel: EditorViewModel,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val listState = rememberLazyListState()
  val uiScope = androidx.compose.runtime.rememberCoroutineScope()
  val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

  val wideLayout = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 660
  val layoutKey = if (wideLayout) "expanded" else "compact"
  val layouts = remember(context) { context.getSharedPreferences("workspace_layout_v1", 0) }
  var plan by remember(layoutKey) { mutableStateOf(PanelPlan.restore(layouts.getString(layoutKey,null), wideLayout)) }
  var designing by remember { mutableStateOf(false) }
  var showToolsMenu by remember { mutableStateOf(false) }
  var showSearchBar by remember { mutableStateOf(false) }
  var timing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
  androidx.compose.runtime.LaunchedEffect(layoutKey) { timing = plan?.wave ?: false }
  if (designing) LayoutDesigner(plan, wideLayout, { designing = false }) { updated ->
    plan = updated
    timing = updated?.wave ?: false
    layouts.edit().putString(layoutKey, updated?.encode()).apply()
    designing = false
  }
  var showExtensions by remember { mutableStateOf(false) }
  if (showExtensions) ExtensionsDialog(viewModel) { showExtensions = false }
  var showQuality by remember { mutableStateOf(false) }
  var showShiftDialog by remember { mutableStateOf(false) }
  var showCleanup by remember { mutableStateOf(false) }
  var review by remember { mutableStateOf(false) }
  var showFindReplaceDialog by remember { mutableStateOf(false) }
  var showExportDialog by remember { mutableStateOf(false) }
  var showVisualSyncDialog by remember { mutableStateOf(false) }
  var showAssStyleDialog by remember { mutableStateOf(false) }
  var showSettingsDialog by remember { mutableStateOf(false) }
  var showSpeech by remember { mutableStateOf(false) }
  var showMkvMuxDialog by remember { mutableStateOf(false) }
  var showAttachmentsDialog by remember { mutableStateOf(false) }
  var showScriptPropsDialog by remember { mutableStateOf(false) }
  var showResampleDialog by remember { mutableStateOf(false) }
  var showPostProcessDialog by remember { mutableStateOf(false) }
  val tab = tabs.active
  var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(if (tab.opened) Page.Editor else Page.Home) }
  BackHandler(enabled = page != Page.Home) { page = Page.Home }
  var pendingBatchParamOption by remember { mutableStateOf<BatchConvertOption?>(null) }
  var pendingDiscardAction by remember { mutableStateOf<(() -> Unit)?>(null) }
  var pendingExportFormat by remember { mutableStateOf(SubtitleFormat.SRT) }
  var seekRequestMs by remember { mutableStateOf<Long?>(null) }

  val history = remember(context) { context.getSharedPreferences("sea",0) }
  var projectUri by androidx.compose.runtime.remember(tab) { tab.uriState }
  val latestState = androidx.compose.runtime.key(projectUri, page) { androidx.compose.runtime.rememberUpdatedState(state) }
  androidx.compose.runtime.DisposableEffect(page,projectUri) {
    val project = projectUri
    onDispose {
      if (project != null && page == Page.Editor) {
        val current = latestState.value
        history.edit().putInt("line:$project", current.selectedCue?.index ?: 1)
          .putLong("position:$project", current.playbackPositionMs).apply()
      }
    }
  }
  LaunchedEffect(page, state.selectedCueId) {
    if (page == Page.Editor && state.selectedCueId != null) {
      val i = state.filteredCues.indexOfFirst { it.id == state.selectedCueId }
      if (i >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == i }) listState.scrollToItem(i)
    }
  }
  suspend fun readText(uri: Uri, original: Boolean) {
        if (!original) tabs.all.firstOrNull { it.source == uri.toString() }?.let {
          tabs.select(it)
          page = Page.Editor
          return
        }
      try {
        val (name, text) = withContext(Dispatchers.IO) {
          val file = runCatching { queryFileName(context,uri) }.getOrNull()
            ?: uri.lastPathSegment?.substringAfterLast('/') ?: "subtitle.bin"
          context.contentResolver.openInputStream(uri)?.use { SubtitleInput.open(it, file) }
            ?: error("Subtitle unavailable")
        }
        if (original) viewModel.loadOriginalForTranslation(text, name) else {
          val project = uri.toString()
          val resume = history.getInt("line:$project", 1)
          val parsed = withContext(Dispatchers.Default) { com.subtitleedit.android.subtitle.SubtitleParser.parse(text,name) }
          val linked = history.getString("video:$project", null)?.let(Uri::parse)?.takeIf { video ->
            context.contentResolver.persistedUriPermissions.any { it.uri == video && it.isReadPermission }
          }
          val opened = tabs.open(linked ?: if (!tab.opened) state.videoUri else null) { editor ->
            editor.loadParsed(parsed)
            parsed.cues.getOrNull(resume-1)?.let { editor.selectCue(it.id) }
            if (linked != null) editor.updatePlaybackState(history.getLong("position:$project",0L),false)
          }
          opened.source = project
          page = Page.Editor
          Projects.record(context,name,uri)
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        tabs.message = tr("Cannot read this subtitle. Choose ASS, SRT or VTT. For video, use Load video.",
          "تعذّرت قراءة الترجمة. اختر ملف ASS أو SRT أو VTT. للفيديو استخدم تحميل فيديو.")
      }
  }
  fun openText(uri: Uri?, original: Boolean) {
    if (uri != null) uiScope.launch { readText(uri, original) }
  }
  LaunchedEffect(tabs.incoming.firstOrNull()) {
    val uri = tabs.incoming.firstOrNull() ?: return@LaunchedEffect
    readText(uri,false)
    tabs.incoming.removeAt(0)
  }
  LaunchedEffect(tabs.message) {
    tabs.message?.let { snackbarHostState.showSnackbar(it); tabs.message = null }
  }

  val openSubtitleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
    openText(it, false)
  }
  val openOriginalLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
    openText(it, true)
  }
  val saveSubtitleLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
  ) { uri ->
    if (uri != null) {
      uiScope.launch {
        val result = withContext(Dispatchers.IO) {
          runCatching {
            val bytes = viewModel.exportBytes(pendingExportFormat)
            val stream = context.contentResolver.openOutputStream(uri)
              ?: error(tr("Unable to open output file","تعذّر فتح ملف الإخراج"))
            stream.use { it.write(bytes) }
            queryFileName(context, uri) ?: "subtitles.${pendingExportFormat.extension}"
          }
        }
        result.onSuccess { name ->
          viewModel.markSaved(name, pendingExportFormat)
          projectUri = uri.toString()
          Projects.record(context,name,uri)
          state.videoUri?.let { v ->
            if (Projects.rememberFile(context, v)) {
              history.edit()
                .putString("video:$uri", v.toString())
                .putString("videoName:$uri", queryFileName(context, v))
                .apply()
            }
          }
        }.onFailure { err ->
          val detail = err.message ?: err::class.simpleName ?: tr("I/O error","خطأ في القراءة أو الكتابة")
          snackbarHostState.showSnackbar(tr("Save failed: $detail","تعذّر الحفظ: $detail"))
        }
      }
    }
  }

  val pickVideoLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val name = queryFileName(context, uri) ?: tr("Video","فيديو")
      page = Page.Editor
      viewModel.setVideoUri(uri)
      Projects.recordVideo(context, name, uri)
      projectUri?.let { project ->
        if (Projects.rememberFile(context,uri)) {
          history.edit()
            .putString("video:$project",uri.toString())
            .putString("videoName:$project", name)
            .apply()
        }
      }
    }
  }

  val extractMkvLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val name = queryFileName(context, uri) ?: "video.mkv"
      page = Page.Editor
      Projects.recordVideo(context, name, uri)
      viewModel.extractFromMkv(context, uri, name)
    }
  }

  fun confirmIfDirty(action: () -> Unit) {
    if (state.document.isDirty) {
      pendingDiscardAction = action
    } else {
      action()
    }
  }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  fun go(action: Action) {
    when (action) {
      Action.New -> { tabs.open(if (!tab.opened) state.videoUri else null) { it.newEmptyDocument() }; page = Page.Editor }
      Action.Open -> openSubtitleLauncher.launch(SubtitleInput.types)
      Action.Video -> pickVideoLauncher.launch(arrayOf("video/*"))
      Action.Extract -> extractMkvLauncher.launch(arrayOf("*/*"))
      Action.Mux -> showMkvMuxDialog = true
      Action.Sync -> { page = Page.Editor; showVisualSyncDialog = true }
      Action.Shift -> { page = Page.Editor; showShiftDialog = true }
      Action.Extensions -> { page = Page.Editor; showExtensions = true }
      Action.Quality -> { page = Page.Editor; showQuality = true }
      Action.Cleanup -> { page = Page.Editor; showCleanup = true }
      Action.Review -> { page = Page.Editor; review = true }
      Action.Replace -> { page = Page.Editor; showFindReplaceDialog = true }
      Action.Batch -> onOpenBatchConvert()
      Action.Styles -> showAssStyleDialog = true
      Action.Preferences -> showSettingsDialog = true
      Action.Sample -> { tabs.open { it.loadSampleDocument() }; page = Page.Editor }
      Action.Translate -> { timing = false; if (!state.isTranslationMode) viewModel.toggleTranslationMode(); page = Page.Editor }
      Action.Timing -> {
        timing = true
        if (!state.showVideoPanel) viewModel.toggleVideoPanel()
        page = Page.Editor
        if (state.videoUri == null) pickVideoLauncher.launch(arrayOf("video/*"))
      }
    }
  }

  if (page != Page.Editor) {
    Box(Modifier.fillMaxSize()) {
      SeaHub(page, state, { page = it }, ::go,
        reopen = { uri -> openText(uri, false) },
        reopenVideo = { uri -> Projects.rememberFile(context, uri); viewModel.setVideoUri(uri); page = Page.Editor },
        restore = { entry -> page = Page.Editor; tabs.open { it.restoreAutosave(entry) } })
      SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = 100.dp))
    }
  } else Scaffold(
    modifier = Modifier.imePadding(),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = { page = Page.Home }) { Icon(Icons.Default.Home, tr("Home","الرئيسية")) }
        },
        title = {
          Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = state.document.fileName + if (state.document.isDirty) " *" else "",
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (state.isTranslationMode) {
                Badge(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                  Text(tr("TRANS","ترجمة"))
                }
              }
            }
            Text(
              text = buildString {
                append(state.document.format.name + "  ·  " + state.document.cues.size + tr(" lines"," سطرًا"))
                if (state.lastAutosaveName != null) append(tr(" • Autosaved"," • حُفظ تلقائيًا"))
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        actions = {
          IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = tr("Undo","تراجع"))
          }
          IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = tr("Redo","إعادة"))
          }
          IconButton(onClick = { showToolsMenu = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = tr("Tools","الأدوات"))
          }
          DropdownMenu(
            expanded = showToolsMenu,
            onDismissRequest = { showToolsMenu = false },
          ) {
            DropdownMenuItem(
              text = { Text(tr("Customize layout","تخصيص التخطيط")) },
              leadingIcon = { Icon(Icons.Default.Tune, null) },
              onClick = { showToolsMenu = false; designing = true },
            )
            DropdownMenuItem(
              text = { Text(tr("Extensions","الإضافات")) },
              leadingIcon = { Icon(androidx.compose.material.icons.Icons.Default.Extension, null) },
              onClick = { showToolsMenu = false; showExtensions = true }
            )
            DropdownMenuItem(
              text = { Text(tr("Load Video","تحميل فيديو")) },
              leadingIcon = { Icon(Icons.Default.VideoFile, null) },
              onClick = {
                showToolsMenu = false
                pickVideoLauncher.launch(arrayOf("video/*"))
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Transcribe video audio…","تفريغ صوت الفيديو…")) },
              leadingIcon = { Icon(Icons.Default.Mic, null) },
              enabled = state.videoUri != null,
              onClick = { showToolsMenu = false; showSpeech = true },
            )
            DropdownMenuItem(
              text = { Text(tr("Open subtitles from current video","فتح ترجمة الفيديو الحالي")) },
              enabled = state.videoUri != null && !state.isExtractingMkv,
              leadingIcon = { Icon(Icons.Default.Movie, null) },
              onClick = {
                showToolsMenu = false
                state.videoUri?.let { uri -> viewModel.extractFromMkv(context, uri, runCatching { queryFileName(context,uri) }.getOrNull() ?: "video.mkv") }
              }
            )
            DropdownMenuItem(
              text = { Text(tr("New project tab","مشروع في تبويب جديد")) },
              leadingIcon = { Icon(Icons.Default.NoteAdd, null) },
              onClick = { showToolsMenu = false; go(Action.New) }
            )
            DropdownMenuItem(
              text = { Text(tr("Open subtitle · all files","فتح ترجمة · كل الملفات")) },
              leadingIcon = { Icon(Icons.Default.FileOpen, null) },
              onClick = { showToolsMenu = false; openSubtitleLauncher.launch(arrayOf("*/*")) }
            )
            DropdownMenuItem(
              text = { Text(tr("Close project","إغلاق المشروع")) },
              leadingIcon = { Icon(Icons.Default.Close, null) },
              onClick = { showToolsMenu = false; confirmIfDirty { tabs.close(tab) } }
            )
            DropdownMenuItem(
              text = { Text(tr("Extract from MKV...","استخراج من MKV…")) },
              leadingIcon = { Icon(Icons.Default.Movie, null) },
              onClick = {
                showToolsMenu = false
                extractMkvLauncher.launch(arrayOf("*/*"))
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Mux MKV (Video + Subs + Fonts)...","دمج الفيديو والترجمة والخطوط…")) },
              leadingIcon = { Icon(Icons.Default.Movie, null) },
              onClick = {
                showToolsMenu = false
                showMkvMuxDialog = true
              },
            )
            DropdownMenuItem(
              text = { Text(if (state.showVideoPanel) tr("Hide Video Panel","إخفاء الفيديو") else tr("Show Video Panel","إظهار الفيديو")) },
              leadingIcon = {
                Icon(if (state.showVideoPanel) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
              },
              onClick = {
                showToolsMenu = false
                viewModel.toggleVideoPanel()
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Shift / Sync Timings","إزاحة التوقيت ومزامنته")) },
              leadingIcon = { Icon(Icons.Default.Schedule, null) },
              onClick = {
                showToolsMenu = false
                showShiftDialog = true
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Shift Selection to Frame","إزاحة المحدد إلى الإطار الحالي")) },
              leadingIcon = { Icon(Icons.Default.FastForward, null) },
              enabled = state.videoUri != null && (state.selectedCueId != null || state.checkedCueIds.isNotEmpty()),
              onClick = {
                showToolsMenu = false
                viewModel.shiftSelectionToVideoFrame()
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Attachments & Fonts...","المرفقات والخطوط…")) },
              leadingIcon = { Icon(Icons.Default.AttachFile, null) },
              onClick = {
                showToolsMenu = false
                showAttachmentsDialog = true
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Script Properties...","خصائص السكربت…")) },
              leadingIcon = { Icon(Icons.Default.Description, null) },
              onClick = {
                showToolsMenu = false
                showScriptPropsDialog = true
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Resample Resolution...","إعادة تحجيم الدقة…")) },
              leadingIcon = { Icon(Icons.Default.AspectRatio, null) },
              onClick = {
                showToolsMenu = false
                showResampleDialog = true
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Timing Post-Processor...","معالج التوقيت اللاحق…")) },
              leadingIcon = { Icon(Icons.Default.Timer, null) },
              onClick = {
                showToolsMenu = false
                showPostProcessDialog = true
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Notes and progress","ملاحظات المراجعة والتقدّم")) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.Assignment, null) },
              onClick = { showToolsMenu = false; review = true },
            )
            DropdownMenuItem(
              text = { Text(tr("Quality check","فحص الجودة")) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.FactCheck, null) },
              onClick = { showToolsMenu = false; showQuality = true },
            )
            DropdownMenuItem(
              text = { Text(tr("Fix Overlaps","إصلاح التداخلات")) },
              leadingIcon = { Icon(Icons.Default.Build, null) },
              onClick = {
                showToolsMenu = false
                viewModel.fixOverlaps()
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Batch Convert...","تحويل جماعي…")) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
              onClick = {
                showToolsMenu = false
                onOpenBatchConvert()
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text(tr("Load Sample Subtitles","تحميل ملف نموذجي")) },
              leadingIcon = { Icon(Icons.Default.Subtitles, null) },
              onClick = {
                showToolsMenu = false
                go(Action.Sample)
              },
            )
            DropdownMenuItem(
              text = { Text(tr("Settings and updates","الإعدادات والتحديثات")) },
              leadingIcon = { Icon(Icons.Default.Info, null) },
              onClick = {
                showToolsMenu = false
                page = Page.Settings
              },
            )
          }
        },
      )
    },
    floatingActionButton = {
      if (!isImeVisible && state.selectedCue == null) {
        FloatingActionButton(onClick = { viewModel.insertCueAfter(state.selectedCueId) }) {
          Icon(Icons.Default.Add, contentDescription = tr("Add Cue","إضافة سطر"))
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      if (tabs.all.size > 1 && !isImeVisible) ProjectBar(tabs, { go(Action.New) }, { confirmIfDirty { tabs.close(tab) } })
      val custom = plan
      val tools: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
      EditorActionToolbar(
        currentFormat = state.document.format,
        currentEncoding = state.encoding,
        isTranslationMode = state.isTranslationMode,
        isRtlMode = state.isRtlMode,
        hideAssTags = state.hideAssTags,
        canUndo = state.canUndo,
        canRedo = state.canRedo,
        onNew = { go(Action.New) },
        onOpen = { openSubtitleLauncher.launch(SubtitleInput.types) },
        onSave = {
          pendingExportFormat = state.document.format
          saveSubtitleLauncher.launch(state.document.fileName)
        },
        onUndo = { viewModel.undo() },
        onRedo = { viewModel.redo() },
        onToggleSearch = { showSearchBar = !showSearchBar },
        onFindReplace = { showFindReplaceDialog = true },
        onVisualSync = { showVisualSyncDialog = true },
        onFixCommonErrors = { viewModel.fixCommonErrors() },
        onAssStyles = { showAssStyleDialog = true },
        onAttachments = { showAttachmentsDialog = true },
        onScriptProperties = { showScriptPropsDialog = true },
        onToggleHideAssTags = { viewModel.toggleHideAssTags() },
        onToggleTranslationMode = { viewModel.toggleTranslationMode() },
        onToggleRtlMode = { viewModel.toggleRtlMode() },
        onSettings = { page = Page.Settings },
        onSelectFormat = { viewModel.setDocumentFormat(it) },
        onSelectEncoding = { viewModel.setEncoding(it) },
        onApplyBatchOption = { opt ->
          pendingBatchParamOption = opt
        },
      )
      HorizontalDivider()
        }
      }
      if (custom == null) tools()
      if (state.isTranslationMode) {
        Surface(
          color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(
                text = tr("Original: ", "الأصل: ") + (state.originalFileName ?: tr("current","الحالي")),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              TextButton(onClick = { openOriginalLauncher.launch(SubtitleInput.types) }) {
                Text(tr("Load Original","تحميل الأصل"), style = MaterialTheme.typography.labelSmall)
              }
              TextButton(onClick = { viewModel.jumpToNextUntranslated() }) {
                Icon(Icons.Default.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text(tr("Next","التالي"), style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }

      if (showSearchBar) {
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = { viewModel.setSearchQuery(it) },
          placeholder = { Text(tr("Filter subtitle text...","البحث في الترجمة…")) },
          singleLine = true,
          trailingIcon = {
            IconButton(onClick = {
              viewModel.setSearchQuery("")
              showSearchBar = false
            }) {
              Icon(Icons.Default.Close, contentDescription = tr("Close Search","إغلاق البحث"))
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }

      val timingCue = state.selectedCue
      val timingVideo = state.videoUri
      val timingActive = timing && timingCue != null && timingVideo != null && state.showVideoPanel && !isImeVisible
      val media: @Composable () -> Unit = {
      if (state.showVideoPanel && !isImeVisible) {
        VideoPreviewPanel(
          document = state.document,
          positionMs = state.playbackPositionMs,
          timing = timing,
          fitPanel = custom != null,
          toggleTiming = {
            timing = !timing
            if (custom != null) {
              plan = custom.copy(wave = timing)
              layouts.edit().putString(layoutKey, plan?.encode()).apply()
            }
          },
          setPosition = viewModel::updateCueText,
          videoUri = state.videoUri,
          selectedCue = state.selectedCue,
          showBuiltInSubtitles = state.showBuiltInVideoSubtitles,
          seekRequestMs = seekRequestMs,
          onSeekConsumed = { seekRequestMs = null },
          onPlaybackPositionChanged = { pos, playing ->
            viewModel.updatePlaybackState(pos, playing)
          },
          onPickVideo = { pickVideoLauncher.launch(arrayOf("video/*")) },
          onToggleBuiltInSubtitles = { viewModel.toggleBuiltInVideoSubtitles() },
          onSetStartFromVideo = {
            state.selectedCueId?.let { viewModel.setCueStartFromPlayback(it) }
          },
          onSetEndFromVideo = {
            state.selectedCueId?.let { viewModel.setCueEndFromPlayback(it) }
          },
          onShiftSelectionToFrame = { viewModel.shiftSelectionToVideoFrame() },
        )
      }

      }
      val waveform: @Composable () -> Unit = {
      if (timingActive && timingCue != null && timingVideo != null) {
        TimingStrip(timingVideo, timingCue, state.playbackPositionMs, { seekRequestMs = it }, custom?.size(Panel.WAVE)) { start, end ->
          viewModel.updateCueTiming(timingCue.id, start, end)
          seekRequestMs = start
        }
      }
      }
      val dialogue: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize()) {
      if (state.isMultiSelectMode) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = tr("${state.checkedCueIds.size} line(s) selected","تم تحديد ${state.checkedCueIds.size} سطرًا"),
              style = MaterialTheme.typography.labelMedium,
            )
            Row {
              TextButton(onClick = { viewModel.selectAllCues() }) {
                Text(tr("Select All","تحديد الكل"), style = MaterialTheme.typography.labelSmall)
              }
              TextButton(onClick = { viewModel.clearCheckedCues() }) {
                Text(tr("Done","تم"), style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }

      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(state.filteredCues, key = { it.id }) { cue ->
          val isSelected = cue.id == state.selectedCueId
          val isChecked = cue.id in state.checkedCueIds
          val isActiveAtPlayback = state.videoUri != null && cue.id == state.activeCueAtPlayback?.id
          SubtitleCueCard(
            cue = cue,
            originalText = if (state.isTranslationMode) state.originalTextFor(cue.index) else null,
            cpsWarningThreshold = state.cpsWarningThreshold,
            isRtlMode = state.isRtlMode,
            hideAssTags = state.hideAssTags,
            isMultiSelectMode = state.isMultiSelectMode,
            isChecked = isChecked,
            isSelected = isSelected,
            isActiveAtPlayback = isActiveAtPlayback,
            onClick = {
              if (state.isMultiSelectMode) {
                viewModel.toggleCueChecked(cue.id)
              } else {
                viewModel.selectCue(cue.id)
                if (state.videoUri != null && state.autoSeekVideoOnTap) {
                  seekRequestMs = cue.startTimeMs
                }
              }
            },
            onLongClick = {
              viewModel.toggleCueChecked(cue.id)
            },
          )
        }
      }

        }
      }
      val textPanel: @Composable () -> Unit = {
      val selectedCue = state.selectedCue
      if (selectedCue != null && (!timingActive || custom != null)) {
        CueEditorBar(
          cue = selectedCue,
          editorHeight = custom?.size(Panel.TEXT),
          availableStyles = state.document.styles,
          originalText = if (state.isTranslationMode) state.originalTextFor(selectedCue.index) else null,
          isRtlMode = state.isRtlMode,
          canMergeNext = state.document.cues.lastOrNull()?.id != selectedCue.id,
          onTextChange = { viewModel.updateCueText(selectedCue.id, it) },
          onStyleChange = { styleName -> viewModel.setCueStyle(selectedCue.id, styleName) },
          onCopyOriginal = { viewModel.copyOriginalToSelected() },
          onNudgeStart = { delta -> viewModel.nudgeStart(selectedCue.id, delta) },
          onNudgeEnd = { delta -> viewModel.nudgeEnd(selectedCue.id, delta) },
          onTimingChange = { startMs, endMs -> viewModel.updateCueTiming(selectedCue.id, startMs, endMs) },
          onSplit = { viewModel.splitCue(selectedCue.id) },
          onMergeNext = { viewModel.mergeWithNext(selectedCue.id) },
          onInsertAfter = { viewModel.insertCueAfter(selectedCue.id) },
          onDelete = { viewModel.deleteCue(selectedCue.id) },
        )
      }

      }
      val workspace: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize()) {
          waveform()
          Box(Modifier.weight(1f)) { dialogue() }
          textPanel()
        }
      }
      if (custom != null) {
        val shown = buildSet {
          if (!isImeVisible) add(Panel.TOOLS)
          if (state.showVideoPanel && !isImeVisible) add(Panel.VIDEO)
          if (timingActive) add(Panel.WAVE)
          if (!isImeVisible || state.selectedCue == null || showSearchBar) add(Panel.LINES)
          if (state.selectedCue != null && !(isImeVisible && showSearchBar)) add(Panel.TEXT)
        }
        CustomWorkspace(custom, shown, isImeVisible, state.videoUri != null) { panel, _ ->
          when (panel) {
            Panel.VIDEO -> media()
            Panel.LINES -> dialogue()
            Panel.TOOLS -> Column(Modifier.verticalScroll(rememberScrollState())) { tools() }
            Panel.WAVE -> Column(Modifier.verticalScroll(rememberScrollState())) { waveform() }
            Panel.TEXT -> Column(Modifier.verticalScroll(rememberScrollState())) { textPanel() }
          }
        }
      } else androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= 560.dp && state.videoUri != null && state.showVideoPanel) {
          Row(Modifier.fillMaxSize()) {
            if (!isImeVisible) {
              Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { media() }
            }
            Box(Modifier.weight(1f)) { workspace() }
          }
        } else {
          Column(Modifier.fillMaxSize()) {
            media()
            Box(Modifier.weight(1f)) { workspace() }
          }
        }
      }
    }
  }

  if (showQuality) QualityDialog(state.document, state.cpsWarningThreshold, { showQuality = false }) {
    showQuality = false
    viewModel.selectCue(it.id)
    seekRequestMs = it.startTimeMs.coerceAtLeast(0)
  }

  if (showShiftDialog) {
    ShiftTimingsDialog(
      hasSelectedCue = state.selectedCueId != null,
      onDismiss = { showShiftDialog = false },
      onApply = { delta, fromSelected -> viewModel.shiftTimings(delta, fromSelected) },
    )
  }

  if (showFindReplaceDialog || showCleanup) {
    TextChangesDialog(state.document, showCleanup, { showFindReplaceDialog = false; showCleanup = false },
      viewModel::applyTextChanges)
  }

  if (review) ReviewDialog(state, { review = false }, { id ->
    viewModel.selectCue(id)
    seekRequestMs = state.document.cues.firstOrNull { it.id == id }?.startTimeMs
  }) { id, text -> viewModel.updateCueText(id, text) }

  if (showExportDialog) {
    ExportFormatDialog(
      currentFormat = state.document.format,
      onDismiss = { showExportDialog = false },
      onSelectFormat = { format ->
        pendingExportFormat = format
        val baseName = state.document.fileName.substringBeforeLast('.')
        saveSubtitleLauncher.launch("$baseName.${format.extension}")
      },
    )
  }

  if (showVisualSyncDialog) {
    val firstStart = state.document.cues.firstOrNull()?.startTimeMs ?: 0L
    val lastEnd = state.document.cues.lastOrNull()?.endTimeMs ?: 10_000L
    VisualSyncDialog(
      initialFirstStartMs = firstStart,
      initialLastEndMs = lastEnd,
      playbackPositionMs = state.playbackPositionMs,
      hasVideo = state.videoUri != null,
      onDismiss = { showVisualSyncDialog = false },
      onApply = { s, e -> viewModel.visualSync(s, e) },
    )
  }

  if (showAssStyleDialog) {
    StylesManagerDialog(
      styles = state.document.styles,
      selectedCueIndex = state.selectedCue?.index,
      onDismiss = { showAssStyleDialog = false },
      onUpsertStyle = { oldName, cfg -> viewModel.upsertStyle(oldName, cfg) },
      onDeleteStyle = { styleName -> viewModel.deleteStyle(styleName) },
      onApplyToSelectedCue = { styleName ->
        state.selectedCueId?.let { viewModel.setCueStyle(it, styleName) }
      },
      onApplyToAllCues = { styleName -> viewModel.applyStyleToAll(styleName) },
    )
  }

  if (showSettingsDialog) {
    EditorSettingsDialog(
      initialCpsThreshold = state.cpsWarningThreshold,
      initialAutoSeek = state.autoSeekVideoOnTap,
      initialAutosaveEnabled = state.autosaveEnabled,
      autosaveFolderName = state.autosaveFolderName,
      onDismiss = { showSettingsDialog = false },
      onSave = { cps, autoSeek, autosave ->
        viewModel.updateSettings(cps, autoSeek)
        viewModel.setAutosaveEnabled(autosave)
      },
      onPickAutosaveFolder = { uri -> viewModel.setAutosaveFolder(uri) },
      onRestoreAutosave = { entry -> page = Page.Editor; tabs.open { it.restoreAutosave(entry) } },
    )
  }

  if (showAttachmentsDialog) {
    AttachmentsDialog(
      document = state.document,
      onDismiss = { showAttachmentsDialog = false },
      onAddAttachment = { name, bytes -> viewModel.addAttachment(name, bytes) },
      onRemoveAttachment = { name -> viewModel.removeAttachment(name) },
    )
  }

  if (showScriptPropsDialog) {
    ScriptPropertiesDialog(
      assHeader = state.document.assHeader,
      onDismiss = { showScriptPropsDialog = false },
      onSave = { props -> viewModel.updateScriptProperties(props) },
    )
  }

  if (showResampleDialog) {
    ResampleResolutionDialog(
      assHeader = state.document.assHeader,
      onDismiss = { showResampleDialog = false },
      onApply = { fx, fy, tx, ty -> viewModel.resampleResolution(fx, fy, tx, ty) },
    )
  }

  if (showPostProcessDialog) {
    TimingPostProcessorDialog(
      onDismiss = { showPostProcessDialog = false },
      onApply = { li, lo, gap -> viewModel.timingPostProcess(li, lo, gap) },
    )
  }

  val batchParamOpt = pendingBatchParamOption
  if (batchParamOpt != null) {
    val selCount = if (state.checkedCueIds.isNotEmpty()) {
      state.checkedCueIds.size
    } else if (state.selectedCueId != null) {
      1
    } else {
      0
    }
    ApplyBatchOptionParamDialog(
      option = batchParamOpt,
      totalCueCount = state.document.cues.size,
      selectedCount = selCount,
      selectedCueIndex = state.selectedCue?.index,
      onDismiss = { pendingBatchParamOption = null },
      onApply = { params, scope -> viewModel.applyBatchTool(batchParamOpt, params, scope) },
    )
  }

  val discardAction = pendingDiscardAction
  if (discardAction != null) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { pendingDiscardAction = null },
      title = { Text(tr("Unsaved Changes","تغييرات غير محفوظة")) },
      text = {
        Text(tr("Discard unsaved changes to ${state.document.fileName}?", "هل تريد تجاهل التغييرات غير المحفوظة في ${state.document.fileName}؟"))
      },
      confirmButton = {
        TextButton(
          onClick = {
            pendingDiscardAction = null
            discardAction()
          },
        ) {
          Text(tr("Discard and close","تجاهل وإغلاق"))
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDiscardAction = null }) {
          Text(tr("Cancel","إلغاء"))
        }
      },
    )
  }

  if (showSpeech) state.videoUri?.let { video ->
    SpeechDialog(video, state.playbackPositionMs, { showSpeech = false }) { lines ->
      showSpeech = false
      tabs.open(state.videoUri) { it.openTranscript(lines); it.updatePlaybackState(state.playbackPositionMs,false) }
    }
  }
  if (showMkvMuxDialog) {
    val snackbarScope = androidx.compose.runtime.rememberCoroutineScope()
    MkvMuxDialog(
      currentDocument = state.document,
      initialVideoUri = state.videoUri,
      onDismiss = { showMkvMuxDialog = false },
      onMuxFinished = { msg ->
        snackbarScope.launch { snackbarHostState.showSnackbar(msg) }
      },
    )
  }

  if (state.pendingMkvTracks.isNotEmpty()) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { viewModel.dismissMkvTrackPicker() },
      title = { Text(tr("Select subtitle track","اختر مسار الترجمة")) },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(6.dp)) {
          state.pendingMkvTracks.forEach { track ->
            val lang = track.language?.uppercase() ?: tr("UND","غير محدد")
            val label = buildString {
              append(tr("Track #${track.trackNumber} ($lang • ${track.format.extension.uppercase()})","المسار #${track.trackNumber} ($lang • ${track.format.extension.uppercase()})"))
              if (!track.name.isNullOrBlank()) append(" — ${track.name}")
              append(tr(" [${track.document.cues.size} cues]"," [${track.document.cues.size} سطرًا]"))
            }
            OutlinedButton(
              onClick = {
                val video = state.trackSource
                viewModel.dismissMkvTrackPicker()
                tabs.open(video) { editor ->
                  editor.selectMkvTrack(track)
                  if (video == state.videoUri) editor.updatePlaybackState(state.playbackPositionMs, false)
                }
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { viewModel.dismissMkvTrackPicker() }) {
          Text(tr("Cancel","إلغاء"))
        }
      },
    )
  }
}

@Composable
private fun EditorActionToolbar(
  currentFormat: SubtitleFormat,
  currentEncoding: TextEncodingOption,
  isTranslationMode: Boolean,
  isRtlMode: Boolean,
  hideAssTags: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  onNew: () -> Unit,
  onOpen: () -> Unit,
  onSave: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleSearch: () -> Unit,
  onFindReplace: () -> Unit,
  onVisualSync: () -> Unit,
  onFixCommonErrors: () -> Unit,
  onAssStyles: () -> Unit,
  onAttachments: () -> Unit,
  onScriptProperties: () -> Unit,
  onToggleHideAssTags: () -> Unit,
  onToggleTranslationMode: () -> Unit,
  onToggleRtlMode: () -> Unit,
  onSettings: () -> Unit,
  onSelectFormat: (SubtitleFormat) -> Unit,
  onSelectEncoding: (TextEncodingOption) -> Unit,
  onApplyBatchOption: (BatchConvertOption) -> Unit,
) {
  var showFormatMenu by remember { mutableStateOf(false) }
  var showEncodingMenu by remember { mutableStateOf(false) }
  var showBatchToolsMenu by remember { mutableStateOf(false) }

  Surface(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 6.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      IconButton(onClick = onNew, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.NoteAdd, contentDescription = tr("New","جديد"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.FileOpen, contentDescription = tr("Open","فتح"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onSave, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.Save, contentDescription = tr("Save","حفظ"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(44.dp)) {
        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = tr("Undo","تراجع"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(44.dp)) {
        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = tr("Redo","إعادة"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onToggleSearch, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.Search, contentDescription = tr("Find","بحث"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onFindReplace, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.FindReplace, contentDescription = tr("Find & Replace","بحث واستبدال"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onVisualSync, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.RemoveRedEye, contentDescription = tr("Visual Sync","مزامنة بصرية"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onFixCommonErrors, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.PlaylistAddCheck, contentDescription = tr("Fix Common Errors","إصلاح الأخطاء الشائعة"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onAssStyles, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.FormatSize, contentDescription = tr("ASS Styles","أنماط ASS"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onAttachments, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.AttachFile, contentDescription = tr("Attachments & Fonts","المرفقات والخطوط"), modifier = Modifier.size(22.dp))
      }
      IconButton(onClick = onScriptProperties, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.Description, contentDescription = tr("Script Properties","خصائص السكربت"), modifier = Modifier.size(22.dp))
      }
      if (hideAssTags) {
        FilledTonalIconButton(onClick = onToggleHideAssTags, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Default.CodeOff, contentDescription = tr("Show ASS Tags","إظهار وسوم ASS"), modifier = Modifier.size(22.dp))
        }
      } else {
        IconButton(onClick = onToggleHideAssTags, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Default.Code, contentDescription = tr("Hide ASS Tags","إخفاء وسوم ASS"), modifier = Modifier.size(22.dp))
        }
      }
      if (isTranslationMode) {
        FilledTonalIconButton(onClick = onToggleTranslationMode, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Default.ViewColumn, contentDescription = tr("Translation Mode","وضع الترجمة"), modifier = Modifier.size(22.dp))
        }
      } else {
        IconButton(onClick = onToggleTranslationMode, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Default.ViewColumn, contentDescription = tr("Translation Mode","وضع الترجمة"), modifier = Modifier.size(22.dp))
        }
      }
      if (isRtlMode) {
        FilledTonalIconButton(onClick = onToggleRtlMode, modifier = Modifier.size(44.dp)) {
          Icon(Icons.AutoMirrored.Filled.FormatTextdirectionRToL, contentDescription = tr("RTL Writing","الكتابة من اليمين"), modifier = Modifier.size(22.dp))
        }
      } else {
        IconButton(onClick = onToggleRtlMode, modifier = Modifier.size(44.dp)) {
          Icon(Icons.AutoMirrored.Filled.FormatTextdirectionRToL, contentDescription = tr("RTL Writing","الكتابة من اليمين"), modifier = Modifier.size(22.dp))
        }
      }
      IconButton(onClick = onSettings, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.Settings, contentDescription = tr("Settings","الإعدادات"), modifier = Modifier.size(22.dp))
      }

      Spacer(Modifier.width(4.dp))
      Box {
        OutlinedButton(
          onClick = { showBatchToolsMenu = true },
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(tr("Tools ▾","الأدوات ▾"), style = MaterialTheme.typography.labelSmall)
        }
        DropdownMenu(expanded = showBatchToolsMenu, onDismissRequest = { showBatchToolsMenu = false }) {
          BatchConvertOption.entries.forEach { opt ->
            DropdownMenuItem(
              text = { Text(opt.label) },
              onClick = {
                showBatchToolsMenu = false
                onApplyBatchOption(opt)
              },
            )
          }
        }
      }

      Spacer(Modifier.width(4.dp))
      Box {
        OutlinedButton(
          onClick = { showFormatMenu = true },
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(currentFormat.extension.uppercase(), style = MaterialTheme.typography.labelSmall)
        }
        DropdownMenu(expanded = showFormatMenu, onDismissRequest = { showFormatMenu = false }) {
          SubtitleFormat.entries.forEach { fmt ->
            DropdownMenuItem(
              text = { Text(fmt.displayName) },
              onClick = {
                showFormatMenu = false
                onSelectFormat(fmt)
              },
            )
          }
        }
      }

      Spacer(Modifier.width(4.dp))
      Box {
        OutlinedButton(
          onClick = { showEncodingMenu = true },
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(currentEncoding.label, style = MaterialTheme.typography.labelSmall)
        }
        DropdownMenu(expanded = showEncodingMenu, onDismissRequest = { showEncodingMenu = false }) {
          TextEncodingOption.entries.forEach { enc ->
            DropdownMenuItem(
              text = { Text(enc.label) },
              onClick = {
                showEncodingMenu = false
                onSelectEncoding(enc)
              },
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubtitleCueCard(
  cue: SubtitleCue,
  originalText: String?,
  cpsWarningThreshold: Int,
  isRtlMode: Boolean,
  hideAssTags: Boolean,
  isMultiSelectMode: Boolean,
  isChecked: Boolean,
  isSelected: Boolean,
  isActiveAtPlayback: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
) {
  val containerColor = when {
    isChecked -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
    isSelected -> MaterialTheme.colorScheme.primaryContainer
    isActiveAtPlayback -> MaterialTheme.colorScheme.secondaryContainer
    else -> MaterialTheme.colorScheme.surfaceContainerLow
  }
  val border = when {
    isChecked -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
    isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    else -> null
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .combinedClickable(
        onClick = onClick,
        onLongClick = onLongClick,
      ),
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = border,
    shape = RoundedCornerShape(if (isSelected) 24.dp else 14.dp),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (isMultiSelectMode) {
          Checkbox(
            checked = isChecked,
            onCheckedChange = { onClick() },
            modifier = Modifier.size(22.dp).padding(end = 6.dp),
          )
        }
        Text(
          text = "\u2066#${cue.index}   ${cue.styleName}\u2069",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(end = 6.dp),
        )
        Text(
          text = String.format(java.util.Locale.US, "%.2f", cue.durationMs / 1000.0) +
            tr("s · "," ث · ") + cue.charsPerSecond + tr(" CPS"," حرف/ث"),
          style = MaterialTheme.typography.labelSmall,
          maxLines = 1,
          softWrap = false,
          color = if (cue.charsPerSecond > cpsWarningThreshold || cue.hasTimingError) {
            MaterialTheme.colorScheme.error
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        )
      }
      Text(
        text = "\u2066${TimeUtils.formatSrt(cue.startTimeMs)}  →  ${TimeUtils.formatSrt(cue.endTimeMs)}\u2069",
        style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
      )
      if (originalText != null) {
        Spacer(Modifier.height(4.dp))
        Text(
          text = originalText.ifBlank { tr("(empty original)","(الأصل فارغ)") },
          style = MaterialTheme.typography.bodySmall,
          fontStyle = FontStyle.Italic,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier
            .fillMaxWidth()
            .background(
              MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
              RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        )
      }
      Spacer(Modifier.height(4.dp))
      val displayedText = if (hideAssTags) {
        com.subtitleedit.android.subtitle.AegisubTools.stripAssTagsForDisplay(cue.text)
      } else {
        cue.text
      }
      Text(
        text = displayedText.ifBlank { tr("(empty)","(فارغ)") },
        style = MaterialTheme.typography.bodyMedium.copy(
          textDirection = if (isRtlMode) TextDirection.Rtl else TextDirection.Content,
        ),
        color = if (cue.text.isBlank()) {
          MaterialTheme.colorScheme.onSurfaceVariant
        } else {
          MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun CueEditorBar(
  editorHeight: Int?,
  cue: SubtitleCue,
  availableStyles: List<AssStyleConfig>,
  originalText: String?,
  isRtlMode: Boolean,
  canMergeNext: Boolean,
  onTextChange: (String) -> Unit,
  onStyleChange: (String) -> Unit,
  onCopyOriginal: () -> Unit,
  onNudgeStart: (Long) -> Unit,
  onNudgeEnd: (Long) -> Unit,
  onTimingChange: (Long, Long) -> Unit,
  onSplit: () -> Unit,
  onMergeNext: () -> Unit,
  onInsertAfter: () -> Unit,
  onDelete: () -> Unit,
) {
  var textDraft by remember(cue.id) { mutableStateOf(cue.text) }
  var showStyleMenu by remember { mutableStateOf(false) }
  var editingStart by remember { mutableStateOf<Boolean?>(null) }
  LaunchedEffect(cue.text) {
    if (textDraft != cue.text) {
      textDraft = cue.text
    }
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = tr("Editing #${cue.index}","تحرير #${cue.index}"),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
          )
          Box {
            OutlinedButton(
              onClick = { showStyleMenu = true },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
              modifier = Modifier.height(36.dp),
            ) {
              Text(cue.styleName, modifier = Modifier.widthIn(max = 82.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded = showStyleMenu, onDismissRequest = { showStyleMenu = false }) {
              availableStyles.forEach { st ->
                DropdownMenuItem(
                  text = { Text("${st.name} (${st.fontName})") },
                  onClick = {
                    showStyleMenu = false
                    onStyleChange(st.name)
                  },
                )
              }
            }
          }
        }
        Row {
          if (originalText != null) {
            IconButton(onClick = onCopyOriginal, modifier = Modifier.size(44.dp)) {
              Icon(Icons.Default.ContentCopy, contentDescription = tr("Copy Original","نسخ الأصل"))
            }
          }
          IconButton(onClick = onInsertAfter, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.Add, contentDescription = tr("Insert Cue After","إدراج سطر بعده"))
          }
          IconButton(onClick = onSplit, modifier = Modifier.size(44.dp)) {
            Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = tr("Split Cue","تقسيم السطر"))
          }
          IconButton(onClick = onMergeNext, enabled = canMergeNext, modifier = Modifier.size(44.dp)) {
            Icon(Icons.AutoMirrored.Filled.CallMerge, contentDescription = tr("Merge with Next","دمج مع التالي"))
          }
          IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.Delete, contentDescription = tr("Delete Cue","حذف السطر"))
          }
        }
      }

      if (originalText != null) {
        Text(
          text = tr("Original: $originalText","الأصل: $originalText"),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TimingNudgeControl(
          label = tr("Start","البداية"),
          timeMs = cue.startTimeMs,
          onEditTime = { editingStart = true },
          onMinus = { onNudgeStart(-100L) },
          onPlus = { onNudgeStart(100L) },
        )
        TimingNudgeControl(
          label = tr("End","النهاية"),
          timeMs = cue.endTimeMs,
          onEditTime = { editingStart = false },
          onMinus = { onNudgeEnd(-100L) },
          onPlus = { onNudgeEnd(100L) },
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(
          "{\\an8}" to tr("Top","أعلى"),
          "{\\an5}" to tr("Mid","وسط"),
          "{\\an2}" to tr("Bot","أسفل"),
          "{\\b1}" to tr("Bold","عريض"),
          "{\\i1}" to tr("Italic","مائل"),
        ).forEach { (tag, label) ->
          OutlinedButton(
            onClick = {
              val updated = if (textDraft.startsWith(tag)) textDraft.removePrefix(tag) else "$tag$textDraft"
              textDraft = updated
              onTextChange(updated)
            },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier.height(26.dp),
          ) {
            Text(label, style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      val effectiveRtl = isRtlMode || containsRtlChars(textDraft)
      CompositionLocalProvider(
        LocalLayoutDirection provides if (effectiveRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
      ) {
        OutlinedTextField(
          value = textDraft,
          onValueChange = {
            textDraft = it
            onTextChange(it)
          },
          label = { Text(if (originalText != null) tr("Translation text","نص الترجمة") else tr("Subtitle text","نص السطر")) },
          textStyle = LocalTextStyle.current.copy(
            textDirection = if (effectiveRtl) TextDirection.Rtl else TextDirection.Content,
          ),
          maxLines = if (editorHeight == null) 3 else Int.MAX_VALUE,
          modifier = Modifier.fillMaxWidth().then(if (editorHeight == null) Modifier else Modifier.height((editorHeight - 155).coerceAtLeast(68).dp)),
        )
      }
    }
  }

  val isEditingStart = editingStart
  if (isEditingStart != null) {
    val initialMs = if (isEditingStart) cue.startTimeMs else cue.endTimeMs
    var timeInput by remember(cue.id, isEditingStart) { mutableStateOf(TimeUtils.formatSrt(initialMs)) }
    val parsedMs = TimeUtils.parseTimestamp(timeInput.trim())
    val invalidOrder = parsedMs != null && (if (isEditingStart) parsedMs >= cue.endTimeMs else parsedMs <= cue.startTimeMs)
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { editingStart = null },
      title = {
        Text(
          if (isEditingStart) tr("Edit Start Timecode","تعديل وقت البداية")
          else tr("Edit End Timecode","تعديل وقت النهاية")
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = timeInput,
            onValueChange = { timeInput = it },
            label = { Text(tr("Timecode (HH:MM:SS,mmm)","الوقت (HH:MM:SS,mmm)")) },
            singleLine = true,
            isError = parsedMs == null || invalidOrder,
            modifier = Modifier.fillMaxWidth(),
          )
          if (parsedMs == null) {
            Text(
              tr("Enter a valid timestamp, e.g. 00:01:23,450 or 0:01:23.45","أدخل وقتًا صحيحًا مثل 00:01:23,450 أو 0:01:23.45"),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          } else if (invalidOrder) {
            Text(
              if (isEditingStart) tr("Start must be before End","يجب أن تكون البداية قبل النهاية")
              else tr("End must be after Start","يجب أن تكون النهاية بعد البداية"),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(-1000L to "-1s", -100L to "-0.1s", 100L to "+0.1s", 1000L to "+1s").forEach { (delta, lbl) ->
              OutlinedButton(
                onClick = {
                  val base = parsedMs ?: initialMs
                  timeInput = TimeUtils.formatSrt((base + delta).coerceAtLeast(0L))
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp),
              ) {
                Text(lbl, style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          enabled = parsedMs != null && !invalidOrder,
          onClick = {
            if (parsedMs != null && !invalidOrder) {
              if (isEditingStart) onTimingChange(parsedMs, cue.endTimeMs)
              else onTimingChange(cue.startTimeMs, parsedMs)
              editingStart = null
            }
          },
        ) { Text(tr("Apply","تطبيق")) }
      },
      dismissButton = {
        TextButton(onClick = { editingStart = null }) { Text(tr("Cancel","إلغاء")) }
      },
    )
  }
}

@Composable
private fun TimingNudgeControl(
  label: String,
  timeMs: Long,
  onEditTime: () -> Unit,
  onMinus: () -> Unit,
  onPlus: () -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Surface(
      onClick = onEditTime,
      shape = RoundedCornerShape(8.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
      Text(
        text = "$label ${TimeUtils.formatCompact(timeMs)}",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
      )
    }
    TextButton(
      onClick = onMinus,
      contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
      modifier = Modifier.height(36.dp),
    ) {
      Text("\u2066−0.1\u2069", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
    }
    TextButton(
      onClick = onPlus,
      contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
      modifier = Modifier.height(36.dp),
    ) {
      Text("\u2066+0.1\u2069", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
    }
  }
}

private fun containsRtlChars(text: String): Boolean {
  for (ch in text) {
    val dir = Character.getDirectionality(ch)
    if (dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
      dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
    ) {
      return true
    }
  }
  return false
}

private fun queryFileName(context: Context, uri: Uri): String? {
  return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    if (nameIdx != -1 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
  }
}
