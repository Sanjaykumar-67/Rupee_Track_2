package com.example.data.parser

import com.example.domain.model.BankType

data class BankSenderRule(
  val id: String,
  val token: String,
  val category: SenderCategory,
  val bankType: BankType?
)

/**
 * Classifies SMS sender headers strictly as a routing/bank clue, NEVER as cryptographic proof.
 * Body content must still be independently validated by bank parsers.
 */
class BankSenderClassifier(
  private val rules: List<BankSenderRule> = DEFAULT_RULES
) {
  companion object {
    val DEFAULT_RULES: List<BankSenderRule> = listOf(
      BankSenderRule("rule_indbnk", "INDBNK", SenderCategory.INDIAN_BANK, BankType.INDIAN_BANK),
      BankSenderRule("rule_canbnk", "CANBNK", SenderCategory.CANARA_BANK, BankType.CANARA_BANK),
      BankSenderRule("rule_canrwd", "CANRWD", SenderCategory.CANARA_REWARD_ONLY, BankType.CANARA_BANK)
    )

    // Matches Indian DLT alphanumeric headers like XX-CANBNK-S, JM-INDBNK-T, AX-CANBNK, CANBNK
    private val DLT_HEADER_REGEX = Regex("^(?:[A-Z0-9]{2}-)?([A-Z0-9]{4,9})(?:-[A-Z0-9]{1,2})?$")
    private val PERSONAL_PHONE_REGEX = Regex("^(?:\\+?91[-\\s]?)?[6-9]\\d{9}$")
    private val DIGITS_ONLY_REGEX = Regex("^\\+?\\d{7,15}$")
  }

  fun normalize(rawSender: String): String =
    rawSender.trim().uppercase().replace(Regex("\\s+"), "")

  fun classify(rawSender: String): SenderClassification {
    val normalized = normalize(rawSender)
    if (normalized.isEmpty()) {
      return SenderClassification(normalized, SenderCategory.UNSUPPORTED, null, "empty_sender")
    }

    // Reject personal mobile numbers and numeric shortcodes immediately
    if (PERSONAL_PHONE_REGEX.matches(normalized) || DIGITS_ONLY_REGEX.matches(normalized)) {
      return SenderClassification(normalized, SenderCategory.UNSUPPORTED, null, "rejected_numeric_sender")
    }

    val headerMatch = DLT_HEADER_REGEX.matchEntire(normalized)
    val coreToken = headerMatch?.groupValues?.getOrNull(1) ?: return SenderClassification(
      normalized, SenderCategory.UNSUPPORTED, null, "malformed_sender_format"
    )

    val matchedRule = rules.firstOrNull { rule -> coreToken == rule.token }
    return if (matchedRule != null) {
      SenderClassification(
        normalizedSender = normalized,
        category = matchedRule.category,
        bankType = matchedRule.bankType,
        matchedRule = matchedRule.id
      )
    } else {
      SenderClassification(normalized, SenderCategory.UNSUPPORTED, null, "no_matching_rule")
    }
  }
}
