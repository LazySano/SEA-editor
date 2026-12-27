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

data class BackupRestoreSummary(
  val autosavesRestored: Int,
  val fontsRestored: Int,
  val prefsRestored: Int,
)

object CloudBackupManager {
  private val ALLOWED_PREFS = setOf("sea.xml", "history.xml")

  fun defaultBackupFileName(): String {
    val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
    return "SEA-Editor-Backup-$stamp.zip"
  }

  fun exportBackupZip(context: Context, destUri: Uri): Int {
    var count = 0
    val stream = context.contentResolver.openOutputStream(destUri)
      ?: error("Unable to open destination file")
    ZipOutputStream(stream.buffered()).use { zip ->
      count += addDirToZip(zip, AutosaveManager.getAutosaveDir(context), "autosave")
      count += addDirToZip(zip, FontManager.getFontsDir(context), "fonts")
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
    return count
  }

  fun restoreBackupZip(context: Context, sourceUri: Uri): BackupRestoreSummary {
    var autosaves = 0
    var fonts = 0
    var prefs = 0
    val autosaveDir = AutosaveManager.getAutosaveDir(context)
    val fontsDir = FontManager.getFontsDir(context)
    val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs").apply { if (!exists()) mkdirs() }

    val stream = context.contentResolver.openInputStream(sourceUri)
      ?: error("Unable to open backup file")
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
    return BackupRestoreSummary(autosaves, fonts, prefs)
  }

  private fun addDirToZip(zip: ZipOutputStream, dir: File, prefix: String): Int {
    if (!dir.isDirectory) return 0
    var count = 0
    dir.listFiles()?.filter { it.isFile }?.forEach { file ->
      zip.putNextEntry(ZipEntry("$prefix/${file.name}"))
      file.inputStream().use { it.copyTo(zip) }
      zip.closeEntry()
      count++
    }
    return count
  }
}
