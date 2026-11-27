package com.humanpoweracademy.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.learning.ReadingContentWidth
import com.humanpoweracademy.core.learning.ReadingLineSpacing
import com.humanpoweracademy.core.learning.ReadingPreferences
import com.humanpoweracademy.core.learning.ReadingTextSize
import com.humanpoweracademy.core.learning.ReadingThemePreference
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.theme.HpaTheme
import com.humanpoweracademy.core.ui.theme.resolveReadingSurfaceColors

@Composable
fun ReadingPreferencesScreen(
  viewModel: ReadingPreferencesViewModel,
  modifier: Modifier = Modifier,
) {
  val prefs by viewModel.preferences.collectAsStateWithLifecycle()

  ReadingPreferencesContent(
    prefs = prefs,
    onTextSizeSelected = viewModel::setTextSize,
    onLineSpacingSelected = viewModel::setLineSpacing,
    onThemeSelected = viewModel::setReadingTheme,
    onWidthSelected = viewModel::setContentWidth,
    modifier = modifier,
  )
}

@Composable
fun ReadingPreferencesContent(
  prefs: ReadingPreferences,
  onTextSizeSelected: (ReadingTextSize) -> Unit,
  onLineSpacingSelected: (ReadingLineSpacing) -> Unit,
  onThemeSelected: (ReadingThemePreference) -> Unit,
  onWidthSelected: (ReadingContentWidth) -> Unit,
  modifier: Modifier = Modifier,
) {
  val readerColors = resolveReadingSurfaceColors(prefs.readingTheme)

  Box(
    modifier = modifier.fillMaxSize().testTag("screen_reading_preferences"),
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
      item(key = "reading_prefs_preview") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(title = stringResource(R.string.reading_prefs_preview_title))
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = prefs.contentWidth.maxWidthDp.dp)
                .testTag("reading_prefs_live_preview"),
            shape = RoundedCornerShape(HpaTheme.cards.cornerRadius),
            color = readerColors.background,
            border = BorderStroke(HpaTheme.borders.hairline, readerColors.border),
          ) {
            val baseBody = MaterialTheme.typography.bodyLarge
            val scaledSize = baseBody.fontSize * prefs.textSize.scaleMultiplier
            Text(
              text = stringResource(R.string.reading_prefs_preview_sample),
              style =
                baseBody.copy(
                  fontSize = scaledSize,
                  lineHeight = scaledSize * prefs.lineSpacing.multiplier,
                ),
              color = readerColors.textPrimary,
              modifier = Modifier.padding(HpaTheme.cards.innerPadding),
            )
          }
        }
      }

      item(key = "reading_prefs_text_size") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(
            title = stringResource(R.string.reading_prefs_text_size),
            technicalCode = prefs.textSize.storageKey.uppercase(),
          )
          HpaSurfaceCard {
            Column {
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_size_small),
                selected = prefs.textSize == ReadingTextSize.SMALL,
                testTag = "reading_pref_size_small",
                onClick = { onTextSizeSelected(ReadingTextSize.SMALL) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_size_medium),
                selected = prefs.textSize == ReadingTextSize.MEDIUM,
                testTag = "reading_pref_size_medium",
                onClick = { onTextSizeSelected(ReadingTextSize.MEDIUM) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_size_large),
                selected = prefs.textSize == ReadingTextSize.LARGE,
                testTag = "reading_pref_size_large",
                onClick = { onTextSizeSelected(ReadingTextSize.LARGE) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_size_xl),
                selected = prefs.textSize == ReadingTextSize.EXTRA_LARGE,
                testTag = "reading_pref_size_xl",
                onClick = { onTextSizeSelected(ReadingTextSize.EXTRA_LARGE) },
              )
            }
          }
        }
      }

      item(key = "reading_prefs_line_spacing") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(
            title = stringResource(R.string.reading_prefs_line_spacing),
            technicalCode = prefs.lineSpacing.storageKey.uppercase(),
          )
          HpaSurfaceCard {
            Column {
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_spacing_compact),
                selected = prefs.lineSpacing == ReadingLineSpacing.COMPACT,
                testTag = "reading_pref_spacing_compact",
                onClick = { onLineSpacingSelected(ReadingLineSpacing.COMPACT) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_spacing_comfortable),
                selected = prefs.lineSpacing == ReadingLineSpacing.COMFORTABLE,
                testTag = "reading_pref_spacing_comfortable",
                onClick = { onLineSpacingSelected(ReadingLineSpacing.COMFORTABLE) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_spacing_relaxed),
                selected = prefs.lineSpacing == ReadingLineSpacing.RELAXED,
                testTag = "reading_pref_spacing_relaxed",
                onClick = { onLineSpacingSelected(ReadingLineSpacing.RELAXED) },
              )
            }
          }
        }
      }

      item(key = "reading_prefs_theme") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(
            title = stringResource(R.string.reading_prefs_theme),
            technicalCode = prefs.readingTheme.storageKey.uppercase(),
          )
          HpaSurfaceCard {
            Column {
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_theme_follow),
                selected = prefs.readingTheme == ReadingThemePreference.FOLLOW_APP,
                testTag = "reading_pref_theme_follow",
                onClick = { onThemeSelected(ReadingThemePreference.FOLLOW_APP) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_theme_obsidian),
                selected = prefs.readingTheme == ReadingThemePreference.DARK_OBSIDIAN,
                testTag = "reading_pref_theme_obsidian",
                onClick = { onThemeSelected(ReadingThemePreference.DARK_OBSIDIAN) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_theme_graphite),
                selected = prefs.readingTheme == ReadingThemePreference.DARK_GRAPHITE,
                testTag = "reading_pref_theme_graphite",
                onClick = { onThemeSelected(ReadingThemePreference.DARK_GRAPHITE) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_theme_sepia),
                selected = prefs.readingTheme == ReadingThemePreference.SEPIA_PAPER,
                testTag = "reading_pref_theme_sepia",
                onClick = { onThemeSelected(ReadingThemePreference.SEPIA_PAPER) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_theme_light),
                selected = prefs.readingTheme == ReadingThemePreference.LIGHT_EDITORIAL,
                testTag = "reading_pref_theme_light",
                onClick = { onThemeSelected(ReadingThemePreference.LIGHT_EDITORIAL) },
              )
            }
          }
        }
      }

      item(key = "reading_prefs_width") {
        Column(
          modifier = Modifier.padding(bottom = HpaTheme.spacing.md),
          verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
        ) {
          HpaSectionHeader(
            title = stringResource(R.string.reading_prefs_width),
            technicalCode = "${prefs.contentWidth.maxWidthDp}DP",
          )
          HpaSurfaceCard {
            Column {
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_width_narrow),
                selected = prefs.contentWidth == ReadingContentWidth.NARROW,
                testTag = "reading_pref_width_narrow",
                onClick = { onWidthSelected(ReadingContentWidth.NARROW) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_width_balanced),
                selected = prefs.contentWidth == ReadingContentWidth.BALANCED,
                testTag = "reading_pref_width_balanced",
                onClick = { onWidthSelected(ReadingContentWidth.BALANCED) },
              )
              HpaHairlineDivider()
              PrefsRadioOption(
                label = stringResource(R.string.reading_prefs_width_wide),
                selected = prefs.contentWidth == ReadingContentWidth.WIDE,
                testTag = "reading_pref_width_wide",
                onClick = { onWidthSelected(ReadingContentWidth.WIDE) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PrefsRadioOption(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 52.dp)
        .clip(RoundedCornerShape(10.dp))
        .clickable(role = Role.RadioButton, onClick = onClick)
        .padding(vertical = 4.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    RadioButton(
      selected = selected,
      onClick = null,
      colors =
        RadioButtonDefaults.colors(
          selectedColor = MaterialTheme.colorScheme.primary,
          unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
  }
}
