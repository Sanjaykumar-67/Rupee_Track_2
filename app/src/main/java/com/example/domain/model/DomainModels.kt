package com.example.domain.model

enum class BankType(val displayName: String, val shortCode: String, val sortOrder: Int) {
  INDIAN_BANK("Indian Bank", "IB", 0),
  CANARA_BANK("Canara Bank", "CB", 1),
  CASH_MANUAL("Cash / Manual", "CM", 2);

  companion object {
    val TRACKED_BANKS: List<BankType> = listOf(INDIAN_BANK, CANARA_BANK)
    val ALL_IN_ORDER: List<BankType> = listOf(INDIAN_BANK, CANARA_BANK, CASH_MANUAL)
  }
}

enum class ThemeMode(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark")
}

enum class TransactionType(val label: String, val isIncomeLike: Boolean) {
  DEBIT("Debit", false),
  CREDIT("Credit", true),
  REFUND("Refund", true),
  TRANSFER("Transfer", false),
  UNKNOWN("Needs Review", false)
}

enum class SourceType(val label: String) {
  SMS_IMPORT("SMS Import"),
  SMS_LIVE("Live SMS"),
  MANUAL("Manual Entry"),
  REVIEW_CONFIRMED("Reviewed Alert")
}

enum class ImportStatus(val label: String) {
  IDLE("Idle"),
  RUNNING("Syncing"),
  COMPLETED("Sync Complete"),
  FAILED("Sync Failed"),
  PAUSED("Paused")
}

enum class ReviewStatus {
  PENDING,
  RESOLVED,
  DISMISSED
}

enum class CategoryType {
  EXPENSE,
  INCOME,
  BOTH
}

enum class ProcessingStatus {
  CONFIRMED,
  MANUAL,
  REVIEWED
}

enum class TimeRangeFilter(val label: String) {
  D7("7D"),
  M1("1M"),
  M3("3M"),
  M6("6M"),
  Y1("1Y"),
  CUSTOM("Custom")
}

enum class InsightTab(val label: String) {
  MONTH("Month"),
  QUARTER("Quarter"),
  YEAR("Year")
}

data class DailyBudgetBreakdown(
  val epochDay: Long,
  val budgetPaise: Long,
  val grossExpensePaise: Long,
  val refundPaise: Long,
  val netSpendPaise: Long,
  val remainingPaise: Long,
  val overBudgetPaise: Long,
  val transactionCount: Int,
  val creditPaise: Long = 0L
) {
  val isOverBudget: Boolean get() = overBudgetPaise > 0L
  val progressFraction: Float
    get() = if (budgetPaise <= 0L) 0f else (netSpendPaise.coerceAtLeast(0L).toFloat() / budgetPaise.toFloat()).coerceIn(0f, 1.5f)
}

data class FinancialSummary(
  val totalExpensePaise: Long = 0L,
  val totalRefundPaise: Long = 0L,
  val netSpendPaise: Long = 0L,
  val totalIncomePaise: Long = 0L,
  val totalTransferPaise: Long = 0L,
  val transactionCount: Int = 0,
  val dailyAverageExpensePaise: Long = 0L,
  val largestExpensePaise: Long = 0L,
  val largestExpenseLabel: String = "",
  val activeDays: Int = 0
)

data class BankAccountSummary(
  val bankType: BankType,
  val accountSuffix: String?,
  val lastReportedBalancePaise: Long?,
  val lastBalanceTimestampMillis: Long?,
  val todayDebitPaise: Long,
  val todayCreditPaise: Long,
  val todayRefundPaise: Long,
  val todayNetSpendPaise: Long,
  val periodDebitPaise: Long,
  val periodCreditPaise: Long,
  val totalTransactionCount: Int,
  val latestTitle: String?,
  val latestAmountPaise: Long?,
  val latestType: TransactionType?,
  val latestTimestampMillis: Long?
)

data class CategoryBreakdownItem(
  val categoryId: Long,
  val name: String,
  val iconKey: String,
  val colorHex: String,
  val spentPaise: Long,
  val percentage: Float,
  val transactionCount: Int,
  val monthlyLimitPaise: Long?
)

data class TrendPoint(
  val label: String,
  val epochDay: Long,
  val expensePaise: Long,
  val incomePaise: Long,
  val refundPaise: Long
)

data class SyncTelemetrySummary(
  val indianBankStatus: ImportStatus = ImportStatus.IDLE,
  val canaraBankStatus: ImportStatus = ImportStatus.IDLE,
  val overallStatus: ImportStatus = ImportStatus.IDLE,
  val scannedCount: Int = 0,
  val indianDetectedCount: Int = 0,
  val canaraDetectedCount: Int = 0,
  val debitImportedCount: Int = 0,
  val creditImportedCount: Int = 0,
  val refundImportedCount: Int = 0,
  val duplicateSkippedCount: Int = 0,
  val ignoredCount: Int = 0,
  val reviewQueuedCount: Int = 0,
  val failedCount: Int = 0,
  val lastSuccessfulImportMillis: Long? = null,
  val lastFailedImportMillis: Long? = null
) {
  val totalDetectedCount: Int get() = indianDetectedCount + canaraDetectedCount
  val totalImportedCount: Int get() = debitImportedCount + creditImportedCount + refundImportedCount
}

data class SmsPermissionStatus(
  val canReadHistoricalSms: Boolean = false,
  val canReceiveLiveSms: Boolean = false
) {
  val isFullyGranted: Boolean get() = canReadHistoricalSms && canReceiveLiveSms
  val isPartiallyGranted: Boolean get() = canReadHistoricalSms != canReceiveLiveSms
}
