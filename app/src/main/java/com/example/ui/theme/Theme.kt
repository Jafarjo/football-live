package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StadiumDarkColorScheme = darkColorScheme(
  primary = PitchLime,
  onPrimary = PitchLimeDark,
  primaryContainer = PitchLimeContainer,
  onPrimaryContainer = PitchLime,
  secondary = SkyFloodlight,
  onSecondary = Color(0xFF001E30),
  secondaryContainer = SkyFloodlightContainer,
  onSecondaryContainer = SkyFloodlight,
  tertiary = TrophyGold,
  onTertiary = Color(0xFF261D00),
  background = PitchNightBg,
  onBackground = TextPrimary,
  surface = StadiumSurface,
  onSurface = TextPrimary,
  surfaceVariant = StadiumSurfaceHigh,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLow = StadiumSurface,
  surfaceContainer = StadiumSurfaceHigh,
  surfaceContainerHigh = StadiumSurfaceHighest,
  outline = StadiumOutline,
  error = LiveCoral,
  onError = Color.White,
  errorContainer = LiveCoralContainer,
  onErrorContainer = LiveCoral,
)

private val PitchLightColorScheme = lightColorScheme(
  primary = LightPrimary,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFD5F5E3),
  onPrimaryContainer = Color(0xFF063A20),
  secondary = LightSecondary,
  onSecondary = Color.White,
  background = LightBg,
  onBackground = Color(0xFF0F172A),
  surface = LightSurface,
  onSurface = Color(0xFF0F172A),
  surfaceVariant = Color(0xFFE4ECE8),
  onSurfaceVariant = Color(0xFF475569),
  outline = Color(0xFFCBD5E1),
  error = LiveCoral,
  onError = Color.White,
)

val AppShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FootballLiveTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) StadiumDarkColorScheme else PitchLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = AppShapes,
    content = content,
  )
}
