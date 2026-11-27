package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Palette contract supporting both Light and Dark monastic modes.
 */
@Immutable
data class HavenColorPalette(
  val canvas: Color,
  val primary: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
  val textOnDark: Color,
  val borderSubtle: Color,
  val borderDefault: Color,
  val borderStrong: Color,
  val surfaceCard: Color,
  val surfaceContainer: Color,
  val surfaceDisabled: Color,
  val buttonDisabled: Color,
  val buttonDisabledText: Color,
  val statusBarText: Color,
  val homeIndicator: Color,
  val snackbarBackground: Color,
  val snackbarText: Color,
  val isDark: Boolean
)

/**
 * Light Haven Monastic Theme Palette:
 * Strictly adheres to pure black-and-white visual weight:
 * #FFFFFF canvas, #171717 near-black actions, #E3E3E3 / #767676 dividers,
 * and #595959 muted labels. Zero red or decorative color.
 */
val HavenLightPalette = HavenColorPalette(
  canvas = Color(0xFFFFFFFF),
  primary = Color(0xFF171717),
  textPrimary = Color(0xFF171717),
  textSecondary = Color(0xFF595959),
  textMuted = Color(0xFF595959),
  textOnDark = Color(0xFFFFFFFF),
  borderSubtle = Color(0xFFE3E3E3),
  borderDefault = Color(0xFF767676),
  borderStrong = Color(0xFF171717),
  surfaceCard = Color(0xFFFFFFFF),
  surfaceContainer = Color(0xFFF5F5F5),
  surfaceDisabled = Color(0xFFF5F5F5),
  buttonDisabled = Color(0xFFEEEEEE),
  buttonDisabledText = Color(0xFF595959),
  statusBarText = Color(0xFF171717),
  homeIndicator = Color(0xFF171717),
  snackbarBackground = Color(0xFF171717),
  snackbarText = Color(0xFFFFFFFF),
  isDark = false
)

/**
 * Dark Haven Monastic Theme Palette:
 * Deep near-black canvas, high-contrast light typography, subtle dark borders.
 */
val HavenDarkPalette = HavenColorPalette(
  canvas = Color(0xFF121212),
  primary = Color(0xFFFFFFFF),
  textPrimary = Color(0xFFF5F5F5),
  textSecondary = Color(0xFFBBBBBB),
  textMuted = Color(0xFFAAAAAA),
  textOnDark = Color(0xFF171717),
  borderSubtle = Color(0xFF303030),
  borderDefault = Color(0xFF767676),
  borderStrong = Color(0xFFFFFFFF),
  surfaceCard = Color(0xFF1C1C1C),
  surfaceContainer = Color(0xFF232323),
  surfaceDisabled = Color(0xFF232323),
  buttonDisabled = Color(0xFF303030),
  buttonDisabledText = Color(0xFFBBBBBB),
  statusBarText = Color(0xFFF5F5F5),
  homeIndicator = Color(0xFFE3E3E3),
  snackbarBackground = Color(0xFF303030),
  snackbarText = Color(0xFFF5F5F5),
  isDark = true
)

val LocalHavenColors = staticCompositionLocalOf { HavenLightPalette }

/**
 * Dynamic access to the active Haven color palette.
 * Recomposes cleanly whenever the user toggles between Light, Dark, and System themes.
 */
object HavenColors {
  val Canvas: Color
    @Composable
    get() = LocalHavenColors.current.canvas

  val Primary: Color
    @Composable
    get() = LocalHavenColors.current.primary

  val TextPrimary: Color
    @Composable
    get() = LocalHavenColors.current.textPrimary

  val TextSecondary: Color
    @Composable
    get() = LocalHavenColors.current.textSecondary

  val TextMuted: Color
    @Composable
    get() = LocalHavenColors.current.textMuted

  val TextOnDark: Color
    @Composable
    get() = LocalHavenColors.current.textOnDark

  val BorderSubtle: Color
    @Composable
    get() = LocalHavenColors.current.borderSubtle

  val BorderDefault: Color
    @Composable
    get() = LocalHavenColors.current.borderDefault

  val BorderStrong: Color
    @Composable
    get() = LocalHavenColors.current.borderStrong

  val SurfaceCard: Color
    @Composable
    get() = LocalHavenColors.current.surfaceCard

  val SurfaceContainer: Color
    @Composable
    get() = LocalHavenColors.current.surfaceContainer

  val SurfaceDisabled: Color
    @Composable
    get() = LocalHavenColors.current.surfaceDisabled

  val ButtonDisabled: Color
    @Composable
    get() = LocalHavenColors.current.buttonDisabled

  val ButtonDisabledText: Color
    @Composable
    get() = LocalHavenColors.current.buttonDisabledText

  val StatusBarText: Color
    @Composable
    get() = LocalHavenColors.current.statusBarText

  val HomeIndicator: Color
    @Composable
    get() = LocalHavenColors.current.homeIndicator

  val SnackbarBackground: Color
    @Composable
    get() = LocalHavenColors.current.snackbarBackground

  val SnackbarText: Color
    @Composable
    get() = LocalHavenColors.current.snackbarText

  val isDark: Boolean
    @Composable
    get() = LocalHavenColors.current.isDark
}
