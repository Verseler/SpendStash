package com.verseler.spendstash.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
  primary = Actual,
  onPrimary = Paper,
  primaryContainer = ActualSoft,
  onPrimaryContainer = ActualOnSoft,
  secondary = InkQuiet,
  onSecondary = Paper,
  background = Paper,
  onBackground = Ink,
  surface = Paper,
  onSurface = Ink,
  surfaceVariant = PaperBand,
  onSurfaceVariant = InkQuiet,
  outline = InkQuiet,
  outlineVariant = Hairline,
  error = Over,
  onError = Paper,
  surfaceContainerLowest = Paper,
  surfaceContainerLow = PaperLow,
  surfaceContainer = PaperBand,
  surfaceContainerHigh = PaperBand,
)

private val DarkColors = darkColorScheme(
  primary = ActualDark,
  onPrimary = ActualOnSoft,
  primaryContainer = ActualSoftDark,
  onPrimaryContainer = ActualSoft,
  secondary = InkQuietDark,
  onSecondary = PaperDark,
  background = PaperDark,
  onBackground = InkDark,
  surface = PaperDark,
  onSurface = InkDark,
  surfaceVariant = HairlineDark,
  onSurfaceVariant = InkQuietDark,
  outline = InkQuietDark,
  outlineVariant = HairlineDark,
  error = OverDark,
  onError = ActualOnSoft,
  surfaceContainerLowest = PaperDark,
  surfaceContainerLow = PaperLowDark,
  surfaceContainer = PaperBandDark,
  surfaceContainerHigh = PaperBandDark,
)

@Composable
fun SpendStashTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) DarkColors else LightColors,
    typography = Typography,
    shapes = AppShapes,
    content = content,
  )
}
