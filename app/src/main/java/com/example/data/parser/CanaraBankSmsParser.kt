package com.example.data.parser

import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.calculation.RefundCalculationService
import com.example.domain.model.BankType
import com.example.domain.model.TransactionType

/**
 * Dedicated Canara Bank SMS parser covering debit, credit, UPI, IMPS/NEFT, refund, and balance-only alerts.
 */
class CanaraBankSmsParser : BankTransactionParser {
  override val bankType: BankType = BankType.CANARA_BANK

  private val debitPattern = Regex(
    "(?:Dr\\.|Dr\\s+|debited(?:\\s+with|\\s+by|\\s+for)?|withdrawn|spent|paid)\\s*(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
    RegexOption.IGNORE_CASE
  )
  private val debitPrefixPattern = Regex(
    "(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:has been\\s+)?(?:debited|Dr\\.?)",
    RegexOption.IGNORE_CASE
  )
  private val creditPattern = Regex(
    "(?:Cr\\.|Cr\\s+|credited(?:\\s+with|\\s+by|\\s+for)?|received|deposited)\\s*(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
    RegexOption.IGNORE_CASE
  )
  private val creditPrefixPattern = Regex(
    "(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:has been\\s+)?(?:credited|Cr\\.?)",
    RegexOption.IGNORE_CASE
  )

  private val toPartyPattern = Regex("\\bto\\s+([^;,.]+?)(?:;|\\.|,|\\s+UPI|\\s+Ref|\\s+Bal|\\s+Not you|\\s+-\\s*Canara|$)", RegexOption.IGNORE_CASE)
  private val fromPartyPattern = Regex("\\bfrom\\s+([^;,.]+?)(?:;|\\.|,|\\s+UPI|\\s+Ref|\\s+Bal|\\s+Not you|\\s+-\\s*Canara|$)", RegexOption.IGNORE_CASE)
  private val towardsPattern = Regex("\\btowards\\s+([^;,.]+?)(?:;|\\.|,|\\s+UPI|\\s+Ref|\\s+Bal|$)", RegexOption.IGNORE_CASE)

  override fun parse(sender: String, body: String, receivedAtMillis: Long): ParseOutcome {
    val clean = TransactionParserUtils.normalizeSpaces(body)
    if (clean.isBlank()) return ParseOutcome.Ignored("empty_body")
    if (TransactionParserUtils.isOtpMessage(clean)) return ParseOutcome.Ignored("otp_message")
    if (TransactionParserUtils.isPromotionalMessage(clean)) return ParseOutcome.Ignored("promo_message")

    val debitMatch = debitPattern.find(clean) ?: debitPrefixPattern.find(clean)
    val creditMatch = creditPattern.find(clean) ?: creditPrefixPattern.find(clean)
    val explicitRefund = RefundCalculationService.hasExplicitRefundWording(clean)

    val accountSuffix = TransactionParserUtils.extractAccountSuffix(clean)
    val balancePaise = TransactionParserUtils.extractBalancePaise(clean)
    val reference = TransactionParserUtils.extractReference(clean)
    val dateStr = TransactionParserUtils.extractDateString(clean)
    val txMillis = if (dateStr != null) DateUtilsLocal.parseBankDateToMillis(dateStr, receivedAtMillis) else receivedAtMillis

    // Contradictory debit AND credit wording (e.g., malformed alert) -> send to review queue safely
    if (debitMatch != null && creditMatch != null && !explicitRefund) {
      return ParseOutcome.Unrecognized(
        bankType = bankType,
        candidateAmountPaise = null,
        candidateDirection = null,
        reason = "contradictory_direction_signals"
      )
    }

    // Balance-only alert
    if (debitMatch == null && creditMatch == null) {
      if (balancePaise != null && Regex("available balance|avl\\.?\\s*bal|current balance", RegexOption.IGNORE_CASE).containsMatchIn(clean)) {
        return ParseOutcome.BalanceOnly(bankType, balancePaise, accountSuffix, txMillis)
      }
      if (!TransactionParserUtils.hasTransactionSignal(clean)) {
        return ParseOutcome.Ignored("no_transaction_signal")
      }
      return ParseOutcome.Unrecognized(
        bankType = bankType,
        candidateAmountPaise = TransactionParserUtils.extractTransactionAmountPaise(clean),
        candidateDirection = null,
        reason = "unmatched_canara_format"
      )
    }

    // Ensure a refund reversal is treated as REFUND (positive credit reducing net spend)
    val isCreditLike = creditMatch != null || (explicitRefund && debitMatch == null)
    val rawAmountStr = when {
      creditMatch != null && explicitRefund -> creditMatch.groupValues[1]
      debitMatch != null -> debitMatch.groupValues[1]
      creditMatch != null -> creditMatch.groupValues[1]
      else -> null
    }
    val amountPaise = rawAmountStr?.let { MoneyUtils.parseRupeesToPaise(it) }
    if (amountPaise == null || amountPaise <= 0L) {
      return ParseOutcome.Unrecognized(
        bankType = bankType,
        candidateAmountPaise = null,
        candidateDirection = if (isCreditLike) TransactionType.CREDIT else TransactionType.DEBIT,
        reason = "invalid_amount"
      )
    }

    val txType = when {
      explicitRefund && creditMatch != null -> TransactionType.REFUND
      creditMatch != null -> TransactionType.CREDIT
      else -> TransactionType.DEBIT
    }

    val counterparty = when {
      txType == TransactionType.DEBIT -> (toPartyPattern.find(clean) ?: towardsPattern.find(clean))?.groupValues?.getOrNull(1)
      else -> fromPartyPattern.find(clean)?.groupValues?.getOrNull(1)
    }?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("Acct", ignoreCase = true) }
      ?: when {
        clean.contains("ATM", ignoreCase = true) -> "ATM Withdrawal"
        txType == TransactionType.REFUND -> "Bank Refund"
        txType == TransactionType.CREDIT -> "Canara Credit"
        else -> "Canara Debit"
      }

    val description = when {
      txType == TransactionType.REFUND -> "Refund • $counterparty"
      clean.contains("UPI", ignoreCase = true) -> "UPI • $counterparty"
      clean.contains("IMPS", ignoreCase = true) -> "IMPS • $counterparty"
      clean.contains("NEFT", ignoreCase = true) -> "NEFT • $counterparty"
      clean.contains("ATM", ignoreCase = true) -> "ATM • $counterparty"
      else -> counterparty
    }

    val category = TransactionParserUtils.inferCategoryName(
      description = "$counterparty $description",
      isRefund = txType == TransactionType.REFUND,
      isCredit = txType == TransactionType.CREDIT
    )

    return ParseOutcome.Transaction(
      ParsedTransactionData(
        bankType = bankType,
        transactionType = txType,
        amountPaise = amountPaise,
        transactionDateMillis = txMillis,
        accountSuffix = accountSuffix,
        senderOrRecipient = counterparty,
        description = description,
        transactionReference = reference,
        balanceAfterPaise = balancePaise,
        explicitRefundWording = explicitRefund,
        suggestedCategoryName = category
      )
    )
  }
}
