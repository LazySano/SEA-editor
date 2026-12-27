package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.FontManager
import com.subtitleedit.android.subtitle.MkvMuxer
import com.subtitleedit.android.subtitle.MkvTrackPlan
import com.subtitleedit.android.subtitle.SubtitleDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MkvMuxDialog(
  currentDocument: SubtitleDocument,
  initialVideoUri: Uri?,
  onDismiss: () -> Unit,
  collected:Set<String>?=null,
  onMuxFinished: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var sourceMkvUri by remember { mutableStateOf(initialVideoUri) }
  var sourceMkvName by remember {
    mutableStateOf(initialVideoUri?.let { queryName(context, it) } ?: tr("No MKV video selected","لم تحدّد فيديو MKV"))
  }
  var trackPlans by remember { mutableStateOf<List<MkvTrackPlan>>(emptyList()) }
  var isScanning by remember { mutableStateOf(false) }

  val appFonts = remember { FontManager.listAppFonts(context) }
  var selectedFontNames by remember { mutableStateOf(collected ?: appFonts.map { it.name }.toSet()) }
  var isMuxing by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(sourceMkvUri) {
    val uri = sourceMkvUri
    if (uri == null) {
      trackPlans = listOf(
        MkvTrackPlan(
          newSubtitleDoc = currentDocument,
          language = "ara",
          name = currentDocument.fileName.substringBeforeLast('.'),
          isDefault = true,
          isForced = false,
          keep = true,
        ),
      )
      return@LaunchedEffect
    }

    isScanning = true
    errorText = null
    val scanned = withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          MkvMuxer.inspectTracks(stream)
        } ?: emptyList()
      }
    }
    isScanning = false
    val existing = scanned.getOrNull().orEmpty()
    val hasExistingDefaultSub = existing.any { it.isSubtitle && it.isDefault }
    trackPlans = existing.map { tr ->
      MkvTrackPlan(
        existingTrack = tr,
        language = tr.language,
        name = tr.name,
        isDefault = tr.isDefault,
        isForced = tr.isForced,
        keep = true,
      )
    } + MkvTrackPlan(
      newSubtitleDoc = currentDocument,
      language = "ara",
      name = currentDocument.fileName.substringBeforeLast('.'),
      isDefault = !hasExistingDefaultSub,
      isForced = false,
      keep = true,
    )
  }

  val pickMkvLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      sourceMkvUri = uri
      sourceMkvName = queryName(context, uri) ?: "input.mkv"
      errorText = null
    }
  }

  val saveMkvLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
  ) { outUri ->
    val inUri = sourceMkvUri
    if (outUri != null && inUri != null) {
      scope.launch {
        isMuxing = true
        errorText = null
        val fontsToAttach = appFonts.filter { it.name in selectedFontNames }.map { it.file }
        val result = withContext(Dispatchers.IO) {
          runCatching {
            context.contentResolver.openInputStream(inUri)?.use { inStream ->
              context.contentResolver.openOutputStream(outUri)?.use { outStream ->
                MkvMuxer.muxWithPlans(
                  inputMkv = inStream,
                  outputStream = outStream,
                  trackPlans = trackPlans,
                  fontFiles = fontsToAttach,
                )
              } ?: error(tr("Cannot open output file","تعذّر فتح ملف الإخراج"))
            } ?: error(tr("Cannot open input MKV","تعذّر فتح ملف MKV"))
          }
        }
        isMuxing = false
        if (result.isSuccess) {
          val outName = queryName(context, outUri) ?: "muxed.mkv"
          val keptSubs = trackPlans.count { it.keep && it.isSubtitle }
          onMuxFinished(tr("Muxed $outName ($keptSubs sub track(s), ${fontsToAttach.size} font(s))","تم دمج $outName (الترجمات: $keptSubs، الخطوط: ${fontsToAttach.size})"))
          onDismiss()
        } else {
          errorText = result.exceptionOrNull()?.message ?: tr("Muxing failed","تعذّر الدمج")
        }
      }
    }
  }

  fun updatePlan(index: Int, transform: (MkvTrackPlan) -> MkvTrackPlan) {
    trackPlans = trackPlans.mapIndexed { i, plan -> if (i == index) transform(plan) else plan }
  }

  fun setDefaultTrack(index: Int, forAudio: Boolean) {
    trackPlans = trackPlans.mapIndexed { i, plan ->
      val sameGroup = if (forAudio) plan.isAudio else plan.isSubtitle
      if (!sameGroup) plan
      else plan.copy(isDefault = (i == index))
    }
  }

  fun setAllAudioKeep(keep: Boolean) {
    trackPlans = trackPlans.map { if (it.isAudio) it.copy(keep = keep) else it }
  }

  fun setAllSubtitlesKeep(keep: Boolean) {
    trackPlans = trackPlans.map { if (it.isSubtitle) it.copy(keep = keep) else it }
  }

  fun movePlan(index: Int, delta: Int) {
    val target = index + delta
    if (target !in trackPlans.indices) return
    val mutable = trackPlans.toMutableList()
    val item = mutable.removeAt(index)
    mutable.add(target, item)
    trackPlans = mutable
  }

  AlertDialog(
    onDismissRequest = { if (!isMuxing) onDismiss() },
    title = { Text(tr("Mux MKV (Tracks + Subs + Fonts)","دمج مسارات MKV والترجمة والخطوط")) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { pickMkvLauncher.launch(arrayOf("*/*")) },
          enabled = !isMuxing,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(sourceMkvName, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        if (isScanning) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(tr("Scanning MKV tracks...","جارٍ فحص مسارات MKV…"), style = MaterialTheme.typography.bodySmall)
          }
        } else {
          val audioTotal = trackPlans.count { it.isAudio }
          val audioKept = trackPlans.count { it.isAudio && it.keep }
          val subTotal = trackPlans.count { it.isSubtitle }
          val subKept = trackPlans.count { it.isSubtitle && it.keep }

          Text(tr("Tracks (${trackPlans.count { it.keep }}/${trackPlans.size} kept)","المسارات المحددة (${trackPlans.count { it.keep }}/${trackPlans.size})"), style = MaterialTheme.typography.labelLarge)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (audioTotal > 0) {
              val allAudioSelected = audioKept == audioTotal
              OutlinedButton(
                onClick = { setAllAudioKeep(!allAudioSelected) },
                enabled = !isMuxing,
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = if (allAudioSelected) tr("Deselect Audio ($audioKept/$audioTotal)","إلغاء تحديد الصوت ($audioKept/$audioTotal)") else tr("Select Audio ($audioKept/$audioTotal)","تحديد الصوت ($audioKept/$audioTotal)"),
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (subTotal > 0) {
              val allSubsSelected = subKept == subTotal
              OutlinedButton(
                onClick = { setAllSubtitlesKeep(!allSubsSelected) },
                enabled = !isMuxing,
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = if (allSubsSelected) tr("Deselect Subs ($subKept/$subTotal)","إلغاء تحديد الترجمة ($subKept/$subTotal)") else tr("Select Subs ($subKept/$subTotal)","تحديد الترجمة ($subKept/$subTotal)"),
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          trackPlans.forEachIndexed { idx, plan ->
            if (!plan.isSubtitle && !plan.isAudio) {
              val ex = plan.existingTrack!!
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "#${ex.trackNumber} ${com.subtitleedit.android.ui.theme.localized(ex.typeLabel)} • ${ex.codecId} (${ex.language})",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Row {
                    IconButton(onClick = { movePlan(idx, -1) }, enabled = idx > 0 && !isMuxing, modifier = Modifier.size(28.dp)) {
                      Icon(Icons.Default.ArrowUpward, contentDescription = tr("Move Up","نقل لأعلى"), modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { movePlan(idx, 1) }, enabled = idx < trackPlans.lastIndex && !isMuxing, modifier = Modifier.size(28.dp)) {
                      Icon(Icons.Default.ArrowDownward, contentDescription = tr("Move Down","نقل لأسفل"), modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            } else {
              val title = when {
                plan.isNewSubtitle -> tr("NEW SUB (${currentDocument.format.extension.uppercase()}) • ${currentDocument.cues.size} cues","ترجمة جديدة (${currentDocument.format.extension.uppercase()}) • ${currentDocument.cues.size} سطرًا")
                plan.isAudio -> {
                  val ex = plan.existingTrack!!
                  tr("AUDIO #${ex.trackNumber} • ${ex.codecId}","صوت #${ex.trackNumber} • ${ex.codecId}")
                }
                else -> {
                  val ex = plan.existingTrack!!
                  tr("SUB #${ex.trackNumber} • ${ex.codecId}","ترجمة #${ex.trackNumber} • ${ex.codecId}")
                }
              }
              Card(
                colors = CardDefaults.cardColors(
                  containerColor = if (plan.keep) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                  } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                  },
                ),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                      Checkbox(
                        checked = plan.keep,
                        onCheckedChange = { checked -> updatePlan(idx) { it.copy(keep = checked) } },
                        enabled = !isMuxing,
                      )
                      Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      if (plan.isDefault && plan.keep) {
                        Spacer(Modifier.width(4.dp))
                        Badge { Text(tr("DEF","افتراضي")) }
                      }
                    }
                    Row {
                      IconButton(onClick = { movePlan(idx, -1) }, enabled = idx > 0 && !isMuxing, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = tr("Move Up","نقل لأعلى"), modifier = Modifier.size(16.dp))
                      }
                      IconButton(onClick = { movePlan(idx, 1) }, enabled = idx < trackPlans.lastIndex && !isMuxing, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = tr("Move Down","نقل لأسفل"), modifier = Modifier.size(16.dp))
                      }
                    }
                  }

                  if (plan.keep) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      OutlinedTextField(
                        value = plan.language,
                        onValueChange = { v -> updatePlan(idx) { it.copy(language = v) } },
                        label = { Text(tr("Lang","اللغة")) },
                        singleLine = true,
                        enabled = !isMuxing,
                        modifier = Modifier.weight(1f),
                      )
                      OutlinedTextField(
                        value = plan.name,
                        onValueChange = { v -> updatePlan(idx) { it.copy(name = v) } },
                        label = { Text(tr("Track name","اسم المسار")) },
                        singleLine = true,
                        enabled = !isMuxing,
                        modifier = Modifier.weight(1.6f),
                      )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      FilterChip(
                        selected = plan.isDefault,
                        onClick = { setDefaultTrack(idx, forAudio = plan.isAudio) },
                        label = { Text(tr("Default","افتراضي")) },
                        enabled = !isMuxing,
                      )
                      FilterChip(
                        selected = plan.isForced,
                        onClick = { updatePlan(idx) { it.copy(isForced = !it.isForced) } },
                        label = { Text(tr("Forced","إجباري")) },
                        enabled = !isMuxing,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        HorizontalDivider()
        Text(tr("Attach Fonts (${selectedFontNames.size}/${appFonts.size})","إرفاق الخطوط (${selectedFontNames.size}/${appFonts.size})"), style = MaterialTheme.typography.labelLarge)
        if (appFonts.isEmpty()) {
          Text(
            text = tr("No fonts in app's fonts folder yet. Import .ttf/.otf in Settings or ASS Styles.","لا توجد خطوط بعد. استورد خطوطًا من المكتبة."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          appFonts.forEach { font ->
            val checked = font.name in selectedFontNames
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isMuxing) {
                  selectedFontNames = if (checked) selectedFontNames - font.name else selectedFontNames + font.name
                },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = checked,
                onCheckedChange = {
                  selectedFontNames = if (it) selectedFontNames + font.name else selectedFontNames - font.name
                },
                enabled = !isMuxing,
              )
              Text(font.file.name, style = MaterialTheme.typography.bodySmall)
            }
          }
        }

        if (errorText != null) {
          Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val base = currentDocument.fileName.substringBeforeLast('.')
          saveMkvLauncher.launch("$base.muxed.mkv")
        },
        enabled = !isMuxing && !isScanning && sourceMkvUri != null,
      ) {
        if (isMuxing) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          Spacer(Modifier.width(6.dp))
          Text(tr("Muxing...","جارٍ الدمج…"))
        } else {
          Text(tr("Mux & Save...","دمج وحفظ…"))
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isMuxing) { Text(tr("Cancel","إلغاء")) }
    },
  )
}

private fun queryName(context: Context, uri: Uri): String? {
  return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    if (idx != -1 && cursor.moveToFirst()) cursor.getString(idx) else null
  }
}
