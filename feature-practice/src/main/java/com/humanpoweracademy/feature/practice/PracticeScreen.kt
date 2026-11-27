package com.humanpoweracademy.feature.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun PracticeScreen(
  viewModel: PracticeViewModel,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  PracticeScreenContent(uiState = uiState, modifier = modifier)
}

@Composable
fun PracticeScreenContent(
  @Suppress("UNUSED_PARAMETER") uiState: PracticeUiState,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().testTag("screen_practice"),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding =
        PaddingValues(
          horizontal = HpaTheme.spacing.screenHorizontal,
          vertical = HpaTheme.spacing.screenVertical,
        ),
      verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sectionGap),
    ) {
      item(key = "practice_header") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
          Text(
            text = stringResource(R.string.practice_header_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }

      item(key = "practice_daily_missions") {
        HpaEmptyStateCard(
          icon = Icons.Outlined.Flag,
          iconContentDescription = stringResource(R.string.practice_daily_title),
          title = stringResource(R.string.practice_daily_title),
          description = stringResource(R.string.practice_daily_desc),
          technicalTag = "DAILY_MISSIONS · PENDING",
        )
      }

      item(key = "practice_chapter_challenges") {
        HpaEmptyStateCard(
          icon = Icons.Outlined.EmojiEvents,
          iconContentDescription = stringResource(R.string.practice_challenges_title),
          title = stringResource(R.string.practice_challenges_title),
          description = stringResource(R.string.practice_challenges_desc),
          technicalTag = "CHAPTER_CHALLENGES · PENDING",
        )
      }
    }
  }
}
