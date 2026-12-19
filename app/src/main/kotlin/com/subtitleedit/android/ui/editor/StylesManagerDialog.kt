package com.subtitleedit.android.ui.editor

import com.subtitleedit.android.ui.theme.tr

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.subtitleedit.android.subtitle.AssStyleConfig
import com.subtitleedit.android.ui.batch.AssStyleDialog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StylesManagerDialog(
  styles: List<AssStyleConfig>,
  selectedCueIndex: Int?,
  onDismiss: () -> Unit,
  onUpsertStyle: (oldName: String?, newConfig: AssStyleConfig) -> Unit,
  onDeleteStyle: (styleName: String) -> Unit,
  onApplyToSelectedCue: (styleName: String) -> Unit,
  onApplyToAllCues: (styleName: String) -> Unit,
) {
  var selectedStyleName by remember(styles) {
    mutableStateOf(styles.firstOrNull()?.name ?: "Default")
  }
  var editingOldName by remember { mutableStateOf<String?>(null) }
  var editingConfig by remember { mutableStateOf<AssStyleConfig?>(null) }

  val selectedStyle = styles.firstOrNull { it.name == selectedStyleName } ?: styles.firstOrNull()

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
          text = tr("Styles Manager (Current Script)","إدارة أنماط الملف الحالي"),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(16.dp),
        )
        HorizontalDivider()

        Column(
          modifier = Modifier
            .heightIn(max = 320.dp)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          styles.forEach { style ->
            val isSelected = style.name == selectedStyle?.name
            Card(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { selectedStyleName = style.name },
              colors = CardDefaults.cardColors(
                containerColor = if (isSelected) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                } else {
                  MaterialTheme.colorScheme.surfaceContainerLow
                },
              ),
              border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Box(
                    modifier = Modifier
                      .size(20.dp)
                      .background(Color(style.primaryColorArgb), RoundedCornerShape(4.dp))
                      .border(1.dp, Color(style.outlineColorArgb), RoundedCornerShape(4.dp)),
                  )
                  Spacer(Modifier.width(10.dp))
                  Column {
                    Text(style.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                      text = tr("${style.fontName} • ${style.fontSize.toInt()}pt • Align ${style.alignment}","${style.fontName} • ${style.fontSize.toInt()} نقطة • محاذاة ${style.alignment}"),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        HorizontalDivider()
        FlowRow(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedButton(onClick = {
            val nextNum = styles.size + 1
            editingOldName = null
            editingConfig = AssStyleConfig(name = tr("Style $nextNum","نمط $nextNum"))
          }) {
            Text(tr("New","جديد"))
          }
          OutlinedButton(
            onClick = {
              if (selectedStyle != null) {
                editingOldName = selectedStyle.name
                editingConfig = selectedStyle
              }
            },
            enabled = selectedStyle != null,
          ) {
            Text(tr("Edit","تعديل"))
          }
          OutlinedButton(
            onClick = {
              if (selectedStyle != null) {
                editingOldName = null
                editingConfig = selectedStyle.copy(name = tr("${selectedStyle.name} Copy","نسخة ${selectedStyle.name}"))
              }
            },
            enabled = selectedStyle != null,
          ) {
            Text(tr("Copy","نسخ"))
          }
          OutlinedButton(
            onClick = {
              if (selectedStyle != null && styles.size > 1) {
                onDeleteStyle(selectedStyle.name)
              }
            },
            enabled = selectedStyle != null && styles.size > 1,
          ) {
            Text(tr("Delete","حذف"))
          }
          if (selectedCueIndex != null && selectedStyle != null) {
            Button(onClick = {
              onApplyToSelectedCue(selectedStyle.name)
              onDismiss()
            }) {
              Text(tr("Apply to #$selectedCueIndex","تطبيق على #$selectedCueIndex"))
            }
          }
          if (selectedStyle != null) {
            OutlinedButton(onClick = {
              onApplyToAllCues(selectedStyle.name)
              onDismiss()
            }) {
              Text(tr("Apply to All","تطبيق على الكل"))
            }
          }
        }

        HorizontalDivider()
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onDismiss) { Text(tr("Close","إغلاق")) }
        }
      }
    }
  }

  val cfg = editingConfig
  if (cfg != null) {
    AssStyleDialog(
      initialConfig = cfg,
      onDismiss = { editingConfig = null },
      onConfirm = { updated ->
        onUpsertStyle(editingOldName, updated)
        selectedStyleName = updated.name
        editingConfig = null
      },
    )
  }
}
