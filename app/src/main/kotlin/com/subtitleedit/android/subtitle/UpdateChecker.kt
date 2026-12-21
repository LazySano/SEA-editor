package com.subtitleedit.android.subtitle

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class UpdateSource(val label: String, val arabicLabel: String, val repoSlug: String) {
  OFFICIAL("Main · Stable (narutojawad)", "الرئيسي · مستقر (narutojawad)", "narutojawad/subtitle-editor-for-android"),
  SEA_EDITOR_FORK("Nightly · Alpha (LazySano)", "ليلي · ألفا (LazySano)", "LazySano/SEA-editor"),
}

data class AppReleaseInfo(
  val tagName: String,
  val versionName: String,
  val releaseNotes: String,
  val apkDownloadUrl: String?,
  val apkName: String?,
  val htmlUrl: String,
  val isNewer: Boolean,
  val isPreRelease: Boolean = false,
)

object UpdateChecker {
  const val DEFAULT_GITHUB_REPO = "narutojawad/subtitle-editor-for-android"

  fun fetchReleases(
    currentVersion: String,
    repoSlug: String = DEFAULT_GITHUB_REPO,
  ): List<AppReleaseInfo> {
    val apiUrl = "https://api.github.com/repos/$repoSlug/releases?per_page=10"
    val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = 10_000
      readTimeout = 10_000
      setRequestProperty("Accept", "application/vnd.github+json")
      setRequestProperty("User-Agent", "SubtitleEditorForAndroid/$currentVersion")
    }

    val code = conn.responseCode
    if (code == 404) {
      error("Repository or releases not found on github.com/$repoSlug")
    }
    if (code !in 200..299) {
      error("GitHub API error ($code)")
    }

    val body = conn.inputStream.bufferedReader().use { it.readText() }
    val array = JSONArray(body)
    val results = mutableListOf<AppReleaseInfo>()
    for (i in 0 until array.length()) {
      results.add(parseReleaseJson(array.getJSONObject(i), currentVersion, repoSlug))
    }
    return results
  }

  fun checkLatestRelease(
    currentVersion: String,
    repoSlug: String = DEFAULT_GITHUB_REPO,
  ): AppReleaseInfo {
    val apiUrl = "https://api.github.com/repos/$repoSlug/releases?per_page=30"
    val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = 10_000
      readTimeout = 10_000
      setRequestProperty("Accept", "application/vnd.github+json")
      setRequestProperty("User-Agent", "SubtitleEditorForAndroid/$currentVersion")
    }

    val code = conn.responseCode
    if (code == 404) {
      error("No releases published yet on github.com/$repoSlug")
    }
    if (code !in 200..299) {
      error("GitHub API error ($code)")
    }

    val body = conn.inputStream.bufferedReader().use { it.readText() }
    val releases = org.json.JSONArray(body)
    val json = (0 until releases.length()).map { releases.getJSONObject(it) }
      .filter { !it.optBoolean("draft") && ("-" in currentVersion || !it.optBoolean("prerelease")) }
      .filter { it.optString("tag_name").matches(Regex("""v?\d+(?:\.\d+)+(?:-(?:alpha|beta|rc)\.?\d*)?""")) }
      .reduceOrNull { best, item ->
        if (isNewerVersion(item.getString("tag_name"), best.getString("tag_name"))) item else best
      } ?: error("No releases")
    return parseReleaseJson(json, currentVersion, repoSlug)
  }

  private fun parseReleaseJson(
    json: JSONObject,
    currentVersion: String,
    repoSlug: String,
  ): AppReleaseInfo {
    val tag = json.optString("tag_name", "0.0")
    val cleanVersion = tag.trimStart('v', 'V')
    val notes = json.optString("body", "")
    val htmlUrl = json.optString("html_url", "https://github.com/$repoSlug/releases")
    val isPre = json.optBoolean("prerelease", false)

    var apkUrl: String? = null
    var apkName: String? = null
    val assets = json.optJSONArray("assets")
    if (assets != null) {
      for (i in 0 until assets.length()) {
        val asset = assets.getJSONObject(i)
        val name = asset.optString("name", "")
        if (name.endsWith(".apk", ignoreCase = true)) {
          apkUrl = asset.optString("browser_download_url", null)
          apkName = name
          break
        }
      }
    }

    return AppReleaseInfo(
      tagName = tag,
      versionName = cleanVersion,
      releaseNotes = notes,
      apkDownloadUrl = apkUrl,
      apkName = apkName,
      htmlUrl = htmlUrl,
      isNewer = isNewerVersion(cleanVersion, currentVersion),
      isPreRelease = isPre,
    )
  }

  fun downloadApk(
    context: Context,
    downloadUrl: String,
    fileName: String,
    onProgress: (Float) -> Unit,
  ): File {
    val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
    val outFile = File(updatesDir, fileName.ifBlank { "update.apk" })
    val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
      instanceFollowRedirects = true
      connectTimeout = 15_000
      readTimeout = 30_000
    }
    val total = conn.contentLength.toLong().coerceAtLeast(1L)
    conn.inputStream.use { input ->
      outFile.outputStream().use { output ->
        val buf = ByteArray(16 * 1024)
        var downloaded = 0L
        while (true) {
          val n = input.read(buf)
          if (n <= 0) break
          output.write(buf, 0, n)
          downloaded += n
          onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
        }
      }
    }
    AppStorage.saveFileToPublicFolder(
      context = context,
      subfolder = AppStorage.SUBFOLDER_UPDATES,
      fileName = outFile.name,
      mimeType = "application/vnd.android.package-archive",
      sourceFile = outFile,
    )
    return outFile
  }

  fun launchApkInstaller(context: Context, apkFile: File) {
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      apkFile,
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }

  fun isNewerVersion(latest: String, current: String): Boolean {
    fun parts(v: String): List<Int> {
      val suffix = v.substringAfter('-', "")
      val stage = when {
        suffix.startsWith("alpha") -> 0
        suffix.startsWith("beta") -> 1
        suffix.startsWith("rc") -> 2
        else -> 3
      }
      val core = v.trimStart('v', 'V').substringBefore('-').split('.')
      return List(3) { core.getOrNull(it)?.toIntOrNull() ?: 0 } +
        listOf(stage, suffix.filter(Char::isDigit).toIntOrNull() ?: 0)
    }
    val a = parts(latest)
    val b = parts(current)
    return a.indices.firstOrNull { a[it] != b[it] }?.let { a[it] > b[it] } ?: false
  }
}
