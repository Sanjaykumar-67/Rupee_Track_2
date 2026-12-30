package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.database.RupeeTrackDatabase
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UnrecognizedAlertEntity
import com.example.data.local.preferences.AppPreferencesDataStore
import com.example.domain.model.BankType
import com.example.domain.model.ReviewStatus
import com.example.domain.model.SourceType
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: RupeeTrackDatabase

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, RupeeTrackDatabase::class.java)
      .allowMainThreadQueries()
      .addCallback(object : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
          RupeeTrackDatabase.seedReferenceRows(db)
        }
      })
      .build()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `app name matches Rupee Track`() {
    assertEquals("Rupee Track", context.getString(R.string.app_name))
  }

  @Test
  fun `database seeds reference categories and accounts with zero fake transactions`() = runBlocking {
    val txCount = db.transactionDao().getAllOnce().size
    val categories = db.categoryDao().getAll()
    val accounts = db.bankAccountDao().getAll()
    assertEquals(0, txCount)
    assertEquals(12, categories.size)
    assertEquals(3, accounts.size)
  }

  @Test
  fun `unique fingerprint prevents duplicate inserts and keeps banks separate`() = runBlocking {
    val indianAcc = db.bankAccountDao().findPrimaryForBank(BankType.INDIAN_BANK)!!
    val canaraAcc = db.bankAccountDao().findPrimaryForBank(BankType.CANARA_BANK)!!
    val cat = db.categoryDao().findByName("Food")!!

    val first = TransactionEntity(
      bankAccountId = indianAcc.id,
      bankType = BankType.INDIAN_BANK,
      transactionType = TransactionType.DEBIT,
      amountPaise = 10_000L,
      transactionDateMillis = 1_760_000_000_000L,
      transactionEpochDay = 20_372L,
      receivedAtMillis = 1_760_000_000_000L,
      description = "UPI • Lunch",
      senderOrRecipient = "Lunch",
      transactionReference = "112233445566",
      categoryId = cat.id,
      sourceMessageFingerprint = "dup_fp_1",
      sourceType = SourceType.SMS_IMPORT
    )
    val row1 = db.transactionDao().insertIgnore(first)
    val rowDup = db.transactionDao().insertIgnore(first.copy(id = 0L))
    assertNotEquals(-1L, row1)
    assertEquals(-1L, rowDup)

    val canaraTx = first.copy(
      id = 0L,
      bankAccountId = canaraAcc.id,
      bankType = BankType.CANARA_BANK,
      transactionType = TransactionType.CREDIT,
      sourceMessageFingerprint = "unique_fp_2"
    )
    assertNotEquals(-1L, db.transactionDao().insertIgnore(canaraTx))

    assertEquals(1, db.transactionDao().observeCountByBank(BankType.INDIAN_BANK).first())
    assertEquals(1, db.transactionDao().observeCountByBank(BankType.CANARA_BANK).first())
  }

  @Test
  fun `unrecognized alerts stay pending until confirmed or dismissed`() = runBlocking {
    val inserted = db.unrecognizedAlertDao().insertIgnore(
      UnrecognizedAlertEntity(
        bankType = BankType.INDIAN_BANK,
        senderId = "AD-INDBNK-S",
        receivedAtMillis = 1_760_000_000_000L,
        redactedPreview = "Alert on A/c XXXX4321",
        fingerprint = "alert_fp_1",
        reviewStatus = ReviewStatus.PENDING
      )
    )
    assertNotEquals(-1L, inserted)
    assertEquals(1, db.unrecognizedAlertDao().observePendingCount().first())

    db.unrecognizedAlertDao().updateStatus(inserted, ReviewStatus.DISMISSED)
    assertEquals(0, db.unrecognizedAlertDao().observePendingCount().first())
  }

  @Test
  fun `theme mode defaults to system and persists toggle updates`() = runBlocking {
    val prefs = AppPreferencesDataStore(context)
    assertEquals(ThemeMode.SYSTEM, prefs.themeMode.first())

    prefs.setThemeMode(ThemeMode.DARK)
    assertEquals(ThemeMode.DARK, prefs.themeMode.first())

    prefs.setThemeMode(ThemeMode.LIGHT)
    assertEquals(ThemeMode.LIGHT, prefs.themeMode.first())

    prefs.setThemeMode(ThemeMode.SYSTEM)
    assertEquals(ThemeMode.SYSTEM, prefs.themeMode.first())
  }
}
