package com.example.presentation.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.data.local.entity.BankAccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DailyBudgetEntity
import com.example.data.local.entity.ProcessingErrorLogEntity
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.local.entity.UnrecognizedAlertEntity
import com.example.data.sms.LiveImportProgress
import com.example.di.AppContainer
import com.example.domain.calculation.BankAccountSummaryService
import com.example.domain.calculation.BudgetCalculator
import com.example.domain.calculation.CategoryAnalyticsService
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.FinancialSummaryCalculator
import com.example.domain.calculation.MoneyUtils
import com.example.domain.calculation.TransactionValidationService
import com.example.domain.model.BankAccountSummary
import com.example.domain.model.BankType
import com.example.domain.model.CategoryBreakdownItem
import com.example.domain.model.DailyBudgetBreakdown
import com.example.domain.model.FinancialSummary
import com.example.domain.model.InsightTab
import com.example.domain.model.SmsPermissionStatus
import com.example.domain.model.SyncTelemetrySummary
import com.example.domain.model.TimeRangeFilter
import com.example.domain.model.TransactionType
import com.example.domain.model.TrendPoint
import com.example.worker.SmsReconciliationWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
  val isLoading: Boolean = true,
  val selectedYear: Int = DateUtilsLocal.currentYearMonth().first,
  val selectedMonthZeroIndexed: Int = DateUtilsLocal.currentYearMonth().second,
  val monthLabel: String = "",
  val monthSummary: FinancialSummary = FinancialSummary(),
  val previousMonthExpenseDeltaPercent: Int? = null,
  val monthlyBudgetPaise: Long = 0L,
  val dailyBudget: DailyBudgetBreakdown = DailyBudgetBreakdown(
    epochDay = DateUtilsLocal.todayEpochDay(),
    budgetPaise = MoneyUtils.DEFAULT_DAILY_BUDGET_PAISE,
    grossExpensePaise = 0L,
    refundPaise = 0L,
    netSpendPaise = 0L,
    remainingPaise = MoneyUtils.DEFAULT_DAILY_BUDGET_PAISE,
    overBudgetPaise = 0L,
    transactionCount = 0
  ),
  val bankSummaries: List<BankAccountSummary> = emptyList(), // Strict order: 1. Indian Bank, 2. Canara Bank
  val trendPoints: List<TrendPoint> = emptyList(),
  val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
  val latestTransactions: List<TransactionWithDetails> = emptyList(),
  val permissionStatus: SmsPermissionStatus = SmsPermissionStatus(),
  val syncTelemetry: SyncTelemetrySummary = SyncTelemetrySummary(),
  val liveProgress: LiveImportProgress = LiveImportProgress(),
  val pendingAlertCount: Int = 0
)

data class InsightUiState(
  val activeTab: InsightTab = InsightTab.MONTH,
  val rangeFilter: TimeRangeFilter = TimeRangeFilter.M1,
  val customStartEpochDay: Long = DateUtilsLocal.todayEpochDay() - 30,
  val customEndEpochDay: Long = DateUtilsLocal.todayEpochDay(),
  val selectedBankFilter: BankType? = null, // null = All, otherwise Indian Bank or Canara Bank
  val summary: FinancialSummary = FinancialSummary(),
  val percentDeltaVsPrevious: Int? = null,
  val trendPoints: List<TrendPoint> = emptyList(),
  val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
  val budgetAdherenceDaysWithin: Int = 0,
  val budgetAdherenceTotalDays: Int = 0,
  val rangeLabel: String = "This Month"
)

data class BudgetUiState(
  val defaultDailyBudgetPaise: Long = MoneyUtils.DEFAULT_DAILY_BUDGET_PAISE,
  val todayBreakdown: DailyBudgetBreakdown = DailyBudgetBreakdown(
    epochDay = DateUtilsLocal.todayEpochDay(),
    budgetPaise = MoneyUtils.DEFAULT_DAILY_BUDGET_PAISE,
    grossExpensePaise = 0L,
    refundPaise = 0L,
    netSpendPaise = 0L,
    remainingPaise = MoneyUtils.DEFAULT_DAILY_BUDGET_PAISE,
    overBudgetPaise = 0L,
    transactionCount = 0
  ),
  val historicalDays: List<DailyBudgetBreakdown> = emptyList(),
  val categories: List<CategoryEntity> = emptyList(),
  val categorySpendThisMonth: Map<Long, Long> = emptyMap(),
  val overBudgetDaysCount: Int = 0,
  val monthlyBudgetTotalPaise: Long = 0L,
  val monthlyNetSpendPaise: Long = 0L
)

data class HistoryFilterState(
  val bankType: BankType? = null,
  val txType: TransactionType? = null,
  val categoryId: Long? = null,
  val startEpochDay: Long? = null,
  val endEpochDay: Long? = null,
  val searchQuery: String = ""
)

class MainViewModel(
  private val container: AppContainer,
  private val appContext: Context
) : ViewModel() {

  private val txRepo = container.transactionRepository
  private val budgetRepo = container.budgetRepository
  private val prefs = container.preferences
  private val scanner = container.smsInboxScanner
  private val coordinator = container.smsImportCoordinator

  private val _selectedMonth = MutableStateFlow(DateUtilsLocal.currentYearMonth())
  private val _permissionStatus = MutableStateFlow(readCurrentPermissions())
  val permissionStatus: StateFlow<SmsPermissionStatus> = _permissionStatus.asStateFlow()

  val onboardingCompleted: StateFlow<Boolean> = prefs.onboardingCompleted
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val themeMode: StateFlow<com.example.domain.model.ThemeMode> = prefs.themeMode
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.domain.model.ThemeMode.SYSTEM)

  fun setThemeMode(mode: com.example.domain.model.ThemeMode) {
    viewModelScope.launch { prefs.setThemeMode(mode) }
  }

  val smsAutoSyncEnabled: StateFlow<Boolean> = prefs.smsAutoSyncEnabled
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val permissionRequestedOnce: StateFlow<Boolean> = prefs.permissionRequestedOnce
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val categories: StateFlow<List<CategoryEntity>> = txRepo.allCategories
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val bankAccounts: StateFlow<List<BankAccountEntity>> = txRepo.allAccounts
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val pendingAlerts: StateFlow<List<UnrecognizedAlertEntity>> = txRepo.pendingAlerts
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val errorLogs: StateFlow<List<ProcessingErrorLogEntity>> = txRepo.recentErrorLogs
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val syncTelemetry: StateFlow<SyncTelemetrySummary> = txRepo.syncTelemetry
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncTelemetrySummary())

  val liveImportProgress: StateFlow<LiveImportProgress> = coordinator.progress

  private val _feedbackMessage = MutableStateFlow<String?>(null)
  val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

  fun clearFeedback() {
    _feedbackMessage.value = null
  }

  private val dashboardInputsFlow = combine(
    txRepo.allTransactions,
    txRepo.allCategories,
    budgetRepo.allDailyBudgets,
    budgetRepo.defaultDailyBudgetPaise,
    _selectedMonth
  ) { allTx, cats, storedBudgets, defaultBudget, ym ->
    DashboardBaseInput(allTx, cats, storedBudgets, defaultBudget, ym)
  }

  private val dashboardMetaFlow = combine(
    _permissionStatus,
    txRepo.syncTelemetry,
    coordinator.progress,
    txRepo.pendingAlertCount,
    txRepo.allAccounts
  ) { perm, telemetry, live, alertCount, accounts ->
    DashboardMetaInput(perm, telemetry, live, alertCount, accounts)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  private val recentMonthTxFlow = _selectedMonth.flatMapLatest { (year, month) ->
    val (startDay, endDay) = DateUtilsLocal.monthRangeEpochDays(year, month)
    txRepo.observeRecentWithDetails(startDay, endDay, limit = 15)
  }

  val dashboardState: StateFlow<DashboardUiState> = combine(
    dashboardInputsFlow,
    dashboardMetaFlow,
    recentMonthTxFlow
  ) { base, meta, latest ->
    val (year, month) = base.yearMonth
    val (startDay, endDay) = DateUtilsLocal.monthRangeEpochDays(year, month)
    val today = DateUtilsLocal.todayEpochDay()
    val monthTx = base.allTx.filter { it.transactionEpochDay in startDay..endDay }
    val daysInMonth = (endDay - startDay + 1).toInt().coerceAtLeast(1)

    val prevYear = if (month == 0) year - 1 else year
    val prevMonth = if (month == 0) 11 else month - 1
    val (prevStart, prevEnd) = DateUtilsLocal.monthRangeEpochDays(prevYear, prevMonth)
    val prevTx = base.allTx.filter { it.transactionEpochDay in prevStart..prevEnd }
    val prevSummary = FinancialSummaryCalculator.summarize(prevTx, (prevEnd - prevStart + 1).toInt())

    val monthSummary = FinancialSummaryCalculator.summarize(monthTx, daysInMonth)
    val todayTx = base.allTx.filter { it.transactionEpochDay == today }
    val todayBudgetLimit = budgetRepo.resolveBudgetForDay(today, base.storedBudgets, base.defaultBudget)
    val todayBreakdown = BudgetCalculator.calculateDailyBudget(today, todayBudgetLimit, todayTx)

    val monthlyBudgetTotal = (startDay..endDay).sumOf { day ->
      budgetRepo.resolveBudgetForDay(day, base.storedBudgets, base.defaultBudget)
    }

    val suffixMap = BankType.TRACKED_BANKS.associateWith { bank ->
      meta.accounts.filter { it.bankType == bank && it.accountSuffix.isNotBlank() }
        .maxByOrNull { it.createdAt }?.accountSuffix
    }
    val bankSummaries = BankAccountSummaryService.buildBankSummaries(
      allTransactions = base.allTx,
      periodTransactions = monthTx,
      todayEpochDay = today,
      accountSuffixByBank = suffixMap
    )

    val trendEnd = if (today in startDay..endDay) today else endDay
    val trendPoints = CategoryAnalyticsService.buildDailyTrendPoints(monthTx, startDay, trendEnd)
    val categoryBreakdown = CategoryAnalyticsService.buildExpenseBreakdown(monthTx, base.categories)

    DashboardUiState(
      isLoading = false,
      selectedYear = year,
      selectedMonthZeroIndexed = month,
      monthLabel = DateUtilsLocal.formatMonthYear(year, month),
      monthSummary = monthSummary,
      previousMonthExpenseDeltaPercent = FinancialSummaryCalculator.computePercentDelta(
        monthSummary.netSpendPaise, prevSummary.netSpendPaise
      ),
      monthlyBudgetPaise = monthlyBudgetTotal,
      dailyBudget = todayBreakdown,
      bankSummaries = bankSummaries,
      trendPoints = trendPoints,
      categoryBreakdown = categoryBreakdown,
      latestTransactions = latest,
      permissionStatus = meta.permission,
      syncTelemetry = meta.telemetry,
      liveProgress = meta.live,
      pendingAlertCount = meta.alertCount
    )
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

  // Insight state
  private val _insightTab = MutableStateFlow(InsightTab.MONTH)
  private val _rangeFilter = MutableStateFlow(TimeRangeFilter.M1)
  private val _customRange = MutableStateFlow(DateUtilsLocal.todayEpochDay() - 30 to DateUtilsLocal.todayEpochDay())
  private val _insightBankFilter = MutableStateFlow<BankType?>(null)

  val insightState: StateFlow<InsightUiState> = combine(
    txRepo.allTransactions,
    txRepo.allCategories,
    budgetRepo.allDailyBudgets,
    budgetRepo.defaultDailyBudgetPaise,
    combine(_insightTab, _rangeFilter, _customRange, _insightBankFilter) { tab, rf, cr, bf ->
      InsightFilterTuple(tab, rf, cr.first, cr.second, bf)
    }
  ) { allTx, cats, storedBudgets, defaultBudget, filters ->
    val today = DateUtilsLocal.todayEpochDay()
    val (startDay, endDay, rangeLabel) = when (filters.rangeFilter) {
      TimeRangeFilter.D7 -> Triple(today - 6, today, "Last 7 Days")
      TimeRangeFilter.M1 -> {
        val (y, m) = DateUtilsLocal.currentYearMonth()
        val (s, e) = DateUtilsLocal.monthRangeEpochDays(y, m)
        Triple(s, e, DateUtilsLocal.formatMonthYear(y, m))
      }
      TimeRangeFilter.M3 -> Triple(today - 89, today, "Last 3 Months")
      TimeRangeFilter.M6 -> Triple(today - 179, today, "Last 6 Months")
      TimeRangeFilter.Y1 -> Triple(today - 364, today, "Last 12 Months")
      TimeRangeFilter.CUSTOM -> Triple(
        filters.customStart,
        filters.customEnd,
        "${DateUtilsLocal.formatEpochDayShort(filters.customStart)} – ${DateUtilsLocal.formatEpochDayShort(filters.customEnd)}"
      )
    }

    val span = (endDay - startDay + 1).coerceAtLeast(1L)
    val prevStart = startDay - span
    val prevEnd = startDay - 1

    val bankFiltered = if (filters.bankFilter == null) allTx else allTx.filter { it.bankType == filters.bankFilter }
    val periodTx = bankFiltered.filter { it.transactionEpochDay in startDay..endDay }
    val prevTx = bankFiltered.filter { it.transactionEpochDay in prevStart..prevEnd }

    val summary = FinancialSummaryCalculator.summarize(periodTx, span.toInt())
    val prevSummary = FinancialSummaryCalculator.summarize(prevTx, span.toInt())
    val delta = FinancialSummaryCalculator.computePercentDelta(summary.netSpendPaise, prevSummary.netSpendPaise)

    val byDay = periodTx.groupBy { it.transactionEpochDay }
    var withinDays = 0
    val adheredEnd = minOf(endDay, today)
    var evaluatedDays = 0
    if (adheredEnd >= startDay) {
      for (day in startDay..adheredEnd) {
        val dBudget = budgetRepo.resolveBudgetForDay(day, storedBudgets, defaultBudget)
        val b = BudgetCalculator.calculateDailyBudget(day, dBudget, byDay[day].orEmpty())
        evaluatedDays++
        if (!b.isOverBudget) withinDays++
      }
    }

    InsightUiState(
      activeTab = filters.tab,
      rangeFilter = filters.rangeFilter,
      customStartEpochDay = filters.customStart,
      customEndEpochDay = filters.customEnd,
      selectedBankFilter = filters.bankFilter,
      summary = summary,
      percentDeltaVsPrevious = delta,
      trendPoints = CategoryAnalyticsService.buildDailyTrendPoints(periodTx, startDay, adheredEnd.coerceAtLeast(startDay)),
      categoryBreakdown = CategoryAnalyticsService.buildExpenseBreakdown(periodTx, cats),
      budgetAdherenceDaysWithin = withinDays,
      budgetAdherenceTotalDays = evaluatedDays,
      rangeLabel = rangeLabel
    )
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightUiState())

  // Budget tab state
  val budgetState: StateFlow<BudgetUiState> = combine(
    txRepo.allTransactions,
    txRepo.allCategories,
    budgetRepo.allDailyBudgets,
    budgetRepo.defaultDailyBudgetPaise
  ) { allTx, cats, storedBudgets, defaultBudget ->
    val today = DateUtilsLocal.todayEpochDay()
    val byDay = allTx.groupBy { it.transactionEpochDay }
    val todayBreakdown = BudgetCalculator.calculateDailyBudget(
      epochDay = today,
      budgetPaise = budgetRepo.resolveBudgetForDay(today, storedBudgets, defaultBudget),
      transactionsOnDay = byDay[today].orEmpty()
    )

    val earliestTxDay = allTx.minOfOrNull { it.transactionEpochDay } ?: (today - 13)
    val histStart = maxOf(today - 29, minOf(earliestTxDay, today - 6))
    val historicalDays = (today downTo histStart).map { day ->
      val dBudget = budgetRepo.resolveBudgetForDay(day, storedBudgets, defaultBudget)
      BudgetCalculator.calculateDailyBudget(day, dBudget, byDay[day].orEmpty())
    }

    val (y, m) = DateUtilsLocal.currentYearMonth()
    val (ms, me) = DateUtilsLocal.monthRangeEpochDays(y, m)
    val monthTx = allTx.filter { it.transactionEpochDay in ms..me }
    val monthCatSpend = monthTx.filter { it.transactionType == TransactionType.DEBIT }
      .groupBy { it.categoryId }
      .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
    val monthlyBudgetTotal = (ms..me).sumOf { budgetRepo.resolveBudgetForDay(it, storedBudgets, defaultBudget) }
    val monthNetSpend = FinancialSummaryCalculator.summarize(monthTx, (me - ms + 1).toInt()).netSpendPaise

    BudgetUiState(
      defaultDailyBudgetPaise = defaultBudget,
      todayBreakdown = todayBreakdown,
      historicalDays = historicalDays,
      categories = cats.filter { it.categoryType != com.example.domain.model.CategoryType.INCOME },
      categorySpendThisMonth = monthCatSpend,
      overBudgetDaysCount = historicalDays.count { it.isOverBudget },
      monthlyBudgetTotalPaise = monthlyBudgetTotal,
      monthlyNetSpendPaise = monthNetSpend
    )
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetUiState())

  // Paged Transaction History
  private val _historyFilter = MutableStateFlow(HistoryFilterState())
  val historyFilter: StateFlow<HistoryFilterState> = _historyFilter.asStateFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  val pagedHistory: Flow<PagingData<TransactionWithDetails>> = _historyFilter
    .flatMapLatest { f ->
      txRepo.pagedTransactions(
        bankType = f.bankType,
        txType = f.txType,
        categoryId = f.categoryId,
        startDay = f.startEpochDay,
        endDay = f.endEpochDay,
        searchQuery = f.searchQuery
      )
    }
    .cachedIn(viewModelScope)

  fun updateHistoryFilter(transform: (HistoryFilterState) -> HistoryFilterState) {
    _historyFilter.value = transform(_historyFilter.value)
  }

  fun setHistoryPreset(bankType: BankType? = null, categoryId: Long? = null, txType: TransactionType? = null) {
    _historyFilter.value = HistoryFilterState(bankType = bankType, categoryId = categoryId, txType = txType)
  }

  fun shiftSelectedMonth(deltaMonths: Int) {
    val (y, m) = _selectedMonth.value
    var newMonth = m + deltaMonths
    var newYear = y
    while (newMonth < 0) {
      newMonth += 12
      newYear--
    }
    while (newMonth > 11) {
      newMonth -= 12
      newYear++
    }
    _selectedMonth.value = newYear to newMonth
  }

  fun setInsightTab(tab: InsightTab) {
    _insightTab.value = tab
    _rangeFilter.value = when (tab) {
      InsightTab.MONTH -> TimeRangeFilter.M1
      InsightTab.QUARTER -> TimeRangeFilter.M3
      InsightTab.YEAR -> TimeRangeFilter.Y1
    }
  }

  fun setRangeFilter(filter: TimeRangeFilter) {
    _rangeFilter.value = filter
    _insightTab.value = when (filter) {
      TimeRangeFilter.D7, TimeRangeFilter.M1 -> InsightTab.MONTH
      TimeRangeFilter.M3, TimeRangeFilter.M6 -> InsightTab.QUARTER
      TimeRangeFilter.Y1 -> InsightTab.YEAR
      TimeRangeFilter.CUSTOM -> _insightTab.value
    }
  }

  fun setCustomDateRange(startEpochDay: Long, endEpochDay: Long) {
    if (endEpochDay >= startEpochDay) {
      _customRange.value = startEpochDay to endEpochDay
      _rangeFilter.value = TimeRangeFilter.CUSTOM
    }
  }

  fun setInsightBankFilter(bank: BankType?) {
    _insightBankFilter.value = bank
  }

  fun refreshPermissionStatus() {
    _permissionStatus.value = readCurrentPermissions()
  }

  private fun readCurrentPermissions(): SmsPermissionStatus = SmsPermissionStatus(
    canReadHistoricalSms = scanner.hasReadSmsPermission(),
    canReceiveLiveSms = scanner.hasReceiveSmsPermission()
  )

  fun markPermissionRequested() {
    viewModelScope.launch { prefs.setPermissionRequestedOnce(true) }
  }

  fun completeOnboarding() {
    viewModelScope.launch { prefs.setOnboardingCompleted(true) }
  }

  fun setSmsAutoSyncEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefs.setSmsAutoSyncEnabled(enabled)
      if (enabled && scanner.hasReadSmsPermission()) {
        SmsReconciliationWorker.schedulePeriodicReconciliation(appContext)
      }
    }
  }

  fun startSmsSync(forceFullRescan: Boolean = false) {
    refreshPermissionStatus()
    if (!scanner.hasReadSmsPermission()) {
      _feedbackMessage.value = "Grant READ_SMS permission to scan bank alerts."
      return
    }
    SmsReconciliationWorker.schedulePeriodicReconciliation(appContext)
    viewModelScope.launch {
      val status = coordinator.runHistoricalImport(forceFullRescan = forceFullRescan)
      _feedbackMessage.value = when (status) {
        com.example.domain.model.ImportStatus.COMPLETED -> "Bank SMS sync finished."
        com.example.domain.model.ImportStatus.FAILED -> "SMS sync failed — check Processing Log in Settings."
        com.example.domain.model.ImportStatus.PAUSED -> "SMS sync paused and will resume from checkpoint."
        else -> null
      }
    }
  }

  fun saveManualTransaction(
    bankType: BankType,
    transactionType: TransactionType,
    amountText: String,
    categoryId: Long?,
    dateMillis: Long,
    note: String,
    receiptUri: String?,
    onSuccess: () -> Unit
  ) {
    val amountPaise = MoneyUtils.parseRupeesToPaise(amountText)
    val accountId = bankAccounts.value.firstOrNull { it.bankType == bankType }?.id
    val error = TransactionValidationService.validateManualEntry(amountPaise, categoryId, accountId)
    if (error != null) {
      _feedbackMessage.value = error
      return
    }
    viewModelScope.launch {
      txRepo.addManualTransaction(
        bankType = bankType,
        bankAccountId = accountId!!,
        transactionType = transactionType,
        amountPaise = amountPaise!!,
        dateMillis = dateMillis,
        categoryId = categoryId!!,
        note = note,
        receiptUri = receiptUri
      )
      _feedbackMessage.value = if (transactionType == TransactionType.DEBIT) "Expense saved" else "Income saved"
      onSuccess()
    }
  }

  fun updateDefaultDailyBudget(amountText: String) {
    val paise = MoneyUtils.parseRupeesToPaise(amountText)
    val error = TransactionValidationService.validateBudget(paise)
    if (error != null) {
      _feedbackMessage.value = error
      return
    }
    viewModelScope.launch {
      budgetRepo.updateDefaultDailyBudget(paise!!)
      _feedbackMessage.value = "Daily budget updated to ${MoneyUtils.formatRupees(paise)}"
    }
  }

  fun updateCategoryLimit(categoryId: Long, amountText: String) {
    viewModelScope.launch {
      if (amountText.isBlank()) {
        txRepo.updateCategoryMonthlyLimit(categoryId, null)
        _feedbackMessage.value = "Category limit cleared"
        return@launch
      }
      val paise = MoneyUtils.parseRupeesToPaise(amountText)
      if (paise == null || paise <= 0L) {
        _feedbackMessage.value = "Enter a valid limit amount."
        return@launch
      }
      txRepo.updateCategoryMonthlyLimit(categoryId, paise)
      _feedbackMessage.value = "Category limit saved"
    }
  }

  fun observeTransactionDetails(txId: Long): Flow<TransactionWithDetails?> =
    txRepo.observeByIdWithDetails(txId)

  fun updateTransactionCategory(txId: Long, categoryId: Long) {
    viewModelScope.launch {
      txRepo.updateCategory(txId, categoryId)
      _feedbackMessage.value = "Category updated"
    }
  }

  fun updateTransactionType(txId: Long, newType: TransactionType) {
    viewModelScope.launch {
      txRepo.updateTransactionType(txId, newType)
      _feedbackMessage.value = "Updated to ${newType.label}"
    }
  }

  fun updateTransactionNote(txId: Long, note: String) {
    viewModelScope.launch {
      txRepo.updateNote(txId, note)
      _feedbackMessage.value = "Note saved"
    }
  }

  fun deleteTransaction(txId: Long, onDeleted: () -> Unit) {
    viewModelScope.launch {
      txRepo.deleteTransaction(txId)
      _feedbackMessage.value = "Transaction deleted"
      onDeleted()
    }
  }

  fun confirmReviewAlert(alertId: Long, type: TransactionType, amountText: String) {
    val paise = MoneyUtils.parseRupeesToPaise(amountText)
    if (paise == null || paise <= 0L) {
      _feedbackMessage.value = "Enter a valid amount greater than ₹0."
      return
    }
    viewModelScope.launch {
      val ok = txRepo.confirmUnrecognizedAlert(alertId, type, paise)
      _feedbackMessage.value = if (ok) "Alert confirmed as ${type.label}" else "Could not confirm alert"
    }
  }

  fun dismissReviewAlert(alertId: Long) {
    viewModelScope.launch {
      txRepo.dismissUnrecognizedAlert(alertId)
      _feedbackMessage.value = "Alert dismissed"
    }
  }

  fun clearErrorLogs() {
    viewModelScope.launch {
      txRepo.clearErrorLogs()
      _feedbackMessage.value = "Error log cleared"
    }
  }

  fun exportBackupJson(uri: Uri) {
    viewModelScope.launch {
      val budgets = budgetRepo.getAllDailyBudgetsOnce()
      txRepo.exportJsonToUri(appContext, uri, budgets)
        .onSuccess { count -> _feedbackMessage.value = "Exported $count transactions to JSON" }
        .onFailure { _feedbackMessage.value = "Export failed" }
    }
  }

  fun exportBackupCsv(uri: Uri) {
    viewModelScope.launch {
      txRepo.exportCsvToUri(appContext, uri)
        .onSuccess { count -> _feedbackMessage.value = "Exported $count transactions to CSV" }
        .onFailure { _feedbackMessage.value = "CSV export failed" }
    }
  }

  private data class DashboardBaseInput(
    val allTx: List<com.example.data.local.entity.TransactionEntity>,
    val categories: List<CategoryEntity>,
    val storedBudgets: List<DailyBudgetEntity>,
    val defaultBudget: Long,
    val yearMonth: Pair<Int, Int>
  )

  private data class DashboardMetaInput(
    val permission: SmsPermissionStatus,
    val telemetry: SyncTelemetrySummary,
    val live: LiveImportProgress,
    val alertCount: Int,
    val accounts: List<BankAccountEntity>
  )

  private data class InsightFilterTuple(
    val tab: InsightTab,
    val rangeFilter: TimeRangeFilter,
    val customStart: Long,
    val customEnd: Long,
    val bankFilter: BankType?
  )

  class Factory(private val container: AppContainer, private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MainViewModel(container, context.applicationContext) as T
    }
  }
}
