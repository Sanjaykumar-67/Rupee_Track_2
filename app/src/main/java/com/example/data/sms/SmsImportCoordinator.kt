package com.example.data.sms

import androidx.room.withTransaction
import com.example.data.local.dao.BankAccountDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.ProcessingErrorLogDao
import com.example.data.local.dao.SmsImportStateDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.database.RupeeTrackDatabase
import com.example.data.local.entity.BankAccountEntity
import com.example.data.local.entity.ProcessingErrorLogEntity
import com.example.data.local.entity.SmsImportStateEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.preferences.AppPreferencesDataStore
import com.example.data.parser.BankSenderClassifier
import com.example.data.parser.BankTransactionParser
import com.example.data.parser.CanaraBankSmsParser
import com.example.data.parser.IndianBankSmsParser
import com.example.data.parser.ParseOutcome
import com.example.data.parser.RefundMatcher
import com.example.data.parser.SenderCategory
import com.example.data.parser.TransactionDeduplicator
import com.example.data.parser.TransactionDirectionClassifier
import com.example.data.parser.TransactionParserUtils
import com.example.data.parser.TransactionValidator
import com.example.data.parser.UnrecognizedAlertProcessor
import com.example.domain.calculation.DateUtilsLocal
import com.example.domain.model.BankType
import com.example.domain.model.ImportStatus
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.SourceType
import com.example.domain.model.TransactionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LiveImportProgress(
  val isRunning: Boolean = false,
  val scannedSoFar: Int = 0,
  val savedSoFar: Int = 0,
  val duplicatesSoFar: Int = 0,
  val reviewQueuedSoFar: Int = 0,
  val errorMessage: String? = null
)

/**
 * Coordinates historical resumable inbox imports, manual reconciliation re-scans,
 * and single incoming live SMS ingestion using strict Room checkpoints and dual deduplication.
 */
class SmsImportCoordinator(
  private val database: RupeeTrackDatabase,
  private val smsInboxScanner: SmsInboxScanner,
  private val senderClassifier: BankSenderClassifier,
  private val canaraParser: CanaraBankSmsParser,
  private val indianParser: IndianBankSmsParser,
  private val refundMatcher: RefundMatcher,
  private val unrecognizedAlertProcessor: UnrecognizedAlertProcessor,
  private val preferences: AppPreferencesDataStore
) {
  private val transactionDao: TransactionDao = database.transactionDao()
  private val bankAccountDao: BankAccountDao = database.bankAccountDao()
  private val categoryDao: CategoryDao = database.categoryDao()
  private val importStateDao: SmsImportStateDao = database.smsImportStateDao()
  private val errorLogDao: ProcessingErrorLogDao = database.processingErrorLogDao()

  private val syncMutex = Mutex()

  private val _progress = MutableStateFlow(LiveImportProgress())
  val progress: StateFlow<LiveImportProgress> = _progress.asStateFlow()

  private fun parserFor(bankType: BankType): BankTransactionParser = when (bankType) {
    BankType.CANARA_BANK -> canaraParser
    BankType.INDIAN_BANK -> indianParser
    BankType.CASH_MANUAL -> error("Manual account has no SMS parser")
  }

  /**
   * Runs historical SMS inbox import or full reconciliation scan.
   * When [forceFullRescan] is true, starts from message ID 0 while keeping dual deduplication active
   * so older/late-arriving SMS or newly parsed formats are safely discovered with zero duplicates.
   */
  suspend fun runHistoricalImport(forceFullRescan: Boolean = false): ImportStatus = withContext(Dispatchers.IO) {
    if (!smsInboxScanner.hasReadSmsPermission()) {
      return@withContext ImportStatus.PAUSED
    }

    syncMutex.withLock {
      val now = System.currentTimeMillis()
      val stateMap = BankType.TRACKED_BANKS.associateWith { bank ->
        val existing = importStateDao.getForBank(bank) ?: SmsImportStateEntity(bankType = bank)
        if (forceFullRescan) {
          existing.copy(
            lastProcessedMessageId = 0L,
            lastProcessedMessageTimestamp = 0L,
            importStatus = ImportStatus.RUNNING,
            scannedCount = 0,
            detectedCount = 0,
            debitCount = 0,
            creditCount = 0,
            refundCount = 0,
            duplicateCount = 0,
            ignoredCount = 0,
            reviewQueuedCount = 0,
            processedCount = 0,
            failedCount = 0,
            updatedAt = now
          )
        } else {
          existing.copy(importStatus = ImportStatus.RUNNING, updatedAt = now)
        }
      }.toMutableMap()

      // Mark both banks RUNNING right away
      stateMap.values.forEach { importStateDao.upsert(it) }

      val startCheckpointId = if (forceFullRescan) {
        0L
      } else {
        stateMap.values.minOfOrNull { it.lastProcessedMessageId } ?: 0L
      }

      var liveScanned = stateMap.values.maxOfOrNull { it.scannedCount } ?: 0
      var liveSaved = stateMap.values.sumOf { it.debitCount + it.creditCount + it.refundCount }
      var liveDuplicates = stateMap.values.sumOf { it.duplicateCount }
      var liveQueued = stateMap.values.sumOf { it.reviewQueuedCount }

      _progress.value = LiveImportProgress(
        isRunning = true,
        scannedSoFar = liveScanned,
        savedSoFar = liveSaved,
        duplicatesSoFar = liveDuplicates,
        reviewQueuedSoFar = liveQueued
      )

      try {
        smsInboxScanner.scanBatches(afterMessageId = startCheckpointId) { batchScanned, lastId, lastTs, candidates ->
          val categoryMap = categoryDao.getAll().associateBy { it.name.lowercase() }
          val uncategorizedId = categoryMap["uncategorized"]?.id ?: categoryDao.getAll().first().id

          // Commit parsed batch & checkpoint atomically inside Room transaction
          database.withTransaction {
            val batchStats = BankType.TRACKED_BANKS.associateWith { BatchDelta() }.toMutableMap()

            for (msg in candidates) {
              val classification = senderClassifier.classify(msg.sender)

              // Isolate CANRWD — never count as account transactions automatically
              if (classification.category == SenderCategory.CANARA_REWARD_ONLY) {
                batchStats[BankType.CANARA_BANK]?.ignored++
                continue
              }

              val bankType = classification.bankType ?: continue
              val delta = batchStats[bankType] ?: continue
              delta.detected++

              try {
                when (val outcome = processCandidateMessage(msg, bankType, SourceType.SMS_IMPORT, categoryMap, uncategorizedId)) {
                  is ProcessResult.Saved -> {
                    when (outcome.type) {
                      TransactionType.DEBIT -> delta.debit++
                      TransactionType.CREDIT -> delta.credit++
                      TransactionType.REFUND -> delta.refund++
                      else -> Unit
                    }
                    liveSaved++
                  }
                  ProcessResult.Duplicate -> {
                    delta.duplicate++
                    liveDuplicates++
                  }
                  ProcessResult.Ignored -> delta.ignored++
                  ProcessResult.QueuedForReview -> {
                    delta.queued++
                    liveQueued++
                  }
                  ProcessResult.Failed -> delta.failed++
                }
              } catch (e: Exception) {
                delta.failed++
                logSafeError(bankType, "batch_parse", e.message ?: "parse_error")
              }
            }

            liveScanned += batchScanned
            val tsNow = System.currentTimeMillis()
            BankType.TRACKED_BANKS.forEach { bank ->
              val current = stateMap[bank]!!
              val d = batchStats[bank]!!
              val updated = current.copy(
                lastProcessedMessageId = maxOf(current.lastProcessedMessageId, lastId),
                lastProcessedMessageTimestamp = maxOf(current.lastProcessedMessageTimestamp, lastTs),
                scannedCount = current.scannedCount + batchScanned,
                detectedCount = current.detectedCount + d.detected,
                debitCount = current.debitCount + d.debit,
                creditCount = current.creditCount + d.credit,
                refundCount = current.refundCount + d.refund,
                duplicateCount = current.duplicateCount + d.duplicate,
                ignoredCount = current.ignoredCount + d.ignored,
                reviewQueuedCount = current.reviewQueuedCount + d.queued,
                processedCount = current.processedCount + d.detected,
                failedCount = current.failedCount + d.failed,
                updatedAt = tsNow
              )
              stateMap[bank] = updated
              importStateDao.upsert(updated)
            }
          }

          _progress.value = LiveImportProgress(
            isRunning = true,
            scannedSoFar = liveScanned,
            savedSoFar = liveSaved,
            duplicatesSoFar = liveDuplicates,
            reviewQueuedSoFar = liveQueued
          )
        }

        val doneAt = System.currentTimeMillis()
        BankType.TRACKED_BANKS.forEach { bank ->
          val current = stateMap[bank]!!
          val finalStatus = if (current.failedCount > 0 && current.debitCount + current.creditCount + current.refundCount == 0 && current.detectedCount > 0) {
            ImportStatus.FAILED
          } else {
            ImportStatus.COMPLETED
          }
          val finished = current.copy(
            importStatus = finalStatus,
            lastSuccessfulImport = if (finalStatus == ImportStatus.COMPLETED) doneAt else current.lastSuccessfulImport,
            lastFailedImport = if (finalStatus == ImportStatus.FAILED) doneAt else current.lastFailedImport,
            updatedAt = doneAt
          )
          stateMap[bank] = finished
          importStateDao.upsert(finished)
        }

        _progress.value = LiveImportProgress(
          isRunning = false,
          scannedSoFar = liveScanned,
          savedSoFar = liveSaved,
          duplicatesSoFar = liveDuplicates,
          reviewQueuedSoFar = liveQueued
        )
        return@withContext ImportStatus.COMPLETED
      } catch (e: CancellationException) {
        val pausedAt = System.currentTimeMillis()
        BankType.TRACKED_BANKS.forEach { bank ->
          val current = stateMap[bank]!!
          importStateDao.upsert(current.copy(importStatus = ImportStatus.PAUSED, updatedAt = pausedAt))
        }
        _progress.value = _progress.value.copy(isRunning = false, errorMessage = "Sync paused — will resume cleanly.")
        throw e
      } catch (e: Exception) {
        val failedAt = System.currentTimeMillis()
        val safeMsg = TransactionParserUtils.redactErrorMessage(e.message ?: "SMS sync failed")
        BankType.TRACKED_BANKS.forEach { bank ->
          val current = stateMap[bank]!!
          importStateDao.upsert(
            current.copy(
              importStatus = ImportStatus.FAILED,
              lastFailedImport = failedAt,
              failedCount = current.failedCount + 1,
              updatedAt = failedAt
            )
          )
        }
        logSafeError(null, "historical_import", safeMsg)
        _progress.value = _progress.value.copy(isRunning = false, errorMessage = safeMsg)
        return@withContext ImportStatus.FAILED
      }
    }
  }

  /**
   * Independent live incoming SMS ingestion path used by BankSmsReceiver.
   * Never runs a full historical scan. Safe to run concurrently with queued messages.
   */
  suspend fun processIncomingMessages(messages: List<RawSmsMessage>): Int = withContext(Dispatchers.IO) {
    if (!preferences.isSmsAutoSyncEnabled()) return@withContext 0
    if (messages.isEmpty()) return@withContext 0

    syncMutex.withLock {
      val categoryMap = categoryDao.getAll().associateBy { it.name.lowercase() }
      val uncategorizedId = categoryMap["uncategorized"]?.id ?: categoryDao.getAll().firstOrNull()?.id ?: return@withContext 0
      var savedCount = 0

      for (msg in messages) {
        val classification = senderClassifier.classify(msg.sender)
        if (!classification.isTrackedBank) {
          if (classification.category == SenderCategory.CANARA_REWARD_ONLY) {
            incrementStateCounter(BankType.CANARA_BANK) { it.copy(ignoredCount = it.ignoredCount + 1) }
          }
          continue
        }
        val bankType = classification.bankType ?: continue

        try {
          val result = processCandidateMessage(msg, bankType, SourceType.SMS_LIVE, categoryMap, uncategorizedId)
          incrementStateCounter(bankType) { s ->
            when (result) {
              is ProcessResult.Saved -> {
                savedCount++
                s.copy(
                  detectedCount = s.detectedCount + 1,
                  debitCount = s.debitCount + if (result.type == TransactionType.DEBIT) 1 else 0,
                  creditCount = s.creditCount + if (result.type == TransactionType.CREDIT) 1 else 0,
                  refundCount = s.refundCount + if (result.type == TransactionType.REFUND) 1 else 0,
                  processedCount = s.processedCount + 1,
                  lastSuccessfulImport = System.currentTimeMillis()
                )
              }
              ProcessResult.Duplicate -> s.copy(detectedCount = s.detectedCount + 1, duplicateCount = s.duplicateCount + 1)
              ProcessResult.Ignored -> s.copy(detectedCount = s.detectedCount + 1, ignoredCount = s.ignoredCount + 1)
              ProcessResult.QueuedForReview -> s.copy(detectedCount = s.detectedCount + 1, reviewQueuedCount = s.reviewQueuedCount + 1)
              ProcessResult.Failed -> s.copy(detectedCount = s.detectedCount + 1, failedCount = s.failedCount + 1, lastFailedImport = System.currentTimeMillis())
            }
          }
        } catch (e: Exception) {
          logSafeError(bankType, "live_sms", e.message ?: "live_parse_error")
          incrementStateCounter(bankType) { it.copy(failedCount = it.failedCount + 1, lastFailedImport = System.currentTimeMillis()) }
        }
      }
      savedCount
    }
  }

  private suspend fun processCandidateMessage(
    msg: RawSmsMessage,
    bankType: BankType,
    sourceType: SourceType,
    categoryMap: Map<String, com.example.data.local.entity.CategoryEntity>,
    uncategorizedId: Long
  ): ProcessResult {
    val outcome = parserFor(bankType).parse(msg.sender, msg.body, msg.receivedAtMillis)
    return when (outcome) {
      is ParseOutcome.Ignored -> ProcessResult.Ignored
      is ParseOutcome.BalanceOnly -> {
        // Safely update account suffix if available; do not invent fake transaction entries for balance-only alerts
        if (!outcome.accountSuffix.isNullOrBlank()) {
          ensureBankAccount(bankType, outcome.accountSuffix)
        }
        ProcessResult.Ignored
      }
      is ParseOutcome.Unrecognized -> {
        val inserted = unrecognizedAlertProcessor.enqueueIfSafe(
          bankType = bankType,
          senderId = senderClassifier.normalize(msg.sender),
          body = msg.body,
          receivedAtMillis = msg.receivedAtMillis,
          smsProviderId = msg.providerId,
          candidateAmountPaise = outcome.candidateAmountPaise,
          candidateDirection = outcome.candidateDirection
        )
        if (inserted) ProcessResult.QueuedForReview else ProcessResult.Duplicate
      }
      is ParseOutcome.Transaction -> {
        val parsed = outcome.data
        val validationError = TransactionValidator.validate(parsed)
        if (validationError != null) {
          logSafeError(bankType, "validate", validationError)
          return ProcessResult.Failed
        }

        val matchedOriginal = refundMatcher.findOriginalDebit(parsed)
        val finalType = TransactionDirectionClassifier.classify(parsed, matchedOriginal)
        val fingerprint = TransactionDeduplicator.buildFingerprint(
          bankType = parsed.bankType,
          accountSuffix = parsed.accountSuffix,
          transactionType = finalType,
          amountPaise = parsed.amountPaise,
          transactionDateMillis = parsed.transactionDateMillis,
          reference = parsed.transactionReference,
          senderOrRecipient = parsed.senderOrRecipient,
          receivedAtMillis = msg.receivedAtMillis,
          smsProviderId = msg.providerId
        )

        if (TransactionDeduplicator.isDuplicate(transactionDao, fingerprint, msg.providerId)) {
          return ProcessResult.Duplicate
        }

        val accountId = ensureBankAccount(parsed.bankType, parsed.accountSuffix.orEmpty())
        val catName = if (finalType == TransactionType.REFUND) "refund" else parsed.suggestedCategoryName.lowercase()
        val categoryId = categoryMap[catName]?.id ?: uncategorizedId
        val epochDay = DateUtilsLocal.millisToEpochDay(parsed.transactionDateMillis)

        val rowId = transactionDao.insertIgnore(
          TransactionEntity(
            bankAccountId = accountId,
            bankType = parsed.bankType,
            transactionType = finalType,
            amountPaise = parsed.amountPaise,
            transactionDateMillis = parsed.transactionDateMillis,
            transactionEpochDay = epochDay,
            receivedAtMillis = msg.receivedAtMillis,
            description = parsed.description,
            senderOrRecipient = parsed.senderOrRecipient,
            transactionReference = parsed.transactionReference,
            balanceAfterPaise = parsed.balanceAfterPaise,
            categoryId = categoryId,
            originalTransactionId = if (finalType == TransactionType.REFUND) matchedOriginal?.id else null,
            sourceSmsProviderId = msg.providerId,
            sourceMessageFingerprint = fingerprint,
            sourceType = sourceType,
            processingStatus = ProcessingStatus.CONFIRMED
          )
        )
        if (rowId == -1L) ProcessResult.Duplicate else ProcessResult.Saved(finalType)
      }
    }
  }

  private suspend fun ensureBankAccount(bankType: BankType, suffix: String): Long {
    val cleanSuffix = suffix.trim().takeLast(4)
    val existing = bankAccountDao.findByBankAndSuffix(bankType, cleanSuffix)
    if (existing != null) return existing.id
    val display = if (cleanSuffix.isNotEmpty()) "${bankType.displayName} ••$cleanSuffix" else bankType.displayName
    val inserted = bankAccountDao.insert(
      BankAccountEntity(
        bankType = bankType,
        accountSuffix = cleanSuffix,
        displayName = display
      )
    )
    if (inserted != -1L) return inserted
    return bankAccountDao.findPrimaryForBank(bankType)?.id ?: 1L
  }

  private suspend fun incrementStateCounter(bankType: BankType, transform: (SmsImportStateEntity) -> SmsImportStateEntity) {
    val current = importStateDao.getForBank(bankType) ?: SmsImportStateEntity(bankType = bankType)
    importStateDao.upsert(transform(current).copy(updatedAt = System.currentTimeMillis()))
  }

  private suspend fun logSafeError(bankType: BankType?, stage: String, rawMessage: String) {
    errorLogDao.insert(
      ProcessingErrorLogEntity(
        bankType = bankType,
        stage = stage,
        safeErrorMessage = TransactionParserUtils.redactErrorMessage(rawMessage)
      )
    )
    errorLogDao.pruneOldLogs()
  }

  private class BatchDelta(
    var detected: Int = 0,
    var debit: Int = 0,
    var credit: Int = 0,
    var refund: Int = 0,
    var duplicate: Int = 0,
    var ignored: Int = 0,
    var queued: Int = 0,
    var failed: Int = 0
  )

  private sealed class ProcessResult {
    data class Saved(val type: TransactionType) : ProcessResult()
    data object Duplicate : ProcessResult()
    data object Ignored : ProcessResult()
    data object QueuedForReview : ProcessResult()
    data object Failed : ProcessResult()
  }
}
