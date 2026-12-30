package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class RupeeTrackPalette(
  val isDark: Boolean,
  val heroStart: Color,
  val heroMid: Color,
  val heroEnd: Color,
  val heroBloom: Color,
  val heroAccentGlow: Color,
  val primary: Color,
  val primaryDark: Color,
  val primarySoftTint: Color,
  val primaryBorderTint: Color,
  val background: Color,
  val cardSurface: Color,
  val cardBorder: Color,
  val surfaceSubtle: Color,
  val divider: Color,
  val inkPrimary: Color,
  val inkSecondary: Color,
  val inkMuted: Color,
  val incomeGreen: Color,
  val incomeGreenBg: Color,
  val expenseRed: Color,
  val expenseRedBg: Color,
  val warningAmber: Color,
  val warningAmberBg: Color,
  val indianBankBlue: Color,
  val indianBankSoft: Color,
  val canaraBankCyan: Color,
  val canaraBankGold: Color,
  val canaraBankSoft: Color,
  val shadowColor: Color,
  val chartGridLine: Color
)

val LightRupeeTrackPalette = RupeeTrackPalette(
  isDark = false,
  heroStart = Color(0xFF565AE8),
  heroMid = Color(0xFF7075F6),
  heroEnd = Color(0xFF8C90FA),
  heroBloom = Color(0xFFA7AAFF),
  heroAccentGlow = Color(0xFF4C50D9),
  primary = Color(0xFF5F65F1),
  primaryDark = Color(0xFF474BD6),
  primarySoftTint = Color(0xFFEEF0FE),
  primaryBorderTint = Color(0xFFC8CBFC),
  background = Color(0xFFF6F7FB),
  cardSurface = Color(0xFFFFFFFF),
  cardBorder = Color(0xFFE8EBF3),
  surfaceSubtle = Color(0xFFF1F3F9),
  divider = Color(0xFFE6E9F2),
  inkPrimary = Color(0xFF171928),
  inkSecondary = Color(0xFF636A80),
  inkMuted = Color(0xFF8E95AA),
  incomeGreen = Color(0xFF149E63),
  incomeGreenBg = Color(0xFFE5F7EF),
  expenseRed = Color(0xFFDF3E55),
  expenseRedBg = Color(0xFFFDECEF),
  warningAmber = Color(0xFFD97706),
  warningAmberBg = Color(0xFFFEF3C7),
  indianBankBlue = Color(0xFF0B4EA2),
  indianBankSoft = Color(0xFFE8F0FB),
  canaraBankCyan = Color(0xFF0087C6),
  canaraBankGold = Color(0xFFF5B000),
  canaraBankSoft = Color(0xFFE5F6FD),
  shadowColor = Color(0x14171928),
  chartGridLine = Color(0xFFEBEEF6)
)

/** Deep Indigo-Slate dark palette crafted to mirror the brand identity cleanly. */
val DarkRupeeTrackPalette = RupeeTrackPalette(
  isDark = true,
  heroStart = Color(0xFF2F338E),
  heroMid = Color(0xFF4348B8),
  heroEnd = Color(0xFF5A5FD9),
  heroBloom = Color(0xFF7D82FF),
  heroAccentGlow = Color(0xFF212468),
  primary = Color(0xFF7E83FF),
  primaryDark = Color(0xFF5F65F1),
  primarySoftTint = Color(0xFF262D52),
  primaryBorderTint = Color(0xFF49528F),
  background = Color(0xFF0E1324),
  cardSurface = Color(0xFF171E35),
  cardBorder = Color(0xFF283254),
  surfaceSubtle = Color(0xFF202946),
  divider = Color(0xFF252F4F),
  inkPrimary = Color(0xFFF3F5FC),
  inkSecondary = Color(0xFFA9B2CC),
  inkMuted = Color(0xFF7C86A4),
  incomeGreen = Color(0xFF38D391),
  incomeGreenBg = Color(0xFF13362C),
  expenseRed = Color(0xFFFF6B81),
  expenseRedBg = Color(0xFF3E1B29),
  warningAmber = Color(0xFFFFBE4F),
  warningAmberBg = Color(0xFF3D2E14),
  indianBankBlue = Color(0xFF77B0FF),
  indianBankSoft = Color(0xFF172C4F),
  canaraBankCyan = Color(0xFF52C6FF),
  canaraBankGold = Color(0xFFFFCA3A),
  canaraBankSoft = Color(0xFF133348),
  shadowColor = Color(0x52050812),
  chartGridLine = Color(0xFF273152)
)

val LocalRupeeTrackColors = staticCompositionLocalOf { LightRupeeTrackPalette }

// Category accent hues (readable on both light & deep indigo-slate surfaces)
val CatFood = Color(0xFFF47C20)
val CatTransport = Color(0xFF6B71F7)
val CatShopping = Color(0xFF29C25A)
val CatEducation = Color(0xFF9C66F5)
val CatHealth = Color(0xFF14B8A6)
val CatBills = Color(0xFFC85AF0)
val CatFun = Color(0xFFEC69AC)
val CatOther = Color(0xFF838AA0)

fun parseHexColor(hex: String, fallback: Color = CatOther): Color {
  return try {
    Color(android.graphics.Color.parseColor(hex))
  } catch (_: Exception) {
    fallback
  }
}
