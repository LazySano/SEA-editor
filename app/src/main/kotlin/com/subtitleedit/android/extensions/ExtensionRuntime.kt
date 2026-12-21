package com.subtitleedit.android.extensions

import android.content.Context
import android.util.AtomicFile
import androidx.javascriptengine.IsolateStartupParameters
import androidx.javascriptengine.JavaScriptSandbox
import java.io.File
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import java.net.URL
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal class ExtensionStore(context: Context) {
  private val dir = File(context.noBackupFilesDir, "sea-extensions")
  private val prefs = context.getSharedPreferences("sea-extension-state",0)

  fun installed(): List<Extension> = dir.listFiles().orEmpty().filter { it.extension == "json" }
    .mapNotNull { file ->
      runCatching { AtomicFile(file).openRead().use { ExtensionApi.parse(ExtensionApi.bounded(it)) } }
        .getOrNull()?.takeIf { file.name == it.id + ".json" }
    }.sortedBy { it.id }

  fun enabled(ext: Extension) = prefs.getBoolean(ext.id,true)
  fun toggle(ext: Extension, active: Boolean) { prefs.edit().putBoolean(ext.id,active).apply() }
  fun remove(ext: Extension) {
    AtomicFile(File(dir,ext.id+".json")).delete()
    prefs.edit().remove(ext.id).apply()
  }

  fun install(ext: Extension) {
    val data = Json.encodeToString(ext)
    ExtensionApi.parse(data)
    val previous = installed().find { it.id == ext.id }
    if (previous != null && previous.version >= ext.version)
      throw ExtensionFailure("Install a higher version for this ID.","ثبّت إصدارًا أحدث لهذا المعرّف.")
    val file = AtomicFile(File(dir,ext.id+".json"))
    val out = file.startWrite()
    try {
      out.write(data.toByteArray())
      file.finishWrite(out)
    } catch (e: Exception) {
      file.failWrite(out)
      throw e
    }
  }
}

internal object ExtensionRuntime {
  private fun unavailable(): Nothing = throw ExtensionFailure(
    "This device needs a compatible Android System WebView with sandbox support.",
    "يتطلب التشغيل إصدارًا متوافقًا من Android System WebView يدعم العزل.")

  @Synchronized
  fun local(context: Context, ext: Extension, lines: List<Line>): List<List<String>> {
    require(!ext.remote && ext.engine == "javascript")
    if (!JavaScriptSandbox.isSupported()) unavailable()
    val pending = JavaScriptSandbox.createConnectedInstanceAsync(context.applicationContext)
    val sandbox = try { pending.get(10,TimeUnit.SECONDS) }
      catch (e: Exception) { pending.cancel(true); throw e }
    sandbox.use { box ->
      if (!box.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_ISOLATE_TERMINATION) ||
          !box.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_ISOLATE_MAX_HEAP_SIZE) ||
          !box.isFeatureSupported(JavaScriptSandbox.JS_FEATURE_EVALUATE_WITHOUT_TRANSACTION_LIMIT)) unavailable()
      val limits = IsolateStartupParameters().apply {
        setMaxHeapSizeBytes(32L * 1024 * 1024)
        setMaxEvaluationReturnSizeBytes(ExtensionApi.LIMIT)
      }
      box.createIsolate(limits).use { isolate ->
        val input = Json.encodeToString(lines)
        val code = "JSON.stringify((function(cues){\n'use strict';\n" + requireNotNull(ext.script) + "\n})(" + input + "))"
        val raw = isolate.evaluateJavaScriptAsync(code).get(5,TimeUnit.SECONDS)
        require(raw.toByteArray().size <= ExtensionApi.LIMIT)
        return Json.decodeFromString<List<List<String>>>(raw)
      }
    }
  }

  @Serializable private data class Request(val text: List<String>, val target_lang: String)
  @Serializable private data class Translation(val text: String)
  @Serializable private data class Response(val translations: List<Translation>)

  // No package-supplied hosts, headers or authentication callbacks.
  fun translate(ext: Extension, lines: List<Line>, key: String): List<List<String>> {
    require(ext.engine == "deepl-free" && ext.script == null && key.length in 1..256 && key.all { it.code in 33..126 })
    val parts = lines.flatMap { it.parts }
    val bytes = Json.encodeToString(Request(parts,requireNotNull(ext.target))).toByteArray()
    if (parts.size !in 1..50 || bytes.size > 120000)
      throw ExtensionFailure("Select up to 50 text fragments per request.","حدّد 50 مقطعًا نصيًا على الأكثر لكل طلب.")
    val connection = URL("https://api-free.deepl.com/v2/translate").openConnection() as HttpsURLConnection
    try {
      connection.instanceFollowRedirects = false
      connection.useCaches = false
      connection.connectTimeout = 10000
      connection.readTimeout = 25000
      connection.requestMethod = "POST"
      connection.doOutput = true
      connection.setRequestProperty("Content-Type","application/json")
      connection.setRequestProperty("Authorization","DeepL-Auth-Key $key")
      connection.setFixedLengthStreamingMode(bytes.size)
      connection.outputStream.use { it.write(bytes) }
      val status = connection.responseCode
      if (status != 200) throw ExtensionFailure("DeepL error ($status). Check your key and quota.",
        "خطأ من DeepL ($status). تحقّق من المفتاح والرصيد.")
      return translated(lines,connection.inputStream.use(ExtensionApi::bounded))
    } finally { connection.disconnect() }
  }

  internal fun translated(lines: List<Line>, raw: String): List<List<String>> {
    val response = Json { ignoreUnknownKeys = true }.decodeFromString<Response>(raw)
    require(response.translations.size == lines.sumOf { it.parts.size })
    val iterator = response.translations.iterator()
    return lines.map { line -> line.parts.map { iterator.next().text } }
  }
}
