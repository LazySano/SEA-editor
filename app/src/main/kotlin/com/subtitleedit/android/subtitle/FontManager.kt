package com.subtitleedit.android.subtitle

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import java.io.File

data class AppFontEntry(
  val name: String,
  val file: File,
)

object FontManager {
  private const val FONTS_DIR_NAME = "fonts"
  private val SUPPORTED_EXTS = setOf("ttf", "otf", "ttc")

  fun getFontsDir(context: Context): File {
    val dir = File(context.filesDir, FONTS_DIR_NAME)
    if (!dir.exists()) {
      dir.mkdirs()
    }
    return dir
  }

  fun listAppFonts(context: Context): List<AppFontEntry> {
    val dir = getFontsDir(context)
    return dir.listFiles()
      ?.filter { it.isFile && it.extension.lowercase() in SUPPORTED_EXTS }
      ?.sortedBy { it.nameWithoutExtension.lowercase() }
      ?.map { file ->
        AppFontEntry(
          name = file.nameWithoutExtension,
          file = file,
        )
      }
      ?: emptyList()
  }

  fun importFont(context: Context, uri: Uri): AppFontEntry? {
    val rawName = queryDisplayName(context, uri) ?: return null
    val ext = rawName.substringAfterLast('.', "").lowercase()
    val safeExt = if (ext in SUPPORTED_EXTS) ext else "ttf"
    val baseName = rawName.substringBeforeLast('.').ifBlank { "CustomFont" }
    val sanitizedBase = baseName.replace(Regex("""[^a-zA-Z0-9._ -]"""), "_").trim()
    val destFile = File(getFontsDir(context), "$sanitizedBase.$safeExt")

    context.contentResolver.openInputStream(uri)?.use { input ->
      destFile.outputStream().use { output ->
        input.copyTo(output)
      }
    } ?: return null

    // Verify Android can load the font file; delete if invalid
    return try {
      Typeface.createFromFile(destFile)
      AppStorage.saveFileToPublicFolder(
        context = context,
        subfolder = AppStorage.SUBFOLDER_FONTS,
        fileName = destFile.name,
        mimeType = "application/octet-stream",
        sourceFile = destFile,
      )
      AppFontEntry(name = destFile.nameWithoutExtension, file = destFile)
    } catch (_: Throwable) {
      destFile.delete()
      null
    }
  }

  fun deleteFont(context: Context, fontName: String): Boolean {
    val entry = listAppFonts(context).firstOrNull { it.name.equals(fontName, ignoreCase = true) }
      ?: return false
    return entry.file.delete()
  }

  fun loadComposeFontFamily(context: Context, fontName: String): FontFamily? {
    val entry = listAppFonts(context).firstOrNull {
      it.name.equals(fontName, ignoreCase = true)
    } ?: return null
    return try {
      FontFamily(Typeface.createFromFile(entry.file))
    } catch (_: Throwable) {
      null
    }
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx != -1 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
  }
}
