package com.subtitleedit.android.ui.editor

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.subtitleedit.android.subtitle.MkvSubtitleExtractor
import com.subtitleedit.android.subtitle.MkvSubtitleTrack
import com.subtitleedit.android.subtitle.SubtitleFormat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.subtitleedit.android.subtitle.AssStyleConfig
import com.subtitleedit.android.subtitle.AssTagParser
import com.subtitleedit.android.subtitle.FontManager
import com.subtitleedit.android.subtitle.SubtitleCue
import com.subtitleedit.android.subtitle.TimeUtils
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPreviewPanel(
  document: com.subtitleedit.android.subtitle.SubtitleDocument,
  positionMs: Long,
  videoUri: Uri?,
  activeCues: List<SubtitleCue>,
  selectedCue: SubtitleCue?,
  documentStyles: List<AssStyleConfig>,
  fallbackStyle: AssStyleConfig,
  isRtlMode: Boolean,
  showBuiltInSubtitles: Boolean,
  seekRequestMs: Long?,
  onSeekConsumed: () -> Unit,
  onPlaybackPositionChanged: (Long, Boolean) -> Unit,
  onPickVideo: () -> Unit,
  onToggleBuiltInSubtitles: () -> Unit,
  onSetStartFromVideo: () -> Unit,
  onSetEndFromVideo: () -> Unit,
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
            text = "Video Preview",
            style = MaterialTheme.typography.titleSmall,
          )
          Text(
            text = "Load a video to preview styled subtitles and sync timings",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        FilledTonalButton(onClick = onPickVideo) {
          Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Load Video")
        }
      }
    }
    return
  }

  val player = remember(context) {
    ExoPlayer.Builder(context).build()
  }
  var repeatLine by remember(videoUri) { mutableStateOf(false) }
  var rangeStart by remember { mutableStateOf(0L) }
  var videoSize by remember(videoUri) { mutableStateOf(player.videoSize) }
  var nativeEnabled by remember(videoUri, document.fileName) { mutableStateOf(true) }
  var tracks by remember(videoUri) { mutableStateOf<List<MkvSubtitleTrack>?>(null) }
  var trackIndex by remember(videoUri) { mutableStateOf(0) }
  var menuOpen by remember(videoUri) { mutableStateOf(false) }
  val useEmbedded = showBuiltInSubtitles && nativeEnabled
  LaunchedEffect(videoUri, useEmbedded) {
    if (!useEmbedded || tracks != null) return@LaunchedEffect
    tracks = try {
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        context.contentResolver.openInputStream(videoUri)?.buffered()?.use { input ->
          input.mark(4)
          val mkv = input.read() == 0x1A && input.read() == 0x45 && input.read() == 0xDF && input.read() == 0xA3
          input.reset()
          if (mkv) MkvSubtitleExtractor.extractTracks(input, "preview.mkv")
            .filter { it.format == SubtitleFormat.ASS && it.document.cues.isNotEmpty() }
          else emptyList()
        }.orEmpty()
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      android.util.Log.w("SEA", "Embedded ASS unavailable", e)
      emptyList()
    }
  }
  val embedded = if (useEmbedded) tracks?.getOrNull(trackIndex) else null
  var playRangeEndMs by remember { mutableStateOf<Long?>(null) }
  var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
  var showSpeedMenu by remember { mutableStateOf(false) }

  LaunchedEffect(videoUri) {
    player.setMediaItem(MediaItem.fromUri(videoUri))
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
        TextButton(onClick = { repeatLine = !repeatLine }) { Text(if (repeatLine) "Loop ✓" else "Loop") }
        if (document.format == SubtitleFormat.ASS || showBuiltInSubtitles) {
          TextButton(onClick = { nativeEnabled = !nativeEnabled }) {
            Text(if (nativeEnabled) "Prefer libass" else "Basic preview")
          }
        }
        if (useEmbedded && tracks == null) Text("Reading ASS…")
        if (useEmbedded && !tracks.isNullOrEmpty()) Box {
          TextButton(onClick = { menuOpen = true }) {
            Text(embedded?.let { "ASS #${it.trackNumber} ${it.language.orEmpty()}" } ?: "Player subtitles")
          }
          DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            tracks.orEmpty().forEachIndexed { i, track ->
              DropdownMenuItem(text = { Text("#${track.trackNumber} ${track.language.orEmpty()} ${track.name.orEmpty()}") },
                onClick = { trackIndex = i; menuOpen = false })
            }
            DropdownMenuItem(text = { Text("Player subtitles") },
              onClick = { trackIndex = -1; menuOpen = false })
          }
        }
      }
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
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
              subtitleView?.visibility = if (showBuiltInSubtitles && embedded == null) View.VISIBLE else View.GONE
              layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
            }
          },
          update = { playerView ->
            playerView.subtitleView?.visibility = if (showBuiltInSubtitles && embedded == null) View.VISIBLE else View.GONE
          },
          modifier = Modifier.fillMaxSize(),
        )

        val ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height.coerceAtLeast(1)
        val w = minOf(boxWidthPx, boxHeightPx * ratio)
        val h = if (ratio > 0) w / ratio else 0f
        val target = embedded?.document ?: document
        val native = if (nativeEnabled && w >= 1 && h >= 1 &&
          target.format == SubtitleFormat.ASS && target.cues.isNotEmpty()) {
          androidx.compose.runtime.key(embedded?.trackNumber, videoUri) {
            NativePreview(target, positionMs, w.toInt(), h.toInt(), videoSize.width,
              videoSize.height, Modifier.align(Alignment.Center).size(with(density) { w.toDp() }, with(density) { h.toDp() }))
          }
        } else false
        if (native || embedded != null || (target.format == SubtitleFormat.ASS && target.cues.isNotEmpty())) {
          Text(if (native) "libass" else "Basic", color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.TopStart).background(Color.Black.copy(alpha = 0.55f)).padding(4.dp))
        }
        if (!native && embedded != null) {
          embedded.document.cues.filter { positionMs >= it.startTimeMs && positionMs < it.endTimeMs }.forEach {
            Text(AssTagParser.parse(it.text).displayText, color = Color.White,
              modifier = Modifier.align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.65f)))
          }
        }
        if (!native && embedded == null) activeCues.filter { it.text.isNotBlank() }.forEach { cue ->
          val parsed = remember(cue.id, cue.text) { AssTagParser.parse(cue.text) }
          if (parsed.displayText.isBlank()) return@forEach

          val style = documentStyles.firstOrNull {
            it.name.equals(cue.styleName, ignoreCase = true)
          } ?: fallbackStyle

          val effectiveFontName = parsed.fontNameOverride ?: style.fontName
          val effectiveFontSize = parsed.fontSizeOverride ?: style.fontSize
          val effectiveBold = parsed.boldOverride ?: style.bold
          val effectiveItalic = parsed.italicOverride ?: style.italic
          val effectiveUnderline = parsed.underlineOverride ?: style.underline
          val effectivePrimary = parsed.primaryColorOverride ?: style.primaryColorArgb
          val effectiveAlignment = parsed.alignmentOverride ?: style.alignment

          val customFont = remember(effectiveFontName) {
            FontManager.loadComposeFontFamily(context, effectiveFontName) ?: FontFamily.Default
          }

          val scaleY = boxHeightPx / style.playResY.coerceAtLeast(1).toFloat()
          val scaleX = boxWidthPx / style.playResX.coerceAtLeast(1).toFloat()
          val fontSizeSp = with(density) { (effectiveFontSize * scaleY).coerceIn(10f, 96f).toSp() }
          val mLeft = with(density) { (style.marginL * scaleX).toDp() }
          val mRight = with(density) { (style.marginR * scaleX).toDp() }
          val mVert = with(density) { (style.marginV * scaleY).toDp() }
          val textAlign = when (effectiveAlignment) {
            1, 4, 7 -> TextAlign.Start
            3, 6, 9 -> TextAlign.End
            else -> TextAlign.Center
          }
          val boxAlign = if (parsed.posOverride != null) {
            Alignment.TopStart
          } else {
            when (effectiveAlignment) {
              7 -> Alignment.TopStart
              8 -> Alignment.TopCenter
              9 -> Alignment.TopEnd
              4 -> Alignment.CenterStart
              5 -> Alignment.Center
              6 -> Alignment.CenterEnd
              1 -> Alignment.BottomStart
              3 -> Alignment.BottomEnd
              else -> Alignment.BottomCenter
            }
          }

          val baseStyle = TextStyle(
            fontFamily = customFont,
            fontSize = fontSizeSp,
            fontWeight = if (effectiveBold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (effectiveItalic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (effectiveUnderline) TextDecoration.Underline else TextDecoration.None,
            textAlign = textAlign,
            textDirection = if (isRtlMode) TextDirection.Rtl else TextDirection.Content,
          )

          val posModifier = if (parsed.posOverride != null) {
            val (px, py) = parsed.posOverride
            val xDp = with(density) { (px * scaleX).toDp() }
            val yDp = with(density) { (py * scaleY).toDp() }
            Modifier.offset(x = xDp, y = yDp)
          } else {
            Modifier.padding(start = mLeft, end = mRight, top = mVert, bottom = mVert)
          }

          Box(
            modifier = Modifier
              .align(boxAlign)
              .then(posModifier),
          ) {
            if (style.opaqueBox) {
              Text(
                text = parsed.displayText,
                style = baseStyle.copy(color = Color(effectivePrimary)),
                modifier = Modifier
                  .background(Color(style.shadowColorArgb).copy(alpha = 0.78f), RoundedCornerShape(4.dp))
                  .padding(horizontal = 8.dp, vertical = 3.dp),
              )
            } else {
              val strokePx = (style.outlineWidth * scaleY * 2.2f).coerceAtLeast(1.5f)
              val shadowOffset = style.shadowDepth * scaleY
              if (style.outlineWidth > 0f) {
                Text(
                  text = parsed.displayText,
                  style = baseStyle.copy(
                    color = Color(style.outlineColorArgb),
                    drawStyle = Stroke(width = strokePx),
                    shadow = if (style.shadowDepth > 0f) {
                      Shadow(
                        color = Color(style.shadowColorArgb),
                        offset = Offset(shadowOffset, shadowOffset),
                        blurRadius = 2f,
                      )
                    } else null,
                  ),
                )
              }
              Text(
                text = parsed.displayText,
                style = baseStyle.copy(color = Color(effectivePrimary)),
              )
            }
          }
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
          Icon(Icons.Default.Replay10, contentDescription = "Back 1s", modifier = Modifier.size(18.dp))
        }
        TextButton(
          onClick = {
            playRangeEndMs = null
            player.seekTo((player.currentPosition - 42L).coerceAtLeast(0L))
          },
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text("-1f", style = MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick = {
          playRangeEndMs = null
          if (player.isPlaying) player.pause() else player.play()
        }, modifier = Modifier.size(34.dp)) {
          Icon(
            if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (player.isPlaying) "Pause" else "Play",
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
          Icon(Icons.Default.PlaylistPlay, contentDescription = "Play Current Line", modifier = Modifier.size(20.dp))
        }
        TextButton(
          onClick = {
            playRangeEndMs = null
            player.seekTo(player.currentPosition + 42L)
          },
          contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text("+1f", style = MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick = {
          playRangeEndMs = null
          player.seekTo(player.currentPosition + 1000L)
        }, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.Forward10, contentDescription = "Forward 1s", modifier = Modifier.size(18.dp))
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
            contentDescription = if (showBuiltInSubtitles) "Hide built-in subtitles" else "Show built-in subtitles",
            modifier = Modifier.size(18.dp),
          )
        }
        OutlinedButton(
          onClick = onSetStartFromVideo,
          enabled = selectedCue != null,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text("Start", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
          onClick = onSetEndFromVideo,
          enabled = selectedCue != null,
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp),
        ) {
          Text("End", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}
