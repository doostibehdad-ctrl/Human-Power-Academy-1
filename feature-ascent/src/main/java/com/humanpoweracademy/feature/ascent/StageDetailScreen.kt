package com.humanpoweracademy.feature.ascent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.learning.ChapterSummary
import com.humanpoweracademy.core.learning.LessonProgressStatus
import com.humanpoweracademy.core.learning.LessonSummaryItem
import com.humanpoweracademy.core.learning.StageDetailData
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun StageDetailScreen(
  viewModel: StageDetailViewModel,
  onNavigateToChapter: (String?, String) -> Unit,
  onNavigateToLesson: (String) -> Unit,
  onNavigateToLibrary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val detail by viewModel.detailState.collectAsStateWithLifecycle()

  StageDetailContent(
    detail = detail,
    onNavigateToChapter = onNavigateToChapter,
    onNavigateToLesson = onNavigateToLesson,
    onNavigateToLibrary = onNavigateToLibrary,
    modifier = modifier,
  )
}

@Composable
fun StageDetailContent(
  detail: StageDetailData?,
  onNavigateToChapter: (String?, String) -> Unit,
  onNavigateToLesson: (String) -> Unit,
  onNavigateToLibrary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  Box(
    modifier = modifier.fillMaxSize().testTag("screen_stage_detail"),
    contentAlignment = Alignment.TopCenter,
  ) {
    if (detail == null) {
      HpaEmptyStateCard(
        icon = Icons.Outlined.LibraryBooks,
        iconContentDescription = stringResource(R.string.nav_stage_detail),
        title = stringResource(R.string.stage_detail_empty_chapters_title),
        description = stringResource(R.string.stage_detail_empty_chapters_desc),
        actionLabel = stringResource(R.string.stage_detail_open_library_cta),
        actionTestTag = "stage_detail_open_library_button",
        onActionClick = onNavigateToLibrary,
        modifier = Modifier.padding(HpaTheme.spacing.screenHorizontal).widthIn(max = 680.dp),
      )
      return@Box
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("stage_detail_list"),
      contentPadding =
        PaddingValues(
          horizontal = HpaTheme.spacing.screenHorizontal,
          vertical = HpaTheme.spacing.screenVertical,
        ),
      verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sectionGap),
    ) {
      item(key = "stage_header_card") {
        HpaSurfaceCard(elevatedLayer = true) {
          Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              HpaTechnicalTag(text = detail.stage.stableId)
              HpaTechnicalTag(text = stageStatusText(detail.stageSummary.status))
            }
            Text(
              text =
                detail.stageSummary.part?.title
                  ?: if (isRtl) detail.stage.persianTitle else detail.stage.englishTitle,
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            detail.stageSummary.part?.description?.takeIf { it.isNotBlank() }?.let { desc ->
              Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (detail.stageSummary.lessonsCount > 0) {
              LinearProgressIndicator(
                progress = { detail.stageSummary.progressFraction },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
              )
              Text(
                text =
                  stringResource(
                    R.string.ascent_stage_chapters_summary,
                    detail.stageSummary.chaptersCount,
                    detail.stageSummary.completedLessonsCount,
                    detail.stageSummary.lessonsCount,
                  ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      if (detail.chapters.isEmpty() && detail.directLessons.isEmpty()) {
        item(key = "stage_empty_chapters") {
          HpaEmptyStateCard(
            icon = Icons.Outlined.LibraryBooks,
            iconContentDescription = stringResource(R.string.stage_detail_empty_chapters_title),
            title = stringResource(R.string.stage_detail_empty_chapters_title),
            description = stringResource(R.string.stage_detail_empty_chapters_desc),
            actionLabel = stringResource(R.string.stage_detail_open_library_cta),
            actionTestTag = "stage_detail_empty_library_button",
            onActionClick = onNavigateToLibrary,
            modifier = Modifier.testTag("stage_detail_empty_card"),
          )
        }
      }

      if (detail.chapters.isNotEmpty()) {
        item(key = "stage_chapters_header") {
          HpaSectionHeader(
            title = stringResource(R.string.stage_detail_chapters_section),
            technicalCode = "${detail.chapters.size}",
          )
        }
        items(
          items = detail.chapters,
          key = { "stage_ch_${it.chapter.chapterId}" },
        ) { chapterSummary ->
          StageChapterCard(
            chapterSummary = chapterSummary,
            onClick = { onNavigateToChapter(detail.stage.stableId, chapterSummary.chapter.chapterId) },
          )
        }
      }

      if (detail.directLessons.isNotEmpty()) {
        item(key = "stage_direct_lessons_header") {
          HpaSectionHeader(
            title = stringResource(R.string.stage_detail_direct_lessons_section),
            technicalCode = "${detail.directLessons.size}",
          )
        }
        items(
          items = detail.directLessons,
          key = { "stage_lesson_${it.lessonId}" },
        ) { lesson ->
          StageLessonRowCard(
            lesson = lesson,
            onClick = { onNavigateToLesson(lesson.lessonId) },
          )
        }
      }
    }
  }
}

@Composable
private fun StageChapterCard(
  chapterSummary: ChapterSummary,
  onClick: () -> Unit,
) {
  HpaSurfaceCard(
    onClick = onClick,
    modifier = Modifier.testTag("stage_chapter_${chapterSummary.chapter.chapterId}"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = chapterSummary.chapter.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        HpaTechnicalTag(text = chapterSummary.chapter.chapterId)
      }
      if (chapterSummary.chapter.description.isNotBlank()) {
        Text(
          text = chapterSummary.chapter.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      LinearProgressIndicator(
        progress = { chapterSummary.progressFraction },
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
      )
      Text(
        text =
          stringResource(
            R.string.chapter_lessons_count,
            chapterSummary.completedLessonsCount,
            chapterSummary.lessons.size,
          ),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
private fun StageLessonRowCard(
  lesson: LessonSummaryItem,
  onClick: () -> Unit,
) {
  HpaSurfaceCard(
    onClick = onClick,
    modifier = Modifier.testTag("stage_lesson_${lesson.lessonId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = lesson.title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (lesson.subtitle.isNotBlank()) {
          Text(
            text = lesson.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      HpaTechnicalTag(
        text =
          when (lesson.progressStatus) {
            LessonProgressStatus.NOT_STARTED -> stringResource(R.string.lesson_status_not_started)
            LessonProgressStatus.IN_PROGRESS -> stringResource(R.string.lesson_status_in_progress)
            LessonProgressStatus.COMPLETED -> stringResource(R.string.lesson_status_completed)
          }
      )
    }
  }
}
