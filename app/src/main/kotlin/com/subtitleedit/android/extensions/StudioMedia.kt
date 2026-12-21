package com.subtitleedit.android.extensions

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.subtitleedit.android.ui.editor.audioPeaks
import kotlinx.serialization.json.*
import java.util.concurrent.TimeUnit

internal object StudioMedia {
  private fun frame(b:Bitmap,ms:Long):JsonObject {
    val image=Bitmap.createScaledBitmap(b,160,(160L*b.height/b.width).toInt().coerceIn(1,240),true)
    val pixels=IntArray(image.width*image.height)
    image.getPixels(pixels,0,image.width,0,0,image.width,image.height)
    return buildJsonObject {
      put("width",image.width)
      put("height",image.height)
      put("timeMs",ms)
      put("rgb",JsonArray(pixels.map { JsonPrimitive(it and 0xffffff) }))
    }
  }

  suspend fun read(ctx:Context,e:Extension,video:Uri?,pos:Long,file:Uri?,model:Uri?):JsonObject {
    val out=mutableMapOf<String,JsonElement>()
    fun readText(uri:Uri?):String {
      if(uri==null || uri.scheme!="content") throw ExtensionFailure("Choose an input file.","اختر ملف الإدخال.")
      return requireNotNull(ctx.contentResolver.openInputStream(uri)).use(ExtensionApi::bounded)
    }
    if("file.read" in e.permissions) out["file"]=JsonPrimitive(readText(file))
    if("model.read" in e.permissions) out["model"]=Json.parseToJsonElement(readText(model)).jsonObject
    if(e.permissions.none { it in setOf("audio.read","frames.read","ocr.read") }) return JsonObject(out)
    if(video==null) throw ExtensionFailure("Load a video first.","حمّل فيديو أولًا.")
    if("audio.read" in e.permissions)
      out["peaks"]=JsonArray(audioPeaks(ctx,video,pos,2000).map { JsonPrimitive(it) })
    if("frames.read" in e.permissions || "ocr.read" in e.permissions) {
      val reader=MediaMetadataRetriever()
      try {
        reader.setDataSource(ctx,video)
        fun bitmap(ms:Long):Bitmap {
          val raw=reader.getScaledFrameAtTime(ms*1000,MediaMetadataRetriever.OPTION_CLOSEST,1280,720)
            ?: throw ExtensionFailure("Cannot decode frame.","تعذّر فك الإطار.")
          return if(raw.config==Bitmap.Config.HARDWARE) raw.copy(Bitmap.Config.ARGB_8888,false) else raw
        }
        val first=bitmap(pos)
        if("frames.read" in e.permissions)
          out["frames"]=JsonArray(listOf(frame(first,pos),frame(bitmap(pos+100),pos+100)))
        if("ocr.read" in e.permissions) {
          val input=InputImage.fromBitmap(first,0)
          val clients=listOf(TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()),
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS))
          try {
            out["ocr"]=JsonArray(clients.map { JsonPrimitive(Tasks.await(it.process(input),20,TimeUnit.SECONDS).text.take(8192)) })
          } finally { clients.forEach { it.close() } }
        }
      } finally { reader.release() }
    }
    return JsonObject(out)
  }
}
