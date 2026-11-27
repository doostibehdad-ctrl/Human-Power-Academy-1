package com.humanpoweracademy.feature.ascent

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.learning.LessonProgressStatus
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme
import com.humanpoweracademy.core.ui.theme.resolveReadingSurfaceColors
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun LessonReaderScreen(
  viewModel: LessonReaderViewModel,
  onNavigateToLesson: (String) -> Unit,
  onNavigateToStoryViewer: (storyId: String?, lessonId: String) -> Unit,
  onNavigateToPersonalNotes: (lessonId: String) -> Unit,
  onNavigateToReadingPreferences: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  LessonReaderContent(
    uiState = uiState,
    onToggleBookmark = viewModel::toggleBookmark,
    onToggleCompleted = viewModel::toggleCompleted,
    onSaveReadingPosition = viewModel::saveReadingPosition,
    onNoteDraftChange = viewModel::onNoteDraftChange,
    onSaveNewNote = viewModel::saveNewNote,
    onNavigateToLesson = onNavigateToLesson,
    onNavigateToStoryViewer = onNavigateToStoryViewer,
    onNavigateToPersonalNotes = onNavigateToPersonalNotes,
    onNavigateToReadingPreferences = onNavigateToReadingPreferences,
    modifier = modifier,
  )
}

@Composable
fun LessonReaderContent(
  uiState: LessonReaderUiState,
  onToggleBookmark: () -> Unit,
  onToggleCompleted: () -> Unit,
  onSaveReadingPosition: (scrollIndex: Int, scrollOffset: Int, progressFraction: Float) -> Unit,
  onNoteDraftChange: (String) -> Unit,
  onSaveNewNote: () -> Unit,
  onNavigateToLesson: (String) -> Unit,
  onNavigateToStoryViewer: (storyId: String?, lessonId: String) -> Unit,
  onNavigateToPersonalNotes: (lessonId: String) -> Unit,
  onNavigateToReadingPreferences: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val prefs = uiState.readingPreferences
  val readerColors = resolveReadingSurfaceColors(prefs.readingTheme)
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val data = uiState.data

  Surface(
    modifier = modifier.fillMaxSize().testTag("screen_lesson_reader"),
    color = readerColors.background,
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (!uiState.isLoading && data == null) {
        HpaEmptyStateCard(
          icon = Icons.Outlined.ErrorOutline,
          iconContentDescription = stringResource(R.string.lesson_missing_title),
          title = stringResource(R.string.lesson_missing_title),
          description = stringResource(R.string.lesson_missing_desc),
          modifier =
            Modifier.padding(HpaTheme.spacing.screenHorizontal)
              .widthIn(max = prefs.contentWidth.maxWidthDp.dp)
              .testTag("lesson_missing_card"),
        )
        return@Box
      }

      if (data == null) return@Box

      val lesson = data.lesson
      val listState = rememberLazyListState()
      var restoredOnce by remember(lesson.lessonId) { mutableStateOf(false) }

      LaunchedEffect(lesson.lessonId, data.readingPosition) {
        val saved = data.readingPosition
        if (!restoredOnce && saved != null && (saved.scrollIndex > 0 || saved.scrollOffset > 0)) {
          restoredOnce = true
          listState.scrollToItem(saved.scrollIndex, saved.scrollOffset)
        }
      }

      LaunchedEffect(lesson.lessonId, listState) {
        snapshotFlow {
          val total = listState.layoutInfo.totalItemsCount.coerceAtLeast(1)
          val visibleLast =
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: listState.firstVisibleItemIndex
          val fraction =
            if (total <= 1) 1f
            else ((visibleLast + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
          Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, fraction)
        }
          .distinctUntilChanged()
          .collect { (index, offset, fraction) ->
            if (index > 0 || offset > 0) {
              onSaveReadingPosition(index, offset, fraction)
            }
          }
      }

      val baseBody = MaterialTheme.typography.bodyLarge
      val scaledBody =
        baseBody.copy(
          fontSize = baseBody.fontSize * prefs.textSize.scaleMultiplier,
          lineHeight = baseBody.fontSize * prefs.textSize.scaleMultiplier * prefs.lineSpacing.multiplier,
        )

      val isCompleted = data.progress?.status == LessonProgressStatus.COMPLETED

      LazyColumn(
        state = listState,
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = prefs.contentWidth.maxWidthDp.dp)
            .testTag("lesson_reader_list"),
        contentPadding =
          PaddingValues(
            horizontal = HpaTheme.spacing.screenHorizontal,
            vertical = HpaTheme.spacing.screenVertical,
          ),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sectionGap),
      ) {
        if (!data.integrity.isValid) {
          item(key = "lesson_integrity_banner") {
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("lesson_integrity_warning_banner"),
              shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(HpaTheme.borders.hairline, MaterialTheme.colorScheme.error),
            ) {
              Column(
                modifier = Modifier.padding(HpaTheme.cards.innerPadding),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = stringResource(R.string.lesson_integrity_warning_title),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                data.integrity.issues.forEach { issue ->
                  Text(
                    text = if (isRtl) issue.fa else issue.en,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }
          }
        }

        item(key = "lesson_header_card") {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
            color = readerColors.surfaceElevated,
            border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
          ) {
            Column(
              modifier = Modifier.padding(HpaTheme.cards.innerPadding),
              verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                HpaTechnicalTag(text = lesson.lessonId)
                HpaTechnicalTag(
                  text =
                    when (data.progress?.status ?: LessonProgressStatus.IN_PROGRESS) {
                      LessonProgressStatus.NOT_STARTED -> stringResource(R.string.lesson_status_not_started)
                      LessonProgressStatus.IN_PROGRESS -> stringResource(R.string.lesson_status_in_progress)
                      LessonProgressStatus.COMPLETED -> stringResource(R.string.lesson_status_completed)
                    }
                )
              }

              Text(
                text = lesson.title,
                style = MaterialTheme.typography.headlineSmall,
                color = readerColors.textPrimary,
              )
              if (lesson.subtitle.isNotBlank()) {
                Text(
                  text = lesson.subtitle,
                  style = MaterialTheme.typography.bodyMedium,
                  color = readerColors.textSecondary,
                )
              }
              lesson.estimatedMinutes?.let { mins ->
                Text(
                  text = stringResource(R.string.lesson_estimated_minutes, mins),
                  style = MaterialTheme.typography.labelLarge,
                  color = readerColors.accent,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
              ) {
                HpaSecondaryButton(
                  text =
                    if (data.isBookmarked) stringResource(R.string.lesson_bookmark_remove)
                    else stringResource(R.string.lesson_bookmark_add),
                  onClick = onToggleBookmark,
                  leadingIcon =
                    if (data.isBookmarked) Icons.Filled.Bookmark
                    else Icons.Outlined.BookmarkBorder,
                  modifier = Modifier.weight(1f).testTag("lesson_bookmark_button"),
                )
                HpaSecondaryButton(
                  text = stringResource(R.string.lesson_open_reading_prefs),
                  onClick = onNavigateToReadingPreferences,
                  leadingIcon = Icons.Outlined.Tune,
                  modifier = Modifier.weight(1f).testTag("lesson_reading_prefs_button"),
                )
              }

              if (lesson.learningObjectives.isNotEmpty()) {
                HpaHairlineDivider()
                Text(
                  text = stringResource(R.string.lesson_objectives_title),
                  style = MaterialTheme.typography.titleSmall,
                  color = readerColors.accent,
                )
                lesson.learningObjectives.forEach { obj ->
                  Text(
                    text = "• $obj",
                    style = scaledBody,
                    color = readerColors.textPrimary,
                  )
                }
              }
            }
          }
        }

        itemsIndexed(
          items = lesson.orderedBlocks,
          key = { index, block -> "block_${index}_${block::class.simpleName}" },
        ) { _, block ->
          LessonBlockCard(
            block = block,
            bodyStyle = scaledBody,
            readerColors = readerColors,
            isRtl = isRtl,
            onOpenStoryViewer = { storyId -> onNavigateToStoryViewer(storyId, lesson.lessonId) },
          )
        }

        item(key = "lesson_personal_notes_inline") {
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("lesson_notes_card"),
            shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
            color = readerColors.surfaceCard,
            border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
          ) {
            Column(
              modifier = Modifier.padding(HpaTheme.cards.innerPadding),
              verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${stringResource(R.string.lesson_notes_title)} (${data.notes.size})",
                  style = MaterialTheme.typography.titleMedium,
                  color = readerColors.accent,
                )
                HpaSecondaryButton(
                  text = stringResource(R.string.nav_personal_notes),
                  onClick = { onNavigateToPersonalNotes(lesson.lessonId) },
                  leadingIcon = Icons.Outlined.EditNote,
                  modifier = Modifier.testTag("lesson_manage_notes_button"),
                )
              }

              OutlinedTextField(
                value = uiState.newNoteDraft,
                onValueChange = onNoteDraftChange,
                placeholder = { Text(stringResource(R.string.lesson_add_note_placeholder)) },
                modifier = Modifier.fillMaxWidth().testTag("lesson_note_input"),
                minLines = 2,
              )
              HpaSecondaryButton(
                text = stringResource(R.string.lesson_save_note),
                onClick = onSaveNewNote,
                enabled = uiState.newNoteDraft.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("lesson_save_note_button"),
              )

              data.notes.take(3).forEach { note ->
                HpaHairlineDivider()
                Text(
                  text = note.noteText,
                  style = MaterialTheme.typography.bodyMedium,
                  color = readerColors.textPrimary,
                )
              }
            }
          }
        }

        item(key = "lesson_footer_controls") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = HpaTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
          ) {
            HpaPrimaryButton(
              text =
                if (isCompleted) stringResource(R.string.lesson_marked_completed)
                else stringResource(R.string.lesson_mark_completed),
              onClick = onToggleCompleted,
              leadingIcon = Icons.Outlined.CheckCircle,
              modifier = Modifier.fillMaxWidth().testTag("lesson_complete_button"),
            )

            if (data.previousLessonId != null || data.nextLessonId != null) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
              ) {
                if (data.previousLessonId != null) {
                  HpaSecondaryButton(
                    text = stringResource(R.string.lesson_prev_button),
                    onClick = { onNavigateToLesson(data.previousLessonId!!) },
                    modifier = Modifier.weight(1f).testTag("lesson_prev_button"),
                  )
                }
                if (data.nextLessonId != null) {
                  HpaSecondaryButton(
                    text = stringResource(R.string.lesson_next_button),
                    onClick = { onNavigateToLesson(data.nextLessonId!!) },
                    modifier = Modifier.weight(1f).testTag("lesson_next_button"),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
