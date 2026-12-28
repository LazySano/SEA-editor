package com.subtitleedit.android.subtitle

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class CloudBackupWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val st = CloudSyncManager.refreshState(applicationContext)
    if (!st.autoBackupEnabled || st.activeProvider == CloudProvider.NONE) {
      return Result.success()
    }
    val (zipFile, _) = runCatching {
      CloudBackupManager.exportBackupZipToCache(applicationContext)
    }.getOrElse { return Result.retry() }

    val current = CloudSyncManager.refreshState(applicationContext)
    if(isStopped || !current.autoBackupEnabled || current.activeProvider != st.activeProvider){zipFile.delete();return Result.success()}
    val upload = try { CloudSyncManager.uploadBackupFile(applicationContext, zipFile) } finally { zipFile.delete() }
    return if (upload.isSuccess) Result.success() else Result.retry()
  }

  companion object {
    private const val WORK_NAME = "sea_auto_cloud_backup"

    fun schedule(
      context: Context,
      enabled: Boolean,
      intervalHours: Int,
      wifiOnly: Boolean,
    ) {
      val wm = WorkManager.getInstance(context.applicationContext)
      if (!enabled) {
        wm.cancelUniqueWork(WORK_NAME)
        return
      }
      val constraints = Constraints.Builder()
        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

      val request = PeriodicWorkRequestBuilder<CloudBackupWorker>(
        intervalHours.toLong().coerceIn(1L, 168L),
        TimeUnit.HOURS,
      )
        .setConstraints(constraints)
        .build()

      wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
  }
}
