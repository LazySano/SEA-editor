package com.subtitleedit.android.ui.batch

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subtitleedit.android.subtitle.AssStyleConfig
import com.subtitleedit.android.subtitle.FontManager

private val PRESET_COLORS = listOf(
  0xFFFFFFFF.toInt(), // White
  0xFFFFFF00.toInt(), // Yellow
  0xFF00FFFF.toInt(), // Cyan
  0xFF00FF00.toInt(), // Green
  0xFFFF8800.toInt(), // Orange
  0xFFFF0000.toInt(), // Red
  0xFF000000.toInt(), // Black
  0xFF222222.toInt(), // Dark Gray
)

private val FONT_PRESETS = listOf("Adobe Arabic", "Arial", "Roboto", "Noto Sans", "Segoe UI", "Times New Roman")
private val WRAP_STYLES = listOf(
  0 to "0: Smart wrapping, top wider",
  1 to "1: End-of-line word wrapping",
  2 to "2: No word wrapping, \\n & \\N break",
  3 to "3: Smart wrapping, lower wider",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssStyleDialog(
  initialConfig: AssStyleConfig,
  onDismiss: () -> Unit,
  onConfirm: (AssStyleConfig) -> Unit,
) {
  var config by remember { mutableStateOf(initialConfig) }
  var styleNameText by remember(initialConfig) { mutableStateOf(initialConfig.name) }
  val context = LocalContext.current
  var appFonts by remember { mutableStateOf(FontManager.listAppFonts(context)) }
  val importFontLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris ->
    if (uris.isNotEmpty()) {
      var lastImported: String? = null
      uris.forEach { uri ->
        FontManager.importFont(context, uri)?.let { lastImported = it.name }
      }
      appFonts = FontManager.listAppFonts(context)
      lastImported?.let { config = config.copy(fontName = it) }
    }
  }
  var fontSizeText by remember(initialConfig) { mutableStateOf(initialConfig.fontSize.toInt().toString()) }
  var marginLText by remember(initialConfig) { mutableStateOf(initialConfig.marginL.toString()) }
  var marginRText by remember(initialConfig) { mutableStateOf(initialConfig.marginR.toString()) }
  var marginVText by remember(initialConfig) { mutableStateOf(initialConfig.marginV.toString()) }
  var outlineText by remember(initialConfig) { mutableStateOf(initialConfig.outlineWidth.toString()) }
  var shadowText by remember(initialConfig) { mutableStateOf(initialConfig.shadowDepth.toString()) }
  var resXText by remember(initialConfig) { mutableStateOf(initialConfig.playResX.toString()) }
  var resYText by remember(initialConfig) { mutableStateOf(initialConfig.playResY.toString()) }
  var activeColorTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .padding(vertical = 16.dp),
      shape = RoundedCornerShape(16.dp),
      tonalElevation = 6.dp,
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Advanced Sub Station Alpha styles",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(16.dp),
        )
        HorizontalDivider()

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Preview
          Text("Preview", style = MaterialTheme.typography.labelLarge)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(110.dp)
              .background(Color(0xFF2B2B2B), RoundedCornerShape(8.dp))
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
              .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = assAlignmentToCompose(config.alignment),
          ) {
            val previewText = "ABCDEFGHIJKL abc"
            val customFontFamily = remember(config.fontName, appFonts) {
              FontManager.loadComposeFontFamily(context, config.fontName) ?: FontFamily.Default
            }
            val previewStyle = TextStyle(
              color = Color(config.primaryColorArgb),
              fontFamily = customFontFamily,
              fontSize = (config.fontSize * 0.35f).coerceIn(14f, 34f).sp,
              fontWeight = if (config.bold) FontWeight.Bold else FontWeight.Normal,
              fontStyle = if (config.italic) FontStyle.Italic else FontStyle.Normal,
              textDecoration = if (config.underline) TextDecoration.Underline else TextDecoration.None,
              shadow = Shadow(
                color = Color(config.outlineColorArgb),
                blurRadius = config.outlineWidth * 2f,
              ),
            )
            Text(
              text = previewText,
              style = previewStyle,
              modifier = if (config.opaqueBox) {
                Modifier
                  .background(Color(config.shadowColorArgb).copy(alpha = 0.75f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              } else {
                Modifier
              },
            )
          }

          // Style Name
          OutlinedTextField(
            value = styleNameText,
            onValueChange = {
              styleNameText = it
              config = config.copy(name = it.ifBlank { "Default" })
            },
            label = { Text("Style name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          // Font
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Font (App Fonts Folder)", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(
              onClick = { importFontLauncher.launch(arrayOf("*/*")) },
            ) {
              Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Import .ttf/.otf", style = MaterialTheme.typography.labelSmall)
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val fontItems = remember(appFonts, config.fontName) {
              val names = appFonts.map { it.name }.toMutableList()
              if (names.none { it.equals(config.fontName, ignoreCase = true) }) {
                names.add(0, "${config.fontName} (not imported)")
              }
              names.map { label ->
                val clean = label.removeSuffix(" (not imported)")
                label to clean
              }
            }
            Box(modifier = Modifier.weight(1.4f)) {
              StyleDropdown(
                label = config.fontName,
                items = fontItems,
                onSelect = { config = config.copy(fontName = it) },
              )
            }
            OutlinedTextField(
              value = fontSizeText,
              onValueChange = {
                fontSizeText = it
                it.toFloatOrNull()?.let { fs -> config = config.copy(fontSize = fs.coerceIn(8f, 200f)) }
              },
              label = { Text("Size") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = config.bold, onCheckedChange = { config = config.copy(bold = it) })
            Text("Bold", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(8.dp))
            Checkbox(checked = config.italic, onCheckedChange = { config = config.copy(italic = it) })
            Text("Italic", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(8.dp))
            Checkbox(checked = config.underline, onCheckedChange = { config = config.copy(underline = it) })
            Text("Underline", style = MaterialTheme.typography.bodySmall)
          }

          // Alignment 3x3
          Text("Alignment", style = MaterialTheme.typography.labelLarge)
          val rows = listOf(
            listOf(7 to "Top/L", 8 to "Top/C", 9 to "Top/R"),
            listOf(4 to "Mid/L", 5 to "Mid/C", 6 to "Mid/R"),
            listOf(1 to "Bot/L", 2 to "Bot/C", 3 to "Bot/R"),
          )
          rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              row.forEach { (alignVal, label) ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .weight(1f)
                    .clickable { config = config.copy(alignment = alignVal) },
                ) {
                  RadioButton(
                    selected = config.alignment == alignVal,
                    onClick = { config = config.copy(alignment = alignVal) },
                  )
                  Text(label, style = MaterialTheme.typography.bodySmall)
                }
              }
            }
          }

          // Colors
          Text("Colors", style = MaterialTheme.typography.labelLarge)
          ColorPickerRow("Primary", config.primaryColorArgb, { config = config.copy(primaryColorArgb = it) }) {
            activeColorTarget = "Primary" to config.primaryColorArgb
          }
          ColorPickerRow("Secondary", config.secondaryColorArgb, { config = config.copy(secondaryColorArgb = it) }) {
            activeColorTarget = "Secondary" to config.secondaryColorArgb
          }
          ColorPickerRow("Outline", config.outlineColorArgb, { config = config.copy(outlineColorArgb = it) }) {
            activeColorTarget = "Outline" to config.outlineColorArgb
          }
          ColorPickerRow("Shadow", config.shadowColorArgb, { config = config.copy(shadowColorArgb = it) }) {
            activeColorTarget = "Shadow" to config.shadowColorArgb
          }

          // Margins
          Text("Margins", style = MaterialTheme.typography.labelLarge)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = marginLText,
              onValueChange = {
                marginLText = it
                it.toIntOrNull()?.let { v -> config = config.copy(marginL = v.coerceAtLeast(0)) }
              },
              label = { Text("Left") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = marginRText,
              onValueChange = {
                marginRText = it
                it.toIntOrNull()?.let { v -> config = config.copy(marginR = v.coerceAtLeast(0)) }
              },
              label = { Text("Right") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = marginVText,
              onValueChange = {
                marginVText = it
                it.toIntOrNull()?.let { v -> config = config.copy(marginV = v.coerceAtLeast(0)) }
              },
              label = { Text("Vertical") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }

          // Border
          Text("Border", style = MaterialTheme.typography.labelLarge)
          Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = !config.opaqueBox, onClick = { config = config.copy(opaqueBox = false) })
            Text("Outline + Shadow", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(12.dp))
            RadioButton(selected = config.opaqueBox, onClick = { config = config.copy(opaqueBox = true) })
            Text("Opaque box", style = MaterialTheme.typography.bodySmall)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = outlineText,
              onValueChange = {
                outlineText = it
                it.toFloatOrNull()?.let { v -> config = config.copy(outlineWidth = v.coerceAtLeast(0f)) }
              },
              label = { Text("Outline") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = shadowText,
              onValueChange = {
                shadowText = it
                it.toFloatOrNull()?.let { v -> config = config.copy(shadowDepth = v.coerceAtLeast(0f)) }
              },
              label = { Text("Shadow") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
          }

          // Resolution
          Text("Video resolution", style = MaterialTheme.typography.labelLarge)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = resXText,
              onValueChange = {
                resXText = it
                it.toIntOrNull()?.let { v -> config = config.copy(playResX = v.coerceAtLeast(1)) }
              },
              label = { Text("Width") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = resYText,
              onValueChange = {
                resYText = it
                it.toIntOrNull()?.let { v -> config = config.copy(playResY = v.coerceAtLeast(1)) }
              },
              label = { Text("Height") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }

          // Options
          Text("Options", style = MaterialTheme.typography.labelLarge)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.weight(1f)) {
              StyleDropdown(
                label = "Collision: ${config.collisions}",
                items = listOf("Normal" to "Normal", "Reverse" to "Reverse"),
                onSelect = { config = config.copy(collisions = it) },
              )
            }
            Box(modifier = Modifier.weight(1.4f)) {
              val currentWrap = WRAP_STYLES.firstOrNull { it.first == config.wrapStyle }?.second ?: "Wrap ${config.wrapStyle}"
              StyleDropdown(
                label = currentWrap,
                items = WRAP_STYLES.map { it.second to it.first },
                onSelect = { config = config.copy(wrapStyle = it) },
              )
            }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = config.scaledBorderAndShadow,
              onCheckedChange = { config = config.copy(scaledBorderAndShadow = it) },
            )
            Text("Scale border and shadow", style = MaterialTheme.typography.bodySmall)
          }

          // Raw header
          Text("Raw header", style = MaterialTheme.typography.labelLarge)
          OutlinedTextField(
            value = config.toAssHeader(),
            onValueChange = {},
            readOnly = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            maxLines = 8,
            modifier = Modifier.fillMaxWidth(),
          )
        }

        HorizontalDivider()
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = {
              val def = AssStyleConfig(name = styleNameText.ifBlank { "Default" })
              config = def
              fontSizeText = def.fontSize.toInt().toString()
              marginLText = def.marginL.toString()
              marginRText = def.marginR.toString()
              marginVText = def.marginV.toString()
              outlineText = def.outlineWidth.toString()
              shadowText = def.shadowDepth.toString()
              resXText = def.playResX.toString()
              resYText = def.playResY.toString()
            },
          ) {
            Text("Reset to defaults")
          }
          Row {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(onClick = { onConfirm(config) }) { Text("OK") }
          }
        }
      }
    }
  }

  val target = activeColorTarget
  if (target != null) {
    AdvancedColorPickerDialog(
      title = "${target.first} Color",
      initialArgb = target.second,
      onDismiss = { activeColorTarget = null },
      onConfirm = { newArgb ->
        config = when (target.first) {
          "Primary" -> config.copy(primaryColorArgb = newArgb)
          "Secondary" -> config.copy(secondaryColorArgb = newArgb)
          "Outline" -> config.copy(outlineColorArgb = newArgb)
          else -> config.copy(shadowColorArgb = newArgb)
        }
        activeColorTarget = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerRow(
  label: String,
  selectedArgb: Int,
  onSelect: (Int) -> Unit,
  onOpenCustom: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(68.dp))
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.weight(1f),
    ) {
      PRESET_COLORS.forEach { argb ->
        val isSelected = argb == selectedArgb
        Box(
          modifier = Modifier
            .size(22.dp)
            .background(Color(argb), RoundedCornerShape(4.dp))
            .border(
              width = if (isSelected) 2.5.dp else 1.dp,
              color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
              shape = RoundedCornerShape(4.dp),
            )
            .clickable { onSelect(argb) },
        )
      }
    }
    Spacer(Modifier.width(6.dp))
    Box(
      modifier = Modifier
        .size(28.dp)
        .background(Color(selectedArgb), RoundedCornerShape(6.dp))
        .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
        .clickable(onClick = onOpenCustom),
    )
  }
}

@Composable
private fun <T> StyleDropdown(
  label: String,
  items: List<Pair<String, T>>,
  onSelect: (T) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
      Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      items.forEach { (text, value) ->
        DropdownMenuItem(
          text = { Text(text) },
          onClick = {
            expanded = false
            onSelect(value)
          },
        )
      }
    }
  }
}

private fun assAlignmentToCompose(alignment: Int): Alignment {
  return when (alignment) {
    7 -> Alignment.TopStart
    8 -> Alignment.TopCenter
    9 -> Alignment.TopEnd
    4 -> Alignment.CenterStart
    5 -> Alignment.Center
    6 -> Alignment.CenterEnd
    1 -> Alignment.BottomStart
    3 -> Alignment.BottomEnd
    else -> Alignment.BottomCenter
  }
}
