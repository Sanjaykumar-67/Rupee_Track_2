package com.example.data.parser

import com.example.domain.model.BankType
import com.example.domain.model.TransactionType

enum class SenderCategory {
  INDIAN_BANK,
  CANARA_BANK,
  CANARA_REWARD_ONLY,
  UNSUPPORTED
}

data class SenderClassification(
  val normalizedSender: String,
  val category: SenderCategory,
  val bankType: BankType?,
  val matchedRule: String
) {
  val isTrackedBank: Boolean get() = bankType != null && (category == SenderCategory.INDIAN_BANK || category == SenderCategory.CANARA_BANK)
}

data class ParsedTransactionData(
  val bankType: BankType,
  val transactionType: TransactionType,
  val amountPaise: Long,
  val transactionDateMillis: Long,
  val accountSuffix: String?,
  val senderOrRecipient: String,
  val description: String,
  val transactionReference: String?,
  val balanceAfterPaise: Long?,
  val explicitRefundWording: Boolean,
  val suggestedCategoryName: String
)

sealed class ParseOutcome {
  data class Transaction(val data: ParsedTransactionData) : ParseOutcome()
  data class BalanceOnly(val bankType: BankType, val balancePaise: Long, val accountSuffix: String?, val timestampMillis: Long) : ParseOutcome()
  data class Ignored(val reason: String) : ParseOutcome()
  data class Unrecognized(
    val bankType: BankType,
    val candidateAmountPaise: Long?,
    val candidateDirection: TransactionType?,
    val reason: String
  ) : ParseOutcome()
}

interface BankTransactionParser {
  val bankType: BankType
  fun parse(sender: String, body: String, receivedAtMillis: Long): ParseOutcome
}
