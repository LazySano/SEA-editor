package com.subtitleedit.android

import android.os.Bundle
import android.content.Intent
import androidx.activity.viewModels
import com.subtitleedit.android.ui.editor.ProjectTabs
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.subtitleedit.android.subtitle.CloudSyncManager
import com.subtitleedit.android.ui.theme.SubtitleEditTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val tabs by viewModels<ProjectTabs>()

  private fun accept(intent: Intent) {
    val uri = intent.data ?: return
    if (uri.scheme == "com.subtitleedit.android" && (uri.host == "oauth2redirect" || uri.path == "/oauth2redirect")) {
      lifecycleScope.launch {
        CloudSyncManager.handleAuthRedirect(this@MainActivity, uri)
      }
      return
    }
    if (intent.action != Intent.ACTION_VIEW || uri.scheme != "content" || uri.authority == "$packageName.fileprovider") return
    tabs.incoming.add(uri)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    accept(intent)
  }

  override fun onResume() {
    super.onResume()
    com.subtitleedit.android.subtitle.ReleaseAlerts.schedule(this)
  }

  override fun onStop() {
    tabs.flush()
    super.onStop()
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    com.subtitleedit.android.ui.theme.SeaPreferences.initialize(this)
    if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) accept(intent)
    enableEdgeToEdge()
    setContent {
      SubtitleEditTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          MainNavigation(tabs)
          com.subtitleedit.android.ui.editor.ReleasePrompt()
        }
      }
    }
  }
}
