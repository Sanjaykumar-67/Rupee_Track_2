package com.example.data.parser

import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.UnrecognizedAlertDao
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UnrecognizedAlertEntity
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.RefundCalculationService
import com.example.domain.model.BankType
import com.example.domain.model.ReviewStatus
import com.example.domain.model.TransactionType
import java.security.MessageDigest

object TransactionDirectionClassifier {
  fun classify(parsed: ParsedTransactionData, matchedOriginalDebit: TransactionEntity?): TransactionType {
    return when {
      parsed.transactionType == TransactionType.REFUND -> TransactionType.REFUND
      parsed.transactionType == TransactionType.CREDIT && (parsed.explicitRefundWording || matchedOriginalDebit != null) -> TransactionType.REFUND
      else -> parsed.transactionType
    }
  }
}

object TransactionValidator {
  fun validate(parsed: ParsedTransactionData): String? {
    if (parsed.amountPaise <= 0L) return "non_positive_amount"
    if (parsed.amountPaise > 1_000_000_000L) return "unrealistic_amount"
    if (parsed.transactionType == TransactionType.UNKNOWN) return "unknown_direction"
    if (parsed.transactionDateMillis <= 0L) return "invalid_timestamp"
    if (parsed.bankType == BankType.CASH_MANUAL) return "invalid_sms_bank"
    return null
  }
}

object TransactionDeduplicator {
  fun buildFingerprint(
    bankType: BankType,
    accountSuffix: String?,
    transactionType: TransactionType,
    amountPaise: Long,
    transactionDateMillis: Long,
    reference: String?,
    senderOrRecipient: String,
    receivedAtMillis: Long,
    smsProviderId: String? = null
  ): String {
    val epochDay = DateUtilsLocal.millisToEpochDay(transactionDateMillis)
    val suffixNorm = accountSuffix?.trim()?.takeLast(4).orEmpty()
    val refNorm = reference?.trim()?.uppercase().orEmpty()
    val key = if (refNorm.length >= 6) {
      // Strong bank reference uniquely identifies the transaction even across different SMS formatting
      "REF|${bankType.name}|$suffixNorm|${transactionType.name}|$amountPaise|$refNorm"
    } else if (!smsProviderId.isNullOrBlank()) {
      // Stable SMS provider message ID prevents duplicate inbox/re-scan entries while allowing two distinct same-amount txns
      "PID|${bankType.name}|$suffixNorm|${transactionType.name}|$amountPaise|$epochDay|$smsProviderId"
    } else {
      // Live fallback fingerprint with minute bucket so two separate identical-amount txns minutes apart stay distinct
      val minuteBucket = receivedAtMillis / 60_000L
      val partyNorm = senderOrRecipient.trim().uppercase().take(24)
      "FBP|${bankType.name}|$suffixNorm|${transactionType.name}|$amountPaise|$epochDay|$partyNorm|$minuteBucket"
    }
    return sha256Hex(key)
  }

  fun buildAlertFingerprint(bankType: BankType, senderId: String, receivedAtMillis: Long, redactedPreview: String): String {
    val minuteBucket = receivedAtMillis / 60_000L
    return sha256Hex("ALT|${bankType.name}|$senderId|$minuteBucket|${redactedPreview.take(40)}")
  }

  suspend fun isDuplicate(
    transactionDao: TransactionDao,
    fingerprint: String,
    smsProviderId: String?
  ): Boolean {
    if (!smsProviderId.isNullOrBlank() && transactionDao.findBySmsProviderId(smsProviderId) != null) {
      return true
    }
    return transactionDao.findByFingerprint(fingerprint) != null
  }

  private fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(32)
  }
}

class RefundMatcher(private val transactionDao: TransactionDao) {
  suspend fun findOriginalDebit(parsed: ParsedTransactionData): TransactionEntity? {
    if (parsed.transactionType != TransactionType.CREDIT && parsed.transactionType != TransactionType.REFUND) {
      return null
    }
    val candidates = transactionDao.getCandidateDebitsForRefund(
      bankType = parsed.bankType,
      maxMillis = parsed.transactionDateMillis + 86_400_000L
    )
    if (candidates.isEmpty()) return null
    val alreadyLinked = transactionDao.getLinkedOriginalDebitIds().toHashSet()
    return RefundCalculationService.findMatchingOriginalDebit(
      bankType = parsed.bankType,
      amountPaise = parsed.amountPaise,
      reference = parsed.transactionReference,
      refundTimestampMillis = parsed.transactionDateMillis,
      explicitRefundWording = parsed.explicitRefundWording,
      existingTransactions = candidates,
      alreadyLinkedDebitIds = alreadyLinked
    )
  }
}

class UnrecognizedAlertProcessor(private val alertDao: UnrecognizedAlertDao) {
  suspend fun enqueueIfSafe(
    bankType: BankType,
    senderId: String,
    body: String,
    receivedAtMillis: Long,
    smsProviderId: String?,
    candidateAmountPaise: Long?,
    candidateDirection: TransactionType?
  ): Boolean {
    // Never enqueue OTPs or promotional junk into the review queue
    if (TransactionParserUtils.isOtpMessage(body) || TransactionParserUtils.isPromotionalMessage(body)) {
      return false
    }
    val redacted = TransactionParserUtils.buildRedactedPreview(body)
    val fp = TransactionDeduplicator.buildAlertFingerprint(bankType, senderId, receivedAtMillis, redacted)
    val rowId = alertDao.insertIgnore(
      UnrecognizedAlertEntity(
        bankType = bankType,
        senderId = senderId,
        receivedAtMillis = receivedAtMillis,
        sourceSmsProviderId = smsProviderId,
        redactedPreview = redacted,
        candidateAmountPaise = candidateAmountPaise,
        candidateDirection = candidateDirection,
        fingerprint = fp,
        reviewStatus = ReviewStatus.PENDING
      )
    )
    return rowId != -1L
  }
}
