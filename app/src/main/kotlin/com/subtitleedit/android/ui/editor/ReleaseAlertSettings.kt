package com.subtitleedit.android.ui.editor

import android.Manifest
import com.subtitleedit.android.subtitle.*
import com.subtitleedit.android.BuildConfig
import kotlinx.coroutines.*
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
      Text(tr("Check narutojawad/SEA-Editor on opening and periodically (about 6 hours with notifications allowed). In-app prompts also cover previews. No automatic downloads.",
        "فحص narutojawad/SEA-Editor عند الفتح وبالخلفية كل ٦ ساعات تقريبًا عند السماح بالإشعارات. تظهر نافذة داخل التطبيق تشمل الإصدارات التجريبية. لا يتم التنزيل تلقائيًا."),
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
@Composable
internal fun ReleasePrompt(load:()->List<AppReleaseInfo> = { UpdateChecker.fetchReleases(BuildConfig.VERSION_NAME,UpdateSource.ORIGINAL) }) {
  val c=LocalContext.current
  val prefs=remember(c){ c.getSharedPreferences("sea",0) }
  var enabled by remember { mutableStateOf(ReleaseAlerts.enabled(c)) }
  var current by remember { mutableStateOf<AppReleaseInfo?>(null) }
  val owner=LocalLifecycleOwner.current
  var resumed by remember { mutableStateOf(false) }
  DisposableEffect(owner,c){
    val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener { _,key ->
      if(key=="releaseAlerts"){
        enabled=ReleaseAlerts.enabled(c)
        if(!enabled) current=null
      }
    }
    val observer=LifecycleEventObserver { _,event ->
      if(event==Lifecycle.Event.ON_RESUME) resumed=true
      if(event==Lifecycle.Event.ON_PAUSE) resumed=false
    }
    prefs.registerOnSharedPreferenceChangeListener(listener)
    owner.lifecycle.addObserver(observer)
    onDispose {
      prefs.unregisterOnSharedPreferenceChangeListener(listener)
      owner.lifecycle.removeObserver(observer)
    }
  }
  var checked by remember { mutableLongStateOf(-900000L) }
  LaunchedEffect(enabled,resumed){
    if(!enabled){checked=-900000L;return@LaunchedEffect}
    if(!resumed || android.os.SystemClock.elapsedRealtime()-checked<900000L)return@LaunchedEffect
    val releases=try {
      withContext(Dispatchers.IO){ load() }
    }catch(e:CancellationException){throw e}catch(e:Exception){return@LaunchedEffect}
    if(!ReleaseAlerts.enabled(c))return@LaunchedEffect
    checked=android.os.SystemClock.elapsedRealtime()
    current=ReleaseAlerts.candidate(releases,prefs.getString("dismissedRelease",null))
  }
  val release=current ?: return
  fun dismiss(){
    prefs.edit().putString("dismissedRelease",release.versionName).apply()
    current=null
  }
  AlertDialog(onDismissRequest={current=null},title={Text(tr("SEA Editor update","تحديث SEA Editor"))},
    text={Text(tr("A new version is available on narutojawad/SEA-Editor","يتوفر إصدار جديد على narutojawad/SEA-Editor")+" · "+release.tagName)},
    confirmButton={TextButton({
      runCatching { c.startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(release.htmlUrl))) }
        .onSuccess { current=null }.onFailure { android.widget.Toast.makeText(c,release.htmlUrl,android.widget.Toast.LENGTH_LONG).show() }
    }){Text(tr("View release","عرض الإصدار"))}},
    dismissButton={TextButton(::dismiss){Text(tr("Skip this version","تخطّي هذا الإصدار"))}})
}
