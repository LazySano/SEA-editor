package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.subtitleedit.android.subtitle.AssStyleConfig
import com.subtitleedit.android.subtitle.AutosaveEntry
import com.subtitleedit.android.subtitle.AutosaveManager
import com.subtitleedit.android.subtitle.BatchConvertOption
import com.subtitleedit.android.subtitle.BatchConvertParams
import com.subtitleedit.android.subtitle.BatchConvertTools
import com.subtitleedit.android.subtitle.MkvSubtitleExtractor
import com.subtitleedit.android.subtitle.MkvSubtitleTrack
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.subtitle.SubtitleDocument
import com.subtitleedit.android.subtitle.SubtitleFormat
import com.subtitleedit.android.subtitle.SubtitleOperations
import com.subtitleedit.android.subtitle.SubtitleParser
import com.subtitleedit.android.subtitle.SubtitleSerializer
import com.subtitleedit.android.subtitle.TextEncodingOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

enum class ToolApplyScope {
  ALL_LINES,
  SELECTED_LINES,
  FROM_SELECTED_ONWARD,
}

data class EditorUiState(
  val document: SubtitleDocument = SubtitleDocument(),
  val selectedCueId: Long? = null,
  val isMultiSelectMode: Boolean = false,
  val checkedCueIds: Set<Long> = emptySet(),
  val videoUri: Uri? = null,
  val playbackPositionMs: Long = 0L,
  val isVideoPlaying: Boolean = false,
  val showVideoPanel: Boolean = true,
  val searchQuery: String = "",
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val isTranslationMode: Boolean = false,
  val originalCues: List<SubtitleCue> = emptyList(),
  val originalFileName: String? = null,
  val encoding: TextEncodingOption = TextEncodingOption.UTF8_BOM,
  val assStyleConfig: AssStyleConfig = AssStyleConfig(),
  val cpsWarningThreshold: Int = 25,
  val autoSeekVideoOnTap: Boolean = true,
  val isRtlMode: Boolean = false,
  val showBuiltInVideoSubtitles: Boolean = false,
  val hideAssTags: Boolean = false,
  val autosaveEnabled: Boolean = true,
  val autosaveFolderUri: Uri? = null,
  val autosaveFolderName: String = "Downloads/SEA-Editor/Auto Backups/",
  val lastAutosaveName: String? = null,
  val isExtractingMkv: Boolean = false,
  val trackSource: Uri? = null,
  val pendingMkvTracks: List<MkvSubtitleTrack> = emptyList(),
  val statusMessage: String? = null,
) {
  val selectedCue: SubtitleCue?
    get() = document.cues.firstOrNull { it.id == selectedCueId }

  val activeCueAtPlayback: SubtitleCue?
    get() = document.cues.firstOrNull {
      playbackPositionMs in it.startTimeMs..it.endTimeMs
    }

  val filteredCues: List<SubtitleCue>
    get() = if (searchQuery.isBlank()) {
      document.cues
    } else {
      document.cues.filter { it.text.contains(searchQuery, ignoreCase = true) }
    }

  fun originalTextFor(cueIndex: Int): String? =
    document.cues.getOrNull(cueIndex - 1)?.let { com.subtitleedit.android.subtitle.TextTools.sourceFor(it, originalCues) }
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = application.getSharedPreferences("sea", Context.MODE_PRIVATE)
  private val _uiState = MutableStateFlow(EditorUiState(
    cpsWarningThreshold = prefs.getInt("cps", 25),
    autoSeekVideoOnTap = prefs.getBoolean("autoSeek", true),
    autosaveEnabled = prefs.getBoolean("autosave", true),
    autosaveFolderUri = prefs.getString("folderUri", null)?.let(Uri::parse),
    autosaveFolderName = prefs.getString("folderName", null) ?: "Documents/SubtitleEdit/"
  ))
  val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

  private val undoStack = ArrayDeque<SubtitleDocument>()
  private val redoStack = ArrayDeque<SubtitleDocument>()
  private var autosaveJob: Job? = null
  internal var backupSuffix = ""

  init {
    val firstId = _uiState.value.document.cues.firstOrNull()?.id
    _uiState.update { it.copy(selectedCueId = firstId) }
  }

  internal fun applyExtension(preview: com.subtitleedit.android.extensions.Preview): Boolean {
    val current = _uiState.value.document
    if (current !== preview.source || preview.count == 0) return false
    val next = preview.applyToSource()
    val selected = _uiState.value.selectedCueId
    commitDocument(next, selected?.takeIf { id -> next.cues.any { it.id==id } } ?: next.cues.firstOrNull()?.id)
    _uiState.update { s -> s.copy(checkedCueIds = s.checkedCueIds.intersect(next.cues.map { it.id }.toSet())) }
    return true
  }

  internal var muxFonts: Pair<String,Set<String>>? = null
  private var frameUri: android.net.Uri? = null
  private var bank = FrameBank()
  internal fun frames(uri:android.net.Uri?):FrameBank {
    if(uri!=frameUri){ frameUri=uri; bank=FrameBank() }
    return bank
  }
  internal fun commitCraft(next:SubtitleDocument) {
    val active=_uiState.value.selectedCueId
    commitDocument(next,active?.takeIf { id->next.cues.any { it.id==id } })
  }

  private var typingId:Long?=null
  private var lastTyping=0L
  private var lastCaret=0
  private var inserting=false

  internal fun typeCue(id:Long,text:String,now:Long=System.nanoTime()/1000000L) {
    val doc=_uiState.value.document
    val cue=doc.cues.firstOrNull { it.id==id } ?: return
    val old=cue.text
    if(old==text)return
    val add=text.length>old.length
    val long=if(add)text else old
    val short=if(add)old else text
    val pos=short.commonPrefixWith(long).length
    if(long.length-short.length!=1 || long[pos]=='\n' || !long.regionMatches(pos+1,short,pos,short.length-pos)){
      updateCueText(id,text)
      return
    }
    val caret=if(add)pos+1 else pos
    val adjacent=if(add)pos==lastCaret else pos==lastCaret || pos+1==lastCaret
    if(typingId==id && adjacent && inserting==add && now-lastTyping in 0L..999L &&
        undoStack.isNotEmpty() && redoStack.isEmpty() && _uiState.value.selectedCueId==id){
      val next=doc.copy(cues=doc.cues.map { if(it.id==id)it.copy(text=text) else it },isDirty=true)
      _uiState.update { it.copy(document=next) }
      scheduleAutosave()
    } else updateCueText(id,text)
    typingId=id
    lastTyping=now
    lastCaret=caret
    inserting=add
  }

  private fun commitDocument(newDoc: SubtitleDocument, selectedId: Long? = _uiState.value.selectedCueId) {
    typingId=null
    undoStack.addLast(_uiState.value.document)
    if (undoStack.size > 50) undoStack.removeFirst()
    redoStack.clear()
    _uiState.update {
      it.copy(
        document = newDoc.copy(isDirty = true),
        selectedCueId = selectedId ?: newDoc.cues.firstOrNull()?.id,
        canUndo = undoStack.isNotEmpty(),
        canRedo = false,
      )
    }
    scheduleAutosave()
  }

  private fun scheduleAutosave() {
    val state = _uiState.value
    if (!state.autosaveEnabled) return
    autosaveJob?.cancel()
    autosaveJob = viewModelScope.launch {
      delay(400L)
      val snap = _uiState.value
      val doc = snap.document
      val backup = if (backupSuffix.isEmpty()) doc else doc.copy(
        fileName = doc.fileName.substringBeforeLast('.') + "-" + backupSuffix + "." + doc.format.extension)
      val appCtx = getApplication<Application>()
      val savedName = withContext(Dispatchers.IO) {
        runCatching {
          AutosaveManager.saveAutosave(
            context = appCtx,
            document = backup,
            encoding = snap.encoding,
            fallbackStyle = snap.assStyleConfig,
            customTreeUri = snap.autosaveFolderUri,
          )
          AutosaveManager.autosaveFileName(backup.fileName, backup.format)
        }.getOrNull()
      }
      if (savedName != null) {
        _uiState.update { it.copy(lastAutosaveName = savedName) }
      }
    }
  }

  fun setAutosaveEnabled(enabled: Boolean) {
    prefs.edit().putBoolean("autosave",enabled).apply()
    _uiState.update {
      it.copy(
        autosaveEnabled = enabled,
        statusMessage = if (enabled) tr("Autosave enabled","فُعّل الحفظ التلقائي") else tr("Autosave disabled","أُوقف الحفظ التلقائي"),
      )
    }
  }

  fun setAutosaveFolder(uri: Uri) {
    val appCtx = getApplication<Application>()
    runCatching { appCtx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
    val name = DocumentFile.fromTreeUri(appCtx, uri)?.name ?: tr("Custom folder","مجلد مخصص")
    prefs.edit().putString("folderUri", uri.toString()).putString("folderName",name).apply()
    _uiState.update {
      it.copy(
        autosaveFolderUri = uri,
        autosaveFolderName = name,
        statusMessage = tr("Autosave folder: $name","مجلد الحفظ: $name"),
      )
    }
  }

  fun restoreAutosave(entry: AutosaveEntry) {
    viewModelScope.launch {
      val content = withContext(Dispatchers.IO) {
        runCatching { entry.file.readText() }.getOrNull()
      }
      if (content != null) {
        loadDocument(content, entry.fileName)
      } else {
        _uiState.update { it.copy(statusMessage = tr("Could not read ${entry.fileName}","تعذرت قراءة ${entry.fileName}")) }
      }
    }
  }

  fun undo() {
    typingId=null
    val prev = undoStack.removeLastOrNull() ?: return
    redoStack.addLast(_uiState.value.document)
    _uiState.update {
      it.copy(
        document = prev,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
    scheduleAutosave()
  }

  fun redo() {
    typingId=null
    val next = redoStack.removeLastOrNull() ?: return
    undoStack.addLast(_uiState.value.document)
    _uiState.update {
      it.copy(
        document = next,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
    scheduleAutosave()
  }

  internal fun restoreTab(snapshot: EditorUiState) {
    val defaults = _uiState.value
    _uiState.value = snapshot.copy(cpsWarningThreshold = defaults.cpsWarningThreshold,
      autoSeekVideoOnTap = defaults.autoSeekVideoOnTap, autosaveEnabled = defaults.autosaveEnabled,
      autosaveFolderUri = defaults.autosaveFolderUri, autosaveFolderName = defaults.autosaveFolderName)
  }

  fun loadDocument(content: String, fileName: String) = loadParsed(SubtitleParser.parse(content, fileName))

  internal fun loadParsed(parsed: SubtitleDocument) {
    undoStack.clear()
    redoStack.clear()
    _uiState.update {
      it.copy(
        showBuiltInVideoSubtitles = false,
        document = parsed,
        originalCues = emptyList(), originalFileName = null, isTranslationMode = false,
        searchQuery = "", checkedCueIds = emptySet(), isMultiSelectMode = false, lastAutosaveName = null,
        selectedCueId = parsed.cues.firstOrNull()?.id,
        canUndo = false,
        canRedo = false,
        statusMessage = tr("Loaded ${parsed.cues.size} lines (${parsed.format.extension.uppercase()})","تم تحميل ${parsed.cues.size} سطرًا (${parsed.format.extension.uppercase()})"),
      )
    }
  }

  fun extractFromMkv(context: Context, uri: Uri, fileName: String) {
    if (_uiState.value.isExtractingMkv) return
    viewModelScope.launch {
      _uiState.update { it.copy(isExtractingMkv = true, statusMessage = tr("Scanning subtitle tracks…","جارٍ فحص مسارات الترجمة…")) }
      val result = withContext(Dispatchers.IO) {
        runCatching {
          com.subtitleedit.android.subtitle.VideoSubtitles.tracks(context.applicationContext, uri, fileName)
        }
      }
      val tracks = result.getOrNull().orEmpty()
      if (result.isFailure) {
        _uiState.update {
          it.copy(
            isExtractingMkv = false,
            statusMessage = tr("Cannot read video tracks","تعذّرت قراءة مسارات الفيديو"),
          )
        }
      } else if (tracks.isEmpty()) {
        _uiState.update {
          it.copy(
            isExtractingMkv = false,
            statusMessage = tr("No supported text subtitles. Try transcribing audio.","لم يُعثر على ترجمة نصية مدعومة. جرّب تفريغ الصوت."),
          )
        }
      } else {
        _uiState.update {
          it.copy(
            isExtractingMkv = false,
            trackSource = uri, statusMessage = null,
            pendingMkvTracks = tracks,
          )
        }
      }
    }
  }

  fun selectMkvTrack(track: MkvSubtitleTrack) {
    undoStack.clear()
    redoStack.clear()
    _uiState.update {
      it.copy(
        showBuiltInVideoSubtitles = false,
        document = track.document,
        originalCues = emptyList(), originalFileName = null, isTranslationMode = false,
        searchQuery = "", checkedCueIds = emptySet(), isMultiSelectMode = false, lastAutosaveName = null,
        selectedCueId = track.document.cues.firstOrNull()?.id,
        pendingMkvTracks = emptyList(),
        canUndo = false,
        canRedo = false,
        statusMessage = tr("Extracted Track #${track.trackNumber} (${track.document.cues.size} cues)","استُخرج المسار #${track.trackNumber} (${track.document.cues.size} سطرًا)"),
      )
    }
  }

  fun dismissMkvTrackPicker() {
    _uiState.update { it.copy(pendingMkvTracks = emptyList(), trackSource = null) }
  }

  fun loadOriginalForTranslation(content: String, fileName: String) {
    val parsed = SubtitleParser.parse(content, fileName)
    _uiState.update {
      it.copy(
        originalCues = parsed.cues,
        originalFileName = fileName,
        isTranslationMode = true,
        statusMessage = tr("Loaded original: $fileName (${parsed.cues.size} cues)","تم فتح الأصل: $fileName (${parsed.cues.size} سطرًا)"),
      )
    }
  }

  fun toggleTranslationMode() {
    _uiState.update { state ->
      val next = !state.isTranslationMode
      val orig = if (next && state.originalCues.isEmpty()) state.document.cues else state.originalCues
      val origName = if (next && state.originalFileName == null) state.document.fileName else state.originalFileName
      state.copy(
        isTranslationMode = next,
        originalCues = orig,
        originalFileName = origName,
        statusMessage = if (next) tr("Translation mode enabled","فُعّل وضع الترجمة") else tr("Normal mode","الوضع العادي"),
      )
    }
  }

  fun toggleRtlMode() {
    _uiState.update { state ->
      val next = !state.isRtlMode
      state.copy(
        isRtlMode = next,
        statusMessage = if (next) tr("Right-to-Left (RTL) enabled","فُعّلت الكتابة من اليمين لليسار") else tr("RTL auto-detect","تحديد الاتجاه تلقائيًا"),
      )
    }
  }

  fun toggleBuiltInVideoSubtitles() {
    _uiState.update { state ->
      val next = !state.showBuiltInVideoSubtitles
      state.copy(
        showBuiltInVideoSubtitles = next,
        statusMessage = if (next) tr("Built-in video subtitles shown","إظهار الترجمة المدمجة") else tr("Built-in video subtitles hidden","إخفاء الترجمة المدمجة"),
      )
    }
  }

  fun copyOriginalToSelected() {
    val state = _uiState.value
    val selected = state.selectedCue ?: return
    val origText = state.originalTextFor(selected.index) ?: return
    updateCueText(selected.id, origText)
  }

  fun jumpToNextUntranslated() {
    val state = _uiState.value
    val cues = state.document.cues
    val currentIdx = cues.indexOfFirst { it.id == state.selectedCueId }.coerceAtLeast(-1)
    val ordered = cues.drop(currentIdx + 1) + cues.take((currentIdx + 1).coerceAtLeast(0))
    val next = ordered.firstOrNull { cue ->
      val orig = state.originalTextFor(cue.index)
      cue.text.isBlank() || (orig != null && cue.text == orig)
    }
    if (next != null) {
      _uiState.update { it.copy(selectedCueId = next.id) }
    } else {
      _uiState.update { it.copy(statusMessage = tr("All cues look translated","جميع الأسطر مترجمة")) }
    }
  }

  fun openTranscript(cues: List<SubtitleCue>) {
    if (cues.isEmpty()) return
    newEmptyDocument()
    _uiState.update {
      it.copy(document = it.document.copy(fileName = "speech-${System.currentTimeMillis()}.ass",
        cues = cues.map { cue -> cue.copy(styleName = it.assStyleConfig.name) }, isDirty = true),
        selectedCueId = cues.first().id)
    }
    scheduleAutosave()
  }

  fun newEmptyDocument() {
    val cue = SubtitleCue(
      id = SubtitleParser.nextId(),
      index = 1,
      startTimeMs = 0L,
      endTimeMs = 3000L,
      text = "",
    )
    val style = _uiState.value.assStyleConfig
    val doc = SubtitleDocument(
      fileName = "untitled.ass",
      format = SubtitleFormat.ASS,
      cues = listOf(cue),
      styles = listOf(style),
      assHeader = style.toAssHeader(),
    )
    undoStack.clear()
    redoStack.clear()
    _uiState.update {
      it.copy(
        document = doc,
        originalCues = emptyList(), originalFileName = null, isTranslationMode = false,
        searchQuery = "", checkedCueIds = emptySet(), isMultiSelectMode = false, lastAutosaveName = null,
        selectedCueId = cue.id,
        canUndo = false,
        canRedo = false,
        statusMessage = null,
      )
    }
  }

  fun loadSampleDocument() {
    val sample = SubtitleOperations.sampleDocument()
    undoStack.clear()
    redoStack.clear()
    _uiState.update {
      it.copy(
        document = sample,
        originalCues = emptyList(), originalFileName = null, isTranslationMode = false,
        searchQuery = "", checkedCueIds = emptySet(), isMultiSelectMode = false, lastAutosaveName = null,
        selectedCueId = sample.cues.firstOrNull()?.id,
        canUndo = false,
        canRedo = false,
        statusMessage = tr("Loaded sample subtitles","تم فتح النموذج"),
      )
    }
  }

  fun setDocumentFormat(format: SubtitleFormat) {
    val doc = _uiState.value.document
    val newName = doc.fileName.substringBeforeLast('.') + "." + format.extension
    commitDocument(doc.copy(format = format, fileName = newName))
  }

  fun setEncoding(encoding: TextEncodingOption) {
    _uiState.update { it.copy(encoding = encoding, statusMessage = tr("Encoding: ${encoding.label}","الترميز: ${encoding.label}")) }
  }

  fun applyAssStyle(config: AssStyleConfig) {
    upsertStyle(config.name, config)
  }

  fun upsertStyle(oldName: String?, newConfig: AssStyleConfig) {
    val doc = _uiState.value.document
    val currentStyles = doc.styles.toMutableList()
    val idx = if (oldName != null) {
      currentStyles.indexOfFirst { it.name.equals(oldName, ignoreCase = true) }
    } else {
      currentStyles.indexOfFirst { it.name.equals(newConfig.name, ignoreCase = true) }
    }
    if (idx >= 0) {
      currentStyles[idx] = newConfig
    } else {
      currentStyles.add(newConfig)
    }
    val updatedCues = if (oldName != null && !oldName.equals(newConfig.name, ignoreCase = true)) {
      doc.cues.map { if (it.styleName.equals(oldName, ignoreCase = true)) it.copy(styleName = newConfig.name) else it }
    } else {
      doc.cues
    }
    val header = currentStyles.first().toAssHeader(currentStyles)
    _uiState.update { it.copy(assStyleConfig = newConfig) }
    commitDocument(
      doc.copy(
        format = SubtitleFormat.ASS,
        fileName = doc.fileName.substringBeforeLast('.') + ".ass",
        styles = currentStyles,
        cues = updatedCues,
        assHeader = header,
      ),
    )
    _uiState.update { it.copy(statusMessage = tr("Saved style '${newConfig.name}'","تم حفظ النمط ${newConfig.name}")) }
  }

  fun deleteStyle(styleName: String) {
    val doc = _uiState.value.document
    if (doc.styles.size <= 1) return
    val remaining = doc.styles.filterNot { it.name.equals(styleName, ignoreCase = true) }
    val fallbackName = remaining.first().name
    val updatedCues = doc.cues.map {
      if (it.styleName.equals(styleName, ignoreCase = true)) it.copy(styleName = fallbackName) else it
    }
    commitDocument(
      doc.copy(
        styles = remaining,
        cues = updatedCues,
        assHeader = remaining.first().toAssHeader(remaining),
      ),
    )
    _uiState.update { it.copy(statusMessage = tr("Deleted style '$styleName'","تم حذف النمط $styleName")) }
  }

  fun setCueStyle(cueId: Long, styleName: String) {
    val doc = _uiState.value.document
    val updated = doc.cues.map { if (it.id == cueId) it.copy(styleName = styleName) else it }
    commitDocument(doc.copy(cues = updated), cueId)
    _uiState.update { it.copy(statusMessage = tr("Applied '$styleName' to line","طُبّق النمط $styleName على السطر")) }
  }

  fun applyStyleToAll(styleName: String) {
    val doc = _uiState.value.document
    val updated = doc.cues.map { it.copy(styleName = styleName) }
    commitDocument(doc.copy(cues = updated))
    _uiState.update { it.copy(statusMessage = tr("Applied '$styleName' to all lines","طُبّق النمط $styleName على جميع الأسطر")) }
  }

  fun exportBytes(format: SubtitleFormat = _uiState.value.document.format): ByteArray {
    val state = _uiState.value
    val styleOverride = if (format == SubtitleFormat.ASS && state.document.assHeader == null) {
      state.assStyleConfig
    } else {
      null
    }
    val text = SubtitleSerializer.serialize(state.document, format, styleOverride)
    return BatchConvertTools.encodeText(text, state.encoding)
  }

  fun markSaved(fileName: String, format: SubtitleFormat) {
    _uiState.update {
      it.copy(
        document = it.document.copy(fileName = fileName, format = format, isDirty = false),
        statusMessage = tr("Saved $fileName","حُفظ $fileName"),
      )
    }
  }

  fun selectCue(cueId: Long?) {
    if(cueId!=_uiState.value.selectedCueId)typingId=null
    _uiState.update { it.copy(selectedCueId = cueId) }
  }

  fun toggleMultiSelectMode() {
    _uiState.update { state ->
      val next = !state.isMultiSelectMode
      state.copy(
        isMultiSelectMode = next,
        checkedCueIds = if (next && state.selectedCueId != null) setOf(state.selectedCueId) else emptySet(),
      )
    }
  }

  fun toggleCueChecked(cueId: Long) {
    _uiState.update { state ->
      val next = state.checkedCueIds.toMutableSet()
      if (!next.add(cueId)) next.remove(cueId)
      state.copy(isMultiSelectMode = true, checkedCueIds = next)
    }
  }

  fun selectAllCues() {
    _uiState.update { state ->
      state.copy(
        isMultiSelectMode = true,
        checkedCueIds = state.document.cues.map { it.id }.toSet(),
      )
    }
  }

  fun clearCheckedCues() {
    _uiState.update { it.copy(checkedCueIds = emptySet(), isMultiSelectMode = false) }
  }

  fun updateCueText(cueId: Long, newText: String) {
    val doc = _uiState.value.document
    if(doc.cues.firstOrNull { it.id==cueId }?.text.let { it==null || it==newText })return
    val updated = doc.cues.map { if (it.id == cueId) it.copy(text = newText) else it }
    commitDocument(doc.copy(cues = updated), cueId)
  }

  fun updateCueTiming(cueId: Long, startTimeMs: Long, endTimeMs: Long) {
    val clampedStart = startTimeMs.coerceAtLeast(0L)
    val clampedEnd = endTimeMs.coerceAtLeast(clampedStart + 10L)
    val doc = _uiState.value.document
    val updated = doc.cues.map {
      if (it.id == cueId) it.copy(startTimeMs = clampedStart, endTimeMs = clampedEnd) else it
    }
    commitDocument(doc.copy(cues = updated), cueId)
  }

  fun nudgeStart(cueId: Long, deltaMs: Long) {
    val cue = _uiState.value.document.cues.firstOrNull { it.id == cueId } ?: return
    updateCueTiming(cueId, cue.startTimeMs + deltaMs, cue.endTimeMs)
  }

  fun nudgeEnd(cueId: Long, deltaMs: Long) {
    val cue = _uiState.value.document.cues.firstOrNull { it.id == cueId } ?: return
    updateCueTiming(cueId, cue.startTimeMs, cue.endTimeMs + deltaMs)
  }

  fun setCueStartFromPlayback(cueId: Long) {
    val pos = _uiState.value.playbackPositionMs
    val cue = _uiState.value.document.cues.firstOrNull { it.id == cueId } ?: return
    val newEnd = maxOf(cue.endTimeMs, pos + 1000L)
    updateCueTiming(cueId, pos, newEnd)
  }

  fun setCueEndFromPlayback(cueId: Long) {
    val pos = _uiState.value.playbackPositionMs
    val cue = _uiState.value.document.cues.firstOrNull { it.id == cueId } ?: return
    if (pos > cue.startTimeMs + 100L) {
      updateCueTiming(cueId, cue.startTimeMs, pos)
    }
  }

  fun insertCueAfter(afterCueId: Long?) {
    val doc = _uiState.value.document
    val idx = doc.cues.indexOfFirst { it.id == afterCueId }
    val newStart = if (idx >= 0) doc.cues[idx].endTimeMs + 100L else 0L
    val newCue = SubtitleCue(
      id = SubtitleParser.nextId(),
      index = 0,
      startTimeMs = newStart,
      endTimeMs = newStart + 2500L,
      text = "",
    )
    val mutable = doc.cues.toMutableList()
    if (idx >= 0) {
      mutable.add(idx + 1, newCue)
    } else {
      mutable.add(newCue)
    }
    commitDocument(doc.copy(cues = SubtitleOperations.renumber(mutable)), newCue.id)
  }

  fun deleteCue(cueId: Long) {
    val doc = _uiState.value.document
    val idx = doc.cues.indexOfFirst { it.id == cueId }
    if (idx == -1) return
    val mutable = doc.cues.toMutableList()
    mutable.removeAt(idx)
    val renumbered = SubtitleOperations.renumber(mutable)
    val nextSelection = renumbered.getOrNull(idx.coerceAtMost(renumbered.lastIndex))?.id
    commitDocument(doc.copy(cues = renumbered), nextSelection)
  }

  fun splitCue(cueId: Long) {
    val doc = _uiState.value.document
    val updated = SubtitleOperations.splitCue(doc.cues, cueId)
    commitDocument(doc.copy(cues = updated), cueId)
  }

  fun mergeWithNext(cueId: Long) {
    val doc = _uiState.value.document
    val updated = SubtitleOperations.mergeWithNext(doc.cues, cueId)
    commitDocument(doc.copy(cues = updated), cueId)
  }

  fun shiftTimings(deltaMs: Long, fromSelectedOnly: Boolean) {
    val doc = _uiState.value.document
    val fromIdx = if (fromSelectedOnly) {
      doc.cues.indexOfFirst { it.id == _uiState.value.selectedCueId }.coerceAtLeast(0)
    } else {
      0
    }
    val updated = SubtitleOperations.shiftTimings(doc.cues, deltaMs, fromIdx)
    commitDocument(doc.copy(cues = updated))
    _uiState.update { it.copy(statusMessage = tr("Shifted timings by ${deltaMs}ms","أزيح التوقيت بمقدار ${deltaMs} مللي ثانية")) }
  }

  fun visualSync(firstCueStartMs: Long, lastCueEndMs: Long) {
    val doc = _uiState.value.document
    if (doc.cues.isEmpty()) return
    val oldStart = doc.cues.first().startTimeMs
    val oldEnd = doc.cues.last().endTimeMs
    val oldSpan = (oldEnd - oldStart).coerceAtLeast(1L)
    val newSpan = (lastCueEndMs - firstCueStartMs).coerceAtLeast(100L)
    val scale = newSpan.toDouble() / oldSpan.toDouble()
    val synced = doc.cues.map { cue ->
      val s = (firstCueStartMs + (cue.startTimeMs - oldStart) * scale).roundToLong().coerceAtLeast(0L)
      val e = (firstCueStartMs + (cue.endTimeMs - oldStart) * scale).roundToLong().coerceAtLeast(s + 100L)
      cue.copy(startTimeMs = s, endTimeMs = e)
    }
    commitDocument(doc.copy(cues = synced))
    _uiState.update { it.copy(statusMessage = tr("Visual sync applied","تمت المزامنة البصرية")) }
  }

  fun fixCommonErrors() {
    val doc = _uiState.value.document
    val fixed = BatchConvertTools.applyOptions(
      document = doc,
      options = setOf(BatchConvertOption.FIX_COMMON_ERRORS, BatchConvertOption.APPLY_MIN_GAP),
    )
    commitDocument(fixed)
    _uiState.update { it.copy(statusMessage = tr("Fixed common errors & overlaps","صُححت الأخطاء الشائعة والتداخلات")) }
  }

  fun applyBatchTool(
    option: BatchConvertOption,
    params: BatchConvertParams = BatchConvertParams(),
    scope: ToolApplyScope = ToolApplyScope.ALL_LINES,
  ) {
    val state = _uiState.value
    val doc = state.document
    val targetIds: Set<Long> = when (scope) {
      ToolApplyScope.ALL_LINES -> doc.cues.map { it.id }.toSet()
      ToolApplyScope.SELECTED_LINES -> {
        if (state.checkedCueIds.isNotEmpty()) state.checkedCueIds
        else listOfNotNull(state.selectedCueId).toSet()
      }
      ToolApplyScope.FROM_SELECTED_ONWARD -> {
        val startIdx = doc.cues.indexOfFirst { it.id == state.selectedCueId }.coerceAtLeast(0)
        doc.cues.drop(startIdx).map { it.id }.toSet()
      }
    }
    if (targetIds.isEmpty()) return

    val updated = if (targetIds.size == doc.cues.size) {
      BatchConvertTools.applyOptions(doc, setOf(option), params)
    } else {
      val selectedIndices = doc.cues.mapIndexedNotNull { idx, c -> if (c.id in targetIds) idx else null }
      val subsetCues = selectedIndices.map { doc.cues[it] }
      val subsetDoc = doc.copy(cues = subsetCues)
      val transformedSubset = BatchConvertTools.applyOptions(subsetDoc, setOf(option), params)

      // Rebuild full list: if 1-to-1 size preserved (most tools), replace in-place;
      // if lines were deleted/merged, remove original targetIds and insert transformed at first selected slot.
      val rebuilt = if (transformedSubset.cues.size == subsetCues.size) {
        val byOrigId = subsetCues.map { it.id }.zip(transformedSubset.cues).toMap()
        doc.cues.map { cue -> byOrigId[cue.id] ?: cue }
      } else {
        val firstIdx = selectedIndices.firstOrNull() ?: 0
        val out = mutableListOf<SubtitleCue>()
        var inserted = false
        doc.cues.forEachIndexed { idx, cue ->
          if (idx == firstIdx && !inserted) {
            out.addAll(transformedSubset.cues)
            inserted = true
          }
          if (cue.id !in targetIds) {
            out.add(cue)
          }
        }
        out
      }
      doc.copy(
        cues = SubtitleOperations.renumber(rebuilt),
        assHeader = transformedSubset.assHeader,
      )
    }
    commitDocument(updated)
    _uiState.update { it.copy(statusMessage = tr("Applied ${option.label} (${targetIds.size} line(s))","طُبّق ${option.label} على ${targetIds.size} سطرًا")) }
  }

  fun fixOverlaps() {
    val doc = _uiState.value.document
    val updated = SubtitleOperations.fixOverlaps(doc.cues)
    commitDocument(doc.copy(cues = updated))
    _uiState.update { it.copy(statusMessage = tr("Fixed overlapping timestamps","صُححت التوقيتات المتداخلة")) }
  }

  fun applyTextChanges(rows: List<SubtitleCue>) {
    val doc = _uiState.value.document
    if (rows.size == doc.cues.size && rows.indices.all { rows[it].id == doc.cues[it].id }) {
      commitDocument(doc.copy(cues = rows))
    }
  }

  fun updateSettings(cpsThreshold: Int, autoSeekOnTap: Boolean) {
    prefs.edit().putInt("cps",cpsThreshold.coerceIn(10,60)).putBoolean("autoSeek",autoSeekOnTap).apply()
    _uiState.update {
      it.copy(
        cpsWarningThreshold = cpsThreshold.coerceIn(10, 60),
        autoSeekVideoOnTap = autoSeekOnTap,
        statusMessage = tr("Settings updated","تم تحديث الإعدادات"),
      )
    }
  }

  fun setSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun setVideoUri(uri: Uri?) {
    _uiState.update { it.copy(videoUri = uri, playbackPositionMs = 0L, showVideoPanel = uri != null) }
  }

  fun toggleVideoPanel() {
    _uiState.update { it.copy(showVideoPanel = !it.showVideoPanel) }
  }

  fun updatePlaybackState(positionMs: Long, isPlaying: Boolean) {
    _uiState.update { it.copy(playbackPositionMs = positionMs, isVideoPlaying = isPlaying) }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun toggleHideAssTags() {
    _uiState.update { it.copy(hideAssTags = !it.hideAssTags) }
  }

  fun addAttachment(name: String, bytes: ByteArray) {
    val doc = _uiState.value.document
    val updated = doc.embeddedFonts.toMutableMap().apply { put(name, bytes) }
    commitDocument(doc.copy(embeddedFonts = updated))
    _uiState.update { it.copy(statusMessage = tr("Attached $name", "تم إرفاق $name")) }
  }

  fun removeAttachment(name: String) {
    val doc = _uiState.value.document
    if (!doc.embeddedFonts.containsKey(name)) return
    val updated = doc.embeddedFonts.toMutableMap().apply { remove(name) }
    commitDocument(doc.copy(embeddedFonts = updated))
    _uiState.update { it.copy(statusMessage = tr("Removed $name", "تمت إزالة $name")) }
  }

  fun shiftSelectionToVideoFrame(alignEnd: Boolean = false) {
    val state = _uiState.value
    val doc = state.document
    val targetIds = if (state.checkedCueIds.isNotEmpty()) {
      state.checkedCueIds
    } else {
      state.selectedCueId?.let { setOf(it) } ?: emptySet()
    }
    val targets = doc.cues.filter { it.id in targetIds }
    if (targets.isEmpty()) return
    val pos = state.playbackPositionMs
    val delta = if (alignEnd) pos - targets.last().endTimeMs else pos - targets.first().startTimeMs
    val updated = doc.cues.map { cue ->
      if (cue.id !in targetIds) cue
      else {
        val dur = cue.durationMs
        val newStart = (cue.startTimeMs + delta).coerceAtLeast(0L)
        cue.copy(startTimeMs = newStart, endTimeMs = newStart + dur)
      }
    }
    commitDocument(doc.copy(cues = updated))
    _uiState.update {
      it.copy(statusMessage = tr("Shifted ${targets.size} line(s) to current frame", "تمت إزاحة ${targets.size} سطرًا إلى الإطار الحالي"))
    }
  }

  fun updateScriptProperties(props: com.subtitleedit.android.subtitle.ScriptProperties) {
    val doc = _uiState.value.document
    val header = com.subtitleedit.android.subtitle.AegisubTools.applyScriptProperties(doc.assHeader ?: doc.styles.firstOrNull()?.toAssHeader(doc.styles), props)
    commitDocument(doc.copy(assHeader = header))
    _uiState.update { it.copy(statusMessage = tr("Script properties updated", "تم تحديث خصائص السكربت")) }
  }

  fun resampleResolution(fromX: Int, fromY: Int, toX: Int, toY: Int) {
    val updated = com.subtitleedit.android.subtitle.AegisubTools.resampleDocument(_uiState.value.document, fromX, fromY, toX, toY)
    commitDocument(updated)
    _uiState.update { it.copy(statusMessage = tr("Resampled to ${toX}×${toY}", "تمت إعادة التحجيم إلى ${toX}×${toY}")) }
  }

  fun timingPostProcess(leadInMs: Long, leadOutMs: Long, maxGapSnapMs: Long) {
    val doc = _uiState.value.document
    val updated = com.subtitleedit.android.subtitle.AegisubTools.timingPostProcess(doc.cues, leadInMs, leadOutMs, maxGapSnapMs)
    commitDocument(doc.copy(cues = updated))
    _uiState.update { it.copy(statusMessage = tr("Timing post-processor applied", "تم تطبيق معالجة التوقيت")) }
  }
}
