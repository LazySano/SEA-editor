package com.subtitleedit.android.ui.editor

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.subtitleedit.android.subtitle.ReleaseAlerts
import com.subtitleedit.android.ui.theme.tr

@Composable
internal fun ReleaseAlertSettings(home:Boolean=false) {
  val c=LocalContext.current
  val owner=LocalLifecycleOwner.current
  val prefs=remember(c) { c.getSharedPreferences("sea",0) }
  var enabled by remember { mutableStateOf(ReleaseAlerts.enabled(c)) }
  var permitted by remember { mutableStateOf(ReleaseAlerts.allowed(c)) }
  var asked by remember { mutableStateOf(prefs.getBoolean("alertsAsked",false)) }
  DisposableEffect(owner,c) {
    val observer=LifecycleEventObserver { _,event ->
      if(event==Lifecycle.Event.ON_RESUME) {
        permitted=ReleaseAlerts.allowed(c)
        enabled=ReleaseAlerts.enabled(c)
      }
    }
    owner.lifecycle.addObserver(observer)
    onDispose { owner.lifecycle.removeObserver(observer) }
  }
  val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
    permitted=ReleaseAlerts.allowed(c)
    ReleaseAlerts.schedule(c)
  }
  fun change(on:Boolean) {
    enabled=on
    ReleaseAlerts.setEnabled(c,on)
    if(on && ReleaseAlerts.needsPermission(c) && !asked) {
      prefs.edit().putBoolean("alertsAsked",true).apply()
      asked=true
      request.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }
  if(home && (permitted || asked || !enabled || !ReleaseAlerts.needsPermission(c))) return
  Surface(shape=MaterialTheme.shapes.large,color=MaterialTheme.colorScheme.surfaceContainerLow) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
      Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(tr("Automatic update alerts","إشعارات التحديث التلقائية"),
          Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
        if(!home) Switch(enabled,::change)
      }
      Text(tr("Check narutojawad/SEA-Editor every 6 hours when online, including previews. No automatic downloads.",
        "فحص مستودع narutojawad/SEA-Editor كل 6 ساعات عند الاتصال، بما فيه الإصدارات التجريبية. لا يتم التنزيل تلقائيًا."),
        style=MaterialTheme.typography.bodySmall)
      if(home) Row {
        TextButton(onClick={change(true)}) { Text(tr("Allow alerts","السماح بالإشعارات")) }
        TextButton(onClick={change(false)}) { Text(tr("No thanks","لا شكرًا")) }
      } else if(enabled && !permitted) {
        Text(tr("Alerts paused by Android","الإشعارات متوقفة في أندرويد"),color=MaterialTheme.colorScheme.error)
        TextButton(onClick={
          if(ReleaseAlerts.needsPermission(c) && !asked) change(true)
          else c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.packageName))
        }) { Text(tr("Enable notifications","تفعيل الإشعارات")) }
      }
    }
  }
}
