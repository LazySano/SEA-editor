package com.subtitleedit.android.subtitle

import android.content.Context
import com.subtitleedit.android.ui.editor.*
import com.subtitleedit.android.extensions.ExtensionApi
import android.net.Uri
import com.subtitleedit.android.ui.theme.SeaPreferences
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupOptions(
  val includeProjects: Boolean = true,
  val includeAutosaves: Boolean = true,
  val includeFonts: Boolean = true,
  val includeExtensions: Boolean = true,
  val includePrefs: Boolean = true,
) {
  fun selectedCount(): Int = listOf(
    includeProjects,
    includeAutosaves,
    includeFonts,
    includeExtensions,
    includePrefs,
  ).count { it }
}

internal data class BackupRestoreSummary(
  val autosavesRestored: Int,
  val fontsRestored: Int,
  val projectsRestored: Int,
  val extensionsRestored: Int,
  val prefsRestored: Int,
  val tabs:List<EditorUiState>,
)

internal object CloudBackupManager {
  private val portableSettings=setOf("cps","autoSeek","autosave","appearance","themeAccent","customColorArgb","uiScale","language")
  private val ALLOWED_PREFS = setOf(
    "sea.xml",
    "history.xml",
    "sea-extension-state.xml",
    "terms.xml",
    "review.xml",
    "workspace_layout_v1.xml",
    "tag-bank.xml",
    "style-shortcuts.xml",
  )

  fun defaultBackupFileName(): String {
    val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
    return "SEA-Editor-Backup-$stamp.zip"
  }

  fun getBackupOptions(context: Context): BackupOptions {
    val p = context.getSharedPreferences("cloud_sync", Context.MODE_PRIVATE)
    return BackupOptions(
      includeProjects = p.getBoolean("opt_projects", true),
      includeAutosaves = p.getBoolean("opt_autosaves", true),
      includeFonts = p.getBoolean("opt_fonts", true),
      includeExtensions = p.getBoolean("opt_extensions", true),
      includePrefs = p.getBoolean("opt_prefs", true),
    )
  }

  fun saveBackupOptions(context: Context, options: BackupOptions) {
    context.getSharedPreferences("cloud_sync", Context.MODE_PRIVATE).edit()
      .putBoolean("opt_projects", options.includeProjects)
      .putBoolean("opt_autosaves", options.includeAutosaves)
      .putBoolean("opt_fonts", options.includeFonts)
      .putBoolean("opt_extensions", options.includeExtensions)
      .putBoolean("opt_prefs", options.includePrefs)
      .apply()
  }

  fun exportBackupZip(
    context: Context,
    destUri: Uri,
    currentDocument: SubtitleDocument? = null,
    encoding: TextEncodingOption = TextEncodingOption.UTF8_BOM,
    fallbackStyle: AssStyleConfig = AssStyleConfig(),
    options: BackupOptions = getBackupOptions(context),
  ): Int {
    val (archive,count)=exportBackupZipToCache(context,currentDocument,encoding,fallbackStyle,options)
    try {
      val stream=context.contentResolver.openOutputStream(destUri,"wt") ?: error("Unable to open destination file")
      stream.use { out->archive.inputStream().use { it.copyTo(out) } }
      return count
    } finally { archive.delete() }
  }

  fun exportBackupZipToCache(
    context: Context,
    currentDocument: SubtitleDocument? = null,
    encoding: TextEncodingOption = TextEncodingOption.UTF8_BOM,
    fallbackStyle: AssStyleConfig = AssStyleConfig(),
    options: BackupOptions = getBackupOptions(context),
  ): Pair<File, Int> {
    val dir = File(context.cacheDir, "backups").apply {
      mkdirs()
      listFiles()?.filter { it.isFile && System.currentTimeMillis()-it.lastModified()>86400000L }?.forEach { it.delete() }
    }
    val outFile = File.createTempFile("SEA-Backup-", ".zip", dir)
    try {
      val count = exportBackupZipToStream(context, outFile.outputStream(), currentDocument, encoding, fallbackStyle, options)
      check(count>0)
      return outFile to count
    }catch(e:Throwable){outFile.delete();throw e}
  }

  private fun exportBackupZipToStream(
    context: Context,
    stream: java.io.OutputStream,
    currentDocument: SubtitleDocument?,
    encoding: TextEncodingOption,
    fallbackStyle: AssStyleConfig,
    options: BackupOptions,
  ): Int {
    var count = 0
    ZipOutputStream(stream.buffered()).use { zip ->
      if (options.includeAutosaves) {
        count += addDirToZip(zip, AutosaveManager.getAutosaveDir(context), "autosave")
      }
      if (options.includeFonts) {
        count += addDirToZip(zip, FontManager.getFontsDir(context), "fonts")
      }
      if (options.includeProjects) {
        count += addDirToZip(zip, File(context.noBackupFilesDir, "projects-v1"), "projects-v1")
        if (currentDocument != null && currentDocument.cues.isNotEmpty()) {
          val styleOverride = if (currentDocument.format == SubtitleFormat.ASS && currentDocument.assHeader == null) fallbackStyle else null
          val text = SubtitleSerializer.serialize(currentDocument, currentDocument.format, styleOverride)
          val bytes = BatchConvertTools.encodeText(text, encoding)
          val name = currentDocument.fileName.ifBlank { "untitled.${currentDocument.format.extension}" }
          zip.putNextEntry(ZipEntry("current/"+name.substringAfterLast('/').substringAfterLast(92.toChar()).ifBlank { "untitled.ass" }))
          zip.write(bytes)
          zip.closeEntry()
          count++
        }
      }
      if (options.includeExtensions) {
        count += addDirToZip(zip, File(context.noBackupFilesDir, "sea-extensions"), "sea-extensions")
      }
      if (options.includePrefs) {
        for(name in ALLOWED_PREFS) {
          val entries=context.getSharedPreferences(name.removeSuffix(".xml"),0).all
            .filterKeys { name!="sea.xml" || it in portableSettings }
          if(entries.isEmpty())continue
          zip.putNextEntry(ZipEntry("prefs/$name"))
          val xml=android.util.Xml.newSerializer()
          xml.setOutput(zip,"UTF-8")
          xml.startDocument("UTF-8",true)
          xml.startTag(null,"map")
          for((key,value) in entries){
            val tag=when(value){
              is Boolean->"boolean"
              is Int->"int"
              is Long->"long"
              is Float->"float"
              is String->"string"
              is Set<*>->"set"
              else->continue
            }
            xml.startTag(null,tag).attribute(null,"name",key)
            when(value){
              is String->xml.text(value)
              is Set<*>->value.filterIsInstance<String>().forEach { xml.startTag(null,"string").text(it).endTag(null,"string") }
              else->xml.attribute(null,"value",value.toString())
            }
            xml.endTag(null,tag)
          }
          xml.endTag(null,"map")
          xml.endDocument()
          xml.flush()
          zip.closeEntry()
          count++
        }
      }
    }
    require(count>0)
    return count
  }

  fun restoreBackupZip(context: Context, sourceUri: Uri): BackupRestoreSummary {
    val stream = context.contentResolver.openInputStream(sourceUri)
      ?: error("Unable to open backup file")
    return restoreBackupZipFromStream(context, stream)
  }

  fun restoreBackupZipFromFile(context: Context, sourceFile: File): BackupRestoreSummary =
    restoreBackupZipFromStream(context, sourceFile.inputStream())

  internal fun copyLimited(input:java.io.InputStream,out:java.io.OutputStream,limit:Long):Long {
    val buffer=ByteArray(32768)
    var total=0L
    while(true){
      val n=input.read(buffer)
      if(n<0)return total
      total+=n
      require(total<=limit)
      out.write(buffer,0,n)
    }
  }

  @Synchronized
  private fun restoreBackupZipFromStream(context: Context, stream: java.io.InputStream): BackupRestoreSummary {
    val stage=File(context.cacheDir,"restore-"+java.util.UUID.randomUUID())
    val limit=256L*1024*1024
    var remaining=limit
    val files=linkedMapOf<String,File>()
    try {
      ZipInputStream(stream.buffered()).use { zip ->
        while(true){
          val entry=zip.nextEntry ?: break
          val path=entry.name
          require(path.length<=512 && '\\' !in path && path.none { it.isISOControl() })
          val segments=path.trimEnd('/').split('/')
          require(segments.all { it.isNotBlank() && it!=".." && it!="." })
          if(entry.isDirectory){require(zip.read()==-1);continue}
          require(segments.size==2 && files.size<4096 && path !in files)
          val (folder,name)=segments
          val file=File(stage,path)
          require(file.canonicalPath.startsWith(stage.canonicalPath+File.separator))
          require(when(folder){
            "prefs" -> name in ALLOWED_PREFS
            "projects-v1" -> name=="tabs.json" || name.matches(Regex("[a-f0-9-]{36}[.]zip"))
            "sea-extensions" -> name.endsWith(".json")
            "fonts" -> file.extension.lowercase() in setOf("ttf","otf","ttc")
            "autosave","current" -> true
            else -> false
          })
          file.parentFile!!.mkdirs()
          val cap=when(folder){
            "prefs","sea-extensions" -> 4L*1024*1024
            "fonts" -> 32L*1024*1024
            else -> limit
          }
          file.outputStream().use { remaining-=copyLimited(zip,it,minOf(remaining,cap)) }
          files[path]=file
        }
      }
      require(files.isNotEmpty())
      // Check nested session archives before deserializing any drafts.
      var expanded=limit
      for((path,file) in files){
        if(path.startsWith("projects-v1/") && file.extension=="zip"){
          ZipInputStream(file.inputStream().buffered()).use { zip ->
            var entries=0
            while(zip.nextEntry!=null){
              require(++entries<=256)
              expanded-=copyLimited(zip,object:java.io.OutputStream(){
                override fun write(b:Int){}
                override fun write(b:ByteArray,off:Int,len:Int){}
              },minOf(expanded,32L*1024*1024))
            }
          }
        }
        if(path.startsWith("sea-extensions/")){
          val ext=file.inputStream().use { ExtensionApi.parse(ExtensionApi.bounded(it)) }
          require(file.name==ext.id+".json")
        }
      }
      val projects=File(stage,"projects-v1")
      val tabs=if(projects.exists()){
        val index=org.json.JSONObject(File(projects,"tabs.json").readText()).getJSONArray("tabs")
        require(index.length()<=128)
        val ids=(0 until index.length()).map { index.getJSONObject(it).getString("id") }
        require(ids.distinct().size==ids.size)
        SessionFiles(context.applicationContext as android.app.Application,projects).restore(true).second.map { it.state }
      }else emptyList()
      val settings=files.filterKeys { it.startsWith("prefs/") }.values.map { readPreferences(context,it) }
      var autosaves=0
      var fonts=0
      var extensions=0
      for((path,file) in files){
        val target=when(path.substringBefore('/')){
          "autosave","current" -> {
            autosaves++
            File(AutosaveManager.getAutosaveDir(context),if(path.startsWith("current/")) "restored-"+file.name else file.name)
          }
          "fonts" -> {fonts++;File(FontManager.getFontsDir(context),file.name)}
          "sea-extensions" -> {
            extensions++
            File(File(context.noBackupFilesDir,"sea-extensions").apply { mkdirs() },file.name)
          }
          else -> continue
        }
        val atomic=android.util.AtomicFile(target)
        val out=atomic.startWrite()
        try {file.inputStream().use { it.copyTo(out) };atomic.finishWrite(out)}
        catch(e:Throwable){atomic.failWrite(out);throw e}
      }
      settings.forEach { check(it.commit()) }
      if(settings.isNotEmpty())android.os.Handler(android.os.Looper.getMainLooper()).post { SeaPreferences.initialize(context.applicationContext) }
      return BackupRestoreSummary(autosaves,fonts,tabs.size,extensions,settings.size,tabs)
    }finally {stage.deleteRecursively()}
  }

  private fun readPreferences(context:Context,file:File):android.content.SharedPreferences.Editor {
    val prefs=context.getSharedPreferences(file.nameWithoutExtension,0)
    val editor=prefs.edit()
    val xml=android.util.Xml.newPullParser()
    val raw=file.readText()
    require(!raw.contains("<!DOCTYPE",true))
    xml.setInput(raw.reader())
    while(xml.next()!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT){
      if(xml.eventType!=org.xmlpull.v1.XmlPullParser.START_TAG || xml.depth!=2) continue
      val key=xml.getAttributeValue(null,"name") ?: continue
      if(file.name=="sea.xml" && key !in portableSettings)continue
      val v=xml.getAttributeValue(null,"value")
      val expected=when(key){
        "uiScale"->"float"
        "cps","customColorArgb"->"int"
        "autosave","autoSeek"->"boolean"
        "appearance","themeAccent","language"->"string"
        else->null
      }
      if(file.name=="sea.xml" && expected!=xml.name)continue
      if(file.name=="sea-extension-state.xml" && xml.name!="boolean")continue
      if(file.name=="workspace_layout_v1.xml" && xml.name!="string")continue
      when(xml.name){
        "string"->editor.putString(key,xml.nextText())
        "int"->editor.putInt(key,v.toInt())
        "long"->editor.putLong(key,v.toLong())
        "boolean"->editor.putBoolean(key,v.toBooleanStrict())
        "float"->editor.putFloat(key,v.toFloat().also { require(it.isFinite()) })
        "set"->{
          val values=mutableSetOf<String>()
          while(xml.next()!=org.xmlpull.v1.XmlPullParser.END_DOCUMENT){
            if(xml.depth==2 && xml.eventType==org.xmlpull.v1.XmlPullParser.END_TAG)break
            if(xml.eventType==org.xmlpull.v1.XmlPullParser.START_TAG && xml.name=="string")values.add(xml.nextText())
          }
          editor.putStringSet(key,values)
        }
      }
    }
    return editor
  }

  private fun addDirToZip(zip: ZipOutputStream, dir: File, prefix: String): Int {
    if (!dir.isDirectory) return 0
    var count = 0
    dir.listFiles()?.forEach { file ->
      if (file.isFile && !file.name.endsWith(".new") && !file.name.endsWith(".bak")) {
        zip.putNextEntry(ZipEntry("$prefix/${file.name}"))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
        count++
      }
    }
    return count
  }
}
