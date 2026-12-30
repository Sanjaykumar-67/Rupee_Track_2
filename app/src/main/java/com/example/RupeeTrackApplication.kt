package com.example

import android.app.Application
import com.example.di.AppContainer
import com.example.worker.SmsReconciliationWorker

class RupeeTrackApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    // Schedule battery-friendly periodic reconciliation only (NOT a real-time SMS listener)
    if (container.smsInboxScanner.hasReadSmsPermission()) {
      SmsReconciliationWorker.schedulePeriodicReconciliation(this)
    }
  }
}
