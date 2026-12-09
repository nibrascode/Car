package com.nibrascode.araba.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.core.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
  primary = ElectricBlue,
  onPrimary = Color.White,
  primaryContainer = ElectricBlueContainer,
  onPrimaryContainer = ElectricBlueBright,
  secondary = SteelCyan,
  onSecondary = Color(0xFF062033),
  secondaryContainer = SteelCyanContainer,
  onSecondaryContainer = Color(0xFFBAE6FD),
  tertiary = StatusHealthy,
  onTertiary = Color(0xFF032219),
  tertiaryContainer = StatusHealthyContainer,
  onTertiaryContainer = Color(0xFF6EE7B7),
  background = GraphiteBackground,
  onBackground = TextPrimaryDark,
  surface = NavySurface,
  onSurface = TextPrimaryDark,
  surfaceVariant = NavySurfaceElevated,
  onSurfaceVariant = TextSecondaryDark,
  surfaceContainerLowest = GraphiteBackground,
  surfaceContainerLow = NavySurface,
  surfaceContainer = NavySurfaceElevated,
  surfaceContainerHigh = NavySurfaceHighest,
  surfaceContainerHighest = Color(0xFF26354E),
  outline = NavyOutline,
  outlineVariant = NavyOutlineSubtle,
  error = StatusOverdue,
  onError = Color.White,
  errorContainer = StatusOverdueContainer,
  onErrorContainer = Color(0xFFFCA5A5),
)

private val LightColorScheme = lightColorScheme(
  primary = ElectricBlueLight,
  onPrimary = Color.White,
  primaryContainer = ElectricBlueLightContainer,
  onPrimaryContainer = Color(0xFF083A8A),
  secondary = SteelCyanLight,
  onSecondary = Color.White,
  secondaryContainer = SteelCyanLightContainer,
  onSecondaryContainer = Color(0xFF0C4A6E),
  tertiary = StatusHealthyLight,
  onTertiary = Color.White,
  tertiaryContainer = StatusHealthyLightContainer,
  onTertiaryContainer = Color(0xFF064E3B),
  background = LightBackground,
  onBackground = TextPrimaryLight,
  surface = LightSurface,
  onSurface = TextPrimaryLight,
  surfaceVariant = LightSurfaceElevated,
  onSurfaceVariant = TextSecondaryLight,
  surfaceContainerLowest = LightSurface,
  surfaceContainerLow = LightBackground,
  surfaceContainer = LightSurfaceElevated,
  surfaceContainerHigh = LightSurfaceHighest,
  surfaceContainerHighest = Color(0xFFD5DDE8),
  outline = LightOutline,
  outlineVariant = Color(0xFFE2E8F0),
  error = StatusOverdueLight,
  onError = Color.White,
  errorContainer = StatusOverdueLightContainer,
  onErrorContainer = Color(0xFF7F1D1D),
)

data class SemanticColors(
  val healthy: Color,
  val onHealthyContainer: Color,
  val healthyContainer: Color,
  val attention: Color,
  val onAttentionContainer: Color,
  val attentionContainer: Color,
  val overdue: Color,
  val onOverdueContainer: Color,
  val overdueContainer: Color,
  val unknown: Color,
  val unknownContainer: Color,
)

private val DarkSemanticColors = SemanticColors(
  healthy = StatusHealthy,
  onHealthyContainer = Color(0xFF6EE7B7),
  healthyContainer = StatusHealthyContainer,
  attention = StatusAttention,
  onAttentionContainer = Color(0xFFFCD34D),
  attentionContainer = StatusAttentionContainer,
  overdue = StatusOverdue,
  onOverdueContainer = Color(0xFFFCA5A5),
  overdueContainer = StatusOverdueContainer,
  unknown = StatusUnknown,
  unknownContainer = StatusUnknownContainer,
)

private val LightSemanticColors = SemanticColors(
  healthy = StatusHealthyLight,
  onHealthyContainer = Color(0xFF065F46),
  healthyContainer = StatusHealthyLightContainer,
  attention = StatusAttentionLight,
  onAttentionContainer = Color(0xFF92400E),
  attentionContainer = StatusAttentionLightContainer,
  overdue = StatusOverdueLight,
  onOverdueContainer = Color(0xFF991B1B),
  overdueContainer = StatusOverdueLightContainer,
  unknown = StatusUnknown,
  unknownContainer = Color(0xFFE2E8F0),
)

val LocalSemanticColors = staticCompositionLocalOf { DarkSemanticColors }

val MaterialTheme.semanticColors: SemanticColors
  @Composable
  @ReadOnlyComposable
  get() = LocalSemanticColors.current

val CarCareShapes = Shapes(
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CarCareTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  language: AppLanguage = AppLanguage.ENGLISH,
  content: @Composable () -> Unit,
) {
  val isDark = when (themeMode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
  }
  val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
  val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors
  val typography = buildCarCareTypography(isArabic = language == AppLanguage.ARABIC)

  CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = CarCareShapes,
      content = content,
    )
  }
}
