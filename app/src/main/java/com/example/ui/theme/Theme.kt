package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RupeeTrackLightColorScheme = lightColorScheme(
  primary = IndigoPrimary,
  onPrimary = Color.White,
  primaryContainer = IndigoSoftTint,
  onPrimaryContainer = IndigoPrimaryDark,
  secondary = IndianBankBlue,
  onSecondary = Color.White,
  secondaryContainer = IndianBankSoft,
  onSecondaryContainer = IndianBankBlue,
  tertiary = IncomeGreen,
  onTertiary = Color.White,
  tertiaryContainer = IncomeGreenBg,
  onTertiaryContainer = IncomeGreen,
  background = AppBackground,
  onBackground = InkPrimary,
  surface = CardSurface,
  onSurface = InkPrimary,
  surfaceVariant = SurfaceSubtle,
  onSurfaceVariant = InkSecondary,
  outline = CardBorder,
  outlineVariant = DividerLight,
  error = ExpenseRed,
  onError = Color.White,
  errorContainer = ExpenseRedBg,
  onErrorContainer = ExpenseRed
)

val RupeeTrackShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RupeeTrackTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = RupeeTrackLightColorScheme,
    typography = Typography,
    shapes = RupeeTrackShapes,
    content = content
  )
}
