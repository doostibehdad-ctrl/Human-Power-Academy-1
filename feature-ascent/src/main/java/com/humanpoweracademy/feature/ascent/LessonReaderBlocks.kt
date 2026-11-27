package com.humanpoweracademy.feature.ascent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.humanpoweracademy.core.learning.LessonRenderBlock
import com.humanpoweracademy.core.learning.StoryIntegrityStatus
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme
import com.humanpoweracademy.core.ui.theme.ReadingSurfaceColors

@Composable
internal fun LessonBlockCard(
  block: LessonRenderBlock,
  bodyStyle: TextStyle,
  readerColors: ReadingSurfaceColors,
  isRtl: Boolean,
  onOpenStoryViewer: (storyId: String?) -> Unit,
) {
  when (block) {
    is LessonRenderBlock.OpeningHook -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_opening_hook_title),
        readerColors = readerColors,
        elevated = true,
        modifier = Modifier.testTag("lesson_block_opening_hook"),
      ) {
        Text(text = block.text, style = bodyStyle, color = readerColors.textPrimary)
      }
    }

    is LessonRenderBlock.Introduction -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_introduction_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_introduction"),
      ) {
        Text(text = block.text, style = bodyStyle, color = readerColors.textPrimary)
      }
    }

    is LessonRenderBlock.EmbeddedStory -> {
      val resolution = block.resolution
      if (resolution.status != StoryIntegrityStatus.VALID || resolution.story == null) {
        Surface(
          modifier = Modifier.fillMaxWidth().testTag("lesson_broken_story_card"),
          shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(HpaTheme.borders.hairline, MaterialTheme.colorScheme.error),
        ) {
          Column(
            modifier = Modifier.padding(HpaTheme.cards.innerPadding),
            verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = stringResource(R.string.story_broken_title),
                tint = MaterialTheme.colorScheme.error,
              )
              Text(
                text = stringResource(R.string.story_broken_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
            resolution.brokenReferenceId?.let { HpaTechnicalTag(text = it) }
            val issueText =
              resolution.issueMessage?.let { if (isRtl) it.fa else it.en }
                ?: stringResource(R.string.story_broken_title)
            Text(
              text = issueText,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      } else {
        val story = resolution.story!!
        ReaderSectionSurface(
          title = "${stringResource(R.string.lesson_story_title)} · ${story.title}",
          technicalCode = story.storyId,
          readerColors = readerColors,
          elevated = true,
          modifier = Modifier.testTag("lesson_block_story"),
        ) {
          if (story.setting.isNotBlank()) {
            Text(
              text = "${stringResource(R.string.story_setting_label)}: ${story.setting}",
              style = MaterialTheme.typography.bodySmall,
              color = readerColors.textSecondary,
            )
          }
          if (story.characters.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              story.characters.take(3).forEach { char ->
                HpaTechnicalTag(
                  text = if (char.isMainCharacter) "CHAR_BEHDAD · ${char.name}" else char.name,
                )
              }
            }
          }
          if (story.scenes.isNotEmpty()) {
            story.scenes.forEach { scene ->
              scene.heading?.let {
                Text(text = it, style = MaterialTheme.typography.titleSmall, color = readerColors.accent)
              }
              Text(text = scene.narrative, style = bodyStyle, color = readerColors.textPrimary)
            }
          } else {
            story.narrative
              .split("\n")
              .map { it.trim() }
              .filter { it.isNotEmpty() }
              .forEach { para ->
                Text(text = para, style = bodyStyle, color = readerColors.textPrimary)
              }
          }
          HpaSecondaryButton(
            text = stringResource(R.string.lesson_open_story_viewer),
            onClick = { onOpenStoryViewer(story.storyId) },
            leadingIcon = Icons.Outlined.AutoStories,
            modifier = Modifier.fillMaxWidth().testTag("lesson_open_story_button"),
          )
        }
      }
    }

    is LessonRenderBlock.CentralQuestion -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_central_question_title),
        readerColors = readerColors,
        elevated = true,
        modifier = Modifier.testTag("lesson_block_central_question"),
      ) {
        Text(
          text = block.question,
          style = MaterialTheme.typography.titleMedium,
          color = readerColors.accent,
        )
      }
    }

    is LessonRenderBlock.StoryAnalysis -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_story_analysis_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_story_analysis"),
      ) {
        block.blocks.forEachIndexed { idx, analysis ->
          if (idx > 0) HpaHairlineDivider()
          if (analysis.storyReference.isNotBlank()) {
            Text(
              text = stringResource(R.string.lesson_analysis_reference, analysis.storyReference),
              style = MaterialTheme.typography.titleSmall,
              color = readerColors.accent,
            )
          }
          LabeledBullets(
            label = stringResource(R.string.lesson_analysis_observations),
            items = analysis.observations,
            bodyStyle = bodyStyle,
            readerColors = readerColors,
          )
          LabeledBullets(
            label = stringResource(R.string.lesson_analysis_interpretations),
            items = analysis.interpretations,
            bodyStyle = bodyStyle,
            readerColors = readerColors,
          )
          LabeledBullets(
            label = stringResource(R.string.lesson_analysis_alternatives),
            items = analysis.alternativeExplanations,
            bodyStyle = bodyStyle,
            readerColors = readerColors,
          )
          if (analysis.conceptLinks.isNotEmpty()) {
            Text(
              text = "${stringResource(R.string.lesson_analysis_concepts)}: ${analysis.conceptLinks.joinToString(" · ")}",
              style = MaterialTheme.typography.labelLarge,
              color = readerColors.textSecondary,
            )
          }
        }
      }
    }

    is LessonRenderBlock.TeachingSections -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_teaching_sections_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_teaching_sections"),
      ) {
        block.sections.forEachIndexed { idx, sec ->
          if (idx > 0) HpaHairlineDivider()
          if (sec.heading.isNotBlank()) {
            Text(
              text = sec.heading,
              style = MaterialTheme.typography.titleMedium,
              color = readerColors.textPrimary,
            )
          }
          if (sec.body.isNotBlank()) {
            sec.body.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { para ->
              Text(text = para, style = bodyStyle, color = readerColors.textPrimary)
            }
          }
          sec.paragraphs.forEach { para ->
            Text(text = para, style = bodyStyle, color = readerColors.textPrimary)
          }
          sec.listItems.forEach { bullet ->
            Text(text = "• $bullet", style = bodyStyle, color = readerColors.textPrimary)
          }
          if (sec.concepts.isNotEmpty()) {
            HpaTechnicalTag(text = sec.concepts.joinToString(" · "))
          }
        }
      }
    }

    is LessonRenderBlock.SecondExamples -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_second_examples_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_second_examples"),
      ) {
        block.examples.forEachIndexed { idx, ex ->
          if (idx > 0) HpaHairlineDivider()
          ex.title?.let {
            Text(text = it, style = MaterialTheme.typography.titleSmall, color = readerColors.accent)
          }
          ex.context?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = readerColors.textSecondary)
          }
          Text(text = ex.text, style = bodyStyle, color = readerColors.textPrimary)
        }
      }
    }

    is LessonRenderBlock.PracticalTechniques -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_practical_techniques_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_practical_techniques"),
      ) {
        block.techniques.forEachIndexed { idx, tech ->
          if (idx > 0) HpaHairlineDivider()
          Text(text = tech.name, style = MaterialTheme.typography.titleMedium, color = readerColors.accent)
          if (tech.purpose.isNotBlank()) {
            Text(
              text = "${stringResource(R.string.lesson_technique_purpose)}: ${tech.purpose}",
              style = bodyStyle,
              color = readerColors.textPrimary,
            )
          }
          LabeledBullets(
            label = stringResource(R.string.lesson_technique_steps),
            items = tech.steps,
            bodyStyle = bodyStyle,
            readerColors = readerColors,
          )
          LabeledBullets(
            label = stringResource(R.string.lesson_technique_contexts),
            items = tech.appropriateContexts,
            bodyStyle = bodyStyle,
            readerColors = readerColors,
          )
          LabeledBullets(
            label = stringResource(R.string.lesson_technique_avoid),
            items = tech.doNotUseWhen,
            bodyStyle = bodyStyle,
            readerColors = readerColors,
          )
          if (tech.ethicalBoundary.isNotBlank()) {
            Text(
              text = "${stringResource(R.string.lesson_technique_ethics)}: ${tech.ethicalBoundary}",
              style = MaterialTheme.typography.bodySmall,
              color = readerColors.textSecondary,
            )
          }
        }
      }
    }

    is LessonRenderBlock.LimitationsAndMisconceptions -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_limitations_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_limitations"),
      ) {
        block.items.forEachIndexed { idx, item ->
          if (idx > 0) HpaHairlineDivider()
          item.title?.let {
            Text(text = it, style = MaterialTheme.typography.titleSmall, color = readerColors.accent)
          }
          Text(text = item.text, style = bodyStyle, color = readerColors.textPrimary)
        }
      }
    }

    is LessonRenderBlock.KeyTakeaways -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_takeaways_title),
        readerColors = readerColors,
        elevated = true,
        modifier = Modifier.testTag("lesson_block_takeaways"),
      ) {
        block.takeaways.forEachIndexed { idx, takeaway ->
          if (idx > 0) HpaHairlineDivider()
          Text(
            text = takeaway.text,
            style = MaterialTheme.typography.titleSmall,
            color = readerColors.textPrimary,
          )
          if (takeaway.explanation.isNotBlank()) {
            Text(
              text = takeaway.explanation,
              style = bodyStyle,
              color = readerColors.textSecondary,
            )
          }
        }
      }
    }

    is LessonRenderBlock.ReflectionQuestions -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_reflection_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_reflection"),
      ) {
        block.questions.forEach { q ->
          Text(text = "• $q", style = bodyStyle, color = readerColors.textPrimary)
        }
      }
    }

    is LessonRenderBlock.Sources -> {
      ReaderSectionSurface(
        title = stringResource(R.string.lesson_sources_title),
        readerColors = readerColors,
        modifier = Modifier.testTag("lesson_block_sources"),
      ) {
        block.sources.forEachIndexed { idx, src ->
          if (idx > 0) HpaHairlineDivider()
          Text(text = src.title, style = MaterialTheme.typography.titleSmall, color = readerColors.textPrimary)
          if (src.citation.isNotBlank()) {
            Text(text = src.citation, style = MaterialTheme.typography.bodySmall, color = readerColors.textSecondary)
          }
          src.note?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = readerColors.textSecondary)
          }
        }
      }
    }

    is LessonRenderBlock.UnsupportedBlock -> {
      Surface(
        modifier = Modifier.fillMaxWidth().testTag("lesson_unsupported_block_${block.fieldKey}"),
        shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
        color = readerColors.surfaceElevated,
        border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
      ) {
        Row(
          modifier = Modifier.padding(HpaTheme.cards.innerPadding),
          horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = readerColors.textSecondary,
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(R.string.lesson_unsupported_block_title, block.fieldKey),
              style = MaterialTheme.typography.titleSmall,
              color = readerColors.textPrimary,
            )
            Text(
              text = stringResource(R.string.lesson_unsupported_block_desc),
              style = MaterialTheme.typography.bodySmall,
              color = readerColors.textSecondary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ReaderSectionSurface(
  title: String,
  readerColors: ReadingSurfaceColors,
  modifier: Modifier = Modifier,
  technicalCode: String? = null,
  elevated: Boolean = false,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
    color = if (elevated) readerColors.surfaceElevated else readerColors.surfaceCard,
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
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = readerColors.accent,
          modifier = Modifier.weight(1f),
        )
        technicalCode?.let { HpaTechnicalTag(text = it) }
      }
      content()
    }
  }
}

@Composable
private fun LabeledBullets(
  label: String,
  items: List<String>,
  bodyStyle: TextStyle,
  readerColors: ReadingSurfaceColors,
) {
  if (items.isEmpty()) return
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(text = label, style = MaterialTheme.typography.labelLarge, color = readerColors.textSecondary)
    items.forEach { item ->
      Text(text = "• $item", style = bodyStyle, color = readerColors.textPrimary)
    }
  }
}
