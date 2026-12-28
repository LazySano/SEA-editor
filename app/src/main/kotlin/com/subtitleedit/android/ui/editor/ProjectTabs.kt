package com.subtitleedit.android.ui.editor

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.*
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.ui.theme.tr
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

internal class ProjectTab(app: Application, val id: String = UUID.randomUUID().toString()) : ViewModelStoreOwner {
  override val viewModelStore = ViewModelStore()
  val editor = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(app))[EditorViewModel::class.java]
  val uriState = mutableStateOf<String?>(null)
  var source by uriState
  var opened by mutableStateOf(false)
  val hasContent get() = opened || editor.uiState.value.let { it.document.cues.isNotEmpty() || it.document.isDirty || it.videoUri != null }
  var listener: Job? = null
  fun clear() {
    listener?.cancel()
    viewModelStore.clear()
  }
  fun snapshot(): TabSnapshot {
    val s = editor.uiState.value
    return TabSnapshot(TabInfo(id,source,s.videoUri?.toString(),s.playbackPositionMs,s.selectedCueId,
      s.encoding.name,s.isTranslationMode,s.isRtlMode,s.hideAssTags,s.showVideoPanel,s.assStyleConfig),s)
  }
}

internal class ProjectTabs(private val app: Application) : AndroidViewModel(app) {
  private val files = SessionFiles(app)
  val all = mutableStateListOf<ProjectTab>()
  var active by mutableStateOf(ProjectTab(app))
    private set
  var ask by mutableStateOf(false)
    private set
  var loading by mutableStateOf(true)
    private set
  var message by mutableStateOf<String?>(null)
  val incoming = mutableStateListOf<Uri>()
  private var pending: Job? = null
  private var lastWrite = 0L
  private var cleared = false
  companion object {
    private val storage = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
  }

  init {
    all.add(active)
    observe(active)
    viewModelScope.launch {
      ask = withContext(storage) { files.exists() }
      loading = false
    }
  }

  private fun distinguishBackups() {
    val names = mutableSetOf<String>()
    for (tab in all) {
      val name = tab.editor.uiState.value.document.fileName.lowercase()
      if (!names.add(name)) tab.editor.backupSuffix = tab.id.take(8)
    }
  }

  private fun observe(tab: ProjectTab) {
    tab.listener = viewModelScope.launch {
      var previous = tab.editor.uiState.value
      tab.editor.uiState.collect { current ->
        if (current.document.fileName != previous.document.fileName) distinguishBackups()
        if (current.document !== previous.document || current.videoUri != previous.videoUri ||
          current.selectedCueId != previous.selectedCueId || current.originalCues !== previous.originalCues ||
          current.encoding != previous.encoding || current.isTranslationMode != previous.isTranslationMode ||
          android.os.SystemClock.elapsedRealtime() - lastWrite > 10000L) schedule()
        previous = current
      }
    }
  }

  fun open(video: Uri? = null, create: (EditorViewModel) -> Unit): ProjectTab {
    val old = active.editor.uiState.value
    val reusable = !active.opened && old.document.cues.isEmpty() && !old.document.isDirty &&
      (old.videoUri == null || video == old.videoUri)
    val tab = if (reusable) active else ProjectTab(app)
    if (video != null && video != tab.editor.uiState.value.videoUri) tab.editor.setVideoUri(video)
    create(tab.editor)
    tab.opened = true
    if (!reusable) {
      all.add(tab)
      observe(tab)
    }
    distinguishBackups()
    select(tab)
    return tab
  }

  fun select(tab: ProjectTab) {
    active = tab
    schedule()
  }

  fun close(tab: ProjectTab) {
    val index = all.indexOf(tab)
    if (index < 0) return
    all.removeAt(index)
    if (all.isEmpty()) all.add(ProjectTab(app).also(::observe))
    if (tab == active) active = all[index.coerceAtMost(all.lastIndex)]
    tab.clear()
    flush()
  }

  private fun schedule() {
    if (loading || ask || pending?.isActive == true) return
    pending = viewModelScope.launch { delay(650); flush() }
  }

  suspend fun prepareBackup() {
    check(!loading && !ask && !cleared)
    val snapshots = all.filter { it.hasContent }.map { it.snapshot() }
    val selected = active.id
    withContext(storage) { files.save(selected, snapshots) }
  }

  fun importProjects(items:List<EditorUiState>) {
    for(item in items) {
      val tab=ProjectTab(app)
      tab.opened=true
      tab.editor.restoreTab(item.copy(document=item.document.copy(isDirty=true)))
      all.add(tab)
      observe(tab)
    }
    if(items.isNotEmpty()){
      distinguishBackups()
      flush()
    }
  }

  fun flush() {
    if (loading || ask || cleared) return
    lastWrite = android.os.SystemClock.elapsedRealtime()
    val snapshots = all.filter { it.hasContent }.map { it.snapshot() }
    val selected = active.id
    // Complete a queued stop/save even after the activity's view model is cleared.
    CoroutineScope(storage).launch {
      try { files.save(selected, snapshots) }
      catch (e: Exception) { withContext(Dispatchers.Main) {
        message = tr("Session save failed. Export your edits.", "تعذّر حفظ الجلسة. صدّر تعديلاتك.")
      } }
    }
  }

  fun decide(restore: Boolean) {
    if (!ask || loading) return
    loading = true
    viewModelScope.launch {
      try {
        if (restore) {
          val (id, saved) = withContext(storage) { files.restore() }
          require(saved.isNotEmpty())
          val restored = saved.map { snap ->
            ProjectTab(app,snap.info.id).apply {
              source = snap.info.source
              opened = true
              editor.restoreTab(snap.state)
            }
          }
          all.forEach { it.clear() }
          all.clear()
          all.addAll(restored)
          distinguishBackups()
          active = restored.firstOrNull { it.id == id } ?: restored.first()
          if (saved.any { it.info.video != null && it.state.videoUri == null })
            message = tr("Reopen unavailable videos to relink them.", "أعد فتح الفيديوهات غير المتاحة لربطها مجددًا.")
        } else withContext(storage) { files.save("",emptyList()) }
        ask = false
        message = if (restore) message else null
      } catch (e: Exception) {
        message = tr("Could not restore the session. Retry or discard it.", "تعذّرت استعادة الجلسة. أعد المحاولة أو تجاهلها.")
      } finally {
        loading = false
        all.filter { it.listener == null }.forEach(::observe)
      }
    }
  }

  override fun onCleared() {
    cleared = true
    all.forEach { it.clear() }
  }
}
