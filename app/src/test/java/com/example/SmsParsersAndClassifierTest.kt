package com.example

import com.example.data.parser.BankSenderClassifier
import com.example.data.parser.CanaraBankSmsParser
import com.example.data.parser.IndianBankSmsParser
import com.example.data.parser.ParseOutcome
import com.example.data.parser.SenderCategory
import com.example.data.parser.TransactionParserUtils
import com.example.domain.model.BankType
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParsersAndClassifierTest {

  private val classifier = BankSenderClassifier()
  private val canaraParser = CanaraBankSmsParser()
  private val indianParser = IndianBankSmsParser()
  private val sampleReceivedMillis = 1_761_897_600_000L

  // --- Sender Classification ---

  @Test
  fun `classifies variable prefix Canara and Indian Bank senders`() {
    listOf("JM-CANBNK-S", "AX-CANBNK-S", "JK-CANBNK-S", "VK-CANBNK-T", "jm-canbnk-s").forEach { sender ->
      val res = classifier.classify(sender)
      assertEquals("Failed for $sender", SenderCategory.CANARA_BANK, res.category)
      assertEquals(BankType.CANARA_BANK, res.bankType)
      assertTrue(res.isTrackedBank)
    }

    listOf("XX-INDBNK-T", "XX-INDBNK-S", "AD-INDBNK-S", "vm-indbnk-t").forEach { sender ->
      val res = classifier.classify(sender)
      assertEquals("Failed for $sender", SenderCategory.INDIAN_BANK, res.category)
      assertEquals(BankType.INDIAN_BANK, res.bankType)
      assertTrue(res.isTrackedBank)
    }
  }

  @Test
  fun `isolates CANRWD as reward only and rejects personal numbers and unrelated senders`() {
    val canrwd = classifier.classify("VM-CANRWD-S")
    assertEquals(SenderCategory.CANARA_REWARD_ONLY, canrwd.category)
    assertFalse(canrwd.isTrackedBank)

    listOf("9876543210", "+919876543210", "JM-ZOMATO-S", "HDFCBK", "AX-PROMOS-P", "", "123456").forEach { sender ->
      val res = classifier.classify(sender)
      assertEquals("Expected unsupported for $sender", SenderCategory.UNSUPPORTED, res.category)
      assertNull(res.bankType)
      assertFalse(res.isTrackedBank)
    }
  }

  // --- Canara Bank Parser (Supplied real fixtures A, B, C, D) ---

  @Test
  fun `parses Canara Example A debit 41`() {
    val sms = "Dear Customer, Acct XXXX9281 Dr. INR 41.00 on 31/10/26 to CHANDRU K; UPI: 006462410375; Bal INR 179.53. Not you? SMS BLOCKUPI to 9901771222 - CanaraBank"
    val outcome = canaraParser.parse("JM-CANBNK-S", sms, sampleReceivedMillis) as ParseOutcome.Transaction
    val tx = outcome.data
    assertEquals(BankType.CANARA_BANK, tx.bankType)
    assertEquals(TransactionType.DEBIT, tx.transactionType)
    assertEquals("9281", tx.accountSuffix)
    assertEquals(4100L, tx.amountPaise)
    assertEquals("CHANDRU K", tx.senderOrRecipient)
    assertEquals("006462410375", tx.transactionReference)
    assertEquals(17953L, tx.balanceAfterPaise)
  }

  @Test
  fun `parses Canara Example B credit 440`() {
    val sms = "Dear Customer, Acct XXXX9281 credited with INR 440.00 on 29/09/26 from PRIYA Y; UPI: 663837048535; Bal INR 7,419.21 - CanaraBank"
    val outcome = canaraParser.parse("AX-CANBNK-S", sms, sampleReceivedMillis) as ParseOutcome.Transaction
    val tx = outcome.data
    assertEquals(TransactionType.CREDIT, tx.transactionType)
    assertEquals(44000L, tx.amountPaise)
    assertEquals("PRIYA Y", tx.senderOrRecipient)
    assertEquals("663837048535", tx.transactionReference)
    assertEquals(741921L, tx.balanceAfterPaise)
  }

  @Test
  fun `parses Canara Example C debit 530`() {
    val sms = "Dear Customer, Acct XXXX9281 Dr. INR 530.00 on 14/10/26 to Mr Mithunraj; UPI: 215514092895; Bal INR 989.75. Not you? SMS BLOCKUPI to 9901771222 - CanaraBank"
    val outcome = canaraParser.parse("JK-CANBNK-S", sms, sampleReceivedMillis) as ParseOutcome.Transaction
    val tx = outcome.data
    assertEquals(TransactionType.DEBIT, tx.transactionType)
    assertEquals(53000L, tx.amountPaise)
    assertEquals("Mr Mithunraj", tx.senderOrRecipient)
    assertEquals("215514092895", tx.transactionReference)
    assertEquals(98975L, tx.balanceAfterPaise)
  }

  @Test
  fun `parses Canara Example D mutual funds debit 100`() {
    val sms = "Dear Customer, Acct XXXX9281 Dr. INR 100.00 on 30/10/26 to MUTUAL FUNDS; UPI: 104369959434; Bal INR 2,125.33 - CanaraBank"
    val outcome = canaraParser.parse("JM-CANBNK-S", sms, sampleReceivedMillis) as ParseOutcome.Transaction
    val tx = outcome.data
    assertEquals(TransactionType.DEBIT, tx.transactionType)
    assertEquals(10000L, tx.amountPaise)
    assertEquals("MUTUAL FUNDS", tx.senderOrRecipient)
    assertEquals("104369959434", tx.transactionReference)
    assertEquals(212533L, tx.balanceAfterPaise)
    assertEquals("Bills", tx.suggestedCategoryName)
  }

  @Test
  fun `handles Canara refund, balance-only, OTP, promo, and contradictory texts`() {
    val refundSms = "Dear Customer, Acct XXXX9281 credited with Rs. 150.00 on 31/10/26 from SWIGGY refund; UPI: 998877665544; Bal INR 1,500.00 - CanaraBank"
    val refund = canaraParser.parse("JM-CANBNK-S", refundSms, sampleReceivedMillis) as ParseOutcome.Transaction
    assertEquals(TransactionType.REFUND, refund.data.transactionType)
    assertEquals(15000L, refund.data.amountPaise)

    val otpSms = "123456 is your OTP for UPI login. Do not share this verification code with anyone."
    assertTrue(canaraParser.parse("JM-CANBNK-S", otpSms, sampleReceivedMillis) is ParseOutcome.Ignored)

    val promoSms = "Congratulations! Pre-approved personal loan offer up to INR 5,00,000. Apply now T&C apply."
    assertTrue(canaraParser.parse("JM-CANBNK-S", promoSms, sampleReceivedMillis) is ParseOutcome.Ignored)

    val balanceSms = "Your Acct XXXX9281 available balance is INR 4,321.50 as on 31/10/26 - CanaraBank"
    val bal = canaraParser.parse("JM-CANBNK-S", balanceSms, sampleReceivedMillis) as ParseOutcome.BalanceOnly
    assertEquals(432150L, bal.balancePaise)

    val contradictory = "Acct XXXX9281 debited INR 100.00 and credited INR 200.00 ref 1234567890"
    assertTrue(canaraParser.parse("JM-CANBNK-S", contradictory, sampleReceivedMillis) is ParseOutcome.Unrecognized)
  }

  // --- Indian Bank Parser (Flexible multi-format regression fixtures) ---

  @Test
  fun `parses multiple Indian Bank debit credit UPI refund and unrecognized formats`() {
    val drSms = "Your A/c XX4321 is debited for Rs.245.50 on 12/11/2026 to Swiggy; UPI Ref No 601234567890. Avl Bal Rs.3,120.75 - Indian Bank"
    val dr = indianParser.parse("AD-INDBNK-S", drSms, sampleReceivedMillis) as ParseOutcome.Transaction
    assertEquals(BankType.INDIAN_BANK, dr.data.bankType)
    assertEquals(TransactionType.DEBIT, dr.data.transactionType)
    assertEquals(24550L, dr.data.amountPaise)
    assertEquals("4321", dr.data.accountSuffix)
    assertEquals("601234567890", dr.data.transactionReference)
    assertEquals(312075L, dr.data.balanceAfterPaise)

    val crSms = "INR 2,000.00 has been credited to your A/c XXXX4321 on 13-11-26 from ARUN K. Ref 778899001122. Bal INR 5,120.75 - IndianBank"
    val cr = indianParser.parse("VM-INDBNK-T", crSms, sampleReceivedMillis) as ParseOutcome.Transaction
    assertEquals(TransactionType.CREDIT, cr.data.transactionType)
    assertEquals(200000L, cr.data.amountPaise)
    assertEquals("ARUN K", cr.data.senderOrRecipient)

    val refundSms = "Refund of Rs.100.00 credited to A/c XX4321 on 14/11/26 Ref 601234567890 Avl Bal Rs.5,220.75"
    val rf = indianParser.parse("XX-INDBNK-S", refundSms, sampleReceivedMillis) as ParseOutcome.Transaction
    assertEquals(TransactionType.REFUND, rf.data.transactionType)
    assertEquals(10000L, rf.data.amountPaise)

    val unknownSms = "Alert: Transaction status pending on A/c XX4321 please verify ref ABC12345 - Indian Bank"
    val unrec = indianParser.parse("XX-INDBNK-S", unknownSms, sampleReceivedMillis)
    assertTrue(unrec is ParseOutcome.Unrecognized)
  }

  @Test
  fun `redacts OTP and long account numbers safely`() {
    val otp = "Your OTP 849201 is valid for 10 mins"
    assertEquals("[OTP message omitted]", TransactionParserUtils.buildRedactedPreview(otp))

    val acctMsg = "Acct 12345678901234 alert for check"
    val preview = TransactionParserUtils.buildRedactedPreview(acctMsg)
    assertFalse(preview.contains("1234567890"))
    assertTrue(preview.contains("XXXX1234"))
  }
}
