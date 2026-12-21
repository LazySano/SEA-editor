package com.subtitleedit.android.ui.editor

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.*

@Composable
internal fun SpeechDialog(video: Uri, positionMs: Long, dismiss: () -> Unit, apply: (List<SubtitleCue>) -> Unit) {
  val context = LocalContext.current.applicationContext
  var tracks by remember(video) { mutableStateOf<List<SpeechTrack>?>(null) }
  var track by remember(video) { mutableIntStateOf(0) }
  var language by remember { mutableStateOf("auto") }
  var job by remember { mutableStateOf<Job?>(null) }
  var elapsed by remember { mutableLongStateOf(0L) }
  var error by remember { mutableStateOf("") }
  var lines by remember { mutableStateOf(emptyList<SubtitleCue>()) }
  val scope = rememberCoroutineScope()
  val start = remember(video) { positionMs.coerceAtLeast(0) }
  var preview by remember { mutableStateOf(false) }
  val running = job != null
  val selected = tracks?.getOrNull(track)
  val languages = linkedMapOf("auto" to tr("Detect language","اكتشاف اللغة"), "ar" to "العربية",
    "ja" to tr("Japanese","اليابانية"), "en" to tr("English","الإنجليزية"),
    "ko" to tr("Korean","الكورية"), "zh" to tr("Chinese","الصينية"),
    "fr" to tr("French","الفرنسية"), "es" to tr("Spanish","الإسبانية"))
  LaunchedEffect(video) {
    tracks = withContext(Dispatchers.IO) { runCatching { speechTracks(context, video) }.getOrDefault(emptyList()) }
  }
  AlertDialog(onDismissRequest = { if (!running) dismiss() },
    title = { Text(tr("Transcribe video audio","تفريغ صوت الفيديو")) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("Whisper creates timed subtitles on this device in the spoken language. Review text and timing before saving.",
          "يحوّل Whisper الكلام إلى سطور موقّتة بلغة المتحدث على جهازك. راجع النص والتوقيت قبل الحفظ."))
        when {
          tracks == null -> LinearProgressIndicator()
          selected == null -> Text(tr("No readable audio track.","لم يُعثر على مسار صوتي قابل للقراءة."))
          running -> {
            val duration = if (preview) 30000L else selected.durationMs
            if (duration > 0) LinearProgressIndicator(progress = { (elapsed.toFloat() / duration).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(tr("Processing audio · ${elapsed / 1000} s","جارٍ تحليل الصوت · ${elapsed / 1000} ث"))
            Text(tr("Keep this dialog open. Cancellation waits for the current segment.",
              "أبقِ النافذة مفتوحة. قد يستغرق الإلغاء حتى نهاية المقطع الحالي."))
          }
          lines.isNotEmpty() -> {
            Text(tr("${lines.size} lines • Open as a new subtitle file?", "${lines.size} سطرًا • فتحها كملف ترجمة جديد؟"))
            lines.take(3).forEach { Text(it.text) }
          }
          else -> {
            SpeechChoice(tr("Audio track","مسار الصوت"), tracks.orEmpty().mapIndexed { i, t ->
              "${i+1} · ${t.language.ifBlank { tr("Unknown","غير محدد") }}"
            }, track) { track = it }
            SpeechChoice(tr("Speech language","لغة الكلام"), languages.values.toList(),
              languages.keys.indexOf(language)) { language = languages.keys.elementAt(it) }
            SpeechChoice(tr("Range","النطاق"), listOf(tr("Full video","الفيديو كاملًا"),
              tr("30 seconds from ${start / 1000} s","30 ثانية من الثانية ${start / 1000}")),
              if (preview) 1 else 0) { preview = it == 1 }
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
          }
        }
      }
    },
    confirmButton = {
      if (!running && selected != null) Button(onClick = {
        if (lines.isNotEmpty()) apply(lines)
        else {
          error = ""
          elapsed = 0
          job = scope.launch {
            try {
              lines = withContext(Dispatchers.IO) {
                SeaSpeech.transcribe(context, video, selected, language,
                  if (preview) start else 0L, if (preview) 30000L else Long.MAX_VALUE / 1000) { elapsed = it }
              }
              if (lines.isEmpty()) error = tr("No speech detected. Try another track or language.",
                "لم يُكتشف كلام. جرّب مسارًا أو لغة أخرى.")
            } catch (e: CancellationException) { throw e }
            catch (e: LinkageError) { error = tr("Speech engine unavailable.","محرك التفريغ غير متاح على هذا الجهاز.") }
            catch (e: Exception) { error = tr("Could not process audio. Try another track or an AAC video.",
              "تعذّرت معالجة الصوت. جرّب مسارًا آخر أو فيديو بصوت AAC.") }
            finally { job = null }
          }
        }
      }) { Text(if (lines.isEmpty()) tr("Start","ابدأ") else tr("Open in editor","فتح في المحرّر")) }
    },
    dismissButton = { TextButton(onClick = { job?.cancel(); dismiss() }) { Text(tr("Cancel","إلغاء")) } })
}

@Composable
private fun SpeechChoice(label: String, items: List<String>, selected: Int, change: (Int) -> Unit) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    OutlinedButton(onClick = { expanded = true }) { Text("$label · ${items[selected]} ▾") }
    DropdownMenu(expanded, { expanded = false }) {
      items.forEachIndexed { i, item ->
        DropdownMenuItem(text = { Text(item) }, onClick = { change(i); expanded = false })
      }
    }
  }
}
