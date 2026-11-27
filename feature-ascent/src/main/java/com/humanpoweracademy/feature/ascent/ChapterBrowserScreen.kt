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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.humanpoweracademy.core.learning.LessonProgressStatus
import com.humanpoweracademy.core.learning.LessonSummaryItem
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme
import kotlin.math.roundToInt

@Composable
fun ChapterBrowserScreen(
  viewModel: ChapterBrowserViewModel,
  onNavigateToLesson: (String) -> Unit,
  onNavigateToLibrary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  ChapterBrowserContent(
    uiState = uiState,
    onSelectChapter = viewModel::selectChapter,
    onNavigateToLesson = onNavigateToLesson,
    onNavigateToLibrary = onNavigateToLibrary,
    modifier = modifier,
  )
}

@Composable
fun ChapterBrowserContent(
  uiState: ChapterBrowserUiState,
  onSelectChapter: (String) -> Unit,
  onNavigateToLesson: (String) -> Unit,
  onNavigateToLibrary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().testTag("screen_chapter_browser"),
    contentAlignment = Alignment.TopCenter,
  ) {
    if (uiState.availableChapters.isEmpty() && uiState.activeChapterDetail == null) {
      HpaEmptyStateCard(
        icon = Icons.Outlined.CollectionsBookmark,
        iconContentDescription = stringResource(R.string.chapter_browser_title),
        title = stringResource(R.string.chapter_browser_empty_title),
        description = stringResource(R.string.chapter_browser_empty_desc),
        actionLabel = stringResource(R.string.stage_detail_open_library_cta),
        actionTestTag = "chapter_browser_open_library_button",
        onActionClick = onNavigateToLibrary,
        modifier = Modifier.padding(HpaTheme.spacing.screenHorizontal).widthIn(max = 680.dp),
      )
      return@Box
    }

    val detail = uiState.activeChapterDetail
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("chapter_browser_list"),
      contentPadding =
        PaddingValues(
          horizontal = HpaTheme.spacing.screenHorizontal,
          vertical = HpaTheme.spacing.screenVertical,
        ),
      verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sectionGap),
    ) {
      if (uiState.availableChapters.size > 1) {
        item(key = "chapter_selector_chips") {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
            items(
              items = uiState.availableChapters,
              key = { "chip_${it.chapter.chapterId}" },
            ) { ch ->
              FilterChip(
                selected = ch.chapter.chapterId == detail?.chapter?.chapterId,
                onClick = { onSelectChapter(ch.chapter.chapterId) },
                label = { Text(ch.chapter.title) },
                modifier = Modifier.testTag("chapter_chip_${ch.chapter.chapterId}"),
              )
            }
          }
        }
      }

      if (detail != null) {
        item(key = "chapter_header_card") {
          HpaSurfaceCard(elevatedLayer = true) {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                HpaTechnicalTag(text = detail.chapter.chapterId)
                detail.stage?.let { HpaTechnicalTag(text = it.englishCode) }
              }
              Text(
                text = detail.chapter.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (detail.chapter.description.isNotBlank()) {
                Text(
                  text = detail.chapter.description,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              LinearProgressIndicator(
                progress = { detail.progressFraction },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
              )
              Text(
                text =
                  stringResource(
                    R.string.chapter_lessons_count,
                    detail.completedLessonsCount,
                    detail.lessons.size,
                  ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("chapter_progress_summary"),
              )

              if (detail.chapter.learningObjectives.isNotEmpty()) {
                HpaHairlineDivider()
                Text(
                  text = stringResource(R.string.chapter_objectives_title),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                detail.chapter.learningObjectives.forEach { objective ->
                  Text(
                    text = "• $objective",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        item(key = "chapter_lessons_header") {
          HpaSectionHeader(
            title = stringResource(R.string.pkg_count_lessons),
            technicalCode = "${detail.lessons.size}",
          )
        }

        items(
          items = detail.lessons,
          key = { "chapter_lesson_${it.lessonId}" },
        ) { lesson ->
          ChapterLessonCard(
            lesson = lesson,
            onClick = { onNavigateToLesson(lesson.lessonId) },
          )
        }

        if (detail.chapter.takeaways.isNotEmpty()) {
          item(key = "chapter_takeaways_section") {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              HpaSectionHeader(title = stringResource(R.string.chapter_takeaways_title))
              detail.chapter.takeaways.forEach { takeaway ->
                HpaSurfaceCard {
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = takeaway.text,
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (takeaway.explanation.isNotBlank()) {
                      Text(
                        text = takeaway.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        if (detail.previousChapterId != null || detail.nextChapterId != null) {
          item(key = "chapter_prev_next_nav") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = HpaTheme.spacing.md),
              horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
            ) {
              if (detail.previousChapterId != null) {
                HpaSecondaryButton(
                  text = stringResource(R.string.chapter_prev_button),
                  onClick = { onSelectChapter(detail.previousChapterId!!) },
                  modifier = Modifier.weight(1f).testTag("chapter_prev_button"),
                )
              }
              if (detail.nextChapterId != null) {
                HpaSecondaryButton(
                  text = stringResource(R.string.chapter_next_button),
                  onClick = { onSelectChapter(detail.nextChapterId!!) },
                  modifier = Modifier.weight(1f).testTag("chapter_next_button"),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChapterLessonCard(
  lesson: LessonSummaryItem,
  onClick: () -> Unit,
) {
  HpaSurfaceCard(
    onClick = onClick,
    modifier = Modifier.testTag("chapter_lesson_card_${lesson.lessonId}"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = lesson.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (lesson.isBookmarked) {
            Icon(
              imageVector = Icons.Outlined.Bookmark,
              contentDescription = stringResource(R.string.nav_bookmarks),
              tint = MaterialTheme.colorScheme.primary,
            )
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

      if (lesson.subtitle.isNotBlank()) {
        Text(
          text = lesson.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HpaTechnicalTag(text = lesson.lessonId)
        lesson.estimatedMinutes?.let { mins ->
          Text(
            text = stringResource(R.string.lesson_estimated_minutes, mins),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (lesson.readingPosition > 0f && lesson.progressStatus == LessonProgressStatus.IN_PROGRESS) {
          Text(
            text = "${(lesson.readingPosition * 100f).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        if (lesson.hasStory) {
          Icon(
            imageVector = Icons.Outlined.AutoStories,
            contentDescription = stringResource(R.string.lesson_story_title),
            tint = MaterialTheme.colorScheme.tertiary,
          )
        }
      }
    }
  }
}
