package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.subtitleedit.android.subtitle.MkvSubtitleExtractor
import com.subtitleedit.android.subtitle.MkvSubtitleTrack
import com.subtitleedit.android.subtitle.SubtitleFormat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.subtitle.TimeUtils
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewPanel(
  document: com.subtitleedit.android.subtitle.SubtitleDocument,
  positionMs: Long,
  timing: Boolean,
  fitPanel: Boolean = false,
  toggleTiming: () -> Unit,
  setPosition: (Long, String) -> Unit,
  videoUri: Uri?,
  selectedCue: SubtitleCue?,
  showBuiltInSubtitles: Boolean,
  seekRequestMs: Long?,
  onSeekConsumed: () -> Unit,
  onPlaybackPositionChanged: (Long, Boolean) -> Unit,
  onPickVideo: () -> Unit,
  onToggleBuiltInSubtitles: () -> Unit,
  onSetStartFromVideo: () -> Unit,
  onSetEndFromVideo: () -> Unit,
  onShiftSelectionToFrame: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  if (videoUri == null) {
    Surface(
      modifier = modifier.fillMaxWidth(),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      tonalElevation = 1.dp,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = tr("Video Preview","معاينة الفيديو"),
            style = MaterialTheme.typography.titleSmall,
          )
          Text(
            text = tr("Load a video to preview styled subtitles and sync timings","حمّل فيديو لمعاينة الترجمة ومزامنة التوقيت"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        FilledTonalButton(onClick = onPickVideo) {
          Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(tr("Load Video","تحميل فيديو"))
        }
      }
    }
    return
  }

  val player = remember(context) {
    ExoPlayer.Builder(context).build().apply {
      trackSelectionParameters = trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, true)
        .build()
    }
  }
  var repeatLine by remember(videoUri) { mutableStateOf(false) }
  var rangeStart by remember { mutableStateOf(0L) }
  var videoSize by remember(videoUri) { mutableStateOf(player.videoSize) }
  val canPosition = document.format == SubtitleFormat.ASS && selectedCue != null &&
    !showBuiltInSubtitles && !selectedCue.text.contains("\\move", ignoreCase = true)
  var placing by remember(videoUri, selectedCue?.id, canPosition) { mutableStateOf(false) }
  var tracks by remember(videoUri) { mutableStateOf<List<MkvSubtitleTrack>?>(null) }
  var trackIndex by remember(videoUri) { mutableStateOf(0) }
  var menuOpen by remember(videoUri) { mutableStateOf(false) }
  var retryScan by remember(videoUri) { mutableStateOf(0) }
  var scanError by remember(videoUri) { mutableStateOf(false) }
  val useEmbedded = showBuiltInSubtitles
  LaunchedEffect(videoUri, useEmbedded, retryScan) {
    if (!useEmbedded || tracks != null) return@LaunchedEffect
    scanError = false
    tracks = try {
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        context.contentResolver.openInputStream(videoUri)?.buffered()?.use { input ->
          input.mark(4)
          val mkv = input.read() == 0x1A && input.read() == 0x45 && input.read() == 0xDF && input.read() == 0xA3
          input.reset()
          if (mkv) MkvSubtitleExtractor.extractTracks(input, "preview.mkv")
            .filter { it.document.cues.isNotEmpty() }
            .sortedByDescending { it.format == SubtitleFormat.ASS }
          else emptyList()
        }.orEmpty()
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      scanError = true
      android.util.Log.w("SEA", "Embedded subtitles unavailable", e)
      emptyList()
    }
  }
  val embedded = if (useEmbedded) tracks?.getOrNull(trackIndex) else null
  var playRangeEndMs by remember { mutableStateOf<Long?>(null) }
  var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
  var showSpeedMenu by remember { mutableStateOf(false) }

  LaunchedEffect(videoUri) {
    player.setMediaItem(MediaItem.fromUri(videoUri), positionMs.coerceAtLeast(0L))
    player.prepare()
  }

  LaunchedEffect(seekRequestMs) {
    if (seekRequestMs != null) {
      playRangeEndMs = null
      player.seekTo(seekRequestMs)
      onPlaybackPositionChanged(seekRequestMs, player.isPlaying)
      onSeekConsumed()
    }
  }

  LaunchedEffect(player) {
    while (true) {
      videoSize = player.videoSize
      val pos = player.currentPosition
      val endLimit = playRangeEndMs
      if (endLimit != null && player.isPlaying && pos >= endLimit) {
        if (repeatLine && endLimit > rangeStart) player.seekTo(rangeStart)
        else {
          player.pause()
          player.seekTo(endLimit)
          playRangeEndMs = null
        }
      }
      onPlaybackPositionChanged(player.currentPosition, player.isPlaying)
      delay(40L)
    }
  }

  DisposableEffect(player) {
    onDispose {
      player.release()
    }
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation = 2.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { repeatLine = !repeatLine }) { Text(if (repeatLine) tr("Loop ✓","تكرار ✓") else tr("Loop","تكرار")) }
        if (selectedCue != null) TextButton(onClick = toggleTiming) {
          Text(if (timing && fitPanel) tr("Hide waveform","إخفاء الموجة") else if (timing) tr("Edit text","تحرير النص") else tr("Waveform","الموجة الصوتية"))
        }
        if (canPosition && selectedCue != null) TextButton(onClick = {
          placing = !placing
          if (placing) {
            player.pause()
            playRangeEndMs = null
            player.seekTo(selectedCue.startTimeMs)
          }
        }) { Text(if (placing) tr("Cancel placement","إلغاء التموضع") else tr("Position","موضع النص")) }
        Text("libass", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        if (useEmbedded && tracks == null) Text(tr("  Reading MKV tracks…","  جارٍ فحص المسارات…"))
        if (useEmbedded && tracks?.isEmpty() == true) {
          Text(if (scanError) tr("  Failed to read MKV","  تعذّرت قراءة MKV") else tr("  No supported MKV text tracks","  لا يوجد مسار نصي مدعوم"))
          TextButton(onClick = { tracks = null; retryScan++ }) { Text(tr("Retry","إعادة المحاولة")) }
          TextButton(onClick = onToggleBuiltInSubtitles) { Text(tr("Use editor","استخدام المحرّر")) }
        }
        if (useEmbedded && !tracks.isNullOrEmpty()) Box {
          TextButton(onClick = { menuOpen = true }) {
            Text(embedded?.let { "${it.format.name} #${it.trackNumber} ${it.language.orEmpty()}" } ?: tr("Select track","اختر مسارًا"))
          }
          DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            tracks.orEmpty().forEachIndexed { i, track ->
              DropdownMenuItem(text = { Text("#${track.trackNumber} ${track.language.orEmpty()} ${track.name.orEmpty()}") },
                onClick = { trackIndex = i; menuOpen = false })
            }
            DropdownMenuItem(text = { Text(tr("Use editor","استخدام المحرّر")) },
              onClick = { menuOpen = false; onToggleBuiltInSubtitles() })
          }
        }
      }
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .then(if (fitPanel) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f))
          .background(Color.Black),
      ) {
        val density = LocalDensity.current
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val boxHeightPx = with(density) { maxHeight.toPx() }

        AndroidView(
          factory = { ctx ->
            PlayerView(ctx).apply {
              this.player = player
              useController = false
              subtitleView?.visibility = View.GONE
              layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
            }
          },
          modifier = Modifier.fillMaxSize(),
        )

        val ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height.coerceAtLeast(1)
        val w = minOf(boxWidthPx, boxHeightPx * ratio)
        val h = if (ratio > 0) w / ratio else 0f
        val target = if (useEmbedded) embedded?.document else document
        if (target != null && target.cues.isNotEmpty() && w >= 1 && h >= 1) {
          androidx.compose.runtime.key(embedded?.trackNumber, videoUri) {
            NativePreview(target, positionMs, w.toInt(), h.toInt(), videoSize.width,
              videoSize.height, Modifier.align(Alignment.Center).size(with(density) { w.toDp() }, with(density) { h.toDp() }))
          }
        }
        if (placing && selectedCue != null && w >= 1 && h >= 1) {
          PositionLayer(Modifier.align(Alignment.Center).size(with(density) { w.toDp() }, with(density) { h.toDp() }),
            document.styleFor(selectedCue.styleName)) { x, y ->
            setPosition(selectedCue.id, positionTag(selectedCue.text,x,y))
            placing = false
          }
        } else {
          Box(
            modifier = Modifier
              .matchParentSize()
              .pointerInput(Unit) {
                detectTapGestures { offset ->
                  val stepMs = if (offset.x < size.width / 2f) -42L else 42L
                  playRangeEndMs = null
                  val maxDur = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                  val targetPos = (player.currentPosition + stepMs).coerceIn(0L, maxDur)
                  player.seekTo(targetPos)
                  onPlaybackPositionChanged(targetPos, player.isPlaying)
                }
              },
          )
        }
      }

      val durationMs = player.duration.coerceAtLeast(0L)
      var isScrubbing by remember { mutableStateOf(false) }
      var scrubPosMs by remember { mutableLongStateOf(0L) }
      val sliderPosMs = (if (isScrubbing) scrubPosMs else positionMs).coerceIn(0L, durationMs.coerceAtLeast(1L))
      if (durationMs > 0L) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Slider(
            value = sliderPosMs.toFloat(),
            onValueChange = { value ->
              isScrubbing = true
              playRangeEndMs = null
              scrubPosMs = value.toLong()
              player.seekTo(scrubPosMs)
              onPlaybackPositionChanged(scrubPosMs, player.isPlaying)
            },
            onValueChangeFinished = {
              isScrubbing = false
            },
            valueRange = 0f..durationMs.toFloat(),
            modifier = Modifier
              .weight(1f)
              .height(28.dp),
          )
          Text(
            text = TimeUtils.formatCompact(durationMs),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        IconButton(onClick = {
          playRangeEndMs = null
          player.seekTo((player.currentPosition - 1000L).coerceAtLeast(0L))
        }, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.Replay10, contentDescription = tr("Back 1s","رجوع ثانية"), modifier = Modifier.size(18.dp))
        }
        TextButton(
          onClick = {
            playRangeEndMs = null
            player.seekTo((player.currentPosition - 42L).coerceAtLeast(0L))
          },
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(tr("-1f","‎-1 إطار"), style = MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick = {
          playRangeEndMs = null
          if (player.isPlaying) player.pause() else player.play()
        }, modifier = Modifier.size(34.dp)) {
          Icon(
            if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (player.isPlaying) tr("Pause","إيقاف مؤقت") else tr("Play","تشغيل"),
            modifier = Modifier.size(20.dp),
          )
        }
        IconButton(
          onClick = {
            val cue = selectedCue ?: return@IconButton
            rangeStart = cue.startTimeMs
            playRangeEndMs = cue.endTimeMs
            player.seekTo(cue.startTimeMs)
            player.play()
          },
          enabled = selectedCue != null,
          modifier = Modifier.size(34.dp),
        ) {
          Icon(Icons.Default.PlaylistPlay, contentDescription = tr("Play Current Line","تشغيل السطر الحالي"), modifier = Modifier.size(20.dp))
        }
        TextButton(
          onClick = {
            playRangeEndMs = null
            player.seekTo(player.currentPosition + 42L)
          },
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(tr("+1f","‎+1 إطار"), style = MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick = {
          playRangeEndMs = null
          player.seekTo(player.currentPosition + 1000L)
        }, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.Forward10, contentDescription = tr("Forward 1s","تقديم ثانية"), modifier = Modifier.size(18.dp))
        }
        Text(
          text = TimeUtils.formatCompact(player.currentPosition),
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
        )
        Box {
          TextButton(
            onClick = { showSpeedMenu = true },
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            modifier = Modifier.height(28.dp),
          ) {
            Text("${(playbackSpeed * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
          }
          DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
            listOf(0.25f, 0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
              DropdownMenuItem(
                text = { Text("${(spd * 100).toInt()}%") },
                onClick = {
                  playbackSpeed = spd
                  player.setPlaybackSpeed(spd)
                  showSpeedMenu = false
                },
              )
            }
          }
        }
        IconButton(onClick = onToggleBuiltInSubtitles, modifier = Modifier.size(34.dp)) {
          Icon(
            imageVector = if (showBuiltInSubtitles) Icons.Default.Subtitles else Icons.Default.SubtitlesOff,
            contentDescription = if (showBuiltInSubtitles) tr("Hide built-in subtitles","إخفاء الترجمة المدمجة") else tr("Show built-in subtitles","إظهار الترجمة المدمجة"),
            modifier = Modifier.size(18.dp),
          )
        }
        OutlinedButton(
          onClick = onSetStartFromVideo,
          enabled = selectedCue != null,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(tr("Start","البداية"), style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
          onClick = onSetEndFromVideo,
          enabled = selectedCue != null,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(tr("End","النهاية"), style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
          onClick = onShiftSelectionToFrame,
          enabled = selectedCue != null,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text(tr("Shift","إزاحة"), style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}
