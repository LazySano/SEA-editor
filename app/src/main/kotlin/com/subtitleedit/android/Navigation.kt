package com.subtitleedit.android

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.subtitleedit.android.ui.batch.BatchConvertScreen
import com.subtitleedit.android.ui.editor.SubtitleEditorScreen

@Composable
fun MainNavigation() {
  val backStack = rememberNavBackStack(Main)

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryProvider =
      entryProvider {
        entry<Main> {
          SubtitleEditorScreen(
            onOpenBatchConvert = { backStack.add(BatchConvert) },
          )
        }
        entry<BatchConvert> {
          BatchConvertScreen(
            onBack = { backStack.removeLastOrNull() },
          )
        }
      },
  )
}
