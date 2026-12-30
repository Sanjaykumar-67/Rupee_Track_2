package com.example.data.sms

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.RupeeTrackApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight BroadcastReceiver for real-time incoming SMS notifications.
 * Uses goAsync() with a bounded coroutine scope and always calls finish() in finally.
 */
class BankSmsReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
    val hasReceive = ContextCompat.checkSelfPermission(
      context, Manifest.permission.RECEIVE_SMS
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasReceive) return

    val messages = SmsMessageExtractor.extractFromIntent(intent)
    if (messages.isEmpty()) return

    val app = context.applicationContext as? RupeeTrackApplication ?: return
    val pendingResult = goAsync()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    scope.launch {
      try {
        app.container.smsImportCoordinator.processIncomingMessages(messages)
      } finally {
        pendingResult.finish()
      }
    }
  }
}
