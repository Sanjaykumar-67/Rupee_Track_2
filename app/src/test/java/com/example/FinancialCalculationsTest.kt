package com.example

import com.example.data.local.entity.TransactionEntity
import com.example.data.parser.TransactionDeduplicator
import com.example.domain.calculation.BankAccountSummaryService
import com.example.domain.calculation.BudgetCalculator
import com.example.domain.calculation.FinancialSummaryCalculator
import com.example.domain.calculation.MoneyUtils
import com.example.domain.calculation.RefundCalculationService
import com.example.domain.model.BankType
import com.example.domain.model.SourceType
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialCalculationsTest {

  private fun tx(
    id: Long,
    bank: BankType = BankType.CANARA_BANK,
    type: TransactionType,
    amountPaise: Long,
    epochDay: Long = 20_000L,
    ref: String? = null,
    balancePaise: Long? = null,
    dateMillis: Long = epochDay * 86_400_000L + 3_600_000L
  ) = TransactionEntity(
    id = id,
    bankAccountId = 1L,
    bankType = bank,
    transactionType = type,
    amountPaise = amountPaise,
    transactionDateMillis = dateMillis,
    transactionEpochDay = epochDay,
    receivedAtMillis = dateMillis,
    description = "Test $id",
    senderOrRecipient = "Party $id",
    transactionReference = ref,
    balanceAfterPaise = balancePaise,
    categoryId = 1L,
    sourceMessageFingerprint = "fp_$id",
    sourceType = SourceType.SMS_IMPORT
  )

  @Test
  fun `exact paise parsing and signed display formatting`() {
    assertEquals(25_000L, MoneyUtils.parseRupeesToPaise("250"))
    assertEquals(41_00L, MoneyUtils.parseRupeesToPaise("41.00"))
    assertEquals(741_921L, MoneyUtils.parseRupeesToPaise("INR 7,419.21"))
    assertNull(MoneyUtils.parseRupeesToPaise("-10"))
    assertNull(MoneyUtils.parseRupeesToPaise("0"))

    assertEquals("−₹100.00", MoneyUtils.formatSignedRupees(10_000L, TransactionType.DEBIT))
    assertEquals("+₹2,000.00", MoneyUtils.formatSignedRupees(200_000L, TransactionType.CREDIT))
    assertEquals("+₹100.00", MoneyUtils.formatSignedRupees(10_000L, TransactionType.REFUND))
  }

  @Test
  fun `daily budget math handles debit, ordinary credit, refund, under, exact, and over budget`() {
    val day = 20_000L
    val list = listOf(
      tx(1, type = TransactionType.DEBIT, amountPaise = 18_000L, epochDay = day),  // ₹180 debit
      tx(2, type = TransactionType.CREDIT, amountPaise = 200_000L, epochDay = day), // ₹2,000 ordinary credit — must NOT reduce spending
      tx(3, type = TransactionType.REFUND, amountPaise = 3_000L, epochDay = day),  // ₹30 confirmed refund
      tx(4, type = TransactionType.UNKNOWN, amountPaise = 50_000L, epochDay = day)  // Unrecognized — zero effect
    )
    val b = BudgetCalculator.calculateDailyBudget(day, 25_000L, list)
    assertEquals(18_000L, b.grossExpensePaise)
    assertEquals(3_000L, b.refundPaise)
    assertEquals(15_000L, b.netSpendPaise)
    assertEquals(10_000L, b.remainingPaise)
    assertEquals(0L, b.overBudgetPaise)
    assertEquals(200_000L, b.creditPaise)
    assertFalse(b.isOverBudget)

    // Exactly equal to ₹250
    val exact = BudgetCalculator.calculateDailyBudget(day, 25_000L, listOf(tx(5, type = TransactionType.DEBIT, amountPaise = 25_000L, epochDay = day)))
    assertEquals(0L, exact.remainingPaise)
    assertFalse(exact.isOverBudget)

    // Over budget
    val over = BudgetCalculator.calculateDailyBudget(day, 25_000L, listOf(tx(6, type = TransactionType.DEBIT, amountPaise = 32_000L, epochDay = day)))
    assertEquals(-7_000L, over.remainingPaise)
    assertEquals(7_000L, over.overBudgetPaise)
    assertTrue(over.isOverBudget)
  }

  @Test
  fun `refund reduces net spending only on receipt date and blocks duplicate linking`() {
    val day1 = 20_001L
    val day2 = 20_002L
    val debit = tx(10, type = TransactionType.DEBIT, amountPaise = 10_000L, epochDay = day1, ref = "REF999888")
    val refund = tx(11, type = TransactionType.REFUND, amountPaise = 10_000L, epochDay = day2, ref = "REF999888")

    val b1 = BudgetCalculator.calculateDailyBudget(day1, 25_000L, listOf(debit))
    assertEquals(10_000L, b1.netSpendPaise)

    val b2 = BudgetCalculator.calculateDailyBudget(day2, 25_000L, listOf(refund))
    assertEquals(-10_000L, b2.netSpendPaise)
    assertEquals(35_000L, b2.remainingPaise)

    // First match succeeds; second match with same alreadyLinkedDebitIds returns null
    val match1 = RefundCalculationService.findMatchingOriginalDebit(
      BankType.CANARA_BANK, 10_000L, "REF999888", refund.transactionDateMillis, true, listOf(debit), emptySet()
    )
    assertNotNull(match1)
    val match2 = RefundCalculationService.findMatchingOriginalDebit(
      BankType.CANARA_BANK, 10_000L, "REF999888", refund.transactionDateMillis, true, listOf(debit), setOf(10L)
    )
    assertNull(match2)
  }

  @Test
  fun `bank summaries strictly order Indian Bank first and Canara Bank second without mixing`() {
    val today = 20_010L
    val ind = tx(1, bank = BankType.INDIAN_BANK, type = TransactionType.DEBIT, amountPaise = 5_000L, epochDay = today, balancePaise = 123_456L)
    val can = tx(2, bank = BankType.CANARA_BANK, type = TransactionType.CREDIT, amountPaise = 20_000L, epochDay = today, balancePaise = 789_000L)

    val summaries = BankAccountSummaryService.buildBankSummaries(listOf(ind, can), listOf(ind, can), today)
    assertEquals(2, summaries.size)
    assertEquals(BankType.INDIAN_BANK, summaries[0].bankType)
    assertEquals(5_000L, summaries[0].todayDebitPaise)
    assertEquals(0L, summaries[0].todayCreditPaise)
    assertEquals(123_456L, summaries[0].lastReportedBalancePaise)

    assertEquals(BankType.CANARA_BANK, summaries[1].bankType)
    assertEquals(0L, summaries[1].todayDebitPaise)
    assertEquals(20_000L, summaries[1].todayCreditPaise)
    assertEquals(789_000L, summaries[1].lastReportedBalancePaise)
  }

  @Test
  fun `percent delta is null when no previous period data exists`() {
    assertNull(FinancialSummaryCalculator.computePercentDelta(50_000L, 0L))
    assertEquals(20, FinancialSummaryCalculator.computePercentDelta(12_000L, 10_000L))
  }

  @Test
  fun `deduplicator fingerprints block exact repeats and separate distinct same-amount txns`() {
    val fp1 = TransactionDeduplicator.buildFingerprint(
      BankType.CANARA_BANK, "9281", TransactionType.DEBIT, 10_000L, 1_700_000_000_000L, "123456789012", "Shop A", 1_700_000_000_000L, "1"
    )
    val fp1Repeat = TransactionDeduplicator.buildFingerprint(
      BankType.CANARA_BANK, "9281", TransactionType.DEBIT, 10_000L, 1_700_000_000_000L, "123456789012", "Shop A", 1_700_000_060_000L, "2"
    )
    assertEquals(fp1, fp1Repeat)

    // Two distinct transactions with same amount & no reference but different provider IDs must NOT collide
    val fpA = TransactionDeduplicator.buildFingerprint(
      BankType.INDIAN_BANK, "4321", TransactionType.DEBIT, 5_000L, 1_700_000_000_000L, null, "Tea Shop", 1_700_000_000_000L, "101"
    )
    val fpB = TransactionDeduplicator.buildFingerprint(
      BankType.INDIAN_BANK, "4321", TransactionType.DEBIT, 5_000L, 1_700_000_000_000L, null, "Tea Shop", 1_700_000_000_000L, "102"
    )
    assertNotEquals(fpA, fpB)
  }
}
