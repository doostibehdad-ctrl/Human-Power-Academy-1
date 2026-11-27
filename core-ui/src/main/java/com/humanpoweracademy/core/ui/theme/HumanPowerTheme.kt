package com.humanpoweracademy.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.humanpoweracademy.core.model.AppLanguage
import com.humanpoweracademy.core.model.AppThemeMode
import com.humanpoweracademy.core.ui.tokens.EditorialLightColorScheme
import com.humanpoweracademy.core.ui.tokens.EditorialLightHpaSemanticColors
import com.humanpoweracademy.core.ui.tokens.GraphiteDarkColorScheme
import com.humanpoweracademy.core.ui.tokens.GraphiteHpaSemanticColors
import com.humanpoweracademy.core.ui.tokens.HpaBorders
import com.humanpoweracademy.core.ui.tokens.HpaButtonTokens
import com.humanpoweracademy.core.ui.tokens.HpaCardTokens
import com.humanpoweracademy.core.ui.tokens.HpaEditorialTextTokens
import com.humanpoweracademy.core.ui.tokens.HpaElevation
import com.humanpoweracademy.core.ui.tokens.HpaMaterialShapes
import com.humanpoweracademy.core.ui.tokens.HpaMaterialTypography
import com.humanpoweracademy.core.ui.tokens.HpaNavigationTokens
import com.humanpoweracademy.core.ui.tokens.HpaSemanticColors
import com.humanpoweracademy.core.ui.tokens.HpaSpacing
import com.humanpoweracademy.core.ui.tokens.LocalHpaBorders
import com.humanpoweracademy.core.ui.tokens.LocalHpaButtonTokens
import com.humanpoweracademy.core.ui.tokens.LocalHpaCardTokens
import com.humanpoweracademy.core.ui.tokens.LocalHpaEditorialText
import com.humanpoweracademy.core.ui.tokens.LocalHpaElevation
import com.humanpoweracademy.core.ui.tokens.LocalHpaNavigationTokens
import com.humanpoweracademy.core.ui.tokens.LocalHpaSemanticColors
import com.humanpoweracademy.core.ui.tokens.LocalHpaSpacing
import com.humanpoweracademy.core.ui.tokens.ObsidianDarkColorScheme
import com.humanpoweracademy.core.ui.tokens.ObsidianHpaSemanticColors

object HpaTheme {
  val semanticColors: HpaSemanticColors
    @Composable @ReadOnlyComposable get() = LocalHpaSemanticColors.current

  val spacing: HpaSpacing
    @Composable @ReadOnlyComposable get() = LocalHpaSpacing.current

  val borders: HpaBorders
    @Composable @ReadOnlyComposable get() = LocalHpaBorders.current

  val elevation: HpaElevation
    @Composable @ReadOnlyComposable get() = LocalHpaElevation.current

  val buttons: HpaButtonTokens
    @Composable @ReadOnlyComposable get() = LocalHpaButtonTokens.current

  val cards: HpaCardTokens
    @Composable @ReadOnlyComposable get() = LocalHpaCardTokens.current

  val navigation: HpaNavigationTokens
    @Composable @ReadOnlyComposable get() = LocalHpaNavigationTokens.current

  val editorialText: HpaEditorialTextTokens
    @Composable @ReadOnlyComposable get() = LocalHpaEditorialText.current
}

@Composable
fun HumanPowerTheme(
  themeMode: AppThemeMode = AppThemeMode.DARK_OBSIDIAN,
  language: AppLanguage = AppLanguage.PERSIAN,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when (themeMode) {
      AppThemeMode.DARK_OBSIDIAN -> ObsidianDarkColorScheme
      AppThemeMode.DARK_GRAPHITE -> GraphiteDarkColorScheme
      AppThemeMode.LIGHT_EDITORIAL -> EditorialLightColorScheme
    }

  val semanticColors =
    when (themeMode) {
      AppThemeMode.DARK_OBSIDIAN -> ObsidianHpaSemanticColors
      AppThemeMode.DARK_GRAPHITE -> GraphiteHpaSemanticColors
      AppThemeMode.LIGHT_EDITORIAL -> EditorialLightHpaSemanticColors
    }

  val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

  CompositionLocalProvider(
    LocalLayoutDirection provides layoutDirection,
    LocalHpaSemanticColors provides semanticColors,
    LocalHpaSpacing provides HpaSpacing(),
    LocalHpaBorders provides HpaBorders(),
    LocalHpaElevation provides HpaElevation(),
    LocalHpaButtonTokens provides HpaButtonTokens(),
    LocalHpaCardTokens provides HpaCardTokens(),
    LocalHpaNavigationTokens provides HpaNavigationTokens(),
    LocalHpaEditorialText provides HpaEditorialTextTokens(),
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = HpaMaterialTypography,
      shapes = HpaMaterialShapes,
      content = content,
    )
  }
}
