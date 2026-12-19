package com.subtitleedit.android.ui.batch

import com.subtitleedit.android.ui.theme.tr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.subtitleedit.android.subtitle.BatchConvertOption
import com.subtitleedit.android.subtitle.BatchSortBy
import com.subtitleedit.android.subtitle.SubtitleFormat
import com.subtitleedit.android.subtitle.TextEncodingOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchConvertScreen(
  onBack: () -> Unit,
  viewModel: BatchConvertViewModel = viewModel(),
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  var showAssStyleDialog by remember { mutableStateOf(false) }

  val pickFilesLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    if (uris.isNotEmpty()) {
      viewModel.addFiles(context, uris)
    }
  }

  val scanFolderLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
  ) { uri ->
    if (uri != null) {
      viewModel.scanFolder(context, uri)
    }
  }

  val pickOutputFolderLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree(),
  ) { uri ->
    if (uri != null) {
      viewModel.setOutputFolder(context, uri)
    }
  }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back","رجوع"))
          }
        },
        title = { Text(tr("Batch Convert","تحويل جماعي")) },
        actions = {
          if (state.files.isNotEmpty()) {
            IconButton(onClick = { viewModel.clearFiles() }) {
              Icon(Icons.Default.DeleteSweep, contentDescription = tr("Clear files","مسح القائمة"))
            }
          }
        },
      )
    },
    bottomBar = {
      Surface(tonalElevation = 4.dp, shadowElevation = 6.dp) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val doneCount = state.filteredFiles.count { it.status == BatchItemStatus.DONE }
          Text(
            text = tr("${state.filteredFiles.size} file(s) • $doneCount converted","${state.filteredFiles.size} ملف • حُوّل $doneCount"),
            style = MaterialTheme.typography.bodyMedium,
          )
          Button(
            onClick = { viewModel.runBatchConvert(context) },
            enabled = !state.isConverting && state.filteredFiles.isNotEmpty(),
          ) {
            if (state.isConverting) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(Modifier.width(8.dp))
              Text(tr("Converting...","جارٍ التحويل…"))
            } else {
              Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(tr("Convert","تحويل"))
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Input section
      SectionCard(title = tr("Input","الإدخال")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = { pickFilesLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("Add Files","إضافة ملفات"))
          }
          OutlinedButton(
            onClick = { scanFolderLauncher.launch(null) },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr("Scan Folder","فحص مجلد"))
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = state.includeSubFolders,
              onCheckedChange = { viewModel.setIncludeSubFolders(it) },
            )
            Text(tr("Include sub folders","تضمين المجلدات الفرعية"), style = MaterialTheme.typography.bodySmall)
          }
          DropdownSelector(
            label = tr("Filter: ${state.filter.label}","تصفية: ${state.filter.label}"),
            options = BatchFileFilter.entries.map { it.label to it },
            onSelect = { viewModel.setFilter(it) },
          )
        }

        if (state.filteredFiles.isEmpty()) {
          Text(
            text = tr("No subtitle files queued. Tap Add Files or Scan Folder.","أضف ملفات الترجمة أو اختر مجلدًا لفحصه."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            state.filteredFiles.forEach { item ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = buildString {
                      append(item.detectedFormat?.extension?.uppercase() ?: tr("UNKNOWN","غير معروف"))
                      append(" • ${formatSize(item.sizeBytes)}")
                      append(" • ${item.status.label}")
                      if (item.errorMessage != null) append(tr(" (${item.errorMessage})","الصيغة: ${item.errorMessage}"))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.status == BatchItemStatus.ERROR) {
                      MaterialTheme.colorScheme.error
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  )
                }
                IconButton(
                  onClick = { viewModel.removeFile(item.uri) },
                  modifier = Modifier.size(32.dp),
                ) {
                  Icon(Icons.Default.Close, contentDescription = tr("Remove","إزالة"), modifier = Modifier.size(16.dp))
                }
              }
              HorizontalDivider()
            }
          }
        }
      }

      // Output section
      SectionCard(title = tr("Output","الإخراج")) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.setSaveInSourceFolder(true) },
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(
            selected = state.saveInSourceFolder,
            onClick = { viewModel.setSaveInSourceFolder(true) },
          )
          Text(tr("Save in source folder (when scanned)","الحفظ في مجلد المصدر بعد الفحص"), style = MaterialTheme.typography.bodyMedium)
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.setSaveInSourceFolder(false) },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            RadioButton(
              selected = !state.saveInSourceFolder,
              onClick = { viewModel.setSaveInSourceFolder(false) },
            )
            Text(
              text = state.outputFolderName,
              style = MaterialTheme.typography.bodyMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(onClick = { pickOutputFolderLauncher.launch(null) }) {
            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(tr("Browse","تصفّح"))
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(
            checked = state.overwriteFiles,
            onCheckedChange = { viewModel.setOverwriteFiles(it) },
          )
          Text(tr("Overwrite existing files","استبدال الملفات الموجودة"), style = MaterialTheme.typography.bodyMedium)
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(modifier = Modifier.weight(1f)) {
            DropdownSelector(
              label = tr("Format: ${state.targetFormat.displayName}","الترميز: ${state.targetFormat.displayName}"),
              options = SubtitleFormat.entries.map { it.displayName to it },
              onSelect = { viewModel.setTargetFormat(it) },
            )
          }
          Box(modifier = Modifier.weight(1f)) {
            DropdownSelector(
              label = tr("Encoding: ${state.encoding.label}","ترتيب حسب: ${state.encoding.label}"),
              options = TextEncodingOption.entries.map { it.label to it },
              onSelect = { viewModel.setEncoding(it) },
            )
          }
        }

        if (state.targetFormat == SubtitleFormat.ASS) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = state.useStyleFromSource,
                onCheckedChange = { viewModel.setUseStyleFromSource(it) },
              )
              Text(tr("Use style from source","استخدام نمط المصدر"), style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(
              onClick = { showAssStyleDialog = true },
              enabled = !state.useStyleFromSource,
            ) {
              Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(tr("Style...","النمط…"))
            }
          }
        }
      }

      // Convert options section
      SectionCard(
        title = tr("Convert options","خيارات التحويل"),
        badgeCount = state.selectedOptions.size,
      ) {
        BatchConvertOption.entries.forEach { option ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { viewModel.toggleOption(option) },
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = option in state.selectedOptions,
              onCheckedChange = { viewModel.toggleOption(option) },
            )
            Text(option.label, style = MaterialTheme.typography.bodyMedium)
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(tr("Optional Batch Replace & Time Shift","استبدال جماعي وإزاحة التوقيت"), style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = state.replaceFind,
            onValueChange = { viewModel.setReplaceFind(it) },
            label = { Text(tr("Find","بحث")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = state.replaceWith,
            onValueChange = { viewModel.setReplaceWith(it) },
            label = { Text(tr("Replace","استبدال")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = state.shiftMsText,
          onValueChange = { viewModel.setShiftMsText(it) },
          label = { Text(tr("Offset time codes (ms, e.g. -500 or 1000)","الإزاحة بالمللي ثانية، مثل ‎-500 أو 1000")) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )

        if (BatchConvertOption.CHANGE_FRAME_RATE in state.selectedOptions) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = state.fromFpsText,
              onValueChange = { viewModel.setFromFpsText(it) },
              label = { Text(tr("From FPS","معدل الإطارات الأصلي")) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = state.toFpsText,
              onValueChange = { viewModel.setToFpsText(it) },
              label = { Text(tr("To FPS","معدل الإطارات المطلوب")) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (BatchConvertOption.ADJUST_SPEED in state.selectedOptions) {
          OutlinedTextField(
            value = state.speedPercentText,
            onValueChange = { viewModel.setSpeedPercentText(it) },
            label = { Text(tr("Speed % (e.g. 100 = normal, 104.27 = 24->25fps)","السرعة بالنسبة المئوية (100 هي السرعة العادية)")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
          )
        }

        if (BatchConvertOption.ADJUST_DURATIONS in state.selectedOptions) {
          OutlinedTextField(
            value = state.durationDeltaMsText,
            onValueChange = { viewModel.setDurationDeltaMsText(it) },
            label = { Text(tr("Adjust durations by (ms)","تعديل المدة بالمللي ثانية")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )
        }

        if (BatchConvertOption.APPLY_DURATION_LIMITS in state.selectedOptions) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = state.minDurationMsText,
              onValueChange = { viewModel.setMinDurationMsText(it) },
              label = { Text(tr("Min duration (ms)","أقصر مدة بالمللي ثانية")) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = state.maxDurationMsText,
              onValueChange = { viewModel.setMaxDurationMsText(it) },
              label = { Text(tr("Max duration (ms)","أطول مدة بالمللي ثانية")) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (BatchConvertOption.DELETE_LINES in state.selectedOptions) {
          OutlinedTextField(
            value = state.deleteMatchingText,
            onValueChange = { viewModel.setDeleteMatchingText(it) },
            label = { Text(tr("Delete lines containing (leave blank for empty lines)","احذف الأسطر المحتوية على النص، أو اتركه فارغًا لحذف الأسطر الفارغة")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        if (BatchConvertOption.CHANGE_ASS_RESOLUTION in state.selectedOptions) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = state.assResXText,
              onValueChange = { viewModel.setAssResXText(it) },
              label = { Text(tr("ASS Width","عرض ASS")) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = state.assResYText,
              onValueChange = { viewModel.setAssResYText(it) },
              label = { Text(tr("ASS Height","ارتفاع ASS")) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (BatchConvertOption.SORT_BY in state.selectedOptions) {
          DropdownSelector(
            label = tr("Sort by: ${state.sortBy.label}","${state.sortBy.label} بايت"),
            options = BatchSortBy.entries.map { it.label to it },
            onSelect = { viewModel.setSortBy(it) },
          )
        }
      }
    }
  }

  if (showAssStyleDialog) {
    AssStyleDialog(
      initialConfig = state.assStyleConfig,
      onDismiss = { showAssStyleDialog = false },
      onConfirm = { updated ->
        viewModel.setAssStyleConfig(updated)
        showAssStyleDialog = false
      },
    )
  }
}

@Composable
private fun SectionCard(
  title: String,
  badgeCount: Int? = null,
  content: @Composable () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (badgeCount != null) {
          Badge { Text(badgeCount.toString()) }
        }
      }
      content()
    }
  }
}

@Composable
private fun <T> DropdownSelector(
  label: String,
  options: List<Pair<String, T>>,
  onSelect: (T) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    OutlinedButton(onClick = { expanded = true }) {
      Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      options.forEach { (text, value) ->
        DropdownMenuItem(
          text = { Text(text) },
          onClick = {
            expanded = false
            onSelect(value)
          },
        )
      }
    }
  }
}

private fun formatSize(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  return if (kb < 1024.0) String.format(tr("%.1f KB","%.1f كيلوبايت"), kb) else String.format(tr("%.1f MB","%.1f ميجابايت"), kb / 1024.0)
}
