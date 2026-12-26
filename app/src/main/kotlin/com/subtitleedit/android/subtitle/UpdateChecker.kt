package com.subtitleedit.android.subtitle

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider

import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
  val tagName: String,
  val versionName: String,
  val releaseNotes: String,
  val apkDownloadUrl: String?,
  val apkName: String?,
  val htmlUrl: String,
  val isNewer: Boolean,
  val preview: Boolean,
)

enum class UpdateSource(val slug: String) {
  SEA(UpdateChecker.DEFAULT_GITHUB_REPO),
  ORIGINAL("narutojawad/SEA-Editor");

  val url get() = "https://github.com/$slug"
}

object UpdateChecker {
  const val DEFAULT_GITHUB_REPO = "LazySano/SEA-editor"

  fun fetchReleases(currentVersion: String, source: UpdateSource): List<AppReleaseInfo> {
    val repoSlug = source.slug
    val apiUrl = "https://api.github.com/repos/$repoSlug/releases?per_page=30"
    val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = 10_000
      readTimeout = 10_000
      setRequestProperty("Accept", "application/vnd.github+json")
      setRequestProperty("User-Agent", "SubtitleEditorForAndroid/$currentVersion")
    }

    return try {
      check(conn.responseCode in 200..299)
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      parseReleases(body, currentVersion, source)
    } finally {
      conn.disconnect()
    }
  }

  internal fun trustedAsset(tag:String,url:String?):String? {
    val prefix=UpdateSource.SEA.url+"/releases/download/$tag/"
    if(url==null || !url.startsWith(prefix)) return null
    val name=url.removePrefix(prefix)
    if(!Regex("""(?i)sea[-_.]?editor(?:[-_.][a-z0-9]+)*\.apk""").matches(name))return null
    if(Regex("debug|unsigned|unaligned|androidtest|arm64|armeabi|x86|v7a|v8a",RegexOption.IGNORE_CASE).containsMatchIn(name))return null
    return name
  }

  internal fun parseReleases(body: String, currentVersion: String, source: UpdateSource): List<AppReleaseInfo> {
    val releases = org.json.JSONArray(body)
    return (0 until releases.length()).mapNotNull { index ->
      val item = releases.optJSONObject(index) ?: return@mapNotNull null
      val tag = item.optString("tag_name")
      if (item.optBoolean("draft") || !tag.matches(Regex("""v?[0-9]+(?:[.][0-9]+)+(?:-(?:alpha|beta|rc)[.]?[0-9]*)?"""))) {
        return@mapNotNull null
      }
      val version = tag.removePrefix("v")
      val newer = source == UpdateSource.SEA && isNewerVersion(version, currentVersion)
      val canonical = "SEA-editor.apk"
      val assets = item.optJSONArray("assets")
      val candidates = if(!newer || assets==null) emptyMap() else
        (0 until assets.length()).mapNotNull {
          val asset=assets.optJSONObject(it) ?: return@mapNotNull null
          val url=asset.optString("browser_download_url")
          val name=trustedAsset(tag,url) ?: return@mapNotNull null
          if(asset.optString("name",name)!=name) null else name to url
        }.toMap()
      val name=canonical.takeIf { it in candidates } ?: candidates.keys.singleOrNull()
      AppReleaseInfo(tag, version, if (item.isNull("body")) "" else item.optString("body"),
        name?.let { candidates[it] }, name,
        "${source.url}/releases/tag/$tag", newer, item.optBoolean("prerelease"))
    }.take(10)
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
