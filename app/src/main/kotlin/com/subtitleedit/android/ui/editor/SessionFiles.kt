@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package com.subtitleedit.android.ui.editor

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import com.subtitleedit.android.subtitle.*
import java.io.File
import java.io.OutputStream
import java.lang.ref.WeakReference
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream

@Serializable
private data class Draft(
  val document: SubtitleDocument,
  val original: List<SubtitleCue>,
  val originalName: String?,
  val fonts: List<String>,
  val preview: String? = null,
)

@Serializable
internal data class TabInfo(
  val id: String, val source: String?, val video: String?, val position: Long,
  val selected: Long?, val encoding: String, val translate: Boolean,
  val rtl: Boolean, val hideTags: Boolean, val showVideo: Boolean,
  val style: AssStyleConfig,
)

@Serializable
private data class SessionIndex(val active: String, val tabs: List<TabInfo>)

internal data class TabSnapshot(val info: TabInfo, val state: EditorUiState)

internal class SessionFiles(private val app: Application, private val dir:File = File(app.noBackupFilesDir,"projects-v1")) {
  private val index = AtomicFile(File(dir,"tabs.json"))
  private val json = Json { ignoreUnknownKeys = true }
  private class Saved(state: EditorUiState) {
    val document = WeakReference(state.document)
    val original = WeakReference(state.originalCues)
    val name = state.originalFileName
  }
  private val written = mutableMapOf<String,Saved>()

  fun exists() = index.baseFile.isFile
  private fun file(id: String): File {
    require(id.matches(Regex("[a-f0-9-]{36}")))
    return File(dir, "$id.zip")
  }

  private fun atomic(file: AtomicFile, block: (OutputStream) -> Unit) {
    val stream = file.startWrite()
    try {
      block(stream)
      file.finishWrite(stream)
    } catch (e: Throwable) {
      file.failWrite(stream)
      throw e
    }
  }

  // Playback and cursor updates only change the small index. No video is copied.
  fun save(active: String, snapshots: List<TabSnapshot>) {
    if (snapshots.isEmpty()) {
      index.delete()
    } else {
      for ((info,state) in snapshots) {
        val last = written[info.id]
        if (last != null && last.document.get() === state.document && last.original.get() === state.originalCues &&
          last.name == state.originalFileName) continue
        val doc = state.document
        atomic(AtomicFile(file(info.id))) { out ->
          val wrapper = object : java.io.FilterOutputStream(out) { override fun close() = flush()
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b,off,len)
          }
          ZipOutputStream(wrapper.buffered()).use { zip ->
            zip.setLevel(1)
            zip.putNextEntry(ZipEntry("project.json"))
            json.encodeToStream(Draft(doc.copy(embeddedFonts = emptyMap()), state.originalCues,
              state.originalFileName, doc.embeddedFonts.keys.toList(), doc.originalAss), zip)
            zip.closeEntry()
            doc.embeddedFonts.values.forEachIndexed { i, bytes ->
              zip.putNextEntry(ZipEntry("font-$i"))
              zip.write(bytes)
              zip.closeEntry()
            }
          }
        }
        written[info.id] = Saved(state)
      }
      atomic(index) { json.encodeToStream(SessionIndex(active,snapshots.map { it.info }),it) }
    }
    val keep = snapshots.map { file(it.info.id).name }.toSet()
    dir.listFiles()?.filter { it.extension == "zip" && it.name !in keep }?.forEach {
      written.remove(it.nameWithoutExtension)
      it.delete()
    }
  }

  fun restore(importing:Boolean=false): Pair<String,List<TabSnapshot>> {
    val stored = index.openRead().use { json.decodeFromStream<SessionIndex>(it) }
    val result = stored.tabs.map { info ->
      val draft = ZipInputStream(AtomicFile(file(info.id)).openRead().buffered()).use { zip ->
        check(zip.nextEntry?.name == "project.json")
        val data = json.decodeFromStream<Draft>(zip)
        val fonts = linkedMapOf<String,ByteArray>()
        data.fonts.forEachIndexed { i,name ->
          check(zip.nextEntry?.name == "font-$i")
          fonts[name] = zip.readBytes()
        }
        data.copy(document = data.document.copy(embeddedFonts = fonts).also { it.originalAss = data.preview })
      }
      var selected: Long? = null
      val cues = draft.document.cues.map { old ->
        val id = SubtitleParser.nextId()
        if (old.id == info.selected) selected = id
        old.copy(id = id)
      }
      val doc = draft.document.copy(cues = cues).also { it.originalAss = draft.preview }
      val video = if(importing)null else info.video?.let(Uri::parse)?.takeIf { uri ->
        runCatching { app.contentResolver.openAssetFileDescriptor(uri,"r")?.use { true } == true }.getOrDefault(false)
      }
      TabSnapshot(info, EditorUiState(document = doc, selectedCueId = selected ?: cues.firstOrNull()?.id,
        videoUri = video, playbackPositionMs = info.position, showVideoPanel = info.showVideo,
        encoding = TextEncodingOption.entries.firstOrNull { it.name == info.encoding } ?: TextEncodingOption.UTF8_BOM,
        assStyleConfig = info.style, isRtlMode = info.rtl, hideAssTags = info.hideTags,
        originalFileName = draft.originalName, originalCues = draft.original, isTranslationMode = info.translate))
    }
    return stored.active to result
  }
}
