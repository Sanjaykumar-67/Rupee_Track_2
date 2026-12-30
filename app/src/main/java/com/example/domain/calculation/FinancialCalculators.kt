package com.example.domain.calculation

import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.BankAccountSummary
import com.example.domain.model.BankType
import com.example.domain.model.CategoryBreakdownItem
import com.example.domain.model.DailyBudgetBreakdown
import com.example.domain.model.FinancialSummary
import com.example.domain.model.TransactionType
import com.example.domain.model.TrendPoint
import kotlin.math.abs

object BudgetCalculator {
  fun calculateDailyBudget(
    epochDay: Long,
    budgetPaise: Long,
    transactionsOnDay: List<TransactionEntity>
  ): DailyBudgetBreakdown {
    var grossExpense = 0L
    var refunds = 0L
    var credits = 0L
    var counted = 0

    for (tx in transactionsOnDay) {
      if (tx.amountPaise <= 0L) continue
      when (tx.transactionType) {
        TransactionType.DEBIT -> {
          grossExpense += tx.amountPaise
          counted++
        }
        TransactionType.REFUND -> {
          refunds += tx.amountPaise
          counted++
        }
        TransactionType.CREDIT -> {
          credits += tx.amountPaise
          counted++
        }
        TransactionType.TRANSFER -> {
          counted++
        }
        TransactionType.UNKNOWN -> Unit // Zero effect on budget until confirmed
      }
    }

    val netSpend = grossExpense - refunds
    val remaining = budgetPaise - netSpend
    val overBudget = if (remaining < 0L) -remaining else 0L

    return DailyBudgetBreakdown(
      epochDay = epochDay,
      budgetPaise = budgetPaise,
      grossExpensePaise = grossExpense,
      refundPaise = refunds,
      netSpendPaise = netSpend,
      remainingPaise = remaining,
      overBudgetPaise = overBudget,
      transactionCount = counted,
      creditPaise = credits
    )
  }
}

object FinancialSummaryCalculator {
  fun summarize(transactions: List<TransactionEntity>, daysInPeriod: Int = 1): FinancialSummary {
    var totalExpense = 0L
    var totalRefund = 0L
    var totalIncome = 0L
    var totalTransfer = 0L
    var largestExpense = 0L
    var largestLabel = ""
    var validCount = 0
    val activeDaysSet = HashSet<Long>()

    for (tx in transactions) {
      if (tx.amountPaise <= 0L) continue
      when (tx.transactionType) {
        TransactionType.DEBIT -> {
          totalExpense += tx.amountPaise
          validCount++
          activeDaysSet.add(tx.transactionEpochDay)
          if (tx.amountPaise > largestExpense) {
            largestExpense = tx.amountPaise
            largestLabel = tx.senderOrRecipient.ifBlank { tx.description }.ifBlank { "Expense" }
          }
        }
        TransactionType.REFUND -> {
          totalRefund += tx.amountPaise
          validCount++
          activeDaysSet.add(tx.transactionEpochDay)
        }
        TransactionType.CREDIT -> {
          totalIncome += tx.amountPaise
          validCount++
          activeDaysSet.add(tx.transactionEpochDay)
        }
        TransactionType.TRANSFER -> {
          totalTransfer += tx.amountPaise
          validCount++
        }
        TransactionType.UNKNOWN -> Unit
      }
    }

    val netSpend = totalExpense - totalRefund
    val divisor = if (daysInPeriod > 0) daysInPeriod else 1
    val avgDaily = if (netSpend > 0L) netSpend / divisor else 0L

    return FinancialSummary(
      totalExpensePaise = totalExpense,
      totalRefundPaise = totalRefund,
      netSpendPaise = netSpend,
      totalIncomePaise = totalIncome,
      totalTransferPaise = totalTransfer,
      transactionCount = validCount,
      dailyAverageExpensePaise = avgDaily,
      largestExpensePaise = largestExpense,
      largestExpenseLabel = largestLabel,
      activeDays = activeDaysSet.size
    )
  }

  fun computePercentDelta(currentPaise: Long, previousPaise: Long): Int? {
    if (previousPaise <= 0L) return null
    val diff = currentPaise - previousPaise
    return ((diff * 100L) / previousPaise).toInt()
  }
}

object BankAccountSummaryService {
  fun buildBankSummaries(
    allTransactions: List<TransactionEntity>,
    periodTransactions: List<TransactionEntity>,
    todayEpochDay: Long,
    accountSuffixByBank: Map<BankType, String?> = emptyMap()
  ): List<BankAccountSummary> {
    // Strict required order: 1. Indian Bank, 2. Canara Bank
    return BankType.TRACKED_BANKS.map { bank ->
      val bankAll = allTransactions.filter { it.bankType == bank && it.transactionType != TransactionType.UNKNOWN }
      val bankPeriod = periodTransactions.filter { it.bankType == bank && it.transactionType != TransactionType.UNKNOWN }
      val bankToday = bankAll.filter { it.transactionEpochDay == todayEpochDay }

      val latestBalanceTx = bankAll
        .filter { it.balanceAfterPaise != null }
        .maxWithOrNull(compareBy<TransactionEntity> { it.transactionDateMillis }.thenBy { it.receivedAtMillis }.thenBy { it.id })

      val latestTx = bankAll
        .maxWithOrNull(compareBy<TransactionEntity> { it.transactionDateMillis }.thenBy { it.receivedAtMillis }.thenBy { it.id })

      val todayDebit = bankToday.filter { it.transactionType == TransactionType.DEBIT }.sumOf { it.amountPaise }
      val todayCredit = bankToday.filter { it.transactionType == TransactionType.CREDIT }.sumOf { it.amountPaise }
      val todayRefund = bankToday.filter { it.transactionType == TransactionType.REFUND }.sumOf { it.amountPaise }

      val periodDebit = bankPeriod.filter { it.transactionType == TransactionType.DEBIT }.sumOf { it.amountPaise }
      val periodCredit = bankPeriod.filter { it.transactionType == TransactionType.CREDIT }.sumOf { it.amountPaise }

      BankAccountSummary(
        bankType = bank,
        accountSuffix = accountSuffixByBank[bank] ?: latestBalanceTx?.description?.takeIf { false },
        lastReportedBalancePaise = latestBalanceTx?.balanceAfterPaise,
        lastBalanceTimestampMillis = latestBalanceTx?.transactionDateMillis,
        todayDebitPaise = todayDebit,
        todayCreditPaise = todayCredit,
        todayRefundPaise = todayRefund,
        todayNetSpendPaise = todayDebit - todayRefund,
        periodDebitPaise = periodDebit,
        periodCreditPaise = periodCredit,
        totalTransactionCount = bankPeriod.size,
        latestTitle = latestTx?.senderOrRecipient?.ifBlank { latestTx.description },
        latestAmountPaise = latestTx?.amountPaise,
        latestType = latestTx?.transactionType,
        latestTimestampMillis = latestTx?.transactionDateMillis
      )
    }
  }
}

object CategoryAnalyticsService {
  fun buildExpenseBreakdown(
    transactions: List<TransactionEntity>,
    categories: List<CategoryEntity>
  ): List<CategoryBreakdownItem> {
    val categoryMap = categories.associateBy { it.id }
    val debits = transactions.filter { it.transactionType == TransactionType.DEBIT && it.amountPaise > 0L }
    if (debits.isEmpty()) return emptyList()

    val grouped = debits.groupBy { it.categoryId }
    val totalDebit = debits.sumOf { it.amountPaise }.coerceAtLeast(1L)

    return grouped.entries.map { (catId, list) ->
      val cat = categoryMap[catId]
      val sum = list.sumOf { it.amountPaise }
      CategoryBreakdownItem(
        categoryId = catId,
        name = cat?.name ?: "Uncategorized",
        iconKey = cat?.iconKey ?: "other",
        colorHex = cat?.colorHex ?: "#7A8095",
        spentPaise = sum,
        percentage = (sum.toFloat() / totalDebit.toFloat()) * 100f,
        transactionCount = list.size,
        monthlyLimitPaise = cat?.monthlyLimitPaise
      )
    }.sortedByDescending { it.spentPaise }
  }

  fun buildDailyTrendPoints(
    transactions: List<TransactionEntity>,
    startEpochDay: Long,
    endEpochDay: Long
  ): List<TrendPoint> {
    if (endEpochDay < startEpochDay) return emptyList()
    val grouped = transactions.groupBy { it.transactionEpochDay }
    val totalDays = (endEpochDay - startEpochDay + 1).toInt().coerceAtLeast(1)

    return if (totalDays <= 45) {
      (startEpochDay..endEpochDay).map { day ->
        val dayTx = grouped[day].orEmpty()
        TrendPoint(
          label = DateUtilsLocal.formatEpochDayShort(day),
          epochDay = day,
          expensePaise = dayTx.filter { it.transactionType == TransactionType.DEBIT }.sumOf { it.amountPaise },
          incomePaise = dayTx.filter { it.transactionType == TransactionType.CREDIT }.sumOf { it.amountPaise },
          refundPaise = dayTx.filter { it.transactionType == TransactionType.REFUND }.sumOf { it.amountPaise }
        )
      }
    } else {
      val bucketSize = (totalDays / 12).coerceAtLeast(7)
      val points = ArrayList<TrendPoint>()
      var cursor = startEpochDay
      while (cursor <= endEpochDay) {
        val bucketEnd = (cursor + bucketSize - 1).coerceAtMost(endEpochDay)
        var exp = 0L
        var inc = 0L
        var ref = 0L
        for (d in cursor..bucketEnd) {
          val list = grouped[d].orEmpty()
          exp += list.filter { it.transactionType == TransactionType.DEBIT }.sumOf { it.amountPaise }
          inc += list.filter { it.transactionType == TransactionType.CREDIT }.sumOf { it.amountPaise }
          ref += list.filter { it.transactionType == TransactionType.REFUND }.sumOf { it.amountPaise }
        }
        points.add(
          TrendPoint(
            label = DateUtilsLocal.formatEpochDayShort(cursor),
            epochDay = cursor,
            expensePaise = exp,
            incomePaise = inc,
            refundPaise = ref
          )
        )
        cursor = bucketEnd + 1
      }
      points
    }
  }
}

object RefundCalculationService {
  private val refundKeywords = listOf(
    "refund", "refunded", "reversal", "reversed", "returned", "chargeback",
    "cashback reversed", "rev:", "txn rev", "upi rev", "failed txn", "auto-reversed"
  )

  fun hasExplicitRefundWording(messageBody: String): Boolean {
    val lower = messageBody.lowercase()
    return refundKeywords.any { lower.contains(it) }
  }

  /**
   * Matches a refund credit candidate to an existing un-refunded debit without
   * allowing the same debit to be matched twice.
   */
  fun findMatchingOriginalDebit(
    bankType: BankType,
    amountPaise: Long,
    reference: String?,
    refundTimestampMillis: Long,
    explicitRefundWording: Boolean,
    existingTransactions: List<TransactionEntity>,
    alreadyLinkedDebitIds: Set<Long>
  ): TransactionEntity? {
    val eligibleDebits = existingTransactions.filter { tx ->
      tx.bankType == bankType &&
        tx.transactionType == TransactionType.DEBIT &&
        tx.id !in alreadyLinkedDebitIds &&
        tx.transactionDateMillis <= refundTimestampMillis + 86_400_000L
    }

    if (!reference.isNullOrBlank() && reference.length >= 6) {
      val exactRefMatch = eligibleDebits.firstOrNull {
        it.transactionReference?.equals(reference, ignoreCase = true) == true
      }
      if (exactRefMatch != null) return exactRefMatch
    }

    // Only match by exact amount + recent window when explicit refund wording is present
    if (explicitRefundWording) {
      val windowMillis = 30L * 86_400_000L
      return eligibleDebits
        .filter { it.amountPaise == amountPaise && abs(refundTimestampMillis - it.transactionDateMillis) <= windowMillis }
        .maxByOrNull { it.transactionDateMillis }
    }
    return null
  }
}

object TransactionValidationService {
  fun validateManualEntry(amountPaise: Long?, categoryId: Long?, bankAccountId: Long?): String? {
    if (amountPaise == null || amountPaise <= 0L) return "Enter a valid amount greater than ₹0."
    if (amountPaise > MoneyUtils.MAX_BUDGET_PAISE * 10L) return "Amount exceeds supported maximum."
    if (categoryId == null || categoryId <= 0L) return "Select a category."
    if (bankAccountId == null || bankAccountId <= 0L) return "Select an account."
    return null
  }

  fun validateBudget(amountPaise: Long?): String? {
    if (amountPaise == null || amountPaise < MoneyUtils.MIN_BUDGET_PAISE) return "Budget must be at least ₹1.00."
    if (amountPaise > MoneyUtils.MAX_BUDGET_PAISE) return "Budget must be ₹10,00,000 or less."
    return null
  }
}
