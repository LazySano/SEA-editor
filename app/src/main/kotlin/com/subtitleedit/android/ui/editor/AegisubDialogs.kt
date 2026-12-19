package com.subtitleedit.android.ui.editor

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.AegisubTools
import com.subtitleedit.android.subtitle.AppFontEntry
import com.subtitleedit.android.subtitle.AppStorage
import com.subtitleedit.android.subtitle.FontManager
import com.subtitleedit.android.subtitle.ScriptProperties
import com.subtitleedit.android.subtitle.SubtitleDocument
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AttachmentsDialog(
  document: SubtitleDocument,
  onDismiss: () -> Unit,
  onAddAttachment: (String, ByteArray) -> Unit,
  onRemoveAttachment: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var appFonts by remember { mutableStateOf<List<AppFontEntry>>(emptyList()) }
  var showFontPicker by remember { mutableStateOf(false) }
  var status by remember { mutableStateOf("") }

  LaunchedEffect(Unit) {
    appFonts = withContext(Dispatchers.IO) { FontManager.listAppFonts(context) }
  }

  val attachFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        val loaded = withContext(Dispatchers.IO) {
          runCatching {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
              val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (idx != -1 && c.moveToFirst()) c.getString(idx) else null
            } ?: "attachment.ttf"
            if (!name.endsWith(".ttf", true) || name.any { it.isISOControl() || it == '/' || it == '\\' }) return@runCatching null
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
              val out = java.io.ByteArrayOutputStream()
              val buffer = ByteArray(8192)
              while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (out.size() + count > 32 * 1024 * 1024) return@runCatching null
                out.write(buffer, 0, count)
              }
              out.toByteArray()
            } ?: return@runCatching null
            name to bytes
          }.getOrNull()
        }
        if (loaded == null) {
          status = tr("Choose a readable TTF font up to 32 MB", "اختر خط TTF قابلًا للقراءة بحجم لا يتجاوز 32 ميغابايت")
        } else {
          if (!loaded.first.endsWith(".ttf", ignoreCase = true)) {
            status = tr("Only .ttf fonts are supported in ASS [Fonts]", "صيغة .ttf فقط مدعومة في مرفقات ASS")
          } else {
            onAddAttachment(loaded.first, loaded.second)
            status = tr("Attached ${loaded.first}", "تم إرفاق ${loaded.first}")
          }
        }
      }
    }
  }

  val attachments = remember(document.embeddedFonts) {
    document.embeddedFonts.entries.sortedBy { it.key.lowercase() }
  }
  val usedStyleFonts = remember(document.styles) {
    document.styles.map { it.fontName.trim() }.filter { it.isNotBlank() }.distinct()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Attachments & Fonts", "المرفقات والخطوط")) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 440.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = { attachFileLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.AttachFile, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(tr("Attach File", "إرفاق ملف"), maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          FilledTonalButton(
            onClick = { showFontPicker = !showFontPicker },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.FontDownload, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(tr("App Fonts", "خطوط التطبيق"), maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        if (showFontPicker) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(tr("Tap a .ttf font to attach:", "اضغط على خط .ttf لإرفاقه:"), style = MaterialTheme.typography.labelMedium)
              val ttfFonts = appFonts.filter { it.file.extension.equals("ttf", ignoreCase = true) }
              if (ttfFonts.isEmpty()) {
                Text(tr("No imported .ttf fonts yet.", "لا توجد خطوط .ttf مستوردة بعد."), style = MaterialTheme.typography.bodySmall)
              } else {
                ttfFonts.take(8).forEach { font ->
                  TextButton(
                    onClick = {
                      scope.launch {
                        val bytes = withContext(Dispatchers.IO) { runCatching { font.file.readBytes() }.getOrNull() }
                        if (bytes != null) {
                          onAddAttachment(font.file.name, bytes)
                          showFontPicker = false
                        }
                      }
                    },
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(font.file.name, modifier = Modifier.fillMaxWidth())
                  }
                }
              }
            }
          }
        }

        if (usedStyleFonts.isNotEmpty()) {
          val availableNames = (appFonts.map { it.name.lowercase() } +
            attachments.map { it.key.substringBeforeLast('.').lowercase() }).toSet()
          val missing = usedStyleFonts.filter { it.lowercase() !in availableNames }
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.small,
          ) {
            Column(Modifier.fillMaxWidth().padding(8.dp)) {
              Text(
                text = tr("Script fonts (${usedStyleFonts.size}): ${usedStyleFonts.joinToString()}", "خطوط السكربت (${usedStyleFonts.size}): ${usedStyleFonts.joinToString()}"),
                style = MaterialTheme.typography.bodySmall,
              )
              if (missing.isNotEmpty()) {
                Text(
                  text = tr("Missing locally: ${missing.joinToString()}", "غير متوفرة محليًا: ${missing.joinToString()}"),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }

        if (status.isNotBlank()) {
          Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        if (attachments.isEmpty()) {
          Text(
            tr("No attachments in current script.", "لا توجد مرفقات في السكربت الحالي."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(attachments, key = { it.key }) { (name, bytes) ->
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${(bytes.size / 1024).coerceAtLeast(1)} " + tr("KB", "كيلوبايت"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  IconButton(onClick = {
                    scope.launch {
                      val saved = withContext(Dispatchers.IO) {
                        AppStorage.saveBytesToPublicFolder(context, AppStorage.SUBFOLDER_FONTS, name, "application/octet-stream", bytes)
                      }
                      status = if (!saved) tr("Could not save the font", "تعذّر حفظ الخط") else tr("Saved to Downloads/SEA-Editor/Fonts/$name", "تم الحفظ في Downloads/SEA-Editor/Fonts/$name")
                    }
                  }) {
                    Icon(Icons.Default.Download, contentDescription = tr("Save", "حفظ"))
                  }
                  IconButton(onClick = { onRemoveAttachment(name) }) {
                    Icon(Icons.Default.Delete, contentDescription = tr("Remove", "إزالة"))
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(tr("Close", "إغلاق")) }
    },
  )
}

@Composable
fun ScriptPropertiesDialog(
  assHeader: String?,
  onDismiss: () -> Unit,
  onSave: (ScriptProperties) -> Unit,
) {
  val initial = remember(assHeader) { AegisubTools.parseScriptProperties(assHeader) }
  var title by remember { mutableStateOf(initial.title) }
  var originalScript by remember { mutableStateOf(initial.originalScript) }
  var playResX by remember { mutableStateOf(initial.playResX.toString()) }
  var playResY by remember { mutableStateOf(initial.playResY.toString()) }
  var wrapStyle by remember { mutableStateOf(initial.wrapStyle.toString()) }
  var scaledBorder by remember { mutableStateOf(initial.scaledBorderAndShadow) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Script Properties", "خصائص السكربت")) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(tr("Title", "العنوان")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = originalScript, onValueChange = { originalScript = it }, label = { Text(tr("Original Script", "السكربت الأصلي")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = playResX,
            onValueChange = { playResX = it.filter(Char::isDigit) },
            label = { Text(tr("PlayResX", "العرض")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = playResY,
            onValueChange = { playResY = it.filter(Char::isDigit) },
            label = { Text(tr("PlayResY", "الارتفاع")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = wrapStyle,
          onValueChange = { wrapStyle = it.filter(Char::isDigit).take(1) },
          label = { Text(tr("WrapStyle (0-3)", "نمط الالتفاف (0-3)")) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Checkbox(checked = scaledBorder, onCheckedChange = { scaledBorder = it })
          Text(tr("Scale Border and Shadow", "تحجيم الحدود والظل"))
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        onSave(
          ScriptProperties(
            title = title.ifBlank { "Default Aegisub file" },
            originalScript = originalScript,
            playResX = playResX.toIntOrNull()?.coerceAtLeast(1) ?: initial.playResX,
            playResY = playResY.toIntOrNull()?.coerceAtLeast(1) ?: initial.playResY,
            wrapStyle = wrapStyle.toIntOrNull()?.coerceIn(0, 3) ?: initial.wrapStyle,
            scaledBorderAndShadow = scaledBorder,
          )
        )
        onDismiss()
      }) { Text(tr("Apply", "تطبيق")) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel", "إلغاء")) }
    },
  )
}

@Composable
fun ResampleResolutionDialog(
  assHeader: String?,
  onDismiss: () -> Unit,
  onApply: (Int, Int, Int, Int) -> Unit,
) {
  val props = remember(assHeader) { AegisubTools.parseScriptProperties(assHeader) }
  var fromX by remember { mutableStateOf(props.playResX.toString()) }
  var fromY by remember { mutableStateOf(props.playResY.toString()) }
  var toX by remember { mutableStateOf("1920") }
  var toY by remember { mutableStateOf("1080") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Resample Resolution", "إعادة تحجيم الدقة")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Source Resolution", "الدقة الأصلية"), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = fromX, onValueChange = { fromX = it.filter(Char::isDigit) }, label = { Text(tr("Width", "العرض")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          OutlinedTextField(value = fromY, onValueChange = { fromY = it.filter(Char::isDigit) }, label = { Text(tr("Height", "الارتفاع")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        }
        Text(tr("Destination Resolution", "الدقة الجديدة"), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = toX, onValueChange = { toX = it.filter(Char::isDigit) }, label = { Text(tr("Width", "العرض")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          OutlinedTextField(value = toY, onValueChange = { toY = it.filter(Char::isDigit) }, label = { Text(tr("Height", "الارتفاع")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("1280×720" to (1280 to 720), "1920×1080" to (1920 to 1080), "3840×2160" to (3840 to 2160)).forEach { (label, res) ->
            FilterChip(
              selected = toX == res.first.toString() && toY == res.second.toString(),
              onClick = { toX = res.first.toString(); toY = res.second.toString() },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        onApply(
          fromX.toIntOrNull()?.coerceAtLeast(1) ?: props.playResX,
          fromY.toIntOrNull()?.coerceAtLeast(1) ?: props.playResY,
          toX.toIntOrNull()?.coerceAtLeast(1) ?: 1920,
          toY.toIntOrNull()?.coerceAtLeast(1) ?: 1080,
        )
        onDismiss()
      }) { Text(tr("Resample", "تحجيم")) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel", "إلغاء")) }
    },
  )
}

@Composable
fun TimingPostProcessorDialog(
  onDismiss: () -> Unit,
  onApply: (Long, Long, Long) -> Unit,
) {
  var leadIn by remember { mutableStateOf("100") }
  var leadOut by remember { mutableStateOf("150") }
  var snapGap by remember { mutableStateOf("250") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(tr("Timing Post-Processor", "معالج التوقيت اللاحق")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = leadIn,
          onValueChange = { leadIn = it.filter(Char::isDigit) },
          label = { Text(tr("Lead-in (ms)", "تمديد البداية (مللي ثانية)")) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = leadOut,
          onValueChange = { leadOut = it.filter(Char::isDigit) },
          label = { Text(tr("Lead-out (ms)", "تمديد النهاية (مللي ثانية)")) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = snapGap,
          onValueChange = { snapGap = it.filter(Char::isDigit) },
          label = { Text(tr("Max adjacent gap to snap (ms)", "أقصى فجوة لإغلاقها (مللي ثانية)")) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = {
        onApply(
          leadIn.toLongOrNull() ?: 0L,
          leadOut.toLongOrNull() ?: 0L,
          snapGap.toLongOrNull() ?: 0L,
        )
        onDismiss()
      }) { Text(tr("Apply", "تطبيق")) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(tr("Cancel", "إلغاء")) }
    },
  )
}
