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
import com.subtitleedit.android.ui.editor.ProjectHost
import com.subtitleedit.android.ui.editor.ProjectTabs

@Composable
internal fun MainNavigation(tabs: ProjectTabs) {
  val backStack = rememberNavBackStack(Main)

  androidx.compose.runtime.LaunchedEffect(tabs.incoming.size) {
    if (tabs.incoming.isNotEmpty()) while (backStack.size > 1) backStack.removeLastOrNull()
  }
  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryProvider =
      entryProvider {
        entry<Main> {
          ProjectHost(tabs,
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
