package com.subtitleedit.android.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.subtitleedit.android.subtitle.*
import io.github.peerless2012.ass.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun NativePreview(document: SubtitleDocument, position: Long, width: Int, height: Int,
                          storageWidth: Int, storageHeight: Int, modifier: Modifier): Boolean {
  val context = LocalContext.current.applicationContext
  val now by rememberUpdatedState(position)
  var images by remember { mutableStateOf<Array<AssTex>?>(null) }
  var ready by remember { mutableStateOf(false) }
  LaunchedEffect(document, width, height, storageWidth, storageHeight) {
    ready = false
    images = null
    if (width <= 0 || height <= 0) return@LaunchedEffect
    try {
      withContext(Dispatchers.IO) {
        val library = Ass()
        try {
          FontManager.getFontsDir(context).listFiles()?.filter { it.isFile }?.forEach {
            ensureActive()
            library.addFont(it.name, it.readBytes())
          }
          document.embeddedFonts.forEach { (name, bytes) ->
            ensureActive()
            library.addFont(name, bytes)
          }
          val track = library.createTrack()
          try {
            track.readBuffer(SubtitleSerializer.serialize(document, SubtitleFormat.ASS).toByteArray())
            check(document.cues.isEmpty() || !track.getEvents().isNullOrEmpty())
            val renderer = library.createRender()
            try {
              renderer.setTrack(track)
              renderer.setStorageSize(storageWidth, storageHeight)
              renderer.setFrameSize(width, height)
              snapshotFlow { now }.distinctUntilChanged().collect { ms ->
                val frame = renderer.renderFrame(ms, AssTexType.BITMAP_RGBA)
                ensureActive()
                if (frame != null && (frame.changed != 0 || !ready)) images = frame.images
                ready = true
              }
            } finally { renderer.release() }
          } finally { track.release() }
        } finally { library.release() }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: LinkageError) {
      android.util.Log.w("SEA", "libass unavailable", e)
      ready = false
    } catch (e: Exception) {
      android.util.Log.w("SEA", "ASS preview failed", e)
      ready = false
    }
  }
  if (ready) Canvas(modifier) {
    drawIntoCanvas { canvas ->
      images?.forEach { part ->
        part.bitmap?.let { canvas.nativeCanvas.drawBitmap(it, part.x.toFloat(), part.y.toFloat(), null) }
      }
    }
  }
  return ready
}
