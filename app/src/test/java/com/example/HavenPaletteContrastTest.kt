package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.HavenLightPalette
import com.example.ui.theme.HavenDarkPalette
import org.junit.Assert.assertTrue
import org.junit.Test

class HavenPaletteContrastTest {
  private fun assertReadable(foreground: Color, background: Color) {
    val a = foreground.luminance()
    val b = background.luminance()
    val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    assertTrue("Text contrast must reach 4.5:1, got $ratio", ratio >= 4.5f)
  }

  @Test fun `both themes keep text and controls readable`() {
    for (palette in listOf(HavenLightPalette, HavenDarkPalette)) {
      for (surface in listOf(palette.canvas, palette.surfaceCard, palette.surfaceContainer)) {
        for (text in listOf(palette.textPrimary, palette.textSecondary, palette.textMuted)) {
          assertReadable(text, surface)
        }
      }
      assertReadable(palette.textOnDark, palette.primary)
      assertReadable(palette.snackbarText, palette.snackbarBackground)
      assertReadable(palette.buttonDisabledText, palette.buttonDisabled)
    }
  }
}
