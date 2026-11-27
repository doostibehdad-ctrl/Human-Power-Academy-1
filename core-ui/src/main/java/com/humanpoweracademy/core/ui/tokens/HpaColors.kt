package com.humanpoweracademy.core.ui.tokens

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

object HpaPalette {
  // Obsidian Dark Foundation
  val ObsidianBlack = Color(0xFF090B0F)
  val CharcoalDeep = Color(0xFF0E1117)
  val GraphiteBase = Color(0xFF131720)
  val GraphiteElevated = Color(0xFF181D28)
  val GraphiteHigh = Color(0xFF1F2634)
  val GraphiteHighest = Color(0xFF262E3F)

  // Slate Dark Alternative
  val SlateNight = Color(0xFF0D1118)
  val SlateSurface = Color(0xFF151A24)
  val SlateContainer = Color(0xFF1C2230)
  val SlateHigh = Color(0xFF242B3B)

  // Editorial Light Alternative
  val AlabasterPaper = Color(0xFFF5F6F8)
  val PureCard = Color(0xFFFFFFFF)
  val StoneLow = Color(0xFFECEFF4)
  val StoneContainer = Color(0xFFE3E7EF)
  val StoneHigh = Color(0xFFD8DEE9)

  // Restrained Indigo / Blue Accents
  val IndigoLuminous = Color(0xFF6E8BFF)
  val IndigoMuted = Color(0xFF4F6AD9)
  val IndigoDeepContainer = Color(0xFF1B264B)
  val IndigoIceInk = Color(0xFFD6E0FF)
  val IndigoEditorialLight = Color(0xFF344FA8)
  val IndigoLightContainer = Color(0xFFE2E8FA)

  // Cool Platinum & Slate Typography
  val AlabasterInk = Color(0xFFECEFF5)
  val SlateMutedInk = Color(0xFF98A2B3)
  val SlateSubtleInk = Color(0xFF707B8E)
  val GraphiteHairline = Color(0xFF262E3E)
  val GraphiteHairlineSubtle = Color(0xFF1B212E)

  val InkCharcoal = Color(0xFF121620)
  val InkSlateLight = Color(0xFF4F596B)
  val LightHairline = Color(0xFFD5DCE6)
  val LightHairlineSubtle = Color(0xFFE6EAF2)

  // Semantic Muted Status
  val SteelCyan = Color(0xFF7CA8B8)
  val SteelCyanContainer = Color(0xFF172B33)
  val ErrorSoft = Color(0xFFE07A7A)
  val ErrorDarkContainer = Color(0xFF3A1D21)
}

@Immutable
data class HpaSemanticColors(
  val surfaceHairline: Color,
  val surfaceHairlineSubtle: Color,
  val surfaceLayer1: Color,
  val surfaceLayer2: Color,
  val accentMuted: Color,
  val textMuted: Color,
  val navBarBackground: Color,
  val navBarActiveIndicator: Color,
  val isDark: Boolean,
)

val ObsidianHpaSemanticColors =
  HpaSemanticColors(
    surfaceHairline = HpaPalette.GraphiteHairline,
    surfaceHairlineSubtle = HpaPalette.GraphiteHairlineSubtle,
    surfaceLayer1 = HpaPalette.GraphiteBase,
    surfaceLayer2 = HpaPalette.GraphiteElevated,
    accentMuted = HpaPalette.IndigoLuminous,
    textMuted = HpaPalette.SlateMutedInk,
    navBarBackground = HpaPalette.CharcoalDeep,
    navBarActiveIndicator = HpaPalette.IndigoDeepContainer,
    isDark = true,
  )

val GraphiteHpaSemanticColors =
  HpaSemanticColors(
    surfaceHairline = Color(0xFF2D3648),
    surfaceHairlineSubtle = Color(0xFF212836),
    surfaceLayer1 = HpaPalette.SlateSurface,
    surfaceLayer2 = HpaPalette.SlateContainer,
    accentMuted = Color(0xFF7E98FF),
    textMuted = Color(0xFFA0ABBE),
    navBarBackground = HpaPalette.SlateNight,
    navBarActiveIndicator = Color(0xFF202C56),
    isDark = true,
  )

val EditorialLightHpaSemanticColors =
  HpaSemanticColors(
    surfaceHairline = HpaPalette.LightHairline,
    surfaceHairlineSubtle = HpaPalette.LightHairlineSubtle,
    surfaceLayer1 = HpaPalette.PureCard,
    surfaceLayer2 = HpaPalette.StoneLow,
    accentMuted = HpaPalette.IndigoEditorialLight,
    textMuted = HpaPalette.InkSlateLight,
    navBarBackground = HpaPalette.PureCard,
    navBarActiveIndicator = HpaPalette.IndigoLightContainer,
    isDark = false,
  )

val ObsidianDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = HpaPalette.IndigoLuminous,
    onPrimary = Color(0xFF0A1024),
    primaryContainer = HpaPalette.IndigoDeepContainer,
    onPrimaryContainer = HpaPalette.IndigoIceInk,
    secondary = Color(0xFF8B9BB4),
    onSecondary = Color(0xFF101520),
    secondaryContainer = HpaPalette.GraphiteElevated,
    onSecondaryContainer = Color(0xFFD4DCEB),
    tertiary = HpaPalette.SteelCyan,
    onTertiary = Color(0xFF0D1D24),
    tertiaryContainer = HpaPalette.SteelCyanContainer,
    onTertiaryContainer = Color(0xFFCDE5EE),
    background = HpaPalette.ObsidianBlack,
    onBackground = HpaPalette.AlabasterInk,
    surface = HpaPalette.CharcoalDeep,
    onSurface = HpaPalette.AlabasterInk,
    surfaceVariant = HpaPalette.GraphiteHigh,
    onSurfaceVariant = HpaPalette.SlateMutedInk,
    surfaceContainerLowest = HpaPalette.ObsidianBlack,
    surfaceContainerLow = HpaPalette.GraphiteBase,
    surfaceContainer = HpaPalette.GraphiteElevated,
    surfaceContainerHigh = HpaPalette.GraphiteHigh,
    surfaceContainerHighest = HpaPalette.GraphiteHighest,
    outline = HpaPalette.GraphiteHairline,
    outlineVariant = HpaPalette.GraphiteHairlineSubtle,
    error = HpaPalette.ErrorSoft,
    onError = Color(0xFF2C0D10),
    errorContainer = HpaPalette.ErrorDarkContainer,
    onErrorContainer = Color(0xFFF6D4D4),
  )

val GraphiteDarkColorScheme: ColorScheme =
  darkColorScheme(
    primary = Color(0xFF7E98FF),
    onPrimary = Color(0xFF0B132C),
    primaryContainer = Color(0xFF202C56),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFF93A3BC),
    onSecondary = Color(0xFF131926),
    secondaryContainer = HpaPalette.SlateContainer,
    onSecondaryContainer = Color(0xFFD8E0EE),
    tertiary = HpaPalette.SteelCyan,
    onTertiary = Color(0xFF0D1D24),
    tertiaryContainer = HpaPalette.SteelCyanContainer,
    onTertiaryContainer = Color(0xFFCDE5EE),
    background = HpaPalette.SlateNight,
    onBackground = HpaPalette.AlabasterInk,
    surface = HpaPalette.SlateSurface,
    onSurface = HpaPalette.AlabasterInk,
    surfaceVariant = HpaPalette.SlateHigh,
    onSurfaceVariant = Color(0xFFA0ABBE),
    surfaceContainerLowest = HpaPalette.SlateNight,
    surfaceContainerLow = HpaPalette.SlateSurface,
    surfaceContainer = HpaPalette.SlateContainer,
    surfaceContainerHigh = HpaPalette.SlateHigh,
    surfaceContainerHighest = Color(0xFF2B3446),
    outline = Color(0xFF2D3648),
    outlineVariant = Color(0xFF212836),
    error = HpaPalette.ErrorSoft,
    onError = Color(0xFF2C0D10),
    errorContainer = HpaPalette.ErrorDarkContainer,
    onErrorContainer = Color(0xFFF6D4D4),
  )

val EditorialLightColorScheme: ColorScheme =
  lightColorScheme(
    primary = HpaPalette.IndigoEditorialLight,
    onPrimary = Color.White,
    primaryContainer = HpaPalette.IndigoLightContainer,
    onPrimaryContainer = Color(0xFF18296B),
    secondary = HpaPalette.InkSlateLight,
    onSecondary = Color.White,
    secondaryContainer = HpaPalette.StoneLow,
    onSecondaryContainer = HpaPalette.InkCharcoal,
    tertiary = Color(0xFF3E6877),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCEBF0),
    onTertiaryContainer = Color(0xFF17313A),
    background = HpaPalette.AlabasterPaper,
    onBackground = HpaPalette.InkCharcoal,
    surface = HpaPalette.PureCard,
    onSurface = HpaPalette.InkCharcoal,
    surfaceVariant = HpaPalette.StoneContainer,
    onSurfaceVariant = HpaPalette.InkSlateLight,
    surfaceContainerLowest = HpaPalette.PureCard,
    surfaceContainerLow = HpaPalette.StoneLow,
    surfaceContainer = HpaPalette.StoneContainer,
    surfaceContainerHigh = HpaPalette.StoneHigh,
    surfaceContainerHighest = Color(0xFFCFD6E3),
    outline = HpaPalette.LightHairline,
    outlineVariant = HpaPalette.LightHairlineSubtle,
  )

val LocalHpaSemanticColors = staticCompositionLocalOf { ObsidianHpaSemanticColors }
