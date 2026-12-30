package com.example.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.BankAccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DailyBudgetEntity
import com.example.data.local.entity.ProcessingErrorLogEntity
import com.example.data.local.entity.SmsImportStateEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.local.entity.UnrecognizedAlertEntity
import com.example.domain.model.BankType
import com.example.domain.model.ReviewStatus
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface BankAccountDao {
  @Query("SELECT * FROM bank_accounts ORDER BY id ASC")
  fun observeAll(): Flow<List<BankAccountEntity>>

  @Query("SELECT * FROM bank_accounts ORDER BY id ASC")
  suspend fun getAll(): List<BankAccountEntity>

  @Query("SELECT * FROM bank_accounts WHERE bankType = :bankType AND accountSuffix = :suffix LIMIT 1")
  suspend fun findByBankAndSuffix(bankType: BankType, suffix: String): BankAccountEntity?

  @Query("SELECT * FROM bank_accounts WHERE bankType = :bankType ORDER BY id ASC LIMIT 1")
  suspend fun findPrimaryForBank(bankType: BankType): BankAccountEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insert(account: BankAccountEntity): Long

  @Update
  suspend fun update(account: BankAccountEntity)
}

@Dao
interface CategoryDao {
  @Query("SELECT * FROM categories ORDER BY id ASC")
  fun observeAll(): Flow<List<CategoryEntity>>

  @Query("SELECT * FROM categories ORDER BY id ASC")
  suspend fun getAll(): List<CategoryEntity>

  @Query("SELECT * FROM categories WHERE name = :name LIMIT 1")
  suspend fun findByName(name: String): CategoryEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insert(category: CategoryEntity): Long

  @Update
  suspend fun update(category: CategoryEntity)

  @Query("UPDATE categories SET monthlyLimitPaise = :limitPaise WHERE id = :categoryId")
  suspend fun updateMonthlyLimit(categoryId: Long, limitPaise: Long?)
}

@Dao
interface TransactionDao {
  @Transaction
  @Query("SELECT * FROM transactions ORDER BY transactionDateMillis DESC, receivedAtMillis DESC, id DESC")
  fun observeAllWithDetails(): Flow<List<TransactionWithDetails>>

  @Query("SELECT * FROM transactions ORDER BY transactionDateMillis DESC, receivedAtMillis DESC, id DESC")
  fun observeAll(): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions ORDER BY transactionDateMillis DESC, receivedAtMillis DESC, id DESC")
  suspend fun getAllOnce(): List<TransactionEntity>

  @Query("SELECT * FROM transactions WHERE transactionEpochDay BETWEEN :startDay AND :endDay ORDER BY transactionDateMillis DESC, receivedAtMillis DESC, id DESC")
  fun observeByDateRange(startDay: Long, endDay: Long): Flow<List<TransactionEntity>>

  @Transaction
  @Query("SELECT * FROM transactions WHERE transactionEpochDay BETWEEN :startDay AND :endDay ORDER BY transactionDateMillis DESC, receivedAtMillis DESC, id DESC LIMIT :limit")
  fun observeRecentWithDetails(startDay: Long, endDay: Long, limit: Int): Flow<List<TransactionWithDetails>>

  @Transaction
  @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
  fun observeByIdWithDetails(id: Long): Flow<TransactionWithDetails?>

  @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): TransactionEntity?

  @Query("SELECT * FROM transactions WHERE sourceMessageFingerprint = :fingerprint LIMIT 1")
  suspend fun findByFingerprint(fingerprint: String): TransactionEntity?

  @Query("SELECT * FROM transactions WHERE sourceSmsProviderId = :providerId LIMIT 1")
  suspend fun findBySmsProviderId(providerId: String): TransactionEntity?

  @Query("SELECT * FROM transactions WHERE bankType = :bankType AND transactionType = 'DEBIT' AND transactionDateMillis <= :maxMillis ORDER BY transactionDateMillis DESC")
  suspend fun getCandidateDebitsForRefund(bankType: BankType, maxMillis: Long): List<TransactionEntity>

  @Query("SELECT originalTransactionId FROM transactions WHERE originalTransactionId IS NOT NULL")
  suspend fun getLinkedOriginalDebitIds(): List<Long>

  @Query("SELECT * FROM transactions WHERE originalTransactionId = :originalId LIMIT 1")
  suspend fun findRefundForOriginal(originalId: Long): TransactionEntity?

  @Transaction
  @Query(
    """
    SELECT * FROM transactions
    WHERE (:bankType IS NULL OR bankType = :bankType)
      AND (:txType IS NULL OR transactionType = :txType)
      AND (:categoryId IS NULL OR categoryId = :categoryId)
      AND (:startDay IS NULL OR transactionEpochDay >= :startDay)
      AND (:endDay IS NULL OR transactionEpochDay <= :endDay)
      AND (
        :searchQuery = ''
        OR LOWER(description) LIKE '%' || LOWER(:searchQuery) || '%'
        OR LOWER(senderOrRecipient) LIKE '%' || LOWER(:searchQuery) || '%'
        OR LOWER(COALESCE(transactionReference, '')) LIKE '%' || LOWER(:searchQuery) || '%'
      )
    ORDER BY transactionDateMillis DESC, receivedAtMillis DESC, id DESC
    """
  )
  fun pagingFiltered(
    bankType: BankType?,
    txType: TransactionType?,
    categoryId: Long?,
    startDay: Long?,
    endDay: Long?,
    searchQuery: String
  ): PagingSource<Int, TransactionWithDetails>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(transaction: TransactionEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertBatchIgnore(transactions: List<TransactionEntity>): List<Long>

  @Update
  suspend fun update(transaction: TransactionEntity)

  @Query("DELETE FROM transactions WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("SELECT COUNT(*) FROM transactions")
  fun observeTotalCount(): Flow<Int>

  @Query("SELECT COUNT(*) FROM transactions WHERE bankType = :bankType")
  fun observeCountByBank(bankType: BankType): Flow<Int>
}

@Dao
interface DailyBudgetDao {
  @Query("SELECT * FROM daily_budgets ORDER BY epochDay DESC")
  fun observeAll(): Flow<List<DailyBudgetEntity>>

  @Query("SELECT * FROM daily_budgets WHERE epochDay = :epochDay LIMIT 1")
  fun observeForDay(epochDay: Long): Flow<DailyBudgetEntity?>

  @Query("SELECT * FROM daily_budgets WHERE epochDay = :epochDay LIMIT 1")
  suspend fun getForDay(epochDay: Long): DailyBudgetEntity?

  @Query("SELECT * FROM daily_budgets WHERE epochDay <= :epochDay ORDER BY epochDay DESC LIMIT 1")
  suspend fun getEffectiveForDay(epochDay: Long): DailyBudgetEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(budget: DailyBudgetEntity): Long

  @Query("SELECT * FROM daily_budgets ORDER BY epochDay DESC")
  suspend fun getAllOnce(): List<DailyBudgetEntity>
}

@Dao
interface SmsImportStateDao {
  @Query("SELECT * FROM sms_import_state ORDER BY id ASC")
  fun observeAll(): Flow<List<SmsImportStateEntity>>

  @Query("SELECT * FROM sms_import_state WHERE bankType = :bankType LIMIT 1")
  suspend fun getForBank(bankType: BankType): SmsImportStateEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(state: SmsImportStateEntity): Long

  @Query("DELETE FROM sms_import_state")
  suspend fun clearAll()
}

@Dao
interface UnrecognizedAlertDao {
  @Query("SELECT * FROM unrecognized_alerts WHERE reviewStatus = :status ORDER BY receivedAtMillis DESC")
  fun observeByStatus(status: ReviewStatus = ReviewStatus.PENDING): Flow<List<UnrecognizedAlertEntity>>

  @Query("SELECT COUNT(*) FROM unrecognized_alerts WHERE reviewStatus = 'PENDING'")
  fun observePendingCount(): Flow<Int>

  @Query("SELECT * FROM unrecognized_alerts WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): UnrecognizedAlertEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(alert: UnrecognizedAlertEntity): Long

  @Query("UPDATE unrecognized_alerts SET reviewStatus = :status WHERE id = :id")
  suspend fun updateStatus(id: Long, status: ReviewStatus)
}

@Dao
interface ProcessingErrorLogDao {
  @Query("SELECT * FROM processing_error_logs ORDER BY occurredAtMillis DESC LIMIT 50")
  fun observeRecent(): Flow<List<ProcessingErrorLogEntity>>

  @Insert
  suspend fun insert(log: ProcessingErrorLogEntity)

  @Query("DELETE FROM processing_error_logs WHERE id NOT IN (SELECT id FROM processing_error_logs ORDER BY occurredAtMillis DESC LIMIT 100)")
  suspend fun pruneOldLogs()

  @Query("DELETE FROM processing_error_logs")
  suspend fun clearAll()
}
