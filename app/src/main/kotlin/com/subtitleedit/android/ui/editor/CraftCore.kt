package com.subtitleedit.android.ui.editor

import kotlin.math.*
import java.util.Locale

internal object CraftCore {
  fun decimal(n:Float)=String.format(Locale.US,"%.3f",n).trimEnd('0').trimEnd('.')
  fun times(raw:String,lastFrame:Int):List<Long> {
    val lines=raw.trimStart('\uFEFF').lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toList()
    require(lines.size in 1..500000)
    if(!lines[0].startsWith("Assume ",true)) {
      val out=lines.map { it.toDouble().also { v -> require(v in 0.0..359999990.0) }.roundToLong() }
      require((1..out.lastIndex).all { out[it]>out[it-1] })
      return out
    }
    val ranges=lines.drop(1).map {
      val v=it.split(",").map { n -> n.trim() }
      require(v.size==3)
      Triple(v[0].toInt(),v[1].toInt(),v[2].toDouble())
    }
    val n=max(lastFrame,ranges.maxOfOrNull { it.second } ?: 0)
    require(n in 1..499999)
    val rate=lines[0].substringAfter(' ').trim().toDouble()
    val rates=DoubleArray(n+1){rate}
    var prev=-1
    for((a,b,r) in ranges){
      require(a>prev && b>=a && b<=n)
      rates.fill(r,a,b+1)
      prev=b
    }
    var ms=0.0
    return rates.map { fps ->
      require(fps in 0.01..1000.0 && ms<=359999990)
      ms.roundToLong().also { ms+=1000.0/fps }
    }
  }
  fun frame(times:List<Long>,ms:Long):Int {
    val found=times.binarySearch(ms)
    return if(found>=0) found else (-found-2).coerceAtLeast(0)
  }
  fun nearest(times:List<Long>,ms:Long,radius:Long):Long {
    if(times.isEmpty())return ms
    val i=frame(times,ms)
    return listOfNotNull(times[i],times.getOrNull(i+1)).minBy { abs(ms-it) }.takeIf { abs(ms-it)<=radius } ?: ms
  }
  data class Part(val text:String,val cs:Int,val type:String="k")
  fun parts(text:String,total:Int):List<Part> {
    val hits=Regex("""\{([^{}]*?)\\(kf|ko|K|k)(\d+)([^{}]*)\}""").findAll(text).toList()
    if(hits.isNotEmpty()) return hits.mapIndexed { i,m ->
      val rest=m.groupValues[1]+m.groupValues[4]
      val value=(if(i==0) text.take(m.range.first) else "")+(if(rest.isEmpty()) "" else "{$rest}")+
        text.substring(m.range.last+1,hits.getOrNull(i+1)?.range?.first ?: text.length)
      Part(value,m.groupValues[3].toIntOrNull()?.coerceIn(0,35999999) ?: 0,m.groupValues[2])
    }
    val words=Regex("""\S+\s*""").findAll(text).map { it.value }.toList()
    val list=if(words.isNotEmpty() && '{' !in text && words.joinToString("")==text && words.size<=total) words else listOf(text)
    return list.mapIndexed { i,w -> Part(w,((i+1L)*total/list.size-i.toLong()*total/list.size).toInt()) }
  }
  fun render(items:List<Part>)=items.joinToString("") { "{\\"+it.type+it.cs+"}"+it.text }
  fun boundary(items:List<Part>,index:Int,cs:Int):List<Part> {
    if(index !in 0 until items.lastIndex) return items
    val sum=items[index].cs+items[index+1].cs
    if(sum<2) return items
    val first=cs.coerceIn(1,sum-1)
    return items.toMutableList().apply {
      this[index]=this[index].copy(cs=first)
      this[index+1]=this[index+1].copy(cs=sum-first)
    }
  }
  fun override(text:String,tag:String):String {
    if(tag.isEmpty()) return text
    val remove=Regex("""\\(move|pos|org|iclip|clip|fad|fade)\(""").findAll(tag).map { it.groupValues[1] }.toSet()
    val cleaned=Regex("""\{[^{}]*\}""").replace(text) { m ->
      var block=m.value
      for(group in listOf("move|pos","org","iclip|clip","fad|fade")) {
        if(group.split('|').any { it in remove }) block=block.replace(Regex("""\\(?:$group)\([^()]*\)"""),"")
      }
      block.takeUnless { it=="{}" }.orEmpty()
    }
    val first=Regex("""^(?:\{[^{}]*\})*""").find(cleaned)!!.value
    return first+"{"+tag+"}"+cleaned.drop(first.length)
  }

  fun svg(raw:String):String {
    val d=Regex("""\bd\s*=\s*["']([^"']+)""").find(raw)?.groupValues?.get(1) ?: raw
    val re=Regex("""[a-zA-Z]|[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?""")
    require(d.length<=32000 && re.replace(d,"").all { it.isWhitespace() || it==',' })
    val tokens=re.findAll(d).map { it.value }.toList()
    var i=0
    var op=' '
    var x=0.0
    var y=0.0
    var sx=x
    var sy=y
    require(tokens.first().uppercase()=="M")
    return buildString {
      while(i<tokens.size){
        if(tokens[i][0].isLetter()) op=tokens[i++].single()
        fun num(base:Double)=tokens[i++].toDouble()+if(op.isLowerCase()) base else 0.0
        fun point(a:Double,b:Double) {
          require(abs(a)<=100000 && abs(b)<=100000)
          append(" "+a.roundToInt()+" "+b.roundToInt())
        }
        val c=op.uppercaseChar()
        append(when(c){'M'->" m"; 'C'->" b"; else->" l"})
        when(c){
          'Z'->{ x=sx;y=sy;op=' ' }
          'H'->x=num(x)
          'V'->y=num(y)
          'M','L','C'->{
            if(c=='C') repeat(2){point(num(x),num(y))}
            x=num(x);y=num(y)
            if(c=='M'){sx=x;sy=y;op=if(op=='m') 'l' else 'L'}
          }
          else->error("SVG M L H V C Z")
        }
        point(x,y)
      }
    }.trim()
  }
}
