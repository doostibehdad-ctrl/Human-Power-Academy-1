package com.humanpoweracademy.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.humanpoweracademy.core.learning.ReadingThemePreference
import com.humanpoweracademy.core.ui.tokens.EditorialLightColorScheme
import com.humanpoweracademy.core.ui.tokens.GraphiteDarkColorScheme
import com.humanpoweracademy.core.ui.tokens.HpaPalette
import com.humanpoweracademy.core.ui.tokens.ObsidianDarkColorScheme

@Immutable
data class ReadingSurfaceColors(
  val background: Color,
  val surfaceCard: Color,
  val surfaceElevated: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val accent: Color,
  val accentContainer: Color,
  val border: Color,
)

@Composable
fun resolveReadingSurfaceColors(themePref: ReadingThemePreference): ReadingSurfaceColors {
  return when (themePref) {
    ReadingThemePreference.FOLLOW_APP ->
      ReadingSurfaceColors(
        background = MaterialTheme.colorScheme.background,
        surfaceCard = MaterialTheme.colorScheme.surfaceContainerLow,
        surfaceElevated = MaterialTheme.colorScheme.surfaceContainer,
        textPrimary = MaterialTheme.colorScheme.onBackground,
        textSecondary = MaterialTheme.colorScheme.onSurfaceVariant,
        accent = MaterialTheme.colorScheme.primary,
        accentContainer = MaterialTheme.colorScheme.primaryContainer,
        border = HpaTheme.semanticColors.surfaceHairline,
      )
    ReadingThemePreference.DARK_OBSIDIAN ->
      ReadingSurfaceColors(
        background = ObsidianDarkColorScheme.background,
        surfaceCard = ObsidianDarkColorScheme.surfaceContainerLow,
        surfaceElevated = ObsidianDarkColorScheme.surfaceContainer,
        textPrimary = ObsidianDarkColorScheme.onBackground,
        textSecondary = ObsidianDarkColorScheme.onSurfaceVariant,
        accent = ObsidianDarkColorScheme.primary,
        accentContainer = ObsidianDarkColorScheme.primaryContainer,
        border = HpaPalette.GraphiteHairline,
      )
    ReadingThemePreference.DARK_GRAPHITE ->
      ReadingSurfaceColors(
        background = GraphiteDarkColorScheme.background,
        surfaceCard = GraphiteDarkColorScheme.surfaceContainerLow,
        surfaceElevated = GraphiteDarkColorScheme.surfaceContainer,
        textPrimary = GraphiteDarkColorScheme.onBackground,
        textSecondary = GraphiteDarkColorScheme.onSurfaceVariant,
        accent = GraphiteDarkColorScheme.primary,
        accentContainer = GraphiteDarkColorScheme.primaryContainer,
        border = Color(0xFF2D3648),
      )
    ReadingThemePreference.SEPIA_PAPER ->
      ReadingSurfaceColors(
        background = Color(0xFFF3ECDD),
        surfaceCard = Color(0xFFFAF5EA),
        surfaceElevated = Color(0xFFEBE2CF),
        textPrimary = Color(0xFF2C2318),
        textSecondary = Color(0xFF5D4F3D),
        accent = Color(0xFF7B5020),
        accentContainer = Color(0xFFE6D5BD),
        border = Color(0xFFD9CBB3),
      )
    ReadingThemePreference.LIGHT_EDITORIAL ->
      ReadingSurfaceColors(
        background = EditorialLightColorScheme.background,
        surfaceCard = EditorialLightColorScheme.surface,
        surfaceElevated = EditorialLightColorScheme.surfaceContainerLow,
        textPrimary = EditorialLightColorScheme.onBackground,
        textSecondary = EditorialLightColorScheme.onSurfaceVariant,
        accent = EditorialLightColorScheme.primary,
        accentContainer = EditorialLightColorScheme.primaryContainer,
        border = HpaPalette.LightHairline,
      )
  }
}
