package com.humanpoweracademy.core.ui.tokens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class HpaSpacing(
  val xxs: Dp = 4.dp,
  val xs: Dp = 8.dp,
  val sm: Dp = 12.dp,
  val md: Dp = 16.dp,
  val lg: Dp = 24.dp,
  val xl: Dp = 32.dp,
  val xxl: Dp = 48.dp,
  val screenHorizontal: Dp = 20.dp,
  val screenVertical: Dp = 16.dp,
  val sectionGap: Dp = 20.dp,
  val cardPadding: Dp = 18.dp,
)

val HpaMaterialShapes =
  Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Immutable
data class HpaBorders(
  val hairline: Dp = 1.dp,
  val accentStroke: Dp = 1.5.dp,
)

@Immutable
data class HpaElevation(
  val flat: Dp = 0.dp,
  val subtle: Dp = 1.dp,
  val card: Dp = 2.dp,
  val navigation: Dp = 4.dp,
)

@Immutable
data class HpaButtonTokens(
  val minHeight: Dp = 48.dp,
  val cornerRadius: Dp = 12.dp,
  val horizontalPadding: Dp = 20.dp,
  val verticalPadding: Dp = 12.dp,
  val iconSpacing: Dp = 8.dp,
)

@Immutable
data class HpaCardTokens(
  val cornerRadius: Dp = 16.dp,
  val innerPadding: Dp = 18.dp,
  val compactPadding: Dp = 14.dp,
  val borderWidth: Dp = 1.dp,
)

@Immutable
data class HpaNavigationTokens(
  val bottomBarHeight: Dp = 72.dp,
  val topBarHeight: Dp = 64.dp,
  val iconSize: Dp = 22.dp,
  val indicatorCornerRadius: Dp = 14.dp,
)

val LocalHpaSpacing = staticCompositionLocalOf { HpaSpacing() }
val LocalHpaBorders = staticCompositionLocalOf { HpaBorders() }
val LocalHpaElevation = staticCompositionLocalOf { HpaElevation() }
val LocalHpaButtonTokens = staticCompositionLocalOf { HpaButtonTokens() }
val LocalHpaCardTokens = staticCompositionLocalOf { HpaCardTokens() }
val LocalHpaNavigationTokens = staticCompositionLocalOf { HpaNavigationTokens() }
