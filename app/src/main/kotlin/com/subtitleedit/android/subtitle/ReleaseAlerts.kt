package com.subtitleedit.android.subtitle

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.work.*
import com.subtitleedit.android.BuildConfig
import com.subtitleedit.android.R
import java.util.concurrent.TimeUnit

internal object ReleaseAlerts {
  private const val CHANNEL = "sea-releases"
  private const val ID = 231
  private const val ENABLED = "releaseAlerts"
  private const val LAST = "lastAlertVersion"
  private fun prefs(c:Context) = c.getSharedPreferences("sea",0)
  fun enabled(c:Context) = prefs(c).getBoolean(ENABLED,true)
  fun needsPermission(c:Context) = Build.VERSION.SDK_INT >= 33 &&
    c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
  private fun manager(c:Context) = c.getSystemService(NotificationManager::class.java)!!
  fun allowed(c:Context):Boolean = !needsPermission(c) && manager(c).areNotificationsEnabled() &&
    manager(c).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

  @Synchronized fun setEnabled(c:Context,on:Boolean) {
    prefs(c).edit().putBoolean(ENABLED,on).apply()
    if (!on) {
      WorkManager.getInstance(c).cancelUniqueWork(CHANNEL)
      manager(c).cancel(ID)
    } else schedule(c)
  }

  @Synchronized fun schedule(c:Context) {
    if (!enabled(c) || !allowed(c)) return
    val work = PeriodicWorkRequestBuilder<ReleaseCheckWorker>(6,TimeUnit.HOURS)
      .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
      .build()
    WorkManager.getInstance(c).enqueueUniquePeriodicWork(CHANNEL,ExistingPeriodicWorkPolicy.KEEP,work)
  }

  fun candidate(releases: List<AppReleaseInfo>, last:String?):AppReleaseInfo? =
    releases.filter { it.isNewer &&
      it.htmlUrl == UpdateSource.SEA.url+"/releases/tag/"+it.tagName &&
      it.apkDownloadUrl == UpdateSource.SEA.url+"/releases/download/"+it.tagName+"/SEA-editor.apk" &&
      (last==null || UpdateChecker.isNewerVersion(it.versionName,last)) }
      .reduceOrNull { best,r -> if(UpdateChecker.isNewerVersion(r.versionName,best.versionName)) r else best }

  @Synchronized fun publish(c:Context,releases:List<AppReleaseInfo>) {
    if (!enabled(c) || !allowed(c)) return
    val prefs=prefs(c)
    val release=candidate(releases,prefs.getString(LAST,null)) ?: return
    val ar=when(prefs.getString("language","system")) {
      "ar" -> true
      "en" -> false
      else -> c.resources.configuration.locales[0].language=="ar"
    }
    val notifications=manager(c)
    notifications.createNotificationChannel(NotificationChannel(CHANNEL,
      if(ar) "تحديثات التطبيق" else "App updates", NotificationManager.IMPORTANCE_DEFAULT))
    val open=PendingIntent.getActivity(c,ID,Intent(Intent.ACTION_VIEW,Uri.parse(release.htmlUrl)),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val notification=Notification.Builder(c,CHANNEL)
      .setSmallIcon(R.drawable.ic_release_alert)
      .setContentTitle(if(ar) "يتوفر تحديث SEA Editor "+release.tagName else "SEA Editor "+release.tagName+" available")
      .setContentText(if(ar) "اضغط لعرض التغييرات وتنزيل التحديث من GitHub" else "Tap to review changes and download on GitHub")
      .setContentIntent(open).setAutoCancel(true).build()
    if (Build.VERSION.SDK_INT >= 33 &&
      c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return
    notifications.notify(ID,notification)
    prefs.edit().putString(LAST,release.versionName).apply()
  }
}

class ReleaseCheckWorker(context:Context,params:WorkerParameters):Worker(context,params) {
  override fun doWork():Result {
    val c=applicationContext
    if (!ReleaseAlerts.enabled(c) || !ReleaseAlerts.allowed(c)) return Result.success()
    return try {
      val releases=UpdateChecker.fetchReleases(BuildConfig.VERSION_NAME,UpdateSource.SEA)
      if (!isStopped) ReleaseAlerts.publish(c,releases)
      Result.success()
    } catch (_:Exception) {
      if(runAttemptCount<2) Result.retry() else Result.success()
    }
  }
}
