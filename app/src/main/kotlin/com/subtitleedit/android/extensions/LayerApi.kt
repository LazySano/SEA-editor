package com.subtitleedit.android.extensions

import com.subtitleedit.android.subtitle.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class Control(val key: String, val label: String, val min: Int, val max: Int, val initial: Int,
                            val labelAr: String? = null)

@Serializable
internal data class ProjectInfo(val format: String, val width: Int, val height: Int, val styles: List<String>,
                                val positionMs: Long, val api: Int)

@Serializable
internal data class Syllable(val text: String, val startMs: Long, val endMs: Long, val tag: String)

@Serializable
private data class Timing(val startMs: Long, val endMs: Long, val style: String? = null, val layer: Int? = null)

@Serializable
private data class Layer(
  val source: Int, val layer: Int, val x: Int, val y: Int,
  val text: String? = null, val polygon: List<List<Int>>? = null,
  val startMs: Long? = null, val endMs: Long? = null,
  val style: String? = null, val anchor: Int = 5, val to: List<Int>? = null,
  val clip: List<Int>? = null, val fade: List<Int>? = null,
  val color: String? = null, val outlineColor: String? = null, val alpha: Int? = null,
  val size: Int? = null, val border: Int? = null, val shadow: Int? = null, val blur: Int? = null,
  val scaleX: Int? = null, val scaleY: Int? = null, val rotation: Int? = null,
  val rotateX: Int? = null, val rotateY: Int? = null, val endRotation: Int? = null,
)

internal object LayerApi {
  private val k = Regex("""\{[^}]*?\\(kf|ko|k|K)(\d+)[^}]*\}""")
  private val blocks = Regex("""\{[^}]*\}""")

  fun syllables(cue: SubtitleCue): List<Syllable> {
    val matches = k.findAll(cue.text).toList()
    var start = cue.startTimeMs
    return matches.mapIndexed { i,m ->
      val until = matches.getOrNull(i+1)?.range?.first ?: cue.text.length
      val end = start + (m.groupValues[2].toIntOrNull() ?: 0) * 10L
      val text = blocks.replace(cue.text.substring(m.range.last+1,until),"")
      Syllable(text,start,end,m.groupValues[1]).also { start = end }
    }
  }

  fun info(doc: SubtitleDocument, positionMs: Long = 0): ProjectInfo {
    val props = AegisubTools.parseScriptProperties(doc.assHeader)
    val style = doc.styles.firstOrNull()
    val width = if (doc.assHeader == null) style?.playResX ?: props.playResX else props.playResX
    val height = if (doc.assHeader == null) style?.playResY ?: props.playResY else props.playResY
    return ProjectInfo(doc.format.name,width,height,doc.styles.map { it.name },positionMs,1)
  }

  private fun validateTime(start: Long, end: Long, ass: Boolean) {
    require(start >= 0 && end in 1..359999990L && end - start >= if (ass) 10L else 1L)
  }

  private fun style(doc: SubtitleDocument, value: String): String {
    require(value.none { it == ',' || it.isISOControl() } && doc.styles.any { it.name == value })
    return value
  }

  fun timing(doc: SubtitleDocument, lines: List<Line>, raw: String): Preview {
    val results = Json.decodeFromString<List<Timing>>(raw)
    require(results.size == lines.size)
    val originals = doc.cues.associateBy { it.index }
    val changes = linkedMapOf<Long,SubtitleCue>()
    results.forEachIndexed { i,t ->
      val cue = originals.getValue(lines[i].index)
      validateTime(t.startMs,t.endMs,doc.format == SubtitleFormat.ASS)
      if (t.style != null || t.layer != null) require(doc.format == SubtitleFormat.ASS)
      val updated = cue.copy(startTimeMs = t.startMs, endTimeMs = t.endMs,
        styleName = t.style?.let { style(doc,it) } ?: cue.styleName,
        assFields = if (t.layer == null) cue.assFields else {
          require(t.layer in 0..999)
          cue.assFields + ("layer" to t.layer.toString())
        })
      if (updated != cue) changes[cue.id] = updated
    }
    return Preview(doc,emptyMap(),retimed = changes)
  }

  private fun rgb(color: String): String {
    require(color.matches(Regex("#[a-fA-F0-9]{6}")))
    return "&H" + color.substring(5) + color.substring(3,5) + color.substring(1,3) + "&"
  }

  fun preview(doc: SubtitleDocument, lines: List<Line>, raw: String): Preview {
    require(doc.format == SubtitleFormat.ASS && raw.toByteArray().size <= ExtensionApi.LIMIT)
    val layers = Json.decodeFromString<List<Layer>>(raw)
    require(layers.size <= 300)
    val allowed = lines.associateBy { it.index }
    val originals = doc.cues.associateBy { it.index }
    val additions = layers.mapIndexed { i,l ->
      val parent = allowed.getValue(l.source)
      val start = l.startMs ?: parent.startMs
      val end = l.endMs ?: parent.endMs
      validateTime(start,end,true)
      require(start >= parent.startMs && end <= parent.endMs)
      val range = -16384..16384
      require(l.layer in 0..999 && l.x in range && l.y in range && l.anchor in 1..9)
      require((l.text == null) != (l.polygon == null))
      val body = if (l.text != null) {
        require(l.text.isNotBlank() && l.text.length <= 512 && l.text.none { it.isISOControl() || it in "{}\\" })
        l.text
      } else {
        val polygon = requireNotNull(l.polygon)
        require(polygon.size in 3..64 && polygon.all { it.size == 2 && it.all { v -> v in -4096..4096 } })
        polygon.mapIndexed { p,point -> (if (p == 0) "m " else "l ") + point.joinToString(" ") }.joinToString(" ")
      }
      val tags = buildString {
        append("{\\an${l.anchor}")
        if (l.to == null) append("\\pos(${l.x},${l.y})")
        else {
          require(l.to.size == 2 && l.to.all { it in range })
          append("\\move(${l.x},${l.y},${l.to[0]},${l.to[1]})")
        }
        l.clip?.let {
          require(it.size == 4 && it.all { v -> v in range } && it[0] < it[2] && it[1] < it[3])
          append("\\clip(" + it.joinToString(",") + ")")
        }
        l.fade?.let {
          require(it.size == 2 && it.all { v -> v in 0..60000 } && it.sum() <= end-start)
          append("\\fad(" + it.joinToString(",") + ")")
        }
        l.color?.let { append("\\1c" + rgb(it)) }
        l.outlineColor?.let { append("\\3c" + rgb(it)) }
        l.alpha?.let { require(it in 0..255); append("\\alpha&H" + it.toString(16).padStart(2,'0') + "&") }
        fun tag(name: String, value: Int?, limits: IntRange) {
          if (value != null) { require(value in limits); append("\\$name$value") }
        }
        tag("fs",l.size,1..320)
        tag("bord",l.border,0..30)
        tag("blur",l.blur,0..12)
        tag("shad",l.shadow,0..30)
        tag("fscx",l.scaleX,1..400)
        tag("fscy",l.scaleY,1..400)
        tag("frz",l.rotation,-3600..3600)
        tag("frx",l.rotateX,-360..360)
        tag("fry",l.rotateY,-360..360)
        l.endRotation?.let { append("\\t("); tag("frz",it,-3600..3600); append(")") }
        if (l.polygon != null) append("\\p1")
        append("}")
      }
      SubtitleCue(SubtitleParser.nextId(),doc.cues.size+i+1,start,end,tags+body,
        l.style?.let { style(doc,it) } ?: originals.getValue(l.source).styleName,
        mapOf("layer" to l.layer.toString()))
    }
    return Preview(doc,emptyMap(),additions)
  }
}
