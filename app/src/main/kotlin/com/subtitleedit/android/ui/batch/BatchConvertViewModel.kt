package com.subtitleedit.android.ui.batch

import com.subtitleedit.android.ui.theme.tr

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subtitleedit.android.subtitle.AssStyleConfig
import com.subtitleedit.android.subtitle.BatchConvertOption
import com.subtitleedit.android.subtitle.BatchConvertParams
import com.subtitleedit.android.subtitle.BatchConvertTools
import com.subtitleedit.android.subtitle.BatchSortBy
import com.subtitleedit.android.subtitle.MkvSubtitleExtractor
import com.subtitleedit.android.subtitle.SubtitleFormat
import com.subtitleedit.android.subtitle.SubtitleParser
import com.subtitleedit.android.subtitle.SubtitleSerializer
import com.subtitleedit.android.subtitle.TextEncodingOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BatchItemStatus(private val english: String) {
  PENDING("Pending"),
  CONVERTING("Converting..."),
  DONE("Converted"),
  ERROR("Error");
  val label: String get() = com.subtitleedit.android.ui.theme.localized(english)
}

data class BatchInputItem(
  val uri: Uri,
  val parentTreeUri: Uri? = null,
  val fileName: String,
  val sizeBytes: Long,
  val detectedFormat: SubtitleFormat?,
  val isMkv: Boolean = false,
  val status: BatchItemStatus = BatchItemStatus.PENDING,
  val errorMessage: String? = null,
)

enum class BatchFileFilter(private val english: String, val format: SubtitleFormat?) {
  ALL("All files", null),
  SRT("SRT (.srt)", SubtitleFormat.SRT),
  VTT("WebVTT (.vtt)", SubtitleFormat.VTT),
  ASS("ASS (.ass)", SubtitleFormat.ASS);
  val label: String get() = com.subtitleedit.android.ui.theme.localized(english)
}

data class BatchConvertUiState(
  val files: List<BatchInputItem> = emptyList(),
  val includeSubFolders: Boolean = true,
  val filter: BatchFileFilter = BatchFileFilter.ALL,
  val saveInSourceFolder: Boolean = false,
  val outputFolderUri: Uri? = null,
  val outputFolderName: String = tr("Select output folder...","تحديد مجلد الإخراج…"),
  val overwriteFiles: Boolean = true,
  val targetFormat: SubtitleFormat = SubtitleFormat.ASS,
  val useStyleFromSource: Boolean = false,
  val assStyleConfig: AssStyleConfig = AssStyleConfig(),
  val encoding: TextEncodingOption = TextEncodingOption.UTF8_BOM,
  val selectedOptions: Set<BatchConvertOption> = setOf(BatchConvertOption.REMOVE_FORMATTING_TAGS),
  val replaceFind: String = "",
  val replaceWith: String = "",
  val shiftMsText: String = "0",
  val fromFpsText: String = "23.976",
  val toFpsText: String = "25.0",
  val speedPercentText: String = "100",
  val durationDeltaMsText: String = "0",
  val minDurationMsText: String = "1000",
  val maxDurationMsText: String = "7000",
  val deleteMatchingText: String = "",
  val sortBy: BatchSortBy = BatchSortBy.START_TIME,
  val assResXText: String = "1920",
  val assResYText: String = "1080",
  val isConverting: Boolean = false,
  val statusMessage: String? = null,
) {
  val filteredFiles: List<BatchInputItem>
    get() = if (filter.format == null) {
      files
    } else {
      files.filter { it.detectedFormat == filter.format }
    }
}

class BatchConvertViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(BatchConvertUiState())
  val uiState: StateFlow<BatchConvertUiState> = _uiState.asStateFlow()

  fun addFiles(context: Context, uris: List<Uri>) {
    val existingUris = _uiState.value.files.map { it.uri }.toSet()
    val newItems = uris.filterNot { it in existingUris }.map { uri ->
      val (name, size) = queryNameAndSize(context, uri)
      BatchInputItem(
        uri = uri,
        fileName = name,
        sizeBytes = size,
        detectedFormat = SubtitleFormat.fromFileName(name),
        isMkv = name.endsWith(".mkv", ignoreCase = true),
      )
    }
    _uiState.update {
      it.copy(
        files = it.files + newItems,
        statusMessage = if (newItems.isNotEmpty()) tr("Added ${newItems.size} file(s)","أُضيف ${newItems.size} ملف") else null,
      )
    }
  }

  fun scanFolder(context: Context, treeUri: Uri) {
    viewModelScope.launch {
      val includeSubs = _uiState.value.includeSubFolders
      val scanned = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val found = mutableListOf<BatchInputItem>()
        collectSubtitleFiles(root, treeUri, includeSubs, found)
        found
      }
      val existing = _uiState.value.files.map { it.uri }.toSet()
      val unique = scanned.filterNot { it.uri in existing }
      _uiState.update {
        it.copy(
          files = it.files + unique,
          outputFolderUri = it.outputFolderUri ?: treeUri,
          outputFolderName = if (it.outputFolderUri == null) {
            DocumentFile.fromTreeUri(context, treeUri)?.name ?: tr("Selected folder","المجلد المحدد")
          } else {
            it.outputFolderName
          },
          statusMessage = tr("Found ${unique.size} subtitle file(s)","عُثر على ${unique.size} ملف ترجمة"),
        )
      }
    }
  }

  private fun collectSubtitleFiles(
    dir: DocumentFile,
    parentTreeUri: Uri,
    recursive: Boolean,
    out: MutableList<BatchInputItem>,
  ) {
    for (child in dir.listFiles()) {
      if (child.isDirectory) {
        if (recursive) {
          collectSubtitleFiles(child, child.uri, true, out)
        }
      } else if (child.isFile) {
        val name = child.name ?: continue
        val fmt = SubtitleFormat.fromFileName(name)
        val isMkv = name.endsWith(".mkv", ignoreCase = true)
        if (fmt == null && !isMkv) continue
        out.add(
          BatchInputItem(
            uri = child.uri,
            parentTreeUri = parentTreeUri,
            fileName = name,
            sizeBytes = child.length(),
            detectedFormat = fmt,
            isMkv = isMkv,
          ),
        )
      }
    }
  }

  fun removeFile(uri: Uri) {
    _uiState.update { state -> state.copy(files = state.files.filterNot { it.uri == uri }) }
  }

  fun clearFiles() {
    _uiState.update { it.copy(files = emptyList()) }
  }

  fun setIncludeSubFolders(include: Boolean) {
    _uiState.update { it.copy(includeSubFolders = include) }
  }

  fun setFilter(filter: BatchFileFilter) {
    _uiState.update { it.copy(filter = filter) }
  }

  fun setSaveInSourceFolder(inSource: Boolean) {
    _uiState.update { it.copy(saveInSourceFolder = inSource) }
  }

  fun setOutputFolder(context: Context, treeUri: Uri) {
    val name = DocumentFile.fromTreeUri(context, treeUri)?.name ?: tr("Output folder","مجلد الإخراج")
    _uiState.update {
      it.copy(
        outputFolderUri = treeUri,
        outputFolderName = name,
        saveInSourceFolder = false,
      )
    }
  }

  fun setOverwriteFiles(overwrite: Boolean) {
    _uiState.update { it.copy(overwriteFiles = overwrite) }
  }

  fun setTargetFormat(format: SubtitleFormat) {
    _uiState.update { it.copy(targetFormat = format) }
  }

  fun setUseStyleFromSource(useSource: Boolean) {
    _uiState.update { it.copy(useStyleFromSource = useSource) }
  }

  fun setAssStyleConfig(config: AssStyleConfig) {
    _uiState.update { it.copy(assStyleConfig = config) }
  }

  fun setEncoding(encoding: TextEncodingOption) {
    _uiState.update { it.copy(encoding = encoding) }
  }

  fun toggleOption(option: BatchConvertOption) {
    _uiState.update { state ->
      val next = state.selectedOptions.toMutableSet()
      if (!next.add(option)) next.remove(option)
      state.copy(selectedOptions = next)
    }
  }

  fun setReplaceFind(value: String) {
    _uiState.update { it.copy(replaceFind = value) }
  }

  fun setReplaceWith(value: String) {
    _uiState.update { it.copy(replaceWith = value) }
  }

  fun setShiftMsText(value: String) {
    _uiState.update { it.copy(shiftMsText = value) }
  }

  fun setFromFpsText(value: String) {
    _uiState.update { it.copy(fromFpsText = value) }
  }

  fun setToFpsText(value: String) {
    _uiState.update { it.copy(toFpsText = value) }
  }

  fun setSpeedPercentText(value: String) {
    _uiState.update { it.copy(speedPercentText = value) }
  }

  fun setDurationDeltaMsText(value: String) {
    _uiState.update { it.copy(durationDeltaMsText = value) }
  }

  fun setMinDurationMsText(value: String) {
    _uiState.update { it.copy(minDurationMsText = value) }
  }

  fun setMaxDurationMsText(value: String) {
    _uiState.update { it.copy(maxDurationMsText = value) }
  }

  fun setDeleteMatchingText(value: String) {
    _uiState.update { it.copy(deleteMatchingText = value) }
  }

  fun setSortBy(sortBy: BatchSortBy) {
    _uiState.update { it.copy(sortBy = sortBy) }
  }

  fun setAssResXText(value: String) {
    _uiState.update { it.copy(assResXText = value) }
  }

  fun setAssResYText(value: String) {
    _uiState.update { it.copy(assResYText = value) }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun runBatchConvert(context: Context) {
    val snapshot = _uiState.value
    val targets = snapshot.filteredFiles
    if (targets.isEmpty()) {
      _uiState.update { it.copy(statusMessage = tr("Add or scan subtitle files first","أضف ملفات ترجمة أو افحص مجلدًا أولًا")) }
      return
    }
    if (!snapshot.saveInSourceFolder && snapshot.outputFolderUri == null) {
      _uiState.update { it.copy(statusMessage = tr("Select an output folder first","حدّد مجلد الإخراج أولًا")) }
      return
    }

    val params = BatchConvertParams(
      replaceRules = if (snapshot.replaceFind.isNotEmpty()) {
        listOf(snapshot.replaceFind to snapshot.replaceWith)
      } else {
        emptyList()
      },
      shiftMs = snapshot.shiftMsText.trim().toLongOrNull() ?: 0L,
      fromFps = snapshot.fromFpsText.trim().toDoubleOrNull() ?: 23.976,
      toFps = snapshot.toFpsText.trim().toDoubleOrNull() ?: 25.0,
      speedPercent = snapshot.speedPercentText.trim().toDoubleOrNull() ?: 100.0,
      durationDeltaMs = snapshot.durationDeltaMsText.trim().toLongOrNull() ?: 0L,
      minDurationMs = snapshot.minDurationMsText.trim().toLongOrNull() ?: 1000L,
      maxDurationMs = snapshot.maxDurationMsText.trim().toLongOrNull() ?: 7000L,
      deleteMatchingText = snapshot.deleteMatchingText,
      sortBy = snapshot.sortBy,
      assResX = snapshot.assResXText.trim().toIntOrNull() ?: 1920,
      assResY = snapshot.assResYText.trim().toIntOrNull() ?: 1080,
    )

    viewModelScope.launch {
      _uiState.update { it.copy(isConverting = true) }
      var successCount = 0

      for (item in targets) {
        updateItemStatus(item.uri, BatchItemStatus.CONVERTING, null)
        val result = withContext(Dispatchers.IO) {
          runCatching {
            val parsed = if (item.isMkv) {
              val tracks = context.contentResolver.openInputStream(item.uri)?.use { stream ->
                MkvSubtitleExtractor.extractTracks(stream, item.fileName)
              } ?: emptyList()
              tracks.firstOrNull()?.document ?: error(tr("No text subtitle track in MKV","لا يوجد مسار ترجمة نصّي في MKV"))
            } else {
              val content = context.contentResolver.openInputStream(item.uri)
                ?.use { com.subtitleedit.android.subtitle.SubtitleInput.read(it, item.fileName) }
                ?: error(tr("Unable to read file","تعذّرت قراءة الملف"))
              SubtitleParser.parse(content, item.fileName)
            }
            val transformed = BatchConvertTools.applyOptions(
              document = parsed,
              options = snapshot.selectedOptions,
              params = params,
            )
            val assStyleOverride = if (snapshot.targetFormat == SubtitleFormat.ASS &&
              (!snapshot.useStyleFromSource || transformed.assHeader == null)
            ) {
              snapshot.assStyleConfig
            } else {
              null
            }
            val serialized = SubtitleSerializer.serialize(
              document = transformed,
              targetFormat = snapshot.targetFormat,
              assStyleOverride = assStyleOverride,
            )
            val bytes = BatchConvertTools.encodeText(serialized, snapshot.encoding)

            val outName = item.fileName.substringBeforeLast('.') + "." + snapshot.targetFormat.extension
            val destDirUri = if (snapshot.saveInSourceFolder) {
              item.parentTreeUri ?: snapshot.outputFolderUri
            } else {
              snapshot.outputFolderUri
            } ?: error(tr("No writable folder for ${item.fileName}; pick an output folder","تعذرت كتابة ${item.fileName}. اختر مجلد الإخراج"))

            val destDir = DocumentFile.fromTreeUri(context, destDirUri)
              ?: error(tr("Cannot access destination folder","تعذّر الوصول إلى مجلد الوجهة"))

            val existing = destDir.findFile(outName)
            val targetDoc = if (existing != null) {
              if (!snapshot.overwriteFiles) {
                error(tr("File exists: $outName","الملف موجود: $outName"))
              }
              existing
            } else {
              destDir.createFile(snapshot.targetFormat.mimeType, outName)
                ?: error(tr("Could not create $outName","تعذر إنشاء $outName"))
            }

            context.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
              out.write(bytes)
            } ?: error(tr("Could not write $outName","تعذرت كتابة $outName"))
          }
        }

        if (result.isSuccess) {
          successCount++
          updateItemStatus(item.uri, BatchItemStatus.DONE, null)
        } else {
          updateItemStatus(item.uri, BatchItemStatus.ERROR, result.exceptionOrNull()?.message)
        }
      }

      _uiState.update {
        it.copy(
          isConverting = false,
          statusMessage = tr("Converted $successCount of ${targets.size} file(s)","تم تحويل $successCount من ${targets.size} ملف"),
        )
      }
    }
  }

  private fun updateItemStatus(uri: Uri, status: BatchItemStatus, error: String?) {
    _uiState.update { state ->
      state.copy(
        files = state.files.map {
          if (it.uri == uri) it.copy(status = status, errorMessage = error) else it
        },
      )
    }
  }

  private fun queryNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
    var name = "subtitle.srt"
    var size = 0L
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
      if (cursor.moveToFirst()) {
        if (nameIdx != -1) name = cursor.getString(nameIdx) ?: name
        if (sizeIdx != -1) size = cursor.getLong(sizeIdx)
      }
    }
    return name to size
  }
}
