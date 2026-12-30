package com.example.data.parser

import com.example.domain.calculation.MoneyUtils

object TransactionParserUtils {
  private val OTP_KEYWORDS = listOf(
    "otp", "one time password", "one-time password", "verification code",
    "do not share", "login password", "mpin", "cvv", "secret code",
    "netbanking password", "passcode", "auth code"
  )

  private val PROMO_KEYWORDS = listOf(
    "pre-approved", "apply now", "limited period offer", "loan offer",
    "credit card offer", "special offer", "exciting offers", "congratulations!",
    "win ", "discount voucher", "t&c apply", "click here", "download app",
    "kyc update", "reward points expiring", "flat 20% off", "flat 50% off",
    "personal loan", "instant loan", "avail now", "upgrade your card"
  )

  private val TX_STRONG_SIGNALS = listOf(
    "dr.", "dr ", "debited", "debit", "cr.", "cr ", "credited", "credit",
    "upi", "imps", "neft", "rtgs", "spent", "paid", "withdrawn", "received",
    "refund", "reversal", "reversed", "acct", "a/c"
  )

  private val CURRENCY_AMOUNT_REGEX = Regex(
    "(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
    RegexOption.IGNORE_CASE
  )

  private val BALANCE_REGEX = Regex(
    "(?:avl\\.?\\s*bal(?:ance)?|avail\\.?\\s*bal(?:ance)?|bal(?:ance)?|clr\\.?\\s*bal)\\s*(?:is|:|-)?\\s*(?:INR|Rs\\.?|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
    RegexOption.IGNORE_CASE
  )

  private val ACCOUNT_SUFFIX_REGEX = Regex(
    "(?:acct|account|a/c|ac)\\s*(?:no\\.?|number)?\\s*[:\\-]?\\s*(?:[X*•]+)?(\\d{3,6})\\b",
    RegexOption.IGNORE_CASE
  )

  private val UPI_REF_REGEX = Regex(
    "(?:UPI(?:\\s*ref(?:\\s*no\\.?)?)?|ref(?:\\s*no\\.?)?|rrn|utr|txn\\s*(?:id|no\\.?)?|imps\\s*ref|neft\\s*ref)\\s*[:\\-#]?\\s*([A-Z0-9]{6,22})",
    RegexOption.IGNORE_CASE
  )

  private val DATE_REGEX = Regex(
    "\\b(\\d{1,2}[/\\-.]\\d{1,2}[/\\-.]\\d{2,4}|\\d{1,2}[-\\s](?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*[-\\s]\\d{2,4})\\b",
    RegexOption.IGNORE_CASE
  )

  private val OTP_DIGITS_SCRUB = Regex("\\b\\d{4,8}\\b")
  private val LONG_DIGIT_MASK = Regex("(?<!\\d)\\d{9,18}(?!\\d)")

  fun normalizeSpaces(text: String): String =
    text.replace('\n', ' ').replace('\r', ' ').replace(Regex("\\s+"), " ").trim()

  fun isOtpMessage(body: String): Boolean {
    val lower = body.lowercase()
    val hasOtpKeyword = OTP_KEYWORDS.any { lower.contains(it) }
    if (!hasOtpKeyword) return false
    // Even if a bank mentions "OTP" in a security disclaimer, only classify as OTP when no strong txn debit/credit happened
    val hasDebitCreditEvent = Regex("\\b(?:dr\\.?|debited|cr\\.?|credited|withdrawn|spent|refunded)\\s*(?:with|by|for|of)?\\s*(?:inr|rs\\.?|₹)", RegexOption.IGNORE_CASE).containsMatchIn(body)
    return !hasDebitCreditEvent
  }

  fun isPromotionalMessage(body: String): Boolean {
    val lower = body.lowercase()
    val hasPromo = PROMO_KEYWORDS.any { lower.contains(it) }
    if (!hasPromo) return false
    val hasRealTxn = Regex("\\b(?:acct|a/c|account)\\b.*\\b(?:dr\\.?|debited|cr\\.?|credited|withdrawn)\\b", RegexOption.IGNORE_CASE).containsMatchIn(body)
    return !hasRealTxn
  }

  fun hasTransactionSignal(body: String): Boolean {
    val lower = body.lowercase()
    return TX_STRONG_SIGNALS.any { lower.contains(it) }
  }

  fun extractBalancePaise(body: String): Long? {
    val match = BALANCE_REGEX.find(body) ?: return null
    return MoneyUtils.parseNonNegativeRupeesToPaise(match.groupValues[1])
  }

  /** Extracts primary transaction amount while explicitly skipping balance amounts. */
  fun extractTransactionAmountPaise(body: String): Long? {
    val balMatchRange = BALANCE_REGEX.find(body)?.range
    val matches = CURRENCY_AMOUNT_REGEX.findAll(body)
    for (match in matches) {
      if (balMatchRange != null && match.range.first >= balMatchRange.first && match.range.last <= balMatchRange.last) {
        continue
      }
      val parsed = MoneyUtils.parseRupeesToPaise(match.groupValues[1])
      if (parsed != null && parsed > 0L) return parsed
    }
    return null
  }

  fun extractAccountSuffix(body: String): String? {
    val match = ACCOUNT_SUFFIX_REGEX.find(body) ?: return null
    return match.groupValues[1].takeLast(4)
  }

  fun extractReference(body: String): String? {
    val match = UPI_REF_REGEX.find(body) ?: return null
    val candidate = match.groupValues[1].trim()
    return candidate.takeIf { it.length >= 6 && it.any { ch -> ch.isDigit() } }
  }

  fun extractDateString(body: String): String? = DATE_REGEX.find(body)?.groupValues?.getOrNull(1)

  /**
   * Produces a safe redacted preview for the Unrecognized Bank Alerts Review Queue.
   * Never preserves OTP digits, full account numbers, or raw personal data.
   */
  fun buildRedactedPreview(body: String): String {
    val collapsed = normalizeSpaces(body)
    if (isOtpMessage(collapsed)) return "[OTP message omitted]"
    val maskedAccounts = LONG_DIGIT_MASK.replace(collapsed) { m ->
      val digits = m.value
      "XXXX" + digits.takeLast(4)
    }
    // Mask 4-6 digit codes that appear right after code/pin/otp words
    val scrubbed = maskedAccounts.replace(
      Regex("(code|pin|otp|passcode)\\s*[:\\-]?\\s*\\d{4,8}", RegexOption.IGNORE_CASE),
      "$1 [REDACTED]"
    )
    return if (scrubbed.length <= 160) scrubbed else scrubbed.take(157) + "..."
  }

  fun redactErrorMessage(raw: String): String {
    val sanitized = OTP_DIGITS_SCRUB.replace(raw, "####")
    return if (sanitized.length <= 140) sanitized else sanitized.take(137) + "..."
  }

  fun inferCategoryName(description: String, isRefund: Boolean, isCredit: Boolean): String {
    if (isRefund) return "Refund"
    val d = description.lowercase()
    return when {
      d.containsAny("swiggy", "zomato", "restaurant", "cafe", "hotel", "bakery", "food", "tea", "coffee", "tiffin", "mess", "canteen", "dominos", "kfc", "biryani") -> "Food"
      d.containsAny("uber", "ola", "rapido", "metro", "irctc", "train", "bus", "petrol", "diesel", "fuel", "hpcl", "bpcl", "iocl", "fastag", "redbus", "auto", "cab", "rail") -> "Transport"
      d.containsAny("amazon", "flipkart", "myntra", "ajio", "meesho", "dmart", "reliance", "mart", "store", "shop", "supermarket", "mall", "bazaar", "bigbasket", "blinkit", "zepto") -> "Shopping"
      d.containsAny("college", "school", "university", "tuition", "exam", "course", "udemy", "coursera", "book", "stationery", "fees", "education", "library") -> "Education"
      d.containsAny("hospital", "clinic", "pharmacy", "medical", "apollo", "medplus", "doctor", "lab", "health", "medicine", "1mg") -> "Health"
      d.containsAny("recharge", "airtel", "jio", "vi ", "bsnl", "electricity", "eb bill", "tneb", "bescom", "water", "gas", "broadband", "wifi", "rent", "insurance", "emi", "mutual fund", "sip", "bill") -> "Bills"
      d.containsAny("netflix", "spotify", "hotstar", "prime", "youtube", "movie", "cinema", "bookmyshow", "pvr", "inox", "game", "play store", "steam") -> "Entertainment"
      isCredit && d.containsAny("salary", "payroll", "stipend", "bonus", "wages") -> "Salary"
      isCredit -> "Transfer"
      else -> "Uncategorized"
    }
  }

  private fun String.containsAny(vararg tokens: String): Boolean = tokens.any { this.contains(it) }
}
