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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.humanpoweracademy.core.learning.StoryIntegrityStatus
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme
import com.humanpoweracademy.core.ui.theme.resolveReadingSurfaceColors

@Composable
fun StoryViewerScreen(
  viewModel: StoryViewerViewModel,
  onNavigateToLesson: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  StoryViewerContent(
    uiState = uiState,
    onSelectStory = viewModel::openStory,
    onNavigateToLesson = onNavigateToLesson,
    modifier = modifier,
  )
}

@Composable
fun StoryViewerContent(
  uiState: StoryViewerUiState,
  onSelectStory: (String) -> Unit,
  onNavigateToLesson: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val prefs = uiState.readingPreferences
  val readerColors = resolveReadingSurfaceColors(prefs.readingTheme)
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val storyData = uiState.storyData

  Surface(
    modifier = modifier.fillMaxSize().testTag("screen_story_viewer"),
    color = readerColors.background,
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (storyData == null || storyData.resolution.status == StoryIntegrityStatus.NO_STORY) {
        HpaEmptyStateCard(
          icon = Icons.Outlined.MenuBook,
          iconContentDescription = stringResource(R.string.nav_story_viewer),
          title = stringResource(R.string.story_empty_title),
          description = stringResource(R.string.story_empty_desc),
          modifier =
            Modifier.padding(HpaTheme.spacing.screenHorizontal)
              .widthIn(max = prefs.contentWidth.maxWidthDp.dp)
              .testTag("story_empty_card"),
        )
        return@Box
      }

      val resolution = storyData.resolution
      val bodyBase = MaterialTheme.typography.bodyLarge
      val scaledBody =
        bodyBase.copy(
          fontSize = bodyBase.fontSize * prefs.textSize.scaleMultiplier,
          lineHeight = bodyBase.fontSize * prefs.textSize.scaleMultiplier * prefs.lineSpacing.multiplier,
        )

      LazyColumn(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = prefs.contentWidth.maxWidthDp.dp)
            .testTag("story_viewer_list"),
        contentPadding =
          PaddingValues(
            horizontal = HpaTheme.spacing.screenHorizontal,
            vertical = HpaTheme.spacing.screenVertical,
          ),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sectionGap),
      ) {
        if (storyData.timelineStories.size > 1) {
          item(key = "story_chronology_switcher") {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
              Text(
                text = stringResource(R.string.story_timeline_title),
                style = MaterialTheme.typography.titleSmall,
                color = readerColors.textSecondary,
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
                items(
                  items = storyData.timelineStories,
                  key = { "story_tab_${it.storyId}" },
                ) { item ->
                  FilterChip(
                    selected = item.storyId == resolution.story?.storyId,
                    onClick = { onSelectStory(item.storyId) },
                    label = { Text(item.title) },
                    modifier = Modifier.testTag("story_timeline_chip_${item.storyId}"),
                  )
                }
              }
            }
          }
        }

        if (resolution.status == StoryIntegrityStatus.BROKEN_REFERENCE ||
          resolution.status == StoryIntegrityStatus.MALFORMED
        ) {
          item(key = "story_integrity_error") {
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("story_integrity_error_card"),
              shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
              color = MaterialTheme.colorScheme.errorContainer,
              border = BorderStroke(HpaTheme.borders.hairline, MaterialTheme.colorScheme.error),
            ) {
              Column(
                modifier = Modifier.padding(HpaTheme.cards.innerPadding),
                verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = stringResource(R.string.story_broken_title),
                    tint = MaterialTheme.colorScheme.error,
                  )
                  Text(
                    text = stringResource(R.string.story_broken_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
                resolution.brokenReferenceId?.let { refId ->
                  HpaTechnicalTag(text = refId)
                }
                val msg =
                  resolution.issueMessage?.let { if (isRtl) it.fa else it.en }
                    ?: stringResource(R.string.story_broken_title)
                Text(
                  text = msg,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }
          return@LazyColumn
        }

        val story = resolution.story ?: return@LazyColumn

        item(key = "story_header") {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
            color = readerColors.surfaceElevated,
            border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
          ) {
            Column(
              modifier = Modifier.padding(HpaTheme.cards.innerPadding),
              verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                HpaTechnicalTag(text = story.storyId)
                HpaTechnicalTag(
                  text =
                    if (story.continuity.type == "recurring_arc") {
                      stringResource(R.string.story_continuity_recurring)
                    } else {
                      stringResource(R.string.story_continuity_standalone)
                    }
                )
              }
              Text(
                text = story.title,
                style = MaterialTheme.typography.headlineSmall,
                color = readerColors.textPrimary,
              )
              if (story.setting.isNotBlank()) {
                Text(
                  text = "${stringResource(R.string.story_setting_label)}: ${story.setting}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = readerColors.textSecondary,
                )
              }
              story.continuity.arcId?.let { arcId ->
                val seqText = story.continuity.sequenceNumber?.let { " · #$it" }.orEmpty()
                HpaTechnicalTag(text = "$arcId$seqText")
              }
            }
          }
        }

        if (story.characters.isNotEmpty()) {
          item(key = "story_characters") {
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("story_characters_card"),
              shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
              color = readerColors.surfaceCard,
              border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
            ) {
              Column(
                modifier = Modifier.padding(HpaTheme.cards.innerPadding),
                verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
              ) {
                Text(
                  text = stringResource(R.string.story_characters_label),
                  style = MaterialTheme.typography.titleSmall,
                  color = readerColors.accent,
                )
                story.characters.forEach { character ->
                  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text =
                          if (character.role.isNotBlank()) "${character.name} — ${character.role}"
                          else character.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = readerColors.textPrimary,
                        modifier = Modifier.weight(1f),
                      )
                      HpaTechnicalTag(
                        text =
                          if (character.isMainCharacter) {
                            stringResource(R.string.story_main_character_badge)
                          } else {
                            character.characterId
                          }
                      )
                    }
                    if (character.briefProfile.isNotBlank()) {
                      Text(
                        text = character.briefProfile,
                        style = MaterialTheme.typography.bodySmall,
                        color = readerColors.textSecondary,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        if (story.scenes.isNotEmpty()) {
          items(
            items = story.scenes,
            key = { it.sceneId },
          ) { scene ->
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("story_scene_${scene.sceneId}"),
              shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
              color = readerColors.surfaceCard,
              border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
            ) {
              Column(
                modifier = Modifier.padding(HpaTheme.cards.innerPadding),
                verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
              ) {
                scene.heading?.let { heading ->
                  Text(
                    text = heading,
                    style = MaterialTheme.typography.titleMedium,
                    color = readerColors.accent,
                  )
                }
                scene.setting?.let { sceneSetting ->
                  Text(
                    text = sceneSetting,
                    style = MaterialTheme.typography.bodySmall,
                    color = readerColors.textSecondary,
                  )
                }
                scene.speaker?.let { speaker ->
                  HpaTechnicalTag(text = speaker)
                }
                Text(
                  text = scene.narrative,
                  style = scaledBody,
                  color = readerColors.textPrimary,
                )
              }
            }
          }
        } else if (story.narrative.isNotBlank()) {
          item(key = "story_narrative_body") {
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("story_narrative_card"),
              shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
              color = readerColors.surfaceCard,
              border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
            ) {
              Column(
                modifier = Modifier.padding(HpaTheme.cards.innerPadding),
                verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
              ) {
                story.narrative
                  .split("\n")
                  .map { it.trim() }
                  .filter { it.isNotEmpty() }
                  .forEach { paragraph ->
                    Text(
                      text = paragraph,
                      style = scaledBody,
                      color = readerColors.textPrimary,
                    )
                  }
              }
            }
          }
        }

        if (story.scenarioContexts.isNotEmpty()) {
          item(key = "story_scenario_contexts") {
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
                Text(
                  text = stringResource(R.string.story_scenario_context_title),
                  style = MaterialTheme.typography.titleSmall,
                  color = readerColors.accent,
                )
                story.scenarioContexts.forEach { scenario ->
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = scenario.title,
                      style = MaterialTheme.typography.titleSmall,
                      color = readerColors.textPrimary,
                    )
                    if (scenario.context.isNotBlank()) {
                      Text(
                        text = scenario.context,
                        style = MaterialTheme.typography.bodyMedium,
                        color = readerColors.textSecondary,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        item(key = "story_navigation_actions") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = HpaTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
          ) {
            if (storyData.previousStoryId != null || storyData.nextStoryId != null) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
              ) {
                if (storyData.previousStoryId != null) {
                  HpaSecondaryButton(
                    text = stringResource(R.string.story_prev_button),
                    onClick = { onSelectStory(storyData.previousStoryId!!) },
                    modifier = Modifier.weight(1f).testTag("story_prev_button"),
                  )
                }
                if (storyData.nextStoryId != null) {
                  HpaSecondaryButton(
                    text = stringResource(R.string.story_next_button),
                    onClick = { onSelectStory(storyData.nextStoryId!!) },
                    modifier = Modifier.weight(1f).testTag("story_next_button"),
                  )
                }
              }
            }

            storyData.relatedLessonId?.let { relatedLessonId ->
              HpaPrimaryButton(
                text =
                  storyData.relatedLessonTitle?.let { "${stringResource(R.string.story_back_to_lesson)} ($it)" }
                    ?: stringResource(R.string.story_back_to_lesson),
                onClick = { onNavigateToLesson(relatedLessonId) },
                leadingIcon = Icons.Outlined.AutoStories,
                modifier = Modifier.fillMaxWidth().testTag("story_back_lesson_button"),
              )
            }
          }
        }
      }
    }
  }
}
