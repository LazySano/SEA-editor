package com.subtitleedit.android.extensions

import android.content.Context
import com.subtitleedit.android.subtitle.*
import kotlinx.serialization.json.*

internal data class StudioSession(val macro:Int=1,val answer:JsonObject?=null,val media:JsonObject=JsonObject(emptyMap()),
  val includeComments:Boolean=false,val answers:List<JsonObject> = emptyList(),val activeId:Long?=null,val report:((String)->Unit)?=null)
internal class StudioPrompt(val data:JsonObject):Exception()

internal object Studio {
  private fun JsonObject.s(k:String)=getValue(k).jsonPrimitive.content
  private fun JsonObject.n(k:String)=s(k).toDouble().also { require(it.isFinite()) }
  private fun JsonObject.i(k:String)=n(k).let { x -> x.toInt().also { require(it.toDouble()==x) } }
  private fun safe(s:String)=s.also { require(it.length<=256 && it.none { c->c==',' || c.isISOControl() }) }
  private fun response(raw:String):JsonObject {
    val r=Json.parseToJsonElement(raw).jsonObject
    r["error"]?.let {
      val reason=it.jsonPrimitive.content.filterNot(Char::isISOControl).take(160)
      throw ExtensionFailure("Check Lua dependencies or selection. $reason","راجع مكتبات Lua والتحديد. $reason")
    }
    r["prompt"]?.let { throw StudioPrompt(it.jsonObject) }
    return r
  }
  private fun modules(ext:Extension)=JsonObject(ext.modules.mapValues { JsonPrimitive(it.value) })
  fun macros(context:Context,ext:Extension):List<String> {
    val input=buildJsonObject { put("source",ext.script); put("modules",modules(ext)) }
    return response(ExtensionRuntime.studio(context,ext,input.toString(),emptyMap()))
      .getValue("names").jsonArray.map { it.jsonPrimitive.content.take(100) }
  }
  fun importLua(context:Context,raw:String,libs:Map<String,String> = emptyMap()):Extension {
    val id=java.security.MessageDigest.getInstance("SHA-256").digest((raw+if(libs.isEmpty()) "" else libs.toSortedMap().toString()).toByteArray())
      .take(12).joinToString("") { "%02x".format(it) }
    val ext=Extension(2,"lua.$id",1,"Lua","Automation 4","Lua macro","automation4",listOf("ass.write"),raw,modules=libs)
    val names=macros(context,ext)
    return ExtensionApi.parse(Json.encodeToString(Extension.serializer(),ext.copy(name=names.first().take(64),
      description="Lua · "+names.joinToString(" / ").take(235))))
  }

  private val fields="name fontname fontsize color1 color2 color3 color4 bold italic underline strikeout scale_x scale_y spacing angle borderstyle outline shadow align margin_l margin_r margin_t encoding".split(" ")
  private val section=Regex("""(?ims)^\[V4\+ Styles]\s*.*?(?=^\[|\z)""")
  private fun styleRows(header:String):List<JsonObject> {
    val lines=requireNotNull(section.find(header)).value.lines()
    val fmt=lines.first { it.startsWith("Format:",true) }
    val standard=AssStyleConfig().toAssHeader().lines().first { it.startsWith("Format:",true) }
    require(fmt.filterNot(Char::isWhitespace).equals(standard.filterNot(Char::isWhitespace),true))
    return lines.filter { it.startsWith("Style:",true) }.map { line ->
      val cols=line.substringAfter(':').split(',').map { it.trim() }
      require(cols.size==fields.size)
      buildJsonObject {
        put("class","style")
        fields.forEachIndexed { i,k ->
          val v=cols[i]
          when(i) {
            0,1,in 3..6 -> put(k,v)
            in 7..10 -> put(k,v.toInt()!=0)
            else -> put(k,v.toDouble())
          }
        }
        put("margin_b",cols[21].toInt())
      }
    }
  }
  private fun styleLine(r:JsonObject)="Style: "+fields.mapIndexed { i,k ->
    when(i) {
      0,1 -> safe(r.s(k)).also { require(it.isNotBlank()) }
      in 3..6 -> r.s(k).also { require(it.matches(Regex("""(?i)&H[0-9a-f]{1,8}&?|-?\d{1,10}"""))) }
      in 7..10 -> if(r.getValue(k).jsonPrimitive.boolean) "-1" else "0"
      else -> {
        val n=r.n(k)
        require(when(i) {
          2 -> n in 0.1..1000.0
          11,12 -> n in 0.0..2000.0
          13,14 -> n in -3600.0..3600.0
          15 -> n==1.0 || n==3.0
          16,17 -> n in 0.0..100.0
          18 -> r.i(k) in 1..9
          else -> r.i(k) in 0..99999
        })
        if(n==n.toInt().toDouble()) n.toInt().toString() else n.toString()
      }
    }
  }.joinToString(",")

  private val nums=mapOf("layer" to "layer","margin_l" to "marginl","margin_r" to "marginr","margin_t" to "marginv")
  private val words=mapOf("actor" to "name","effect" to "effect")
  private fun row(c:SubtitleCue)=buildJsonObject {
    put("class","dialogue")
    put("text",c.text.replace("\n","\\N"))
    put("start_time",c.startTimeMs)
    put("end_time",c.endTimeMs)
    put("style",c.styleName)
    put("comment",false)
    for((k,key) in words) put(k,c.assFields[key].orEmpty())
    for((k,key) in nums) put(k,c.assFields[key]?.toIntOrNull() ?: 0)
    put("margin_b",c.assFields["marginv"]?.toIntOrNull() ?: 0)
  }

  fun preview(context:Context,ext:Extension,doc:SubtitleDocument,ids:Set<Long>?,options:Map<String,Int>,
              position:Long,session:StudioSession):Preview {
    if(doc.format!=SubtitleFormat.ASS) throw ExtensionFailure("Open ASS first.","افتح ملف ASS أولًا.")
    if(ext.permissions.size>1 && ext.permissions.drop(1).any {
      (when(it) { "audio.read" -> "peaks"; else -> it.substringBefore('.') }) !in session.media
    }) throw ExtensionFailure("Approve required inputs.","وافق على المدخلات المطلوبة.")
    val cues=doc.cues.filter { ids==null || it.id in ids }
    if(cues.size !in 1..500) throw ExtensionFailure("Select 1–500 cues.","حدّد من سطر واحد إلى 500 سطر.")
    val header=doc.assHeader ?: doc.styles.first().toAssHeader(doc.styles)
    val styles=try { styleRows(header) } catch (_:Exception) {
      throw ExtensionFailure("Expected a standard ASS V4+ style header.","يلزم ملف ASS بترويسة أنماط V4+ قياسية.")
    }
    val lua=ext.engine=="automation4"
    val withComments=lua && session.includeComments
    val comments=if(withComments) LuaHost.parseComments(header).map { c ->
      JsonObject(row(c)+("comment" to JsonPrimitive(true)))
    } else emptyList()
    val rows=JsonArray(styles+comments+cues.map(::row))
    require(rows.toString().toByteArray().size<=ExtensionApi.LIMIT)
    val input=buildJsonObject {
      put("rows",rows)
      put("project",Json.encodeToJsonElement(ProjectInfo.serializer(),LayerApi.info(doc,position).copy(api=2)))
      put("selection",JsonArray(cues.indices.map { JsonPrimitive(styles.size+comments.size+it+1) }))
      put("options",JsonObject(options.mapValues { JsonPrimitive(it.value) }))
      put("media",session.media)
      put("macro",session.macro)
      if(lua) {
        put("source",ext.script)
        put("modules",modules(ext))
        put("answers",JsonArray(session.answers))
        put("active",styles.size+comments.size+1+cues.indexOfFirst { it.id==session.activeId }.coerceAtLeast(0))
        if(withComments || ext.script.orEmpty().contains("karaskel")) put("info",LuaHost.info(header))
      }
      session.answer?.let { put("answer",it) }
    }
    val result=response(if(lua) LuaHost.run(context,ext,input,options)
      else ExtensionRuntime.studio(context,ext,input.toString(),options))
    result["console"]?.jsonPrimitive?.content?.let { session.report?.invoke(it.take(4096)) }
    val output=result.getValue("rows").jsonArray.map { it.jsonObject }
    require(output.all { it.s("class") in setOf("style","dialogue") })
    val newStyles=output.filter { it.s("class")=="style" }
    val (returnedComments,events)=output.filter { it.s("class")=="dialogue" }
      .partition { it["comment"]?.jsonPrimitive?.booleanOrNull==true }
    if(returnedComments.isNotEmpty() && !withComments) throw ExtensionFailure(
      "Enable ASS comments to use templates.","فعّل تعليقات ASS لتشغيل القوالب.")
    require(newStyles.size in 1..256 && events.size<=cues.size+300)
    val names=newStyles.map { it.s("name").lowercase() }
    require(names.distinct().size==names.size)
    val review=mutableListOf<String>()
    val styleLines=newStyles.map(::styleLine)
    val oldLines=styles.map(::styleLine)
    val styleHeader=if(oldLines==styleLines) header else {
      val block=section.find(header)!!
      val format=block.value.lines().first { it.startsWith("Format:",true) }
      for(line in oldLines-styleLines.toSet()) review.add("− $line")
      for(line in styleLines-oldLines.toSet()) review.add("+ $line")
      require(review.isNotEmpty())
      val notes=block.value.lines().filter { it.trimStart().startsWith(";") }
      header.replaceRange(block.range,(listOf("[V4+ Styles]",format)+notes+styleLines).joinToString("\n")+"\n\n")
    }
    val newHeader=if(withComments) LuaHost.replaceComments(styleHeader,comments.map(LuaHost::encodeComment),
      returnedComments.map(LuaHost::encodeComment),review) else styleHeader
    val updated=events.mapIndexed { i,r ->
      val old=cues.getOrNull(i)
      val text=r.s("text")
      require(text.length<=8192 && text.none { it=='\r'||it=='\n'||it=='\u0000' })
      val start=r.i("start_time").toLong()
      val end=r.i("end_time").toLong()
      require(start>=0 && end in start+10..359999990L && r["comment"]?.jsonPrimitive?.booleanOrNull!=true)
      val style=safe(r.s("style"))
      require(style.lowercase() in names || style==old?.styleName)
      val meta=old?.assFields.orEmpty().toMutableMap()
      val before=old?.let(::row)
      for((k,key) in nums) {
        val value=r.i(k)
        require(value in 0..99999)
        if(before?.i(k)!=value) meta[key]=value.toString()
      }
      for((k,key) in words) if(before?.s(k)!=r.s(k)) meta[key]=safe(r.s(k))
      SubtitleCue(old?.id ?: SubtitleParser.nextId(),old?.index ?: 0,start,end,
        if(before?.s("text")==text) requireNotNull(old).text else text,style,meta)
    }
    fun summary(c:SubtitleCue)=listOf(c.startTimeMs,c.endTimeMs,c.styleName,c.assFields,c.text).joinToString(" · ")
    for(i in 0 until maxOf(cues.size,updated.size)) {
      val a=cues.getOrNull(i)
      val b=updated.getOrNull(i)
      if(a!=b) review.add(listOfNotNull(a?.let { "− #"+it.index+" "+summary(it) },b?.let { "+ "+summary(it) }).joinToString("\n"))
    }
    val slots=cues.mapIndexed { i,c -> c.id to i }.toMap()
    val final=doc.cues.flatMap { c ->
      val i=slots[c.id]
      when {
        i==null -> listOf(c)
        i==cues.lastIndex -> updated.drop(i)
        else -> listOfNotNull(updated.getOrNull(i))
      }
    }.mapIndexed { i,c -> c.copy(index=i+1) }
    require(final.isNotEmpty())
    val removed=styles.map { it.s("name").lowercase() }-names.toSet()
    require(final.none { it.styleName.lowercase() in removed })
    val next=if(newHeader==header) doc.copy(cues=final)
      else doc.copy(cues=final,assHeader=newHeader,styles=AssStyleConfig.parseFromAssHeader(newHeader))
    return Preview(doc,emptyMap(),revised=next,review=review)
  }
}
