package com.subtitleedit.android

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.subtitleedit.android.subtitle.*
import org.junit.Assert.*
import org.junit.Test

class ReleaseAlertTest {
  @Test fun alertOnceAndRespectDisable() {
    val inst=InstrumentationRegistry.getInstrumentation()
    val c=inst.targetContext
    if(Build.VERSION.SDK_INT>=33) inst.uiAutomation.grantRuntimePermission(c.packageName,Manifest.permission.POST_NOTIFICATIONS)
    val manager=c.getSystemService(NotificationManager::class.java)!!
    val prefs=c.getSharedPreferences("sea",0)
    val url=UpdateSource.SEA.url+"/releases/download/v99.0/SEA-editor.apk"
    val releases=UpdateChecker.parseReleases("""[{"tag_name":"v99.0","assets":[{"browser_download_url":"$url"}]}]""",BuildConfig.VERSION_NAME,UpdateSource.SEA)
    fun visible()=manager.activeNotifications.any { it.notification.channelId=="sea-releases" }
    fun awaitState(expected:Boolean) {
      repeat(50) {
        if(visible()==expected) return
        Thread.sleep(50)
      }
      assertEquals(expected,visible())
    }
    try {
      prefs.edit().remove("lastAlertVersion").putBoolean("releaseAlerts",true).commit()
      ReleaseAlerts.publish(c,releases)
      awaitState(true)
      assertEquals("99.0",prefs.getString("lastAlertVersion",null))
      manager.cancelAll()
      awaitState(false)
      ReleaseAlerts.publish(c,releases)
      assertFalse(visible())
      ReleaseAlerts.setEnabled(c,false)
      prefs.edit().remove("lastAlertVersion").commit()
      ReleaseAlerts.publish(c,releases)
      assertNull(prefs.getString("lastAlertVersion",null))
      assertFalse(visible())
    } finally {
      prefs.edit().remove("lastAlertVersion").remove("releaseAlerts").commit()
      manager.cancelAll()
    }
  }
}
