package com.subtitleedit.android.subtitle

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream

/**
 * Mirrors app-generated files (updates, imported fonts, auto backups) into a
 * user-accessible `Downloads/SEA-Editor/<Subfolder>/` directory so they remain
 * easy to find and survive app uninstalls.
 */
object AppStorage {
  const val ROOT_FOLDER = "SEA-Editor"
  const val SUBFOLDER_UPDATES = "Updates"
  const val SUBFOLDER_FONTS = "Fonts"
  const val SUBFOLDER_AUTO_BACKUPS = "Auto Backups"

  fun saveBytesToPublicFolder(
    context: Context,
    subfolder: String,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ): Boolean {
    return writeToPublicFolder(context, subfolder, fileName, mimeType) { out ->
      out.write(bytes)
    }
  }

  fun saveFileToPublicFolder(
    context: Context,
    subfolder: String,
    fileName: String,
    mimeType: String,
    sourceFile: File,
  ): Boolean {
    return writeToPublicFolder(context, subfolder, fileName, mimeType) { out ->
      sourceFile.inputStream().use { input -> input.copyTo(out) }
    }
  }

  private fun writeToPublicFolder(
    context: Context,
    subfolder: String,
    fileName: String,
    mimeType: String,
    writer: (OutputStream) -> Unit,
  ): Boolean {
    if (fileName.isBlank() || fileName in listOf(".", "..") || fileName.any { it == '/' || it == '\\' || it.isISOControl() }) return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      runCatching {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$ROOT_FOLDER/$subfolder/"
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
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
          },
        ) ?: return@runCatching false

        resolver.openOutputStream(targetUri, "wt")?.use(writer) != null
      }.getOrDefault(false)
    } else {
      @Suppress("DEPRECATION")
      runCatching {
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val subDir = File(downloadsDir, "$ROOT_FOLDER/$subfolder")
        if (!subDir.exists()) subDir.mkdirs()
        File(subDir, fileName).outputStream().use(writer)
        true
      }.getOrDefault(false)
    }
  }
}
