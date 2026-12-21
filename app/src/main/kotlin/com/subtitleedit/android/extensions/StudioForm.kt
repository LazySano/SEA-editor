package com.subtitleedit.android.extensions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.subtitleedit.android.ui.theme.tr
import androidx.compose.ui.Modifier
import kotlinx.serialization.json.*

private fun JsonObject.str(k:String)=this[k]?.jsonPrimitive?.content.orEmpty()
internal fun validPrompt(p:JsonObject)=runCatching {
  val fields=p.getValue("fields").jsonArray
  val buttons=p.getValue("buttons").jsonArray
  fields.size in 1..24 && buttons.size in 1..6 && buttons.all { it.jsonPrimitive.content.length in 1..64 } &&
    fields.all {
      val f=it.jsonObject
      val type=f.str("class")
      f.values.all { v -> v is JsonPrimitive || (v is JsonArray && v.size<=80 && v.all { it is JsonPrimitive }) } &&
        (type=="label" || (type in listOf("edit","textbox","intedit","floatedit","checkbox","dropdown","color","alpha") &&
          f.str("name").isNotBlank() && (type!="dropdown" || f.get("items") is JsonArray)))
    }
}.getOrDefault(false)

@Composable
internal fun StudioForm(p:JsonObject,close:()->Unit,save:(JsonObject)->Unit) {
  val fields=p.getValue("fields").jsonArray.map { it.jsonObject }
  var values by remember(p) { mutableStateOf(fields.associate { f ->
    f.str("name") to f.str("value").ifEmpty { f.str("text") }
  }) }
  AlertDialog(onDismissRequest=close,title={ Text(tr("Extension options","خيارات الإضافة")) },
    text={
      Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(tr("Choose a button, then preview again.","اختر زرًا ثم اضغط معاينة مرة أخرى."))
        for(f in fields) {
          val key=f.str("name")
          val value=values[key].orEmpty()
          val label=f.str("label").ifBlank { key }
          when(f.str("class")) {
            "label" -> Text(label)
            "checkbox" -> Row { Checkbox(value=="true",{ values=values+(key to it.toString()) }); Text(label) }
            "dropdown" -> {
              Text(label)
              for(item in f.getValue("items").jsonArray) {
                val s=item.jsonPrimitive.content
                TextButton(onClick={ values=values+(key to s) }) { Text(if(value==s) "✓ $s" else s) }
              }
            }
            else -> OutlinedTextField(value,{values=values+(key to it.take(2048))},label={Text(label)})
          }
        }
        for(btn in p.getValue("buttons").jsonArray) {
          TextButton(onClick={ save(buildJsonObject {
            put("button",btn)
            put("values",JsonObject(values.mapValues { JsonPrimitive(it.value) }))
          }) }) { Text(btn.jsonPrimitive.content) }
        }
      }
    },confirmButton={ TextButton(onClick=close) { Text(tr("Close","إغلاق")) } })
}
