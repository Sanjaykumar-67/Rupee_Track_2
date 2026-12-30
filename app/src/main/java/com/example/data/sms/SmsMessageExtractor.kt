package com.example.data.sms

import android.content.Intent
import android.provider.Telephony

data class RawSmsMessage(
  val providerId: String?,
  val numericId: Long,
  val sender: String,
  val body: String,
  val receivedAtMillis: Long
)

object SmsMessageExtractor {
  /**
   * Safely extracts incoming SMS messages from an SMS_RECEIVED broadcast, concatenating multi-part PDUs
   * grouped by sender so split bank alerts parse as a single coherent message.
   */
  fun extractFromIntent(intent: Intent?): List<RawSmsMessage> {
    if (intent == null || intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
      return emptyList()
    }
    val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return emptyList()
    if (parts.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<android.telephony.SmsMessage>>()
    for (part in parts) {
      val sender = part.displayOriginatingAddress ?: part.originatingAddress ?: continue
      grouped.getOrPut(sender) { mutableListOf() }.add(part)
    }

    return grouped.map { (sender, segments) ->
      val body = segments.joinToString(separator = "") { it.displayMessageBody ?: it.messageBody.orEmpty() }
      val ts = segments.minOfOrNull { it.timestampMillis }?.takeIf { it > 0L } ?: System.currentTimeMillis()
      RawSmsMessage(
        providerId = null,
        numericId = 0L,
        sender = sender,
        body = body,
        receivedAtMillis = ts
      )
    }
  }
}
