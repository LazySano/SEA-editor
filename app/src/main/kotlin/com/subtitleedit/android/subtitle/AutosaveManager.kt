package com.subtitleedit.android.subtitle

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

data class AutosaveEntry(
  val fileName: String,
  val file: File,
  val lastModifiedMs: Long,
)

object AutosaveManager {
  private const val AUTOSAVE_DIR_NAME = "autosave"

  fun autosaveFileName(originalFileName: String, format: SubtitleFormat): String {
    val base = originalFileName.substringBeforeLast('.').ifBlank { "untitled" }
    val cleanBase = if (base.endsWith("_autosave")) base else "${base}_autosave"
    return "$cleanBase.${format.extension}"
  }

  fun getAutosaveDir(context: Context): File {
    val dir = File(context.filesDir, AUTOSAVE_DIR_NAME)
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  fun saveAutosave(
    context: Context,
    document: SubtitleDocument,
    encoding: TextEncodingOption,
    fallbackStyle: AssStyleConfig,
    customTreeUri: Uri? = null,
  ) {
    val fileName = autosaveFileName(document.fileName, document.format)
    val styleOverride = if (document.format == SubtitleFormat.ASS && document.assHeader == null) {
      fallbackStyle
    } else {
      null
    }
    val text = SubtitleSerializer.serialize(document, document.format, styleOverride)
    val bytes = BatchConvertTools.encodeText(text, encoding)

    // 1. Always keep internal copy for instant in-app restore
    val internalFile = File(getAutosaveDir(context), fileName)
    internalFile.writeBytes(bytes)

    // 2. Write to user-chosen SAF folder if configured, otherwise to Downloads/SEA-Editor/Auto Backups/
    if (customTreeUri != null) {
      runCatching {
        val dir = DocumentFile.fromTreeUri(context, customTreeUri) ?: return@runCatching
        val existing = dir.findFile(fileName)
        val target = existing ?: dir.createFile("application/octet-stream", fileName) ?: return@runCatching
        context.contentResolver.openOutputStream(target.uri)?.use { out ->
          out.write(bytes)
        }
      }
    } else {
      AppStorage.saveBytesToPublicFolder(
        context = context,
        subfolder = AppStorage.SUBFOLDER_AUTO_BACKUPS,
        fileName = fileName,
        mimeType = "application/octet-stream",
        bytes = bytes,
      )
    }
  }

  fun listAutosaves(context: Context): List<AutosaveEntry> {
    return getAutosaveDir(context).listFiles()
      ?.filter { it.isFile }
      ?.sortedByDescending { it.lastModified() }
      ?.map { AutosaveEntry(it.name, it, it.lastModified()) }
      ?: emptyList()
  }

  fun deleteAutosave(entry: AutosaveEntry): Boolean = entry.file.delete()
}
