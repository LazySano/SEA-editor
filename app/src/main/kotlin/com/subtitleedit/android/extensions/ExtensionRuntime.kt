package com.subtitleedit.android.extensions

import android.content.Context
import android.util.AtomicFile
import androidx.javascriptengine.IsolateStartupParameters
import androidx.javascriptengine.JavaScriptSandbox
import java.io.File
import java.util.concurrent.TimeUnit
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
  private fun evaluate(context: Context, ext: Extension, lines: List<Line>,
                       project: ProjectInfo, options: Map<String,Int>, body: String, response: String, studioCode: String? = null): String {
    for (control in ext.controls) require(options.getValue(control.key) in control.min..control.max)
    require(options.size == ext.controls.size)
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
        val input = Json.encodeToString(lines) + "," + Json.encodeToString(project) + "," + Json.encodeToString(options)
        val helpers = context.assets.open("sea-api-1.js").bufferedReader().use { it.readText() }
        val code = studioCode ?: (helpers + "\nJSON.stringify((function(cues, project, options, response){\n'use strict';\n" + body + "\n})(" + input + ",JSON.parse(" + Json.encodeToString(response) + ")))")
        val raw = isolate.evaluateJavaScriptAsync(code).get(5,TimeUnit.SECONDS)
        require(raw.toByteArray().size <= ExtensionApi.LIMIT)
        return raw
      }
    }
  }

  fun studio(context: Context, ext: Extension, input: String, options: Map<String,Int>): String {
    fun asset(name:String) = context.assets.open(name).bufferedReader().use { it.readText() }
    val data = "JSON.parse(" + Json.encodeToString(input) + ")"
    val base = asset("sea-api-1.js")+"\n"+asset("sea-api-2.js")+"\n"
    val code = if(ext.engine=="automation4") {
      val libraries = listOf("utils","utils-auto4","karaskel","karaskel-auto4","unicode","aegisub.util","cleantags")
        .associateWith { asset("automation/$it.lua") }
      val bundle = Json.encodeToString(libraries)
      asset("fengari.js")+"\n"+base+"JSON.stringify(automation(Object.assign("+data+",{builtins:"+bundle+"}),"+Json.encodeToString(asset("automation.lua"))+"))"
    } else base+"JSON.stringify((function(input){'use strict';\n"+ext.script+"\n})("+data+"))"
    return evaluate(context,ext,emptyList(),ProjectInfo("ASS",1,1,emptyList(),0,2),options,"","null",code)
  }

  fun preview(context: Context, ext: Extension, doc: com.subtitleedit.android.subtitle.SubtitleDocument,
              ids: Set<Long>?, options: Map<String,Int>, key: String, positionMs: Long = 0,
              consent: Boolean = false, session: StudioSession = StudioSession()): Preview {
    if (ext.api==2) {
      require(ext.permissions.size==1 || consent)
      return Studio.preview(context,ext,doc,ids,options,positionMs,session)
    }
    val lines = ExtensionApi.lines(doc,ids)
    if (ext.layers && doc.format != com.subtitleedit.android.subtitle.SubtitleFormat.ASS)
      throw ExtensionFailure("Choose an ASS project first.","اختر مشروع ASS أولًا.")
    val project = LayerApi.info(doc,positionMs)
    val response = if (ext.remote) {
      require(consent)
      val body = evaluate(context,ext,lines,project,options,requireNotNull(ext.request),"null")
      require(Json.parseToJsonElement(body) is kotlinx.serialization.json.JsonObject)
      NetworkBroker.post(requireNotNull(ext.endpoint),body,key)
    } else "null"
    val raw = evaluate(context,ext,lines,project,options,requireNotNull(ext.script),response)
    if (ext.timing) return LayerApi.timing(doc,lines,raw)
    return if (ext.layers) LayerApi.preview(doc,lines,raw)
      else ExtensionApi.preview(doc,lines,Json.decodeFromString<List<List<String>>>(raw))
  }
}
