package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.humanpoweracademy.core.ui.R as CoreUiR
import com.humanpoweracademy.core.ui.components.HpaLtrBrandWordmark
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  isFoundationReady: Boolean,
  onSplashComplete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val alphaAnim = remember { Animatable(0f) }
  val translationYAnim = remember { Animatable(18f) }

  LaunchedEffect(Unit) {
    alphaAnim.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
    )
  }

  LaunchedEffect(Unit) {
    translationYAnim.animateTo(
      targetValue = 0f,
      animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
    )
  }

  LaunchedEffect(isFoundationReady) {
    if (isFoundationReady) {
      delay(850L)
      onSplashComplete()
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .safeDrawingPadding()
        .padding(HpaTheme.spacing.lg)
        .testTag("screen_splash"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier =
        Modifier
          .alpha(alphaAnim.value)
          .graphicsLayer { translationY = translationYAnim.value },
    ) {
      Box(
        modifier =
          Modifier
            .size(104.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(
              width = HpaTheme.borders.hairline,
              color = HpaTheme.semanticColors.surfaceHairline,
              shape = RoundedCornerShape(24.dp),
            ),
      ) {
        Image(
          painter = painterResource(id = R.drawable.hpa_launcher_emblem_1795770997640),
          contentDescription = stringResource(CoreUiR.string.cd_brand_emblem),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }

      Spacer(modifier = Modifier.height(HpaTheme.spacing.lg))

      HpaLtrBrandWordmark(
        text = stringResource(CoreUiR.string.brand_wordmark),
        large = true,
      )

      Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

      Text(
        text = stringResource(CoreUiR.string.splash_subtitle),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(HpaTheme.spacing.lg))

      HpaTechnicalTag(text = stringResource(CoreUiR.string.phase_one_badge))
    }

    Text(
      text = stringResource(CoreUiR.string.splash_initializing),
      style = MaterialTheme.typography.bodySmall,
      color = HpaTheme.semanticColors.textMuted,
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = HpaTheme.spacing.md),
    )
  }
}
