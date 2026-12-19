package com.subtitleedit.android.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.AppReleaseInfo
import com.subtitleedit.android.subtitle.AutosaveEntry
import com.subtitleedit.android.subtitle.AutosaveManager
import com.subtitleedit.android.subtitle.BatchConvertOption
import com.subtitleedit.android.subtitle.BatchConvertParams
import com.subtitleedit.android.subtitle.BatchSortBy
import com.subtitleedit.android.subtitle.FontManager
import com.subtitleedit.android.subtitle.TimeUtils
import com.subtitleedit.android.subtitle.UpdateChecker
import com.subtitleedit.android.subtitle.UpdateSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VisualSyncDialog(
  initialFirstStartMs: Long,
  initialLastEndMs: Long,
  playbackPositionMs: Long,
  hasVideo: Boolean,
  onDismiss: () -> Unit,
  onApply: (firstStartMs: Long, lastEndMs: Long) -> Unit,
) {
  var startText by remember { mutableStateOf(TimeUtils.formatSrt(initialFirstStartMs)) }
  var endText by remember { mutableStateOf(TimeUtils.formatSrt(initialLastEndMs)) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Visual Sync") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Match the first cue's start and last cue's end to linearly sync all subtitles.",
          style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
          value = startText,
          onValueChange = { startText = it },
          label = { Text("First cue start (HH:MM:SS,mmm)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (hasVideo) {
          OutlinedButton(
            onClick = { startText = TimeUtils.formatSrt(playbackPositionMs) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Set Start from Video (${TimeUtils.formatCompact(playbackPositionMs)})")
          }
        }
        OutlinedTextField(
          value = endText,
          onValueChange = { endText = it },
          label = { Text("Last cue end (HH:MM:SS,mmm)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (hasVideo) {
          OutlinedButton(
            onClick = { endText = TimeUtils.formatSrt(playbackPositionMs) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Set End from Video (${TimeUtils.formatCompact(playbackPositionMs)})")
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val s = TimeUtils.parseTimestamp(startText)
          val e = TimeUtils.parseTimestamp(endText)
          if (s != null && e != null && e > s) {
            onApply(s, e)
            onDismiss()
          }
        },
      ) {
        Text("Sync")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun EditorSettingsDialog(
  initialCpsThreshold: Int,
  initialAutoSeek: Boolean,
  initialAutosaveEnabled: Boolean,
  autosaveFolderName: String,
  onDismiss: () -> Unit,
  onSave: (cpsThreshold: Int, autoSeek: Boolean, autosaveEnabled: Boolean) -> Unit,
  onPickAutosaveFolder: (android.net.Uri) -> Unit,
  onRestoreAutosave: (AutosaveEntry) -> Unit,
) {
  var cpsText by remember { mutableStateOf(initialCpsThreshold.toString()) }
  var autoSeek by remember { mutableStateOf(initialAutoSeek) }
  var autosaveEnabled by remember { mutableStateOf(initialAutosaveEnabled) }
  val context = LocalContext.current
  var appFonts by remember { mutableStateOf(FontManager.listAppFonts(context)) }
  var autosaves by remember { mutableStateOf(AutosaveManager.listAutosaves(context)) }
  val importFontLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    if (uris.isNotEmpty()) {
      uris.forEach { FontManager.importFont(context, it) }
      appFonts = FontManager.listAppFonts(context)
    }
  }
  val pickAutosaveFolderLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
  ) { uri ->
    if (uri != null) {
      onPickAutosaveFolder(uri)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Settings") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = cpsText,
          onValueChange = { cpsText = it },
          label = { Text("CPS warning threshold") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = autoSeek, onCheckedChange = { autoSeek = it })
          Text("Seek video when tapping a cue", style = MaterialTheme.typography.bodyMedium)
        }
        HorizontalDivider()
        Text("Autosave (_autosave secondary file)", style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = autosaveEnabled, onCheckedChange = { autosaveEnabled = it })
          Text("Auto-save every change", style = MaterialTheme.typography.bodyMedium)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Folder: $autosaveFolderName",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 6.dp),
          )
          OutlinedButton(onClick = { pickAutosaveFolderLauncher.launch(null) }) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Folder", style = MaterialTheme.typography.labelSmall)
          }
        }
        if (autosaves.isNotEmpty()) {
          Text("Saved Autosaves (${autosaves.size})", style = MaterialTheme.typography.labelMedium)
          autosaves.take(4).forEach { entry ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = entry.fileName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = {
                  onRestoreAutosave(entry)
                  onDismiss()
                },
                modifier = Modifier.size(28.dp),
              ) {
                Icon(Icons.Default.Restore, contentDescription = "Restore", modifier = Modifier.size(16.dp))
              }
              IconButton(
                onClick = {
                  AutosaveManager.deleteAutosave(entry)
                  autosaves = AutosaveManager.listAutosaves(context)
                },
                modifier = Modifier.size(28.dp),
              ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
              }
            }
          }
        }
        HorizontalDivider()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("App Fonts (${appFonts.size})", style = MaterialTheme.typography.labelLarge)
          OutlinedButton(onClick = { importFontLauncher.launch(arrayOf("*/*")) }) {
            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Import", style = MaterialTheme.typography.labelSmall)
          }
        }
        if (appFonts.isEmpty()) {
          Text(
            text = "No custom fonts imported yet. Import .ttf/.otf/.ttc files into the app's fonts folder.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          appFonts.take(5).forEach { font ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(font.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              IconButton(
                onClick = {
                  FontManager.deleteFont(context, font.name)
                  appFonts = FontManager.listAppFonts(context)
                },
                modifier = Modifier.size(28.dp),
              ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete font", modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val cps = cpsText.trim().toIntOrNull() ?: initialCpsThreshold
          onSave(cps, autoSeek, autosaveEnabled)
          onDismiss()
        },
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

private data class ChangelogEntry(
  val version: String,
  val changes: List<String>,
)

private val APP_CHANGELOG = listOf(
  ChangelogEntry("v0.16", listOf("Added LazySano/SEA-editor fork to updater + ability to choose which release to install")),
  ChangelogEntry("v0.15", listOf("Added in-app Check for Updates & Download Latest APK via GitHub Releases")),
  ChangelogEntry("v0.14", listOf(
    "Renamed app to Subtitle Editor for Android",
    "Added Play Line (start-to-end auto-stop), frame step (-1f/+1f), playback speed (25%-200%), and quick ASS tag buttons",
  )),
  ChangelogEntry("v0.13", listOf("Long-press multi-select on cues + All / Selected / From #N scope for Tools")),
  ChangelogEntry("v0.12", listOf("Added Tools ▾ dropdown in editor with all Batch Convert operations")),
  ChangelogEntry("v0.11", listOf("MKV audio track management + Select/Deselect All for Audio & Subs")),
  ChangelogEntry("v0.10", listOf("MKV subtitle track manager (keep/remove, reorder, Default/Forced, Lang/Name)")),
  ChangelogEntry("v0.9", listOf("Added About section with app version + Unsaved Changes confirmation")),
  ChangelogEntry("v0.8", listOf("Autosave _autosave backup files to Documents/SubtitleEdit/")),
  ChangelogEntry("v0.6", listOf("Fixed .txt extension appended when saving .ass/.srt/.vtt")),
  ChangelogEntry("v0.5", listOf("Defaulted new and sample files to .ass format")),
  ChangelogEntry("v0.4", listOf("Added HSV/RGB/Hex advanced color picker in ASS Styles")),
  ChangelogEntry("v0.3", listOf("Fixed Android ICU regex crash on save/export")),
  ChangelogEntry("v0.2", listOf("Fixed Storage Access Framework save crash")),
  ChangelogEntry("v0.1", listOf("Initial versioned release (SRT/VTT/ASS, Aegisub Styles, MKV extract/mux, RTL, app fonts)")),
)

@Composable
fun AboutDialog(
  versionName: String,
  versionCode: Long,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var selectedSource by remember { mutableStateOf(UpdateSource.OFFICIAL) }
  var isChecking by remember { mutableStateOf(false) }
  var isDownloading by remember { mutableStateOf(false) }
  var downloadingTag by remember { mutableStateOf<String?>(null) }
  var downloadProgress by remember { mutableStateOf(0f) }
  var releases by remember { mutableStateOf<List<AppReleaseInfo>>(emptyList()) }
  var hasChecked by remember { mutableStateOf(false) }
  var updateError by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = { if (!isDownloading) onDismiss() },
    title = { Text("About Subtitle Editor for Android") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Subtitle Editor for Android",
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = "Version $versionName (build $versionCode) • Alpha",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "This app is in alpha and may contain bugs. Keep backups of important files.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )

        HorizontalDivider()
        Text("Update Source", style = MaterialTheme.typography.labelLarge)
        UpdateSource.entries.forEach { source ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .clickable(enabled = !isChecking && !isDownloading) {
                selectedSource = source
                releases = emptyList()
                hasChecked = false
                updateError = null
              },
          ) {
            androidx.compose.material3.RadioButton(
              selected = selectedSource == source,
              onClick = {
                selectedSource = source
                releases = emptyList()
                hasChecked = false
                updateError = null
              },
              enabled = !isChecking && !isDownloading,
            )
            Column {
              Text(source.label, style = MaterialTheme.typography.bodyMedium)
              Text(
                text = source.repoSlug,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        OutlinedButton(
          onClick = {
            scope.launch {
              isChecking = true
              hasChecked = false
              updateError = null
              val res = withContext(Dispatchers.IO) {
                runCatching { UpdateChecker.fetchReleases(versionName, selectedSource.repoSlug) }
              }
              isChecking = false
              hasChecked = true
              res.onSuccess { releases = it }
                .onFailure { updateError = it.message ?: "Update check failed" }
            }
          },
          enabled = !isChecking && !isDownloading,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(if (isChecking) "Checking GitHub..." else "Check for Updates")
        }

        if (hasChecked && releases.isEmpty() && updateError == null) {
          Text(
            text = "No releases found on ${selectedSource.repoSlug}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        releases.forEach { info ->
          androidx.compose.material3.Card(
            colors = androidx.compose.material3.CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = buildString {
                    append(info.tagName)
                    if (info.isNewer) append(" • Newer")
                    if (info.isPreRelease) append(" • Pre-release")
                  },
                  style = MaterialTheme.typography.labelLarge,
                  color = if (info.isNewer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
              }
              if (info.releaseNotes.isNotBlank()) {
                Text(
                  text = info.releaseNotes.take(180),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (info.apkDownloadUrl != null) {
                androidx.compose.material3.Button(
                  onClick = {
                    scope.launch {
                      isDownloading = true
                      downloadingTag = info.tagName
                      downloadProgress = 0f
                      updateError = null
                      val dlRes = withContext(Dispatchers.IO) {
                        runCatching {
                          UpdateChecker.downloadApk(
                            context = context,
                            downloadUrl = info.apkDownloadUrl,
                            fileName = info.apkName ?: "SubtitleEditor-${info.versionName}.apk",
                            onProgress = { downloadProgress = it },
                          )
                        }
                      }
                      isDownloading = false
                      downloadingTag = null
                      dlRes.onSuccess { apkFile ->
                        UpdateChecker.launchApkInstaller(context, apkFile)
                      }.onFailure {
                        updateError = it.message ?: "Download failed"
                      }
                    }
                  },
                  enabled = !isDownloading,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    if (isDownloading && downloadingTag == info.tagName) {
                      "Downloading ${(downloadProgress * 100).toInt()}%..."
                    } else {
                      "Download & Install ${info.tagName}"
                    },
                  )
                }
              } else {
                Text(
                  text = "No APK attached to this release",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (updateError != null) {
          Text(
            text = updateError!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        HorizontalDivider()
        Text("Changelog", style = MaterialTheme.typography.labelLarge)
        APP_CHANGELOG.forEach { entry ->
          Text(
            text = entry.version,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          entry.changes.forEach { item ->
            Text(
              text = "• $item",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("OK") }
    },
  )
}

@Composable
fun ApplyBatchOptionParamDialog(
  option: BatchConvertOption,
  totalCueCount: Int,
  selectedCount: Int,
  selectedCueIndex: Int?,
  onDismiss: () -> Unit,
  onApply: (BatchConvertParams, ToolApplyScope) -> Unit,
) {
  var scope by remember {
    mutableStateOf(if (selectedCount > 1) ToolApplyScope.SELECTED_LINES else ToolApplyScope.ALL_LINES)
  }
  var fromFps by remember { mutableStateOf("23.976") }
  var toFps by remember { mutableStateOf("25.0") }
  var shiftMs by remember { mutableStateOf("500") }
  var speedPercent by remember { mutableStateOf("100") }
  var durationDelta by remember { mutableStateOf("500") }
  var minDur by remember { mutableStateOf("1000") }
  var maxDur by remember { mutableStateOf("7000") }
  var deleteText by remember { mutableStateOf("") }
  var resX by remember { mutableStateOf("1920") }
  var resY by remember { mutableStateOf("1080") }
  var sortBy by remember { mutableStateOf(BatchSortBy.START_TIME) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(option.label) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("Apply to", style = MaterialTheme.typography.labelLarge)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().clickable { scope = ToolApplyScope.ALL_LINES },
        ) {
          androidx.compose.material3.RadioButton(
            selected = scope == ToolApplyScope.ALL_LINES,
            onClick = { scope = ToolApplyScope.ALL_LINES },
          )
          Text("All lines ($totalCueCount)", style = MaterialTheme.typography.bodyMedium)
        }
        if (selectedCount > 0) {
          val selLabel = if (selectedCount == 1 && selectedCueIndex != null) {
            "Selected line (#$selectedCueIndex)"
          } else {
            "Selected lines ($selectedCount)"
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { scope = ToolApplyScope.SELECTED_LINES },
          ) {
            androidx.compose.material3.RadioButton(
              selected = scope == ToolApplyScope.SELECTED_LINES,
              onClick = { scope = ToolApplyScope.SELECTED_LINES },
            )
            Text(selLabel, style = MaterialTheme.typography.bodyMedium)
          }
        }
        if (selectedCueIndex != null) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { scope = ToolApplyScope.FROM_SELECTED_ONWARD },
          ) {
            androidx.compose.material3.RadioButton(
              selected = scope == ToolApplyScope.FROM_SELECTED_ONWARD,
              onClick = { scope = ToolApplyScope.FROM_SELECTED_ONWARD },
            )
            Text("From #$selectedCueIndex onward", style = MaterialTheme.typography.bodyMedium)
          }
        }

        when (option) {
          BatchConvertOption.CHANGE_FRAME_RATE -> {
            HorizontalDivider()
            OutlinedTextField(value = fromFps, onValueChange = { fromFps = it }, label = { Text("From FPS") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = toFps, onValueChange = { toFps = it }, label = { Text("To FPS") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.OFFSET_TIMECODES -> {
            HorizontalDivider()
            OutlinedTextField(value = shiftMs, onValueChange = { shiftMs = it }, label = { Text("Offset (ms, e.g. -500 or 1000)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.ADJUST_SPEED -> {
            HorizontalDivider()
            OutlinedTextField(value = speedPercent, onValueChange = { speedPercent = it }, label = { Text("Speed % (100 = normal)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.ADJUST_DURATIONS -> {
            HorizontalDivider()
            OutlinedTextField(value = durationDelta, onValueChange = { durationDelta = it }, label = { Text("Adjust durations by (ms)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.APPLY_DURATION_LIMITS -> {
            HorizontalDivider()
            OutlinedTextField(value = minDur, onValueChange = { minDur = it }, label = { Text("Min duration (ms)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = maxDur, onValueChange = { maxDur = it }, label = { Text("Max duration (ms)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.DELETE_LINES -> {
            HorizontalDivider()
            OutlinedTextField(value = deleteText, onValueChange = { deleteText = it }, label = { Text("Delete lines containing (blank = empty)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.CHANGE_ASS_RESOLUTION -> {
            HorizontalDivider()
            OutlinedTextField(value = resX, onValueChange = { resX = it }, label = { Text("Width (PlayResX)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = resY, onValueChange = { resY = it }, label = { Text("Height (PlayResY)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.SORT_BY -> {
            HorizontalDivider()
            BatchSortBy.entries.forEach { sb ->
              Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.RadioButton(selected = sortBy == sb, onClick = { sortBy = sb })
                Text(sb.label)
              }
            }
          }
          else -> Unit
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onApply(
            BatchConvertParams(
              shiftMs = shiftMs.trim().toLongOrNull() ?: 0L,
              fromFps = fromFps.trim().toDoubleOrNull() ?: 23.976,
              toFps = toFps.trim().toDoubleOrNull() ?: 25.0,
              speedPercent = speedPercent.trim().toDoubleOrNull() ?: 100.0,
              durationDeltaMs = durationDelta.trim().toLongOrNull() ?: 0L,
              minDurationMs = minDur.trim().toLongOrNull() ?: 1000L,
              maxDurationMs = maxDur.trim().toLongOrNull() ?: 7000L,
              deleteMatchingText = deleteText,
              sortBy = sortBy,
              assResX = resX.trim().toIntOrNull() ?: 1920,
              assResY = resY.trim().toIntOrNull() ?: 1080,
            ),
            scope,
          )
          onDismiss()
        },
      ) { Text("Apply") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
