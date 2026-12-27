package com.subtitleedit.android.subtitle

import android.content.Context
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

data class BackupRestoreSummary(
  val autosavesRestored: Int,
  val fontsRestored: Int,
  val projectsRestored: Int,
  val extensionsRestored: Int,
  val prefsRestored: Int,
)

object CloudBackupManager {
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
    val stream = context.contentResolver.openOutputStream(destUri)
      ?: error("Unable to open destination file")
    return exportBackupZipToStream(context, stream, currentDocument, encoding, fallbackStyle, options)
  }

  fun exportBackupZipToCache(
    context: Context,
    currentDocument: SubtitleDocument? = null,
    encoding: TextEncodingOption = TextEncodingOption.UTF8_BOM,
    fallbackStyle: AssStyleConfig = AssStyleConfig(),
    options: BackupOptions = getBackupOptions(context),
  ): Pair<File, Int> {
    val dir = File(context.cacheDir, "backups").apply {
      if (exists()) listFiles()?.forEach { it.delete() } else mkdirs()
    }
    val outFile = File(dir, defaultBackupFileName())
    val count = exportBackupZipToStream(context, outFile.outputStream(), currentDocument, encoding, fallbackStyle, options)
    return outFile to count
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
          zip.putNextEntry(ZipEntry("current/$name"))
          zip.write(bytes)
          zip.closeEntry()
          count++
        }
      }
      if (options.includeExtensions) {
        count += addDirToZip(zip, File(context.noBackupFilesDir, "sea-extensions"), "sea-extensions")
      }
      if (options.includePrefs) {
        val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        if (prefsDir.isDirectory) {
          prefsDir.listFiles()?.filter { it.isFile && it.name in ALLOWED_PREFS }?.forEach { file ->
            zip.putNextEntry(ZipEntry("prefs/${file.name}"))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            count++
          }
        }
      }
    }
    return count
  }

  fun restoreBackupZip(context: Context, sourceUri: Uri): BackupRestoreSummary {
    val stream = context.contentResolver.openInputStream(sourceUri)
      ?: error("Unable to open backup file")
    return restoreBackupZipFromStream(context, stream)
  }

  fun restoreBackupZipFromFile(context: Context, sourceFile: File): BackupRestoreSummary =
    restoreBackupZipFromStream(context, sourceFile.inputStream())

  private fun restoreBackupZipFromStream(context: Context, stream: java.io.InputStream): BackupRestoreSummary {
    var autosaves = 0
    var fonts = 0
    var projects = 0
    var extensions = 0
    var prefs = 0
    val autosaveDir = AutosaveManager.getAutosaveDir(context)
    val fontsDir = FontManager.getFontsDir(context)
    val projectsDir = File(context.noBackupFilesDir, "projects-v1").apply { if (!exists()) mkdirs() }
    val extensionsDir = File(context.noBackupFilesDir, "sea-extensions").apply { if (!exists()) mkdirs() }
    val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs").apply { if (!exists()) mkdirs() }

    ZipInputStream(stream.buffered()).use { zip ->
      while (true) {
        val entry = zip.nextEntry ?: break
        if (entry.isDirectory) {
          zip.closeEntry()
          continue
        }
        val name = entry.name.replace('\\', '/')
        if (name.contains("..")) {
          zip.closeEntry()
          continue
        }
        val baseName = name.substringAfterLast('/')
        if (baseName.isBlank()) {
          zip.closeEntry()
          continue
        }
        when {
          name.startsWith("autosave/") -> {
            val out = File(autosaveDir, baseName)
            out.outputStream().use { zip.copyTo(it) }
            autosaves++
          }
          name.startsWith("fonts/") -> {
            val ext = baseName.substringAfterLast('.', "").lowercase()
            if (ext in setOf("ttf", "otf", "ttc")) {
              val out = File(fontsDir, baseName)
              out.outputStream().use { zip.copyTo(it) }
              fonts++
            }
          }
          name.startsWith("projects-v1/") -> {
            val out = File(projectsDir, baseName)
            out.outputStream().use { zip.copyTo(it) }
            projects++
          }
          name.startsWith("sea-extensions/") -> {
            val rel = name.removePrefix("sea-extensions/").trimStart('/')
            if (rel.isNotBlank()) {
              val out = File(extensionsDir, rel)
              out.parentFile?.mkdirs()
              out.outputStream().use { zip.copyTo(it) }
              extensions++
            }
          }
          name.startsWith("prefs/") && baseName in ALLOWED_PREFS -> {
            val out = File(prefsDir, baseName)
            out.outputStream().use { zip.copyTo(it) }
            prefs++
          }
        }
        zip.closeEntry()
      }
    }
    if (prefs > 0) {
      SeaPreferences.initialize(context)
    }
    return BackupRestoreSummary(autosaves, fonts, projects, extensions, prefs)
  }

  private fun addDirToZip(zip: ZipOutputStream, dir: File, prefix: String): Int {
    if (!dir.isDirectory) return 0
    var count = 0
    dir.listFiles()?.forEach { file ->
      if (file.isDirectory) {
        count += addDirToZip(zip, file, "$prefix/${file.name}")
      } else if (file.isFile) {
        zip.putNextEntry(ZipEntry("$prefix/${file.name}"))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
        count++
      }
    }
    return count
  }
}
