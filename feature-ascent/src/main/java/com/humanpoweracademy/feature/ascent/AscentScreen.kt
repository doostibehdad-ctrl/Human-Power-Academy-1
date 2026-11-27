package com.humanpoweracademy.feature.ascent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.learning.LearningStageSummary
import com.humanpoweracademy.core.learning.StageProgressStatus
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun AscentScreen(
  viewModel: AscentViewModel,
  onNavigateToStageDetail: (String) -> Unit,
  onNavigateToChapterBrowser: () -> Unit,
  onNavigateToStoryViewer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  AscentScreenContent(
    uiState = uiState,
    onStageClick = { onNavigateToStageDetail(it.stage.stableId) },
    onNavigateToChapterBrowser = onNavigateToChapterBrowser,
    onNavigateToStoryViewer = onNavigateToStoryViewer,
    modifier = modifier,
  )
}

@Composable
fun AscentScreenContent(
  uiState: AscentUiState,
  onStageClick: (LearningStageSummary) -> Unit,
  onNavigateToChapterBrowser: () -> Unit = {},
  onNavigateToStoryViewer: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  Box(
    modifier = modifier.fillMaxSize().testTag("screen_ascent"),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("ascent_stages_list"),
      contentPadding =
        PaddingValues(
          horizontal = HpaTheme.spacing.screenHorizontal,
          vertical = HpaTheme.spacing.screenVertical,
        ),
      verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
    ) {
      item(key = "ascent_header") {
        Column(
          modifier = Modifier.fillMaxWidth().padding(bottom = HpaTheme.spacing.xs),
          verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
        ) {
          Text(
            text = stringResource(R.string.ascent_header_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.ascent_header_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = HpaTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
          ) {
            HpaSecondaryButton(
              text = stringResource(R.string.stage_detail_browse_all_chapters),
              onClick = onNavigateToChapterBrowser,
              leadingIcon = Icons.Outlined.CollectionsBookmark,
              modifier = Modifier.weight(1f).testTag("ascent_browse_chapters_button"),
            )
            HpaSecondaryButton(
              text = stringResource(R.string.home_story_timeline_cta),
              onClick = onNavigateToStoryViewer,
              leadingIcon = Icons.Outlined.MenuBook,
              modifier = Modifier.weight(1f).testTag("ascent_story_viewer_button"),
            )
          }
        }
      }

      items(
        items = uiState.stageSummaries,
        key = { it.stage.stableId },
      ) { summary ->
        AscentStageCard(
          summary = summary,
          isRtl = isRtl,
          onClick = { onStageClick(summary) },
        )
      }
    }
  }
}

@Composable
private fun AscentStageCard(
  summary: LearningStageSummary,
  isRtl: Boolean,
  onClick: () -> Unit,
) {
  val stage = summary.stage
  HpaSurfaceCard(
    modifier = Modifier.testTag("ascent_stage_${stage.stableId}"),
    elevatedLayer = summary.status == StageProgressStatus.IN_PROGRESS,
    onClick = onClick,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.md),
      ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Box(
            modifier =
              Modifier
                .size(44.dp)
                .background(
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                  shape = RoundedCornerShape(12.dp),
                )
                .border(
                  width = HpaTheme.borders.hairline,
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                  shape = RoundedCornerShape(12.dp),
                ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stage.formattedOrder,
              style = HpaTheme.editorialText.stageIndex,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (isRtl) stage.persianTitle else stage.englishTitle,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            HpaTechnicalTag(text = stage.englishCode)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stageStatusText(summary.status),
              style = MaterialTheme.typography.bodySmall,
              color =
                if (summary.status == StageProgressStatus.COMPLETED ||
                  summary.status == StageProgressStatus.IN_PROGRESS
                ) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
              Text(
                text = stage.stableId,
                style = HpaTheme.editorialText.technicalIdentifier,
                color = HpaTheme.semanticColors.textMuted,
              )
            }
          }
        }
      }

      if (summary.lessonsCount > 0 || summary.chaptersCount > 0) {
        Text(
          text =
            stringResource(
              R.string.ascent_stage_chapters_summary,
              summary.chaptersCount,
              summary.completedLessonsCount,
              summary.lessonsCount,
            ),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(
          progress = { summary.progressFraction },
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
      }

      if (summary.status == StageProgressStatus.LOCKED && summary.prerequisiteStageIds.isNotEmpty()) {
        Text(
          text =
            stringResource(
              R.string.ascent_stage_locked_reason,
              summary.prerequisiteStageIds.joinToString(", "),
            ),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
internal fun stageStatusText(status: StageProgressStatus): String =
  when (status) {
    StageProgressStatus.NOT_AVAILABLE -> stringResource(R.string.stage_status_not_available)
    StageProgressStatus.AVAILABLE -> stringResource(R.string.stage_status_available)
    StageProgressStatus.IN_PROGRESS -> stringResource(R.string.stage_status_in_progress)
    StageProgressStatus.COMPLETED -> stringResource(R.string.stage_status_completed)
    StageProgressStatus.LOCKED -> stringResource(R.string.stage_status_locked)
  }
