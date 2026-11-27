package com.humanpoweracademy.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Tune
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
import com.humanpoweracademy.core.learning.LearningStageSummary
import com.humanpoweracademy.core.learning.LessonProgressStatus
import com.humanpoweracademy.core.learning.LessonSummaryItem
import com.humanpoweracademy.core.learning.StageProgressStatus
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaLtrBrandWordmark
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  onNavigateToAscent: () -> Unit,
  onNavigateToLibrary: () -> Unit,
  onNavigateToStage: (String) -> Unit,
  onNavigateToChapter: (String?, String?) -> Unit,
  onNavigateToLesson: (String) -> Unit,
  onNavigateToStoryTimeline: () -> Unit,
  onNavigateToBookmarks: () -> Unit,
  onNavigateToNotes: () -> Unit,
  onNavigateToReadingPreferences: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  HomeScreenContent(
    uiState = uiState,
    onNavigateToAscent = onNavigateToAscent,
    onNavigateToLibrary = onNavigateToLibrary,
    onNavigateToStage = onNavigateToStage,
    onNavigateToChapter = onNavigateToChapter,
    onNavigateToLesson = onNavigateToLesson,
    onNavigateToStoryTimeline = onNavigateToStoryTimeline,
    onNavigateToBookmarks = onNavigateToBookmarks,
    onNavigateToNotes = onNavigateToNotes,
    onNavigateToReadingPreferences = onNavigateToReadingPreferences,
    modifier = modifier,
  )
}

@Composable
fun HomeScreenContent(
  uiState: HomeUiState,
  onNavigateToAscent: () -> Unit,
  onNavigateToLibrary: () -> Unit,
  onNavigateToStage: (String) -> Unit = {},
  onNavigateToChapter: (String?, String?) -> Unit = { _, _ -> },
  onNavigateToLesson: (String) -> Unit = {},
  onNavigateToStoryTimeline: () -> Unit = {},
  onNavigateToBookmarks: () -> Unit = {},
  onNavigateToNotes: () -> Unit = {},
  onNavigateToReadingPreferences: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val home = uiState.learningHome
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  Box(
    modifier = modifier.fillMaxSize().testTag("screen_home"),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("home_content_list"),
      contentPadding =
        PaddingValues(
          horizontal = HpaTheme.spacing.screenHorizontal,
          vertical = HpaTheme.spacing.screenVertical,
        ),
      verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sectionGap),
    ) {
      item(key = "home_welcome_card") {
        HpaSurfaceCard(elevatedLayer = true) {
          Column(modifier = Modifier.fillMaxWidth()) {
            HpaTechnicalTag(text = uiState.foundationInfo.phaseIdentifier)
            Spacer(modifier = Modifier.height(HpaTheme.spacing.sm))
            HpaLtrBrandWordmark(text = uiState.foundationInfo.productName)
            Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))
            Text(
              text = stringResource(R.string.home_welcome_title),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (home.hasActiveContent) {
              Spacer(modifier = Modifier.height(HpaTheme.spacing.sm))
              LinearProgressIndicator(
                progress = { home.overallProgressFraction },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
              )
              Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))
              Text(
                text =
                  stringResource(
                    R.string.home_overall_progress_summary,
                    home.completedLessonsCount,
                    home.totalActiveLessons,
                  ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("home_overall_progress_text"),
              )
            } else {
              Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))
              Text(
                text = stringResource(R.string.home_welcome_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (!home.hasActiveContent) {
        item(key = "home_current_stage_empty") {
          Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
            HpaSectionHeader(
              title = stringResource(R.string.home_section_stage),
              technicalCode = "7 STAGES",
            )
            HpaEmptyStateCard(
              icon = Icons.Outlined.Explore,
              iconContentDescription = stringResource(R.string.home_section_stage),
              title = stringResource(R.string.home_stage_empty_title),
              description = stringResource(R.string.home_stage_empty_desc),
              actionLabel = stringResource(R.string.home_stage_cta),
              actionTestTag = "home_explore_ascent_button",
              onActionClick = onNavigateToAscent,
            )
          }
        }

        item(key = "home_continue_learning_empty") {
          Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
            HpaSectionHeader(title = stringResource(R.string.home_section_continue))
            HpaEmptyStateCard(
              icon = Icons.Outlined.AutoStories,
              iconContentDescription = stringResource(R.string.home_section_continue),
              title = stringResource(R.string.home_continue_empty_title),
              description = stringResource(R.string.home_continue_empty_desc),
              actionLabel = stringResource(R.string.home_continue_cta),
              actionTestTag = "home_open_library_button",
              onActionClick = onNavigateToLibrary,
            )
          }
        }
      } else {
        item(key = "home_continue_learning_active") {
          Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
            HpaSectionHeader(
              title = stringResource(R.string.home_section_continue),
              technicalCode = home.continueLesson?.lessonId,
            )
            val targetLesson = home.continueLesson
            if (targetLesson != null) {
              ContinueLearningCard(
                lesson = targetLesson,
                hasOpenedBefore = home.lastOpenedLesson != null,
                onOpenLesson = { onNavigateToLesson(targetLesson.lessonId) },
              )
            }
          }
        }

        val currentStage = home.currentStage
        if (currentStage != null) {
          item(key = "home_current_stage_active") {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              HpaSectionHeader(
                title = stringResource(R.string.home_section_stage),
                technicalCode = currentStage.stage.stableId,
              )
              CurrentStageCard(
                summary = currentStage,
                isRtl = isRtl,
                onOpenStage = { onNavigateToStage(currentStage.stage.stableId) },
                onOpenAscent = onNavigateToAscent,
              )
            }
          }
        }
      }

      item(key = "home_personal_tools") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(title = stringResource(R.string.home_tools_section))
          HpaSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
              ) {
                HpaSecondaryButton(
                  text = "${stringResource(R.string.nav_bookmarks)} (${home.bookmarksCount})",
                  onClick = onNavigateToBookmarks,
                  leadingIcon = Icons.Outlined.BookmarkBorder,
                  modifier = Modifier.weight(1f).testTag("home_bookmarks_button"),
                )
                HpaSecondaryButton(
                  text = "${stringResource(R.string.nav_personal_notes)} (${home.notesCount})",
                  onClick = onNavigateToNotes,
                  leadingIcon = Icons.Outlined.EditNote,
                  modifier = Modifier.weight(1f).testTag("home_notes_button"),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
              ) {
                HpaSecondaryButton(
                  text = stringResource(R.string.home_story_timeline_cta),
                  onClick = onNavigateToStoryTimeline,
                  leadingIcon = Icons.Outlined.MenuBook,
                  modifier = Modifier.weight(1f).testTag("home_story_arc_button"),
                )
                HpaSecondaryButton(
                  text = stringResource(R.string.nav_reading_preferences),
                  onClick = onNavigateToReadingPreferences,
                  leadingIcon = Icons.Outlined.Tune,
                  modifier = Modifier.weight(1f).testTag("home_reading_prefs_button"),
                )
              }
            }
          }
        }
      }

      if (home.availableChapters.isNotEmpty()) {
        item(key = "home_available_chapters_header") {
          HpaSectionHeader(
            title = stringResource(R.string.home_chapters_available_section),
            technicalCode = "${home.availableChapters.size}",
          )
        }
        items(
          items = home.availableChapters.take(6),
          key = { "home_ch_${it.chapter.chapterId}" },
        ) { chapterSummary ->
          HomeChapterCard(
            chapterSummary = chapterSummary,
            onClick = {
              onNavigateToChapter(chapterSummary.chapter.stageId, chapterSummary.chapter.chapterId)
            },
          )
        }
      }

      item(key = "home_recent_activity") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(title = stringResource(R.string.home_recent_lessons_section))
          if (home.recentLessons.isEmpty()) {
            HpaEmptyStateCard(
              icon = Icons.Outlined.History,
              iconContentDescription = stringResource(R.string.home_recent_lessons_section),
              title = stringResource(R.string.home_activity_empty_title),
              description = stringResource(R.string.home_activity_empty_desc),
            )
          } else {
            HpaSurfaceCard {
              Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
                home.recentLessons.forEachIndexed { index, lesson ->
                  if (index > 0) HpaHairlineDivider()
                  RecentLessonRow(
                    lesson = lesson,
                    onClick = { onNavigateToLesson(lesson.lessonId) },
                  )
                }
              }
            }
          }
        }
      }

      if (!home.hasActiveContent) {
        item(key = "home_progress_overview") {
          Column(
            modifier = Modifier.padding(bottom = HpaTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
          ) {
            HpaSectionHeader(
              title = stringResource(R.string.home_section_progress),
              technicalCode = "ROOM v${uiState.localData.schemaVersion}",
            )
            HpaEmptyStateCard(
              icon = Icons.Outlined.Insights,
              iconContentDescription = stringResource(R.string.home_section_progress),
              title = stringResource(R.string.home_progress_empty_title),
              description = stringResource(R.string.home_progress_empty_desc),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ContinueLearningCard(
  lesson: LessonSummaryItem,
  hasOpenedBefore: Boolean,
  onOpenLesson: () -> Unit,
) {
  HpaSurfaceCard(
    elevatedLayer = true,
    modifier = Modifier.testTag("home_continue_card"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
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
        HpaTechnicalTag(text = lessonStatusLabel(lesson.progressStatus))
      }
      if (lesson.subtitle.isNotBlank()) {
        Text(
          text = lesson.subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (lesson.readingPosition > 0f && lesson.progressStatus == LessonProgressStatus.IN_PROGRESS) {
        LinearProgressIndicator(
          progress = { lesson.readingPosition },
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        Text(
          text = "${(lesson.readingPosition * 100f).roundToInt()}%",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      HpaPrimaryButton(
        text =
          if (hasOpenedBefore) stringResource(R.string.home_continue_cta_lesson)
          else stringResource(R.string.home_start_first_lesson),
        onClick = onOpenLesson,
        leadingIcon = Icons.Outlined.AutoStories,
        modifier = Modifier.testTag("home_continue_learning_button"),
      )
    }
  }
}

@Composable
private fun CurrentStageCard(
  summary: LearningStageSummary,
  isRtl: Boolean,
  onOpenStage: () -> Unit,
  onOpenAscent: () -> Unit,
) {
  HpaSurfaceCard(modifier = Modifier.testTag("home_current_stage_card")) {
    Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isRtl) summary.stage.persianTitle else summary.stage.englishTitle,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        HpaTechnicalTag(text = stageStatusLabel(summary.status))
      }
      summary.part?.description?.takeIf { it.isNotBlank() }?.let { desc ->
        Text(
          text = desc,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
        )
      }
      Text(
        text =
          stringResource(
            R.string.home_stage_progress_counts,
            summary.chaptersCount,
            summary.lessonsCount,
            summary.completedLessonsCount,
          ),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
      ) {
        HpaPrimaryButton(
          text = stringResource(R.string.home_open_stage_cta),
          onClick = onOpenStage,
          modifier = Modifier.weight(1f).testTag("home_open_current_stage_button"),
        )
        HpaSecondaryButton(
          text = stringResource(R.string.nav_ascent),
          onClick = onOpenAscent,
          modifier = Modifier.testTag("home_explore_ascent_button"),
        )
      }
    }
  }
}

@Composable
private fun HomeChapterCard(
  chapterSummary: ChapterSummary,
  onClick: () -> Unit,
) {
  HpaSurfaceCard(
    onClick = onClick,
    modifier = Modifier.testTag("home_chapter_${chapterSummary.chapter.chapterId}"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = chapterSummary.chapter.title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        HpaTechnicalTag(
          text = "${chapterSummary.completedLessonsCount}/${chapterSummary.lessons.size}",
        )
      }
      if (chapterSummary.chapter.description.isNotBlank()) {
        Text(
          text = chapterSummary.chapter.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
        )
      }
    }
  }
}

@Composable
private fun RecentLessonRow(
  lesson: LessonSummaryItem,
  onClick: () -> Unit,
) {
  HpaSurfaceCard(
    onClick = onClick,
    elevatedLayer = false,
    modifier = Modifier.testTag("home_recent_lesson_${lesson.lessonId}"),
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
        lesson.chapterTitle?.let { ch ->
          Text(
            text = ch,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      HpaTechnicalTag(text = lessonStatusLabel(lesson.progressStatus))
    }
  }
}

@Composable
private fun lessonStatusLabel(status: LessonProgressStatus): String =
  when (status) {
    LessonProgressStatus.NOT_STARTED -> stringResource(R.string.lesson_status_not_started)
    LessonProgressStatus.IN_PROGRESS -> stringResource(R.string.lesson_status_in_progress)
    LessonProgressStatus.COMPLETED -> stringResource(R.string.lesson_status_completed)
  }

@Composable
private fun stageStatusLabel(status: StageProgressStatus): String =
  when (status) {
    StageProgressStatus.NOT_AVAILABLE -> stringResource(R.string.stage_status_not_available)
    StageProgressStatus.AVAILABLE -> stringResource(R.string.stage_status_available)
    StageProgressStatus.IN_PROGRESS -> stringResource(R.string.stage_status_in_progress)
    StageProgressStatus.COMPLETED -> stringResource(R.string.stage_status_completed)
    StageProgressStatus.LOCKED -> stringResource(R.string.stage_status_locked)
  }
