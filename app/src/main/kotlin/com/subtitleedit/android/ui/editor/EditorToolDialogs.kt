package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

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
    title = { Text(tr("Visual Sync","مزامنة بصرية")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = tr("Match the first cue's start and last cue's end to linearly sync all subtitles.","حدّد بداية السطر الأول ونهاية السطر الأخير لمزامنة بقية الأسطر تلقائيًا."),
          style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
          value = startText,
          onValueChange = { startText = it },
          label = { Text(tr("First cue start (HH:MM:SS,mmm)","بداية السطر الأول (HH:MM:SS,mmm)")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (hasVideo) {
          OutlinedButton(
            onClick = { startText = TimeUtils.formatSrt(playbackPositionMs) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(tr("Set Start from Video (${TimeUtils.formatCompact(playbackPositionMs)})","بداية من الفيديو (${TimeUtils.formatCompact(playbackPositionMs)})"))
          }
        }
        OutlinedTextField(
          value = endText,
          onValueChange = { endText = it },
          label = { Text(tr("Last cue end (HH:MM:SS,mmm)","نهاية السطر الأخير (HH:MM:SS,mmm)")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (hasVideo) {
          OutlinedButton(
            onClick = { endText = TimeUtils.formatSrt(playbackPositionMs) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(tr("Set End from Video (${TimeUtils.formatCompact(playbackPositionMs)})","نهاية من الفيديو (${TimeUtils.formatCompact(playbackPositionMs)})"))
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
        Text(tr("Sync","مزامنة"))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel","إلغاء")) }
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
    title = { Text(tr("Settings","الإعدادات")) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = cpsText,
          onValueChange = { cpsText = it },
          label = { Text(tr("CPS warning threshold","حد التحذير لعدد الأحرف في الثانية")) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = autoSeek, onCheckedChange = { autoSeek = it })
          Text(tr("Seek video when tapping a cue","الانتقال في الفيديو عند لمس السطر"), style = MaterialTheme.typography.bodyMedium)
        }
        HorizontalDivider()
        Text(tr("Autosave (_autosave secondary file)","نسخة حفظ تلقائي إضافية"), style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = autosaveEnabled, onCheckedChange = { autosaveEnabled = it })
          Text(tr("Auto-save every change","حفظ كل تعديل تلقائيًا"), style = MaterialTheme.typography.bodyMedium)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = tr("Folder: $autosaveFolderName","المجلد: $autosaveFolderName"),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 6.dp),
          )
          OutlinedButton(onClick = { pickAutosaveFolderLauncher.launch(null) }) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(tr("Folder","مجلد"), style = MaterialTheme.typography.labelSmall)
          }
        }
        if (autosaves.isNotEmpty()) {
          Text(tr("Saved Autosaves (${autosaves.size})","النسخ المحفوظة (${autosaves.size})"), style = MaterialTheme.typography.labelMedium)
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
                Icon(Icons.Default.Restore, contentDescription = tr("Restore","استعادة"), modifier = Modifier.size(16.dp))
              }
              IconButton(
                onClick = {
                  AutosaveManager.deleteAutosave(entry)
                  autosaves = AutosaveManager.listAutosaves(context)
                },
                modifier = Modifier.size(28.dp),
              ) {
                Icon(Icons.Default.Delete, contentDescription = tr("Delete","حذف"), modifier = Modifier.size(16.dp))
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
          Text(tr("App Fonts (${appFonts.size})","خطوط التطبيق (${appFonts.size})"), style = MaterialTheme.typography.labelLarge)
          OutlinedButton(onClick = { importFontLauncher.launch(arrayOf("*/*")) }) {
            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(tr("Import","استيراد"), style = MaterialTheme.typography.labelSmall)
          }
        }
        if (appFonts.isEmpty()) {
          Text(
            text = tr("No custom fonts imported yet. Import .ttf/.otf/.ttc files into the app's fonts folder.","لم تُستورد خطوط بعد. يمكنك إضافة خطوط TTF أو OTF أو TTC."),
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
                Icon(Icons.Default.Delete, contentDescription = tr("Delete font","حذف الخط"), modifier = Modifier.size(16.dp))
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
        Text(tr("Save","حفظ"))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel","إلغاء")) }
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
        Text(tr("Apply to","نطاق التطبيق"), style = MaterialTheme.typography.labelLarge)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().clickable { scope = ToolApplyScope.ALL_LINES },
        ) {
          androidx.compose.material3.RadioButton(
            selected = scope == ToolApplyScope.ALL_LINES,
            onClick = { scope = ToolApplyScope.ALL_LINES },
          )
          Text(tr("All lines ($totalCueCount)","كل الأسطر ($totalCueCount)"), style = MaterialTheme.typography.bodyMedium)
        }
        if (selectedCount > 0) {
          val selLabel = if (selectedCount == 1 && selectedCueIndex != null) {
            tr("Selected line (#$selectedCueIndex)","السطر المحدد (#$selectedCueIndex)")
          } else {
            tr("Selected lines ($selectedCount)","الأسطر المحددة ($selectedCount)")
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
            Text(tr("From #$selectedCueIndex onward","من السطر #$selectedCueIndex حتى النهاية"), style = MaterialTheme.typography.bodyMedium)
          }
        }

        when (option) {
          BatchConvertOption.CHANGE_FRAME_RATE -> {
            HorizontalDivider()
            OutlinedTextField(value = fromFps, onValueChange = { fromFps = it }, label = { Text(tr("From FPS","معدل الإطارات الأصلي")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = toFps, onValueChange = { toFps = it }, label = { Text(tr("To FPS","معدل الإطارات المطلوب")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.OFFSET_TIMECODES -> {
            HorizontalDivider()
            OutlinedTextField(value = shiftMs, onValueChange = { shiftMs = it }, label = { Text(tr("Offset (ms, e.g. -500 or 1000)","الإزاحة بالمللي ثانية، مثل ‎-500 أو 1000")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.ADJUST_SPEED -> {
            HorizontalDivider()
            OutlinedTextField(value = speedPercent, onValueChange = { speedPercent = it }, label = { Text(tr("Speed % (100 = normal)","السرعة بالنسبة المئوية (100 عادية)")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.ADJUST_DURATIONS -> {
            HorizontalDivider()
            OutlinedTextField(value = durationDelta, onValueChange = { durationDelta = it }, label = { Text(tr("Adjust durations by (ms)","تعديل المدة بالمللي ثانية")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.APPLY_DURATION_LIMITS -> {
            HorizontalDivider()
            OutlinedTextField(value = minDur, onValueChange = { minDur = it }, label = { Text(tr("Min duration (ms)","أقصر مدة بالمللي ثانية")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = maxDur, onValueChange = { maxDur = it }, label = { Text(tr("Max duration (ms)","أطول مدة بالمللي ثانية")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.DELETE_LINES -> {
            HorizontalDivider()
            OutlinedTextField(value = deleteText, onValueChange = { deleteText = it }, label = { Text(tr("Delete lines containing (blank = empty)","حذف الأسطر المحتوية على النص أو تركه فارغًا لحذف الفارغة")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
          BatchConvertOption.CHANGE_ASS_RESOLUTION -> {
            HorizontalDivider()
            OutlinedTextField(value = resX, onValueChange = { resX = it }, label = { Text(tr("Width (PlayResX)","العرض (PlayResX)")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = resY, onValueChange = { resY = it }, label = { Text(tr("Height (PlayResY)","الارتفاع (PlayResY)")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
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
      ) { Text(tr("Apply","تطبيق")) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel","إلغاء")) }
    },
  )
}
