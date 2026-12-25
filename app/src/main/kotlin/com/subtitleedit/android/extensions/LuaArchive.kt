package com.subtitleedit.android.extensions

import java.io.InputStream
import java.util.zip.ZipInputStream

internal data class LuaSource(val text:String,val libraries:Map<String,String> = emptyMap())

internal object LuaArchive {
  // Never extract an archive to disk. Bound compressed bytes and every expanded entry, even ignored files.
  fun read(input:InputStream):LuaSource {
    val stream=input.buffered()
    stream.mark(4)
    val zip=stream.read()==80 && stream.read()==75 && stream.read()==3 && stream.read()==4
    stream.reset()
    if(!zip) return LuaSource(ExtensionApi.bounded(stream))
    val data=ByteArray(1024*1024+1)
    var length=0
    while(length<data.size) {
      val count=stream.read(data,length,data.size-length)
      if(count<0) break
      require(count>0)
      length+=count
    }
    require(length<data.size)
    val sources=linkedMapOf<String,String>()
    var remaining=1024*1024
    var entries=0
    ZipInputStream(data.inputStream(0,length)).use { archive ->
      while(true) {
        val entry=archive.nextEntry ?: break
        val name=entry.name.replace('\\','/')
        require(++entries<=100 && name.length<=256 && !name.startsWith("/") && ".." !in name.split('/'))
        val bytes=java.io.ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true) {
          val count=archive.read(buffer)
          if(count<0) break
          remaining-=count
          require(remaining>=0 && count>0)
          bytes.write(buffer,0,count)
        }
        if(name.endsWith(".lua",true) && !name.startsWith("__MACOSX/")) {
          require(sources.size<13 && bytes.size()<=ExtensionApi.LIMIT && name !in sources)
          sources[name]=ExtensionApi.bounded(bytes.toByteArray().inputStream())
        }
      }
    }
    val candidates=sources.filterValues { it.contains("register_macro") || it.contains("register_filter") }
    val main=sources.keys.singleOrNull() ?: candidates.keys.singleOrNull()
      ?: sources.keys.singleOrNull { it.substringAfterLast('/').equals("main.lua",true) }
      ?: throw ExtensionFailure("Pick a ZIP with one entry script or main.lua.",
        "اختر أرشيفًا فيه سكربت رئيسي واحد أو ملف main.lua.")
    val script=sources.remove(main)!!
    val root=main.substringBeforeLast('/',"").let { if(it.isEmpty()) "" else "$it/" }
    val libs=mutableMapOf<String,String>()
    for((file,text) in sources) {
      val path=file.removePrefix(root).substringAfter("include/").dropLast(4)
      val key=path.replace('/','.')
      require(key.matches(Regex("[A-Za-z0-9_.-]{1,100}")) && libs.put(key,text)==null)
    }
    return LuaSource(script,libs)
  }
}
