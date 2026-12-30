package com.example.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.example.data.local.entity.UnrecognizedAlertEntity
import com.example.domain.model.BankType
import com.example.domain.model.CategoryType
import com.example.domain.model.ImportStatus
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SourceType
import com.example.domain.model.TransactionType

class RupeeTrackConverters {
  @TypeConverter fun fromBankType(v: BankType): String = v.name
  @TypeConverter fun toBankType(v: String): BankType = runCatching { BankType.valueOf(v) }.getOrDefault(BankType.CASH_MANUAL)

  @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
  @TypeConverter fun toTransactionType(v: String): TransactionType = runCatching { TransactionType.valueOf(v) }.getOrDefault(TransactionType.UNKNOWN)

  @TypeConverter fun fromSourceType(v: SourceType): String = v.name
  @TypeConverter fun toSourceType(v: String): SourceType = runCatching { SourceType.valueOf(v) }.getOrDefault(SourceType.MANUAL)

  @TypeConverter fun fromImportStatus(v: ImportStatus): String = v.name
  @TypeConverter fun toImportStatus(v: String): ImportStatus = runCatching { ImportStatus.valueOf(v) }.getOrDefault(ImportStatus.IDLE)

  @TypeConverter fun fromReviewStatus(v: ReviewStatus): String = v.name
  @TypeConverter fun toReviewStatus(v: String): ReviewStatus = runCatching { ReviewStatus.valueOf(v) }.getOrDefault(ReviewStatus.PENDING)

  @TypeConverter fun fromCategoryType(v: CategoryType): String = v.name
  @TypeConverter fun toCategoryType(v: String): CategoryType = runCatching { CategoryType.valueOf(v) }.getOrDefault(CategoryType.BOTH)

  @TypeConverter fun fromProcessingStatus(v: ProcessingStatus): String = v.name
  @TypeConverter fun toProcessingStatus(v: String): ProcessingStatus = runCatching { ProcessingStatus.valueOf(v) }.getOrDefault(ProcessingStatus.CONFIRMED)
}

@Database(
  entities = [
    BankAccountEntity::class,
    CategoryEntity::class,
    TransactionEntity::class,
    DailyBudgetEntity::class,
    SmsImportStateEntity::class,
    UnrecognizedAlertEntity::class,
    ProcessingErrorLogEntity::class
  ],
  version = 1,
  exportSchema = false
)
@TypeConverters(RupeeTrackConverters::class)
abstract class RupeeTrackDatabase : RoomDatabase() {
  abstract fun bankAccountDao(): BankAccountDao
  abstract fun categoryDao(): CategoryDao
  abstract fun transactionDao(): TransactionDao
  abstract fun dailyBudgetDao(): DailyBudgetDao
  abstract fun smsImportStateDao(): SmsImportStateDao
  abstract fun unrecognizedAlertDao(): UnrecognizedAlertDao
  abstract fun processingErrorLogDao(): ProcessingErrorLogDao

  companion object {
    const val DB_NAME = "rupee_track.db"

    /**
     * Reserved explicit migration anchor so schema upgrades never use destructive fallback.
     * Add future MIGRATION_1_2, MIGRATION_2_3 objects here and register in [ALL_MIGRATIONS].
     */
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()

    @Volatile
    private var instance: RupeeTrackDatabase? = null

    fun getInstance(context: Context): RupeeTrackDatabase =
      instance ?: synchronized(this) {
        instance ?: buildDatabase(context.applicationContext).also { instance = it }
      }

    private fun buildDatabase(appContext: Context): RupeeTrackDatabase {
      return Room.databaseBuilder(appContext, RupeeTrackDatabase::class.java, DB_NAME)
        .addMigrations(*ALL_MIGRATIONS)
        .addCallback(SeedReferenceDataCallback())
        .build()
    }

    /** Seeds ONLY reference categories & bank accounts — NEVER sample/fake transactions. */
    fun seedReferenceRows(db: SupportSQLiteDatabase) {
      val now = System.currentTimeMillis()
      val accounts = listOf(
        Triple(BankType.INDIAN_BANK.name, "", "Indian Bank"),
        Triple(BankType.CANARA_BANK.name, "", "Canara Bank"),
        Triple(BankType.CASH_MANUAL.name, "", "Cash / Manual")
      )
      accounts.forEach { (type, suffix, name) ->
        db.execSQL(
          "INSERT OR IGNORE INTO bank_accounts (bankType, accountSuffix, displayName, isActive, createdAt) VALUES (?, ?, ?, 1, ?)",
          arrayOf<Any>(type, suffix, name, now)
        )
      }

      val categories = listOf(
        arrayOf<Any>("Food", "food", "#F47C20", CategoryType.EXPENSE.name),
        arrayOf<Any>("Transport", "transport", "#5F65F1", CategoryType.EXPENSE.name),
        arrayOf<Any>("Shopping", "shopping", "#24B44A", CategoryType.EXPENSE.name),
        arrayOf<Any>("Education", "education", "#8E55E8", CategoryType.EXPENSE.name),
        arrayOf<Any>("Health", "health", "#0EA5A4", CategoryType.EXPENSE.name),
        arrayOf<Any>("Bills", "bills", "#B94BE3", CategoryType.EXPENSE.name),
        arrayOf<Any>("Entertainment", "fun", "#E15BA2", CategoryType.EXPENSE.name),
        arrayOf<Any>("Salary", "salary", "#18A96B", CategoryType.INCOME.name),
        arrayOf<Any>("Refund", "refund", "#18A96B", CategoryType.INCOME.name),
        arrayOf<Any>("Transfer", "transfer", "#4D7CFE", CategoryType.BOTH.name),
        arrayOf<Any>("Other", "other", "#7A8095", CategoryType.BOTH.name),
        arrayOf<Any>("Uncategorized", "uncategorized", "#9BA1B2", CategoryType.BOTH.name)
      )
      categories.forEach { args ->
        db.execSQL(
          "INSERT OR IGNORE INTO categories (name, iconKey, colorHex, categoryType, monthlyLimitPaise) VALUES (?, ?, ?, ?, NULL)",
          args
        )
      }

      // Seed initial import state rows for both tracked banks in IDLE status
      BankType.TRACKED_BANKS.forEach { bank ->
        db.execSQL(
          """
          INSERT OR IGNORE INTO sms_import_state
            (bankType, lastProcessedMessageId, lastProcessedMessageTimestamp, importStatus,
             lastSuccessfulImport, lastFailedImport, scannedCount, detectedCount,
             debitCount, creditCount, refundCount, duplicateCount, ignoredCount,
             reviewQueuedCount, processedCount, failedCount, updatedAt)
          VALUES (?, 0, 0, 'IDLE', NULL, NULL, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ?)
          """.trimIndent(),
          arrayOf<Any>(bank.name, now)
        )
      }
    }

    private class SeedReferenceDataCallback : Callback() {
      override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        seedReferenceRows(db)
      }

      override fun onOpen(db: SupportSQLiteDatabase) {
        super.onOpen(db)
        // Ensures reference rows exist even on restored/empty databases without touching transactions.
        seedReferenceRows(db)
      }
    }
  }
}
