package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.model.ThemeMode

private val RupeeTrackLightColorScheme = lightColorScheme(
  primary = LightRupeeTrackPalette.primary,
  onPrimary = Color.White,
  primaryContainer = LightRupeeTrackPalette.primarySoftTint,
  onPrimaryContainer = LightRupeeTrackPalette.primaryDark,
  secondary = LightRupeeTrackPalette.indianBankBlue,
  onSecondary = Color.White,
  secondaryContainer = LightRupeeTrackPalette.indianBankSoft,
  onSecondaryContainer = LightRupeeTrackPalette.indianBankBlue,
  tertiary = LightRupeeTrackPalette.incomeGreen,
  onTertiary = Color.White,
  tertiaryContainer = LightRupeeTrackPalette.incomeGreenBg,
  onTertiaryContainer = LightRupeeTrackPalette.incomeGreen,
  background = LightRupeeTrackPalette.background,
  onBackground = LightRupeeTrackPalette.inkPrimary,
  surface = LightRupeeTrackPalette.cardSurface,
  onSurface = LightRupeeTrackPalette.inkPrimary,
  surfaceVariant = LightRupeeTrackPalette.surfaceSubtle,
  onSurfaceVariant = LightRupeeTrackPalette.inkSecondary,
  outline = LightRupeeTrackPalette.cardBorder,
  outlineVariant = LightRupeeTrackPalette.divider,
  error = LightRupeeTrackPalette.expenseRed,
  onError = Color.White,
  errorContainer = LightRupeeTrackPalette.expenseRedBg,
  onErrorContainer = LightRupeeTrackPalette.expenseRed
)

private val RupeeTrackDarkColorScheme = darkColorScheme(
  primary = DarkRupeeTrackPalette.primary,
  onPrimary = Color(0xFF0E1128),
  primaryContainer = DarkRupeeTrackPalette.primarySoftTint,
  onPrimaryContainer = Color(0xFFDCE0FF),
  secondary = DarkRupeeTrackPalette.indianBankBlue,
  onSecondary = Color(0xFF081A33),
  secondaryContainer = DarkRupeeTrackPalette.indianBankSoft,
  onSecondaryContainer = DarkRupeeTrackPalette.indianBankBlue,
  tertiary = DarkRupeeTrackPalette.incomeGreen,
  onTertiary = Color(0xFF062118),
  tertiaryContainer = DarkRupeeTrackPalette.incomeGreenBg,
  onTertiaryContainer = DarkRupeeTrackPalette.incomeGreen,
  background = DarkRupeeTrackPalette.background,
  onBackground = DarkRupeeTrackPalette.inkPrimary,
  surface = DarkRupeeTrackPalette.cardSurface,
  onSurface = DarkRupeeTrackPalette.inkPrimary,
  surfaceVariant = DarkRupeeTrackPalette.surfaceSubtle,
  onSurfaceVariant = DarkRupeeTrackPalette.inkSecondary,
  outline = DarkRupeeTrackPalette.cardBorder,
  outlineVariant = DarkRupeeTrackPalette.divider,
  error = DarkRupeeTrackPalette.expenseRed,
  onError = Color(0xFF2D0A14),
  errorContainer = DarkRupeeTrackPalette.expenseRedBg,
  onErrorContainer = DarkRupeeTrackPalette.expenseRed
)

val RupeeTrackShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp)
)

val AppColors: RupeeTrackPalette
  @Composable
  @ReadOnlyComposable
  get() = LocalRupeeTrackColors.current

@Composable
fun RupeeTrackTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  content: @Composable () -> Unit
) {
  val isDark = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }
  val palette = if (isDark) DarkRupeeTrackPalette else LightRupeeTrackPalette
  val colorScheme = if (isDark) RupeeTrackDarkColorScheme else RupeeTrackLightColorScheme

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !isDark
      controller.isAppearanceLightNavigationBars = !isDark
    }
  }

  CompositionLocalProvider(LocalRupeeTrackColors provides palette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = RupeeTrackShapes,
      content = content
    )
  }
}
