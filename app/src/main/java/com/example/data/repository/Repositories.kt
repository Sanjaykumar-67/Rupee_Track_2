package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.data.local.dao.BankAccountDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.DailyBudgetDao
import com.example.data.local.dao.ProcessingErrorLogDao
import com.example.data.local.dao.SmsImportStateDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.UnrecognizedAlertDao
import com.example.data.local.entity.BankAccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DailyBudgetEntity
import com.example.data.local.entity.ProcessingErrorLogEntity
import com.example.data.local.entity.SmsImportStateEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.local.entity.UnrecognizedAlertEntity
import com.example.data.local.preferences.AppPreferencesDataStore
import com.example.data.parser.TransactionDeduplicator
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.calculation.MoneyUtils
import com.example.domain.model.BankType
import com.example.domain.model.ImportStatus
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SourceType
import com.example.domain.model.SyncTelemetrySummary
import com.example.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class TransactionRepository(
  private val transactionDao: TransactionDao,
  private val bankAccountDao: BankAccountDao,
  private val categoryDao: CategoryDao,
  private val importStateDao: SmsImportStateDao,
  private val alertDao: UnrecognizedAlertDao,
  private val errorLogDao: ProcessingErrorLogDao
) {
  val allTransactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
  val allAccounts: Flow<List<BankAccountEntity>> = bankAccountDao.observeAll()
  val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
  val pendingAlerts: Flow<List<UnrecognizedAlertEntity>> = alertDao.observeByStatus(ReviewStatus.PENDING)
  val pendingAlertCount: Flow<Int> = alertDao.observePendingCount()
  val recentErrorLogs: Flow<List<ProcessingErrorLogEntity>> = errorLogDao.observeRecent()

  val syncTelemetry: Flow<SyncTelemetrySummary> = importStateDao.observeAll().map { states ->
    val indian = states.firstOrNull { it.bankType == BankType.INDIAN_BANK }
    val canara = states.firstOrNull { it.bankType == BankType.CANARA_BANK }
    val indStatus = indian?.importStatus ?: ImportStatus.IDLE
    val canStatus = canara?.importStatus ?: ImportStatus.IDLE
    val overall = when {
      indStatus == ImportStatus.RUNNING || canStatus == ImportStatus.RUNNING -> ImportStatus.RUNNING
      indStatus == ImportStatus.FAILED || canStatus == ImportStatus.FAILED -> ImportStatus.FAILED
      indStatus == ImportStatus.PAUSED || canStatus == ImportStatus.PAUSED -> ImportStatus.PAUSED
      indStatus == ImportStatus.COMPLETED || canStatus == ImportStatus.COMPLETED -> ImportStatus.COMPLETED
      else -> ImportStatus.IDLE
    }
    SyncTelemetrySummary(
      indianBankStatus = indStatus,
      canaraBankStatus = canStatus,
      overallStatus = overall,
      scannedCount = maxOf(indian?.scannedCount ?: 0, canara?.scannedCount ?: 0),
      indianDetectedCount = indian?.detectedCount ?: 0,
      canaraDetectedCount = canara?.detectedCount ?: 0,
      debitImportedCount = (indian?.debitCount ?: 0) + (canara?.debitCount ?: 0),
      creditImportedCount = (indian?.creditCount ?: 0) + (canara?.creditCount ?: 0),
      refundImportedCount = (indian?.refundCount ?: 0) + (canara?.refundCount ?: 0),
      duplicateSkippedCount = (indian?.duplicateCount ?: 0) + (canara?.duplicateCount ?: 0),
      ignoredCount = (indian?.ignoredCount ?: 0) + (canara?.ignoredCount ?: 0),
      reviewQueuedCount = (indian?.reviewQueuedCount ?: 0) + (canara?.reviewQueuedCount ?: 0),
      failedCount = (indian?.failedCount ?: 0) + (canara?.failedCount ?: 0),
      lastSuccessfulImportMillis = listOfNotNull(indian?.lastSuccessfulImport, canara?.lastSuccessfulImport).maxOrNull(),
      lastFailedImportMillis = listOfNotNull(indian?.lastFailedImport, canara?.lastFailedImport).maxOrNull()
    )
  }

  fun observeTransactionsInRange(startDay: Long, endDay: Long): Flow<List<TransactionEntity>> =
    transactionDao.observeByDateRange(startDay, endDay)

  fun observeRecentWithDetails(startDay: Long, endDay: Long, limit: Int = 15): Flow<List<TransactionWithDetails>> =
    transactionDao.observeRecentWithDetails(startDay, endDay, limit)

  fun observeByIdWithDetails(id: Long): Flow<TransactionWithDetails?> =
    transactionDao.observeByIdWithDetails(id)

  fun pagedTransactions(
    bankType: BankType? = null,
    txType: TransactionType? = null,
    categoryId: Long? = null,
    startDay: Long? = null,
    endDay: Long? = null,
    searchQuery: String = ""
  ): Flow<PagingData<TransactionWithDetails>> {
    return Pager(
      config = PagingConfig(pageSize = 30, prefetchDistance = 10, enablePlaceholders = false),
      pagingSourceFactory = {
        transactionDao.pagingFiltered(
          bankType = bankType,
          txType = txType,
          categoryId = categoryId,
          startDay = startDay,
          endDay = endDay,
          searchQuery = searchQuery.trim()
        )
      }
    ).flow
  }

  suspend fun addManualTransaction(
    bankType: BankType,
    bankAccountId: Long,
    transactionType: TransactionType,
    amountPaise: Long,
    dateMillis: Long,
    categoryId: Long,
    note: String,
    receiptUri: String?
  ): Long = withContext(Dispatchers.IO) {
    val cleanNote = note.trim().ifBlank {
      when (transactionType) {
        TransactionType.DEBIT -> "Manual Expense"
        TransactionType.CREDIT -> "Manual Income"
        TransactionType.REFUND -> "Manual Refund"
        else -> "Manual Entry"
      }
    }
    val epochDay = DateUtilsLocal.millisToEpochDay(dateMillis)
    val fp = "MANUAL-${UUID.randomUUID()}"
    transactionDao.insertIgnore(
      TransactionEntity(
        bankAccountId = bankAccountId,
        bankType = bankType,
        transactionType = transactionType,
        amountPaise = kotlin.math.abs(amountPaise),
        transactionDateMillis = dateMillis,
        transactionEpochDay = epochDay,
        receivedAtMillis = System.currentTimeMillis(),
        description = cleanNote,
        senderOrRecipient = cleanNote,
        transactionReference = null,
        balanceAfterPaise = null,
        categoryId = categoryId,
        sourceSmsProviderId = null,
        sourceMessageFingerprint = fp,
        sourceType = SourceType.MANUAL,
        receiptUri = receiptUri,
        processingStatus = ProcessingStatus.MANUAL
      )
    )
  }

  suspend fun updateCategory(transactionId: Long, newCategoryId: Long) = withContext(Dispatchers.IO) {
    val existing = transactionDao.getById(transactionId) ?: return@withContext
    transactionDao.update(
      existing.copy(
        categoryId = newCategoryId,
        processingStatus = ProcessingStatus.REVIEWED,
        updatedAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun updateTransactionType(transactionId: Long, newType: TransactionType) = withContext(Dispatchers.IO) {
    val existing = transactionDao.getById(transactionId) ?: return@withContext
    val newCatId = if (newType == TransactionType.REFUND) {
      categoryDao.findByName("Refund")?.id ?: existing.categoryId
    } else existing.categoryId
    transactionDao.update(
      existing.copy(
        transactionType = newType,
        categoryId = newCatId,
        processingStatus = ProcessingStatus.REVIEWED,
        updatedAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun updateNote(transactionId: Long, newNote: String) = withContext(Dispatchers.IO) {
    val existing = transactionDao.getById(transactionId) ?: return@withContext
    val clean = newNote.trim().ifBlank { existing.senderOrRecipient }
    transactionDao.update(
      existing.copy(
        description = clean,
        senderOrRecipient = clean,
        updatedAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun deleteTransaction(transactionId: Long) = withContext(Dispatchers.IO) {
    transactionDao.deleteById(transactionId)
  }

  suspend fun updateCategoryMonthlyLimit(categoryId: Long, limitPaise: Long?) = withContext(Dispatchers.IO) {
    categoryDao.updateMonthlyLimit(categoryId, limitPaise)
  }

  suspend fun confirmUnrecognizedAlert(
    alertId: Long,
    confirmedType: TransactionType,
    amountPaise: Long,
    categoryId: Long? = null
  ): Boolean = withContext(Dispatchers.IO) {
    val alert = alertDao.getById(alertId) ?: return@withContext false
    if (amountPaise <= 0L) return@withContext false
    val account = bankAccountDao.findPrimaryForBank(alert.bankType) ?: return@withContext false
    val fallbackCat = if (confirmedType == TransactionType.REFUND) {
      categoryDao.findByName("Refund")?.id
    } else {
      categoryDao.findByName("Uncategorized")?.id
    } ?: categoryDao.getAll().firstOrNull()?.id ?: return@withContext false
    val chosenCategory = categoryId ?: fallbackCat

    val fp = TransactionDeduplicator.buildFingerprint(
      bankType = alert.bankType,
      accountSuffix = account.accountSuffix,
      transactionType = confirmedType,
      amountPaise = amountPaise,
      transactionDateMillis = alert.receivedAtMillis,
      reference = null,
      senderOrRecipient = alert.senderId,
      receivedAtMillis = alert.receivedAtMillis,
      smsProviderId = alert.sourceSmsProviderId
    )
    transactionDao.insertIgnore(
      TransactionEntity(
        bankAccountId = account.id,
        bankType = alert.bankType,
        transactionType = confirmedType,
        amountPaise = amountPaise,
        transactionDateMillis = alert.receivedAtMillis,
        transactionEpochDay = DateUtilsLocal.millisToEpochDay(alert.receivedAtMillis),
        receivedAtMillis = alert.receivedAtMillis,
        description = "Reviewed • ${alert.senderId}",
        senderOrRecipient = alert.senderId,
        categoryId = chosenCategory,
        sourceSmsProviderId = alert.sourceSmsProviderId,
        sourceMessageFingerprint = fp,
        sourceType = SourceType.REVIEW_CONFIRMED,
        processingStatus = ProcessingStatus.REVIEWED
      )
    )
    alertDao.updateStatus(alertId, ReviewStatus.RESOLVED)
    true
  }

  suspend fun dismissUnrecognizedAlert(alertId: Long) = withContext(Dispatchers.IO) {
    alertDao.updateStatus(alertId, ReviewStatus.DISMISSED)
  }

  suspend fun clearErrorLogs() = withContext(Dispatchers.IO) {
    errorLogDao.clearAll()
  }

  suspend fun exportJsonToUri(context: Context, uri: Uri, budgets: List<DailyBudgetEntity>): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        val txList = transactionDao.getAllOnce()
        val categories = categoryDao.getAll().associateBy { it.id }
        val root = JSONObject().apply {
          put("app", "Rupee Track")
          put("version", "1.2")
          put("exportedAtMillis", System.currentTimeMillis())
          put("currency", "INR")
          put("note", "Monetary amounts are stored in exact integer paise (1 INR = 100 paise).")
          put("transactions", JSONArray().apply {
            txList.forEach { tx ->
              put(JSONObject().apply {
                put("bank", tx.bankType.displayName)
                put("type", tx.transactionType.name)
                put("amountPaise", tx.amountPaise)
                put("amountFormatted", MoneyUtils.formatSignedRupees(tx.amountPaise, tx.transactionType))
                put("dateEpochDay", tx.transactionEpochDay)
                put("dateMillis", tx.transactionDateMillis)
                put("description", tx.description)
                put("counterparty", tx.senderOrRecipient)
                put("reference", tx.transactionReference ?: JSONObject.NULL)
                put("balanceAfterPaise", tx.balanceAfterPaise ?: JSONObject.NULL)
                put("category", categories[tx.categoryId]?.name ?: "Uncategorized")
                put("source", tx.sourceType.name)
              })
            }
          })
          put("dailyBudgets", JSONArray().apply {
            budgets.forEach { b ->
              put(JSONObject().apply {
                put("epochDay", b.epochDay)
                put("budgetAmountPaise", b.budgetAmountPaise)
              })
            }
          })
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Could not open export destination")
        txList.size
      }
    }

  suspend fun exportCsvToUri(context: Context, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
    runCatching {
      val txList = transactionDao.getAllOnce()
      val categories = categoryDao.getAll().associateBy { it.id }
      val sb = StringBuilder()
      sb.appendLine("Date,Bank,Type,Amount_INR,Amount_Paise,Category,Party,Description,Reference,Balance_Paise,Source")
      txList.forEach { tx ->
        val dateStr = DateUtilsLocal.formatEpochDayFull(tx.transactionEpochDay)
        val catName = categories[tx.categoryId]?.name ?: "Uncategorized"
        val signedRupees = String.format(java.util.Locale.US, "%s%.2f", if (tx.transactionType == TransactionType.DEBIT) "-" else "", tx.amountPaise / 100.0)
        sb.appendLine(
          listOf(
            dateStr,
            tx.bankType.displayName,
            tx.transactionType.name,
            signedRupees,
            tx.amountPaise.toString(),
            catName,
            csvEscape(tx.senderOrRecipient),
            csvEscape(tx.description),
            csvEscape(tx.transactionReference.orEmpty()),
            tx.balanceAfterPaise?.toString().orEmpty(),
            tx.sourceType.name
          ).joinToString(",")
        )
      }
      context.contentResolver.openOutputStream(uri)?.use { out ->
        out.write(sb.toString().toByteArray(Charsets.UTF_8))
      } ?: error("Could not open export destination")
      txList.size
    }
  }

  private fun csvEscape(value: String): String {
    val clean = value.replace("\"", "\"\"")
    return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) "\"$clean\"" else clean
  }
}

class BudgetRepository(
  private val dailyBudgetDao: DailyBudgetDao,
  private val preferences: AppPreferencesDataStore
) {
  val defaultDailyBudgetPaise: Flow<Long> = preferences.defaultDailyBudgetPaise
  val allDailyBudgets: Flow<List<DailyBudgetEntity>> = dailyBudgetDao.observeAll()

  suspend fun getAllDailyBudgetsOnce(): List<DailyBudgetEntity> = withContext(Dispatchers.IO) {
    dailyBudgetDao.getAllOnce()
  }

  suspend fun getBudgetForDay(epochDay: Long): Long = withContext(Dispatchers.IO) {
    dailyBudgetDao.getForDay(epochDay)?.budgetAmountPaise
      ?: dailyBudgetDao.getEffectiveForDay(epochDay)?.budgetAmountPaise
      ?: preferences.getDefaultDailyBudgetPaise()
  }

  /**
   * Updates the default daily budget starting today while preserving every earlier day's stored budget.
   */
  suspend fun updateDefaultDailyBudget(newBudgetPaise: Long) = withContext(Dispatchers.IO) {
    val today = DateUtilsLocal.todayEpochDay()
    val yesterday = today - 1
    // Preserve yesterday's effective budget if it hasn't been explicitly stored yet
    val prevDefault = preferences.getDefaultDailyBudgetPaise()
    if (dailyBudgetDao.getForDay(yesterday) == null && dailyBudgetDao.getAllOnce().isEmpty()) {
      dailyBudgetDao.upsert(DailyBudgetEntity(epochDay = yesterday, budgetAmountPaise = prevDefault))
    }
    preferences.setDefaultDailyBudgetPaise(newBudgetPaise)
    dailyBudgetDao.upsert(
      DailyBudgetEntity(
        epochDay = today,
        budgetAmountPaise = newBudgetPaise,
        updatedAt = System.currentTimeMillis()
      )
    )
  }

  suspend fun setBudgetForSpecificDay(epochDay: Long, budgetPaise: Long) = withContext(Dispatchers.IO) {
    dailyBudgetDao.upsert(
      DailyBudgetEntity(
        epochDay = epochDay,
        budgetAmountPaise = budgetPaise,
        updatedAt = System.currentTimeMillis()
      )
    )
  }

  fun resolveBudgetForDay(epochDay: Long, stored: List<DailyBudgetEntity>, defaultPaise: Long): Long {
    val exact = stored.firstOrNull { it.epochDay == epochDay }
    if (exact != null) return exact.budgetAmountPaise
    val prior = stored.filter { it.epochDay < epochDay }.maxByOrNull { it.epochDay }
    return prior?.budgetAmountPaise ?: defaultPaise
  }
}
