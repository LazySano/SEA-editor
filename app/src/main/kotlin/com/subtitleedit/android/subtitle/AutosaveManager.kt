package com.subtitleedit.android.subtitle

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File

data class AutosaveEntry(
  val fileName: String,
  val file: File,
  val lastModifiedMs: Long,
)

object AutosaveManager {
  private const val AUTOSAVE_DIR_NAME = "autosave"
  private const val PUBLIC_SUBFOLDER = "SubtitleEdit"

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

    // 2. Write to user-chosen SAF folder if configured, otherwise to Documents/SubtitleEdit/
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
      saveToPublicDocuments(context, fileName, bytes)
    }
  }

  private fun saveToPublicDocuments(context: Context, fileName: String, bytes: ByteArray) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      runCatching {
        val resolver = context.contentResolver
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$PUBLIC_SUBFOLDER/"
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf(fileName, relativePath)

        val existingUri = resolver.query(
          collection,
          arrayOf(MediaStore.MediaColumns._ID),
          selection,
          selectionArgs,
          null,
        )?.use { cursor ->
          if (cursor.moveToFirst()) {
            val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
            ContentUris.withAppendedId(collection, id)
          } else {
            null
          }
        }

        val targetUri = existingUri ?: resolver.insert(
          collection,
          ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
          },
        ) ?: return@runCatching

        resolver.openOutputStream(targetUri)?.use { out ->
          out.write(bytes)
        }
      }
    } else {
      @Suppress("DEPRECATION")
      runCatching {
        val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val subDir = File(docsDir, PUBLIC_SUBFOLDER)
        if (!subDir.exists()) subDir.mkdirs()
        File(subDir, fileName).writeBytes(bytes)
      }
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
