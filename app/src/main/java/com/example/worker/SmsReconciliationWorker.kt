package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.RupeeTrackApplication
import com.example.domain.model.ImportStatus
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager worker strictly for resumable historical SMS imports,
 * interrupted sync recovery, and periodic reconciliation. NOT a real-time SMS listener.
 */
class SmsReconciliationWorker(
  appContext: Context,
  workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val app = applicationContext as? RupeeTrackApplication ?: return Result.failure()
    val coordinator = app.container.smsImportCoordinator
    if (!app.container.smsInboxScanner.hasReadSmsPermission()) {
      return Result.success()
    }
    if (!app.container.preferences.isSmsAutoSyncEnabled()) {
      return Result.success()
    }

    val forceRescan = inputData.getBoolean(KEY_FORCE_RESCAN, false)
    return when (coordinator.runHistoricalImport(forceFullRescan = forceRescan)) {
      ImportStatus.COMPLETED -> Result.success()
      ImportStatus.PAUSED -> Result.success()
      ImportStatus.FAILED -> if (runAttemptCount < 2) Result.retry() else Result.failure()
      else -> Result.success()
    }
  }

  companion object {
    const val KEY_FORCE_RESCAN = "force_rescan"
    private const val UNIQUE_ONE_TIME = "rupee_track_sms_import"
    private const val UNIQUE_PERIODIC = "rupee_track_sms_reconcile"

    fun enqueueImmediateImport(context: Context, forceFullRescan: Boolean = false) {
      val request = OneTimeWorkRequestBuilder<SmsReconciliationWorker>()
        .setInputData(workDataOf(KEY_FORCE_RESCAN to forceFullRescan))
        .build()
      WorkManager.getInstance(context).enqueueUniqueWork(
        UNIQUE_ONE_TIME,
        ExistingWorkPolicy.REPLACE,
        request
      )
    }

    fun schedulePeriodicReconciliation(context: Context) {
      val request = PeriodicWorkRequestBuilder<SmsReconciliationWorker>(12, TimeUnit.HOURS)
        .setConstraints(
          Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        )
        .build()
      WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        UNIQUE_PERIODIC,
        ExistingPeriodicWorkPolicy.KEEP,
        request
      )
    }
  }
}
