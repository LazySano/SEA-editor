package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.subtitleedit.android.subtitle.*
import io.github.peerless2012.ass.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged

// libass returns no frame for an empty interval. An unchanged frame instead
// refers to the last set of bitmaps and must keep them on screen.
internal fun AssRender.previewImages(ms: Long, previous: Array<AssTex>?): Array<AssTex>? {
  val frame = renderFrame(ms, AssTexType.BITMAP_RGBA) ?: return null
  return if (frame.changed == 0) previous else frame.images
}

@Composable
internal fun NativePreview(document: SubtitleDocument, position: Long, width: Int, height: Int,
                          storageWidth: Int, storageHeight: Int, modifier: Modifier) {
  val context = LocalContext.current.applicationContext
  val now by rememberUpdatedState(position)
  var images by remember { mutableStateOf<Array<AssTex>?>(null) }
  var failed by remember { mutableStateOf(false) }
  var retry by remember { mutableIntStateOf(0) }
  LaunchedEffect(document, width, height, storageWidth, storageHeight, retry) {
    failed = false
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
            track.readBuffer(document.previewScript().toByteArray())
            check(document.cues.isEmpty() || !track.getEvents().isNullOrEmpty())
            val renderer = library.createRender()
            try {
              renderer.setTrack(track)
              renderer.setStorageSize(storageWidth, storageHeight)
              renderer.setFrameSize(width, height)
              snapshotFlow { now }.distinctUntilChanged().collect { ms ->
                val next = renderer.previewImages(ms, images)
                ensureActive()
                images = next
              }
            } finally { renderer.release() }
          } finally { track.release() }
        } finally { library.release() }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: LinkageError) {
      android.util.Log.w("SEA", "libass unavailable", e)
      failed = true
      images = null
    } catch (e: Exception) {
      android.util.Log.w("SEA", "ASS preview failed", e)
      failed = true
      images = null
    }
  }
  if (images != null) Canvas(modifier) {
    drawIntoCanvas { canvas ->
      images?.forEach { part ->
        part.bitmap?.let { canvas.nativeCanvas.drawBitmap(it, part.x.toFloat(), part.y.toFloat(), null) }
      }
    }
  }
  if (failed) Box(modifier, contentAlignment = Alignment.Center) {
    Button(onClick = { retry++ }) { Text(tr("libass failed · Retry","تعذّر تشغيل libass · إعادة المحاولة")) }
  }
}
