package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalTonalElevationEnabled
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val HavenLightColorScheme = lightColorScheme(
  scrim = Color.Black,
  primaryFixed = HavenLightPalette.surfaceContainer,
  primaryFixedDim = HavenLightPalette.surfaceContainer,
  onPrimaryFixed = HavenLightPalette.textPrimary,
  onPrimaryFixedVariant = HavenLightPalette.textSecondary,
  secondaryFixed = HavenLightPalette.surfaceContainer,
  secondaryFixedDim = HavenLightPalette.surfaceContainer,
  onSecondaryFixed = HavenLightPalette.textPrimary,
  onSecondaryFixedVariant = HavenLightPalette.textSecondary,
  tertiaryFixed = HavenLightPalette.surfaceContainer,
  tertiaryFixedDim = HavenLightPalette.surfaceContainer,
  onTertiaryFixed = HavenLightPalette.textPrimary,
  onTertiaryFixedVariant = HavenLightPalette.textSecondary,
  primary = HavenLightPalette.primary,
  onPrimary = HavenLightPalette.textOnDark,
  primaryContainer = HavenLightPalette.primary,
  onPrimaryContainer = HavenLightPalette.textOnDark,
  secondary = HavenLightPalette.textSecondary,
  onSecondary = HavenLightPalette.canvas,
  background = HavenLightPalette.canvas,
  onBackground = HavenLightPalette.textPrimary,
  surface = HavenLightPalette.canvas,
  surfaceTint = HavenLightPalette.canvas,
  inversePrimary = HavenLightPalette.textOnDark,
  inverseSurface = HavenLightPalette.primary,
  inverseOnSurface = HavenLightPalette.textOnDark,
  onSurface = HavenLightPalette.textPrimary,
  surfaceVariant = HavenLightPalette.surfaceContainer,
  onSurfaceVariant = HavenLightPalette.textSecondary,
  outline = HavenLightPalette.borderDefault,
  outlineVariant = HavenLightPalette.borderSubtle,
  surfaceContainer = HavenLightPalette.surfaceContainer,
  surfaceContainerHigh = HavenLightPalette.surfaceContainer,
  surfaceContainerHighest = HavenLightPalette.surfaceContainer,
  surfaceContainerLow = HavenLightPalette.surfaceCard,
  surfaceContainerLowest = HavenLightPalette.canvas,
  surfaceBright = HavenLightPalette.surfaceCard,
  surfaceDim = HavenLightPalette.canvas,
  secondaryContainer = HavenLightPalette.surfaceContainer,
  onSecondaryContainer = HavenLightPalette.textPrimary,
  tertiary = HavenLightPalette.primary,
  onTertiary = HavenLightPalette.textOnDark,
  tertiaryContainer = HavenLightPalette.surfaceContainer,
  onTertiaryContainer = HavenLightPalette.textPrimary,
  errorContainer = HavenLightPalette.surfaceContainer,
  onErrorContainer = HavenLightPalette.textPrimary,
  error = HavenLightPalette.primary, // Strict monastic design: no decorative red
  onError = HavenLightPalette.textOnDark
)

val HavenDarkColorScheme = darkColorScheme(
  scrim = Color.Black,
  primaryFixed = HavenDarkPalette.surfaceContainer,
  primaryFixedDim = HavenDarkPalette.surfaceContainer,
  onPrimaryFixed = HavenDarkPalette.textPrimary,
  onPrimaryFixedVariant = HavenDarkPalette.textSecondary,
  secondaryFixed = HavenDarkPalette.surfaceContainer,
  secondaryFixedDim = HavenDarkPalette.surfaceContainer,
  onSecondaryFixed = HavenDarkPalette.textPrimary,
  onSecondaryFixedVariant = HavenDarkPalette.textSecondary,
  tertiaryFixed = HavenDarkPalette.surfaceContainer,
  tertiaryFixedDim = HavenDarkPalette.surfaceContainer,
  onTertiaryFixed = HavenDarkPalette.textPrimary,
  onTertiaryFixedVariant = HavenDarkPalette.textSecondary,
  primary = HavenDarkPalette.primary,
  onPrimary = HavenDarkPalette.textOnDark,
  primaryContainer = HavenDarkPalette.primary,
  onPrimaryContainer = HavenDarkPalette.textOnDark,
  secondary = HavenDarkPalette.textSecondary,
  onSecondary = HavenDarkPalette.canvas,
  background = HavenDarkPalette.canvas,
  onBackground = HavenDarkPalette.textPrimary,
  surface = HavenDarkPalette.canvas,
  surfaceTint = HavenDarkPalette.canvas,
  inversePrimary = HavenDarkPalette.textOnDark,
  inverseSurface = HavenDarkPalette.primary,
  inverseOnSurface = HavenDarkPalette.textOnDark,
  onSurface = HavenDarkPalette.textPrimary,
  surfaceVariant = HavenDarkPalette.surfaceContainer,
  onSurfaceVariant = HavenDarkPalette.textSecondary,
  outline = HavenDarkPalette.borderDefault,
  outlineVariant = HavenDarkPalette.borderSubtle,
  surfaceContainer = HavenDarkPalette.surfaceContainer,
  surfaceContainerHigh = HavenDarkPalette.surfaceContainer,
  surfaceContainerHighest = HavenDarkPalette.surfaceContainer,
  surfaceContainerLow = HavenDarkPalette.surfaceCard,
  surfaceContainerLowest = HavenDarkPalette.canvas,
  surfaceBright = HavenDarkPalette.surfaceCard,
  surfaceDim = HavenDarkPalette.canvas,
  secondaryContainer = HavenDarkPalette.surfaceContainer,
  onSecondaryContainer = HavenDarkPalette.textPrimary,
  tertiary = HavenDarkPalette.primary,
  onTertiary = HavenDarkPalette.textOnDark,
  tertiaryContainer = HavenDarkPalette.surfaceContainer,
  onTertiaryContainer = HavenDarkPalette.textPrimary,
  errorContainer = HavenDarkPalette.surfaceContainer,
  onErrorContainer = HavenDarkPalette.textPrimary,
  error = HavenDarkPalette.primary,
  onError = HavenDarkPalette.textOnDark
)

@Composable
fun HavenTheme(
  themeMode: ThemeMode = ThemeManager.themeMode,
  content: @Composable () -> Unit
) {
  val systemDark = isSystemInDarkTheme()
  val darkTheme = when (themeMode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
  }

  val palette = if (darkTheme) HavenDarkPalette else HavenLightPalette
  val colorScheme = if (darkTheme) HavenDarkColorScheme else HavenLightColorScheme

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !darkTheme
        insetsController.isAppearanceLightNavigationBars = !darkTheme
      }
    }
  }

  CompositionLocalProvider(
    LocalHavenColors provides palette,
    LocalTonalElevationEnabled provides false,
    LocalContentColor provides palette.textPrimary
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = HavenTypography,
      content = content
    )
  }
}

@Composable
fun MyApplicationTheme(
  content: @Composable () -> Unit
) {
  HavenTheme(content = content)
}
