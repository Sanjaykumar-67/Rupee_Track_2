package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Indigo fintech design tokens matched to the approved reference (image_80095c53.png)
val IndigoHeroStart = Color(0xFF565AE8)
val IndigoHeroMid = Color(0xFF7075F6)
val IndigoHeroEnd = Color(0xFF8C90FA)
val IndigoHeroBloom = Color(0xFFA7AAFF)

val IndigoPrimary = Color(0xFF5F65F1)
val IndigoPrimaryDark = Color(0xFF474BD6)
val IndigoSoftTint = Color(0xFFEEF0FE)
val IndigoBorderTint = Color(0xFFC8CBFC)

val AppBackground = Color(0xFFF6F7FB)
val CardSurface = Color(0xFFFFFFFF)
val CardBorder = Color(0xFFECEEF5)
val SurfaceSubtle = Color(0xFFF1F2F8)
val DividerLight = Color(0xFFE7E9F2)

val InkPrimary = Color(0xFF171928)
val InkSecondary = Color(0xFF6E7387)
val InkMuted = Color(0xFF9BA1B2)

val IncomeGreen = Color(0xFF18A96B)
val IncomeGreenBg = Color(0xFFE6F7EF)

val ExpenseRed = Color(0xFFE5485D)
val ExpenseRedBg = Color(0xFFFDECEF)

val WarningAmber = Color(0xFFD97706)
val WarningAmberBg = Color(0xFFFEF3C7)

// Bank identity accents (consistent order: 1. Indian Bank, 2. Canara Bank)
val IndianBankBlue = Color(0xFF0B4EA2)
val IndianBankSoft = Color(0xFFE8F0FB)

val CanaraBankCyan = Color(0xFF0095DA)
val CanaraBankGold = Color(0xFFFFB800)
val CanaraBankSoft = Color(0xFFE5F6FD)

// Category bar colors matching reference
val CatFood = Color(0xFFF47C20)
val CatTransport = Color(0xFF5F65F1)
val CatShopping = Color(0xFF24B44A)
val CatEducation = Color(0xFF8E55E8)
val CatHealth = Color(0xFF0EA5A4)
val CatBills = Color(0xFFB94BE3)
val CatFun = Color(0xFFE15BA2)
val CatOther = Color(0xFF7A8095)

fun parseHexColor(hex: String, fallback: Color = CatOther): Color {
  return try {
    Color(android.graphics.Color.parseColor(hex))
  } catch (_: Exception) {
    fallback
  }
}
