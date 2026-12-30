package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.model.BankType
import com.example.domain.model.CategoryType
import com.example.domain.model.ImportStatus
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SourceType
import com.example.domain.model.TransactionType

@Entity(
  tableName = "bank_accounts",
  indices = [Index(value = ["bankType", "accountSuffix"], unique = true)]
)
data class BankAccountEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val bankType: BankType,
  val accountSuffix: String = "",
  val displayName: String,
  val isActive: Boolean = true,
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "categories",
  indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val iconKey: String,
  val colorHex: String,
  val categoryType: CategoryType,
  val monthlyLimitPaise: Long? = null
)

@Entity(
  tableName = "transactions",
  foreignKeys = [
    ForeignKey(
      entity = BankAccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["bankAccountId"],
      onDelete = ForeignKey.RESTRICT
    ),
    ForeignKey(
      entity = CategoryEntity::class,
      parentColumns = ["id"],
      childColumns = ["categoryId"],
      onDelete = ForeignKey.RESTRICT
    ),
    ForeignKey(
      entity = TransactionEntity::class,
      parentColumns = ["id"],
      childColumns = ["originalTransactionId"],
      onDelete = ForeignKey.SET_NULL
    )
  ],
  indices = [
    Index(value = ["sourceMessageFingerprint"], unique = true),
    Index(value = ["bankAccountId"]),
    Index(value = ["bankType", "transactionEpochDay"]),
    Index(value = ["transactionEpochDay"]),
    Index(value = ["transactionType"]),
    Index(value = ["categoryId"]),
    Index(value = ["originalTransactionId"]),
    Index(value = ["transactionReference"]),
    Index(value = ["sourceSmsProviderId"])
  ]
)
data class TransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val bankAccountId: Long,
  val bankType: BankType,
  val transactionType: TransactionType,
  /** Always strictly positive magnitude in integer paise (1 INR = 100 paise). Direction is stored in [transactionType]. */
  val amountPaise: Long,
  val transactionDateMillis: Long,
  val transactionEpochDay: Long,
  val receivedAtMillis: Long,
  val description: String,
  val senderOrRecipient: String,
  val transactionReference: String? = null,
  val balanceAfterPaise: Long? = null,
  val categoryId: Long,
  val originalTransactionId: Long? = null,
  val sourceSmsProviderId: String? = null,
  val sourceMessageFingerprint: String,
  val sourceType: SourceType,
  val receiptUri: String? = null,
  val processingStatus: ProcessingStatus = ProcessingStatus.CONFIRMED,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis()
)

data class TransactionWithDetails(
  @Embedded val transaction: TransactionEntity,
  @Relation(parentColumn = "categoryId", entityColumn = "id")
  val category: CategoryEntity?,
  @Relation(parentColumn = "bankAccountId", entityColumn = "id")
  val bankAccount: BankAccountEntity?
)

@Entity(
  tableName = "daily_budgets",
  indices = [Index(value = ["epochDay"], unique = true)]
)
data class DailyBudgetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val epochDay: Long,
  val budgetAmountPaise: Long,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "sms_import_state",
  indices = [Index(value = ["bankType"], unique = true)]
)
data class SmsImportStateEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val bankType: BankType,
  val lastProcessedMessageId: Long = 0L,
  val lastProcessedMessageTimestamp: Long = 0L,
  val importStatus: ImportStatus = ImportStatus.IDLE,
  val lastSuccessfulImport: Long? = null,
  val lastFailedImport: Long? = null,
  val scannedCount: Int = 0,
  val detectedCount: Int = 0,
  val debitCount: Int = 0,
  val creditCount: Int = 0,
  val refundCount: Int = 0,
  val duplicateCount: Int = 0,
  val ignoredCount: Int = 0,
  val reviewQueuedCount: Int = 0,
  val processedCount: Int = 0,
  val failedCount: Int = 0,
  val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "unrecognized_alerts",
  indices = [
    Index(value = ["fingerprint"], unique = true),
    Index(value = ["reviewStatus", "receivedAtMillis"]),
    Index(value = ["bankType"])
  ]
)
data class UnrecognizedAlertEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val bankType: BankType,
  val senderId: String,
  val receivedAtMillis: Long,
  val sourceSmsProviderId: String? = null,
  val redactedPreview: String,
  val candidateAmountPaise: Long? = null,
  val candidateDirection: TransactionType? = null,
  val fingerprint: String,
  val reviewStatus: ReviewStatus = ReviewStatus.PENDING,
  val createdAt: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "processing_error_logs",
  indices = [Index(value = ["occurredAtMillis"])]
)
data class ProcessingErrorLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val bankType: BankType?,
  val stage: String,
  @ColumnInfo(name = "safeErrorMessage") val safeErrorMessage: String,
  val occurredAtMillis: Long = System.currentTimeMillis()
)
