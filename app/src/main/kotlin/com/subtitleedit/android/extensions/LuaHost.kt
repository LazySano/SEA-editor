package com.subtitleedit.android.extensions

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import com.subtitleedit.android.subtitle.*
import kotlinx.serialization.json.*

internal object LuaHost {
  private fun JsonObject.field(key:String)=getValue(key).jsonPrimitive.content
  private val comment=Regex("""(?im)^[ \t]*Comment:[^\r\n]*""")
  fun comments(header:String)=comment.findAll(header).map { it.value }.toList()

  fun parseComments(header:String):List<SubtitleCue> {
    val lines=comments(header)
    if(lines.isEmpty()) return emptyList()
    require(lines.size<=300 && lines.sumOf { it.length }<=64000)
    val format=header.substringAfter("[Events]","").lines().firstOrNull { it.startsWith("Format:",true) }
    require(format?.substringAfter(':')?.split(',')?.map { it.trim().lowercase() }==SubtitleParser.eventFields)
    return lines.map { line ->
      val v=line.substringAfter(':').trimStart().split(',',limit=10)
      require(v.size==10)
      val fields=SubtitleParser.eventFields.zip(v).toMap()-setOf("text","start","end","style")
      SubtitleCue(0,0,requireNotNull(TimeUtils.parseTimestamp(v[1])),requireNotNull(TimeUtils.parseTimestamp(v[2])),v[9],v[3],fields)
    }
  }

  fun encodeComment(r:JsonObject):String {
    fun int(k:String)=r.field(k).toInt().also { require(it in 0..99999) }
    fun str(k:String)=r.field(k).also { require(it.length<=256 && it.none { ch -> ch.isISOControl() || ch==',' }) }
    val start=r.field("start_time").toLong()
    val end=r.field("end_time").toLong()
    require(start>=0 && end in start..359999990L)
    val text=r.field("text")
    require(text.length<=8192 && text.none { it=='\r'||it=='\n'||it=='\u0000' })
    return "Comment: "+listOf(int("layer"),TimeUtils.formatAss(start),TimeUtils.formatAss(end),str("style"),
      str("actor"),int("margin_l"),int("margin_r"),int("margin_t"),str("effect"),text).joinToString(",")
  }

  fun replaceComments(header:String,old:List<String>,next:List<String>,review:MutableList<String>):String {
    require(next.size<=300)
    if(old==next) return header
    for(i in 0 until maxOf(old.size,next.size)) {
      if(old.getOrNull(i)==next.getOrNull(i)) continue
      old.getOrNull(i)?.let { review.add("− $it") }
      next.getOrNull(i)?.let { review.add("+ $it") }
    }
    return (comment.replace(header,"").trimEnd()+"\n"+next.joinToString("\n")).trimEnd()
  }

  fun info(header:String)=JsonArray(header.lineSequence().take(100).filter {
    it.substringBefore(':').trim().lowercase() in setOf("playresx","playresy","wrapstyle","scaledborderandshadow","scripttype","ycbcr matrix")
  }.map { line -> buildJsonObject {
    put("class","info")
    put("section","[Script Info]")
    put("key",line.substringBefore(':').trim())
    put("value",line.substringAfter(':').trim())
    put("raw",line)
  } }.toList())

  private fun measure(values:JsonArray):JsonArray {
    fun number(i:Int)=values[i].jsonPrimitive.float.also { require(it.isFinite()) }
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    val flags=(if(number(2)!=0f) Typeface.BOLD else 0) or (if(number(3)!=0f) Typeface.ITALIC else 0)
    paint.typeface=Typeface.create(values[0].jsonPrimitive.content.take(128),flags)
    paint.textSize=number(1).coerceIn(1f,1000f)
    val x=number(4).coerceIn(0f,2000f)/100f
    val y=number(5).coerceIn(0f,2000f)/100f
    val text=values[7].jsonPrimitive.content
    require(text.length<=8192)
    val extra=number(6).coerceIn(-3600f,3600f)*(text.codePointCount(0,text.length)-1).coerceAtLeast(0)
    val metrics=paint.fontMetrics
    return buildJsonArray {
      add((paint.measureText(text)+extra)*x)
      add((metrics.descent-metrics.ascent)*y)
      add(metrics.descent*y)
      add(metrics.leading*y)
    }
  }

  fun run(context:Context,ext:Extension,input:JsonObject,options:Map<String,Int>):String {
    val metrics=mutableMapOf<String,JsonElement>()
    repeat(4) {
      val data=JsonObject(input+("metrics" to JsonObject(metrics))).toString()
      val raw=ExtensionRuntime.studio(context,ext,data,options)
      val requests=Json.parseToJsonElement(raw).jsonObject["measure"]?.jsonArray ?: return raw
      require(metrics.size+requests.size<=512)
      for(request in requests) {
        val obj=request.jsonObject
        metrics[obj.field("key")]=measure(obj.getValue("values").jsonArray)
      }
    }
    throw ExtensionFailure("Reduce the selection for text measurement.","قلّل التحديد لقياس النصوص.")
  }
}
