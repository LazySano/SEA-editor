package com.subtitleedit.android.extensions

import com.subtitleedit.android.subtitle.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream

@Serializable
internal data class Extension(
  val api: Int,
  val id: String,
  val version: Int,
  val name: String,
  val author: String,
  val description: String,
  val engine: String,
  val permissions: List<String>,
  val script: String? = null,
  val endpoint: String? = null,
  val request: String? = null,
  val controls: List<Control> = emptyList(),
  val nameAr: String? = null,
  val descriptionAr: String? = null,
  val modules: Map<String,String> = emptyMap(),
) {
  val timing get() = engine == "timing"
  val layers get() = engine == "ass-layers"
  val remote get() = endpoint != null
}

internal class ExtensionFailure(val en: String, val ar: String) : Exception(en)
internal data class Preview(val source: SubtitleDocument, val changes: Map<Long,String>, val additions: List<SubtitleCue> = emptyList(),
                            val retimed: Map<Long,SubtitleCue> = emptyMap(), val revised: SubtitleDocument? = null,
                            val review: List<String> = emptyList()) {
  val count get() = review.size + additions.size + changes.size + retimed.size
  fun applyToSource() = revised ?: source.copy(cues = source.cues.map { cue ->
    retimed[cue.id] ?: changes[cue.id]?.let { cue.copy(text = it) } ?: cue
  } + additions)
}

@Serializable
internal data class Line(val index: Int, val startMs: Long, val endMs: Long, val parts: List<String>,
                         val style: String, val layer: Int, val syllables: List<Syllable>)

internal object ExtensionApi {
  const val LIMIT = 131072
  private val identifier = Regex("[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+")
  private val invalid = Regex("""[\u0000-\u001F\u007F\u202A-\u202E\u2066-\u2069]""")
  private val tags = Regex("""\{[^}]*\}|<[^>\r\n]*>|\\[Nhn]|\r\n|[\r\n]""")
  private val drawing = Regex("""\\p[1-9]""")
  private val markup = Regex("""[{}<>]|\\[Nnh]""")

  fun bounded(input: InputStream): String {
    val buffer = ByteArray(LIMIT+1)
    var size = 0
    while (size < buffer.size) {
      val n = input.read(buffer,size,buffer.size-size)
      if (n < 0) break
      require(n > 0)
      size += n
    }
    require(size <= LIMIT)
    return buffer.decodeToString(0,size,throwOnInvalidSequence = true).removePrefix("\uFEFF")
  }

  fun parse(raw: String): Extension {
    require(raw.toByteArray().size <= LIMIT)
    val ext = Json.decodeFromString<Extension>(raw)
    if (ext.api !in 1..2) throw ExtensionFailure("Unsupported extension API. Expected 1 or 2.","واجهة الإضافة غير مدعومة. المطلوب API 1 أو 2.")
    require(ext.id.length <= 64 && identifier.matches(ext.id) && ext.version > 0)
    for (label in listOfNotNull(ext.name,ext.author,ext.nameAr))
      require(label.isNotBlank() && label.length <= 64 && !invalid.containsMatchIn(label))
    for (desc in listOfNotNull(ext.description,ext.descriptionAr))
      require(desc.isNotBlank() && desc.length <= 256 && !invalid.containsMatchIn(desc))
    require(ext.controls.size <= 8 && ext.controls.map { it.key }.distinct().size == ext.controls.size)
    for (control in ext.controls) {
      require(control.key.matches(Regex("[a-z][a-z0-9_]{0,31}")))
      require(control.min >= -16384 && control.max <= 16384 && control.min < control.max && control.initial in control.min..control.max)
      listOfNotNull(control.label,control.labelAr).forEach {
        require(it.isNotBlank() && it.length <= 48 && !invalid.containsMatchIn(it))
      }
    }
    if(ext.modules.isNotEmpty()) {
      require(ext.api==2 && ext.engine=="automation4" && ext.modules.size<=12)
      require(ext.modules.keys.all { it.matches(Regex("[A-Za-z0-9_.-]{1,100}")) })
    }
    if (ext.api == 2) {
      require(ext.engine in setOf("automation4","studio") && !ext.script.isNullOrBlank())
      require(ext.endpoint == null && ext.request == null)
      require(ext.permissions.firstOrNull()=="ass.write" && ext.permissions.distinct()==ext.permissions)
      require(ext.permissions.drop(1).all { it in setOf("frames.read","ocr.read","audio.read","file.read","model.read") })
      if (ext.engine=="automation4") require(ext.permissions.size==1 && ext.controls.isEmpty())
      return ext
    }
    val capability = when (ext.engine) {
      "timing" -> "timing.write"
      "ass-layers" -> "ass.generate"
      "javascript" -> "text.write"
      else -> error("Unsupported engine")
    }
    require(!ext.script.isNullOrBlank())
    if (ext.endpoint == null) require(ext.permissions == listOf(capability) && ext.request == null)
    else {
      require(ext.permissions == listOf(capability,"network.post") && !ext.request.isNullOrBlank())
      val uri = java.net.URI(ext.endpoint)
      require(ext.endpoint.length <= 256 && uri.scheme == "https" && uri.host != null &&
        uri.host.matches(Regex("[a-z0-9.-]+[.][a-z]{2,}")) && uri.port == -1 && uri.rawUserInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null && uri.rawPath.matches(Regex("[a-zA-Z0-9_./~-]*")))
    }
    return ext
  }

  private fun editable(text: String): List<IntRange> {
    if (drawing.containsMatchIn(text)) return emptyList()
    val ranges = mutableListOf<IntRange>()
    var from = 0
    fun add(end: Int) {
      if (end > from) {
        val fragment = text.substring(from,end)
        if (fragment.isNotBlank() && !markup.containsMatchIn(fragment) && !invalid.containsMatchIn(fragment))
          ranges.add(from until end)
      }
    }
    for (match in tags.findAll(text)) {
      add(match.range.first)
      from = match.range.last + 1
    }
    add(text.length)
    return ranges
  }

  fun lines(doc: SubtitleDocument, ids: Set<Long>?): List<Line> {
    val result = mutableListOf<Line>()
    var chars = 0
    for (cue in doc.cues) {
      if (ids != null && cue.id !in ids) continue
      chars += cue.text.length
      if (chars > 64000 || cue.text.length > 8192 || result.size >= 500)
        throw ExtensionFailure("Select fewer lines (500 lines / 64k characters).","حدّد عددًا أقل من السطور (500 سطر / 64 ألف محرف).")
      val parts = editable(cue.text).map { cue.text.substring(it) }
      if (parts.isNotEmpty()) result.add(Line(cue.index,cue.startTimeMs,cue.endTimeMs,parts,cue.styleName,
        cue.assFields["layer"]?.toIntOrNull() ?: 0,LayerApi.syllables(cue)))
    }
    if (result.isEmpty()) throw ExtensionFailure("No editable dialogue.","لا توجد سطور حوار قابلة للتعديل.")
    require(Json.encodeToString(result).toByteArray().size <= LIMIT)
    return result
  }

  fun preview(doc: SubtitleDocument, lines: List<Line>, output: List<List<String>>): Preview {
    require(lines.size == output.size)
    val byIndex = doc.cues.associateBy { it.index }
    require(byIndex.size == doc.cues.size)
    val changes = linkedMapOf<Long,String>()
    var total = 0
    lines.forEachIndexed { i, line ->
      val cue = byIndex.getValue(line.index)
      val ranges = editable(cue.text)
      val parts = output[i]
      require(parts.size == ranges.size && parts.size == line.parts.size)
      val text = buildString {
        var last = 0
        for ((j,range) in ranges.withIndex()) {
          val part = parts[j]
          require(cue.text.substring(range) == line.parts[j])
          require(part.isNotBlank() && !invalid.containsMatchIn(part) && !markup.containsMatchIn(part))
          part.encodeToByteArray(throwOnInvalidSequence = true)
          append(cue.text,last,range.first)
          append(part)
          last = range.last + 1
        }
        append(cue.text,last,cue.text.length)
      }
      total += text.length
      require(text.length <= 8192 && total <= LIMIT)
      require(tags.findAll(text).map { it.value }.toList() == tags.findAll(cue.text).map { it.value }.toList())
      if (text != cue.text) changes[cue.id] = text
    }
    return Preview(doc,changes)
  }
}
