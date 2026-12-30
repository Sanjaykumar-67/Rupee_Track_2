package com.example.data.parser

import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.calculation.RefundCalculationService
import com.example.domain.model.BankType
import com.example.domain.model.TransactionType

/**
 * Dedicated, extensible Indian Bank SMS parser supporting multiple real-world debit, credit,
 * UPI, IMPS, NEFT, refund/reversal, and balance-only alert structures without fabricating fields.
 */
class IndianBankSmsParser : BankTransactionParser {
  override val bankType: BankType = BankType.INDIAN_BANK

  // Separate rule collections so new Indian Bank templates can be added independently
  private val debitPatterns = listOf(
    Regex("(?:debited(?:\\s+by|\\s+for|\\s+with)?|dr\\.?|withdrawn|spent|paid)\\s*(?:of\\s*)?(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE),
    Regex("(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:is|has been|was)?\\s*(?:debited|withdrawn|spent|paid|deducted|dr\\.?)", RegexOption.IGNORE_CASE),
    Regex("a/c\\s*[^\\s]+\\s*debited\\s*(?:for|by|with)?\\s*(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
  )

  private val creditPatterns = listOf(
    Regex("(?:credited(?:\\s+by|\\s+with|\\s+for)?|cr\\.?|received|deposited)\\s*(?:of\\s*)?(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE),
    Regex("(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:is|has been|was)?\\s*(?:credited|deposited|received|cr\\.?)", RegexOption.IGNORE_CASE),
    Regex("a/c\\s*[^\\s]+\\s*credited\\s*(?:with|by|for)?\\s*(?:INR|Rs\\.?|₹)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
  )

  private val refundPatterns = listOf(
    Regex("(?:refund|reversal|reversed)\\s*(?:of\\s*)?(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE),
    Regex("(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:has been\\s+|is\\s+)?(?:refunded|reversed)", RegexOption.IGNORE_CASE)
  )

  private val toPartyPatterns = listOf(
    Regex("\\bto\\s+(?:VPA\\s+)?([^;,.]+?)(?:;|\\.|,|\\s+Ref|\\s+UPI|\\s+RRN|\\s+Bal|\\s+Avl|\\s+on\\s+\\d|-\\s*Indian|$)", RegexOption.IGNORE_CASE),
    Regex("\\btransfer(?:red)?\\s+to\\s+([^;,.]+?)(?:;|\\.|,|\\s+Ref|\\s+Bal|$)", RegexOption.IGNORE_CASE),
    Regex("\\bat\\s+([^;,.]+?)(?:\\s+on\\s+\\d|;|\\.|,|\\s+Avl|\\s+Bal|$)", RegexOption.IGNORE_CASE)
  )

  private val fromPartyPatterns = listOf(
    Regex("\\bfrom\\s+(?:VPA\\s+)?([^;,.]+?)(?:;|\\.|,|\\s+Ref|\\s+UPI|\\s+RRN|\\s+Bal|\\s+Avl|\\s+on\\s+\\d|-\\s*Indian|$)", RegexOption.IGNORE_CASE),
    Regex("\\bby\\s+([^;,.]+?)(?:\\s+Ref|\\s+UPI|;|\\.|,|\\s+Bal|$)", RegexOption.IGNORE_CASE)
  )

  override fun parse(sender: String, body: String, receivedAtMillis: Long): ParseOutcome {
    val clean = TransactionParserUtils.normalizeSpaces(body)
    if (clean.isBlank()) return ParseOutcome.Ignored("empty_body")
    if (TransactionParserUtils.isOtpMessage(clean)) return ParseOutcome.Ignored("otp_message")
    if (TransactionParserUtils.isPromotionalMessage(clean)) return ParseOutcome.Ignored("promo_message")

    val accountSuffix = TransactionParserUtils.extractAccountSuffix(clean)
    val balancePaise = TransactionParserUtils.extractBalancePaise(clean)
    val reference = TransactionParserUtils.extractReference(clean)
    val dateStr = TransactionParserUtils.extractDateString(clean)
    val txMillis = if (dateStr != null) DateUtilsLocal.parseBankDateToMillis(dateStr, receivedAtMillis) else receivedAtMillis
    val explicitRefund = RefundCalculationService.hasExplicitRefundWording(clean)

    val refundMatch = refundPatterns.firstNotNullOfOrNull { it.find(clean) }
    val debitMatch = debitPatterns.firstNotNullOfOrNull { it.find(clean) }
    val creditMatch = creditPatterns.firstNotNullOfOrNull { it.find(clean) }

    // Reject contradictory debit + credit alerts into review queue safely
    if (debitMatch != null && creditMatch != null && refundMatch == null && !explicitRefund) {
      return ParseOutcome.Unrecognized(
        bankType = bankType,
        candidateAmountPaise = null,
        candidateDirection = null,
        reason = "contradictory_direction_signals"
      )
    }

    val selectedMatch = when {
      refundMatch != null -> refundMatch to TransactionType.REFUND
      creditMatch != null && explicitRefund -> creditMatch to TransactionType.REFUND
      creditMatch != null -> creditMatch to TransactionType.CREDIT
      debitMatch != null -> debitMatch to TransactionType.DEBIT
      else -> null
    }

    if (selectedMatch == null) {
      if (balancePaise != null && Regex("available balance|avl\\.?\\s*bal|current balance|bal\\s*is", RegexOption.IGNORE_CASE).containsMatchIn(clean)) {
        return ParseOutcome.BalanceOnly(bankType, balancePaise, accountSuffix, txMillis)
      }
      if (!TransactionParserUtils.hasTransactionSignal(clean)) {
        return ParseOutcome.Ignored("no_transaction_signal")
      }
      return ParseOutcome.Unrecognized(
        bankType = bankType,
        candidateAmountPaise = TransactionParserUtils.extractTransactionAmountPaise(clean),
        candidateDirection = inferCandidateDirection(clean),
        reason = "unmatched_indian_bank_format"
      )
    }

    val (match, txType) = selectedMatch
    val amountPaise = MoneyUtils.parseRupeesToPaise(match.groupValues[1])
    if (amountPaise == null || amountPaise <= 0L) {
      return ParseOutcome.Unrecognized(
        bankType = bankType,
        candidateAmountPaise = null,
        candidateDirection = txType,
        reason = "invalid_amount"
      )
    }

    // Avoid treating balance amount as transaction amount if regex overlapped
    if (balancePaise != null && amountPaise == balancePaise &&
      Regex("bal(?:ance)?\\s*(?:is|:|-)?\\s*(?:INR|Rs\\.?|₹)?\\s*" + Regex.escape(match.groupValues[1]), RegexOption.IGNORE_CASE).containsMatchIn(clean) &&
      debitMatch == null && creditMatch == null
    ) {
      return ParseOutcome.BalanceOnly(bankType, balancePaise, accountSuffix, txMillis)
    }

    val partyPatterns = if (txType == TransactionType.DEBIT) toPartyPatterns else fromPartyPatterns
    val counterparty = partyPatterns.firstNotNullOfOrNull { it.find(clean)?.groupValues?.getOrNull(1) }
      ?.trim()
      ?.takeIf { it.isNotBlank() && !it.startsWith("A/c", ignoreCase = true) && !it.startsWith("Acct", ignoreCase = true) && !it.equals("your", ignoreCase = true) }
      ?: when {
        clean.contains("ATM", ignoreCase = true) -> "ATM Withdrawal"
        txType == TransactionType.REFUND -> "Indian Bank Refund"
        txType == TransactionType.CREDIT -> "Indian Bank Credit"
        else -> "Indian Bank Debit"
      }

    val description = when {
      txType == TransactionType.REFUND -> "Refund • $counterparty"
      clean.contains("UPI", ignoreCase = true) -> "UPI • $counterparty"
      clean.contains("IMPS", ignoreCase = true) -> "IMPS • $counterparty"
      clean.contains("NEFT", ignoreCase = true) -> "NEFT • $counterparty"
      clean.contains("RTGS", ignoreCase = true) -> "RTGS • $counterparty"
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

  private fun inferCandidateDirection(clean: String): TransactionType? {
    val hasDr = Regex("\\b(debited|debit|dr\\.?|withdrawn|spent|paid)\\b", RegexOption.IGNORE_CASE).containsMatchIn(clean)
    val hasCr = Regex("\\b(credited|credit|cr\\.?|received|deposited)\\b", RegexOption.IGNORE_CASE).containsMatchIn(clean)
    val hasRef = RefundCalculationService.hasExplicitRefundWording(clean)
    return when {
      hasRef -> TransactionType.REFUND
      hasDr && !hasCr -> TransactionType.DEBIT
      hasCr && !hasDr -> TransactionType.CREDIT
      else -> null
    }
  }
}
