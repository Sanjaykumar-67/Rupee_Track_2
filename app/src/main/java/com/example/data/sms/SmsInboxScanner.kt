package com.example.data.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.data.parser.BankSenderClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cursor-paginated SMS inbox scanner. Never loads the entire inbox into memory,
 * checks sender IDs before extracting/parsing full bodies, and ignores personal conversations.
 */
class SmsInboxScanner(
  private val context: Context,
  private val senderClassifier: BankSenderClassifier
) {
  companion object {
    const val DEFAULT_BATCH_SIZE = 100
  }

  fun hasReadSmsPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

  fun hasReceiveSmsPermission(): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

  /**
   * Streams batches of candidate bank SMS messages ordered ascending by (_ID) so checkpoints
   * advance monotonically and survive process death or cancellation.
   */
  suspend fun scanBatches(
    afterMessageId: Long,
    batchSize: Int = DEFAULT_BATCH_SIZE,
    onBatch: suspend (batchScannedTotal: Int, lastIdInBatch: Long, lastTsInBatch: Long, candidates: List<RawSmsMessage>) -> Unit
  ): Int = withContext(Dispatchers.IO) {
    if (!hasReadSmsPermission()) {
      throw SecurityException("READ_SMS permission is not granted")
    }

    val projection = arrayOf(
      Telephony.Sms.Inbox._ID,
      Telephony.Sms.Inbox.ADDRESS,
      Telephony.Sms.Inbox.BODY,
      Telephony.Sms.Inbox.DATE
    )

    var cursorAfterId = afterMessageId
    var totalScanned = 0

    while (true) {
      val selection = "${Telephony.Sms.Inbox._ID} > ?"
      val selectionArgs = arrayOf(cursorAfterId.toString())
      val sortOrder = "${Telephony.Sms.Inbox._ID} ASC LIMIT $batchSize"

      val candidates = ArrayList<RawSmsMessage>()
      var rowsInBatch = 0
      var lastId = cursorAfterId
      var lastTs = 0L

      val cursor = try {
        context.contentResolver.query(
          Telephony.Sms.Inbox.CONTENT_URI,
          projection,
          selection,
          selectionArgs,
          sortOrder
        )
      } catch (e: SecurityException) {
        throw e
      } catch (_: Exception) {
        // Some OEM providers reject LIMIT inside sortOrder; fall back to bounded manual loop
        context.contentResolver.query(
          Telephony.Sms.Inbox.CONTENT_URI,
          projection,
          selection,
          selectionArgs,
          "${Telephony.Sms.Inbox._ID} ASC"
        )
      }

      if (cursor == null) break

      cursor.use { c ->
        val idIdx = c.getColumnIndexOrThrow(Telephony.Sms.Inbox._ID)
        val addrIdx = c.getColumnIndexOrThrow(Telephony.Sms.Inbox.ADDRESS)
        val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.Inbox.BODY)
        val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.Inbox.DATE)

        while (c.moveToNext() && rowsInBatch < batchSize) {
          rowsInBatch++
          totalScanned++
          val msgId = c.getLong(idIdx)
          val sender = c.getString(addrIdx).orEmpty()
          val ts = c.getLong(dateIdx)
          lastId = msgId
          lastTs = ts

          // Filter strictly by sender header FIRST — never read/store unrelated personal chat bodies
          val classification = senderClassifier.classify(sender)
          if (classification.isTrackedBank || classification.category == com.example.data.parser.SenderCategory.CANARA_REWARD_ONLY) {
            val body = c.getString(bodyIdx).orEmpty()
            candidates.add(
              RawSmsMessage(
                providerId = msgId.toString(),
                numericId = msgId,
                sender = sender,
                body = body,
                receivedAtMillis = ts
              )
            )
          }
        }
      }

      if (rowsInBatch == 0) break

      onBatch(rowsInBatch, lastId, lastTs, candidates)
      cursorAfterId = lastId

      if (rowsInBatch < batchSize) break
    }

    totalScanned
  }
}
