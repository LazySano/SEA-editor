package com.subtitleedit.android.ui.editor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.ui.theme.tr
import kotlinx.coroutines.*
import kotlin.math.*

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDirection

internal fun parseEntry(raw:String,frames:List<Long>,byFrame:Boolean):Long? {
  val value=raw.trim().map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("").replace('٫','.').replace('،',',')
  if(byFrame)return value.toIntOrNull()?.let(frames::getOrNull)
  if(!Regex("""(?:\d{1,2}:)?[0-5]?\d:[0-5]?\d[.,]\d{1,3}""").matches(value))return null
  return TimeUtils.parseTimestamp(value)
}

@Composable
internal fun TimeEntry(cue:SubtitleCue,start:Boolean,frames:List<Long>,close:()->Unit,apply:(Long,Long)->Unit){
  val initial=if(start)cue.startTimeMs else cue.endTimeMs
  var byFrame by remember { mutableStateOf(false) }
  var raw by remember { mutableStateOf(TimeUtils.formatSrt(initial)) }
  val ms=parseEntry(raw,frames,byFrame)
  val a=if(start)ms else cue.startTimeMs
  val b=if(start)cue.endTimeMs else ms
  val ok=a!=null && b!=null && b-a>=10
  AlertDialog(onDismissRequest=close,
    title={Text(if(start)tr("Start time","وقت البداية") else tr("End time","وقت النهاية"))},
    text={
      Column(Modifier.verticalScroll(rememberScrollState())){
        if(frames.isNotEmpty()){
          FilterChip(byFrame,{
            raw=if(byFrame)TimeUtils.formatSrt(ms ?: initial) else CraftCore.frame(frames,ms ?: initial).toString()
            byFrame=!byFrame
          },{Text(tr("Frame number (from 0)","رقم الإطار (من صفر)"))})
        }else Text(tr("Scan video or import timecodes in Timing → Timecodes to use frames.","لإدخال رقم الإطار، افحص الفيديو أو استورد التوقيت من التوقيت ← توقيت الإطارات."))
        OutlinedTextField(raw,{raw=it.take(18)},Modifier.fillMaxWidth().testTag("time-entry"),singleLine=true,
          textStyle=LocalTextStyle.current.copy(textDirection=TextDirection.Ltr),
          label={Text(if(byFrame)"0 … "+frames.lastIndex else "HH:MM:SS,mmm")},isError=!ok)
        Text(when{
          ms==null && byFrame->tr("Frame out of range","رقم الإطار خارج النطاق")
          ms==null->tr("Example 0:01:23.45","مثال 0:01:23.45")
          !ok->tr("End must follow start by at least 10 ms","يجب أن تلي النهاية البداية بفارق ١٠ مللي ثانية على الأقل")
          else->TimeUtils.formatSrt(ms)
        },color=if(ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        Strip {
          for(d in if(byFrame)listOf(-1,1) else listOf(-1000,-100,100,1000)){
            OutlinedButton({
              raw=if(byFrame)(CraftCore.frame(frames,ms ?: initial)+d).coerceIn(0,frames.lastIndex).toString()
                else TimeUtils.formatSrt(((ms ?: initial)+d).coerceIn(0L,359999999L))
            }){Text((if(d>0)"+" else "")+d+if(byFrame)" f" else " ms")}
          }
        }
      }
    },
    confirmButton={TextButton({
      if(a!=null && b!=null && (a!=cue.startTimeMs || b!=cue.endTimeMs))apply(a,b)
      close()
    },enabled=ok){Text(tr("Apply","تطبيق"))}},
    dismissButton={TextButton(close){Text(tr("Cancel","إلغاء"))}})
}
