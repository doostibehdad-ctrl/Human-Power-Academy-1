package com.humanpoweracademy.feature.settings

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.model.AppLanguage
import com.humanpoweracademy.core.model.AppThemeMode
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  onOpenReadingPreferences: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  SettingsScreenContent(
    uiState = uiState,
    onLanguageSelected = viewModel::setLanguage,
    onThemeSelected = viewModel::setThemeMode,
    onOpenReadingPreferences = onOpenReadingPreferences,
    modifier = modifier,
  )
}

@Composable
fun SettingsScreenContent(
  uiState: SettingsUiState,
  onLanguageSelected: (AppLanguage) -> Unit,
  onThemeSelected: (AppThemeMode) -> Unit,
  onOpenReadingPreferences: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().testTag("screen_settings"),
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
      item(key = "settings_language") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(
            title = stringResource(R.string.settings_language_section),
            technicalCode = uiState.preferences.language.code.uppercase(),
          )
          HpaSurfaceCard {
            Column {
              SettingsRadioRow(
                label = stringResource(R.string.settings_language_persian),
                selected = uiState.preferences.language == AppLanguage.PERSIAN,
                testTag = "settings_lang_persian",
                onClick = { onLanguageSelected(AppLanguage.PERSIAN) },
              )
              HpaHairlineDivider()
              SettingsRadioRow(
                label = stringResource(R.string.settings_language_english),
                selected = uiState.preferences.language == AppLanguage.ENGLISH,
                testTag = "settings_lang_english",
                onClick = { onLanguageSelected(AppLanguage.ENGLISH) },
              )
            }
          }
        }
      }

      item(key = "settings_theme") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(
            title = stringResource(R.string.settings_theme_section),
            technicalCode = uiState.preferences.themeMode.storageKey.uppercase(),
          )
          HpaSurfaceCard {
            Column {
              SettingsRadioRow(
                label = stringResource(R.string.settings_theme_obsidian),
                selected = uiState.preferences.themeMode == AppThemeMode.DARK_OBSIDIAN,
                testTag = "settings_theme_obsidian",
                onClick = { onThemeSelected(AppThemeMode.DARK_OBSIDIAN) },
              )
              HpaHairlineDivider()
              SettingsRadioRow(
                label = stringResource(R.string.settings_theme_graphite),
                selected = uiState.preferences.themeMode == AppThemeMode.DARK_GRAPHITE,
                testTag = "settings_theme_graphite",
                onClick = { onThemeSelected(AppThemeMode.DARK_GRAPHITE) },
              )
              HpaHairlineDivider()
              SettingsRadioRow(
                label = stringResource(R.string.settings_theme_light),
                selected = uiState.preferences.themeMode == AppThemeMode.LIGHT_EDITORIAL,
                testTag = "settings_theme_light",
                onClick = { onThemeSelected(AppThemeMode.LIGHT_EDITORIAL) },
              )
            }
          }
        }
      }

      item(key = "settings_reading_prefs") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(title = stringResource(R.string.reading_prefs_section_title))
          HpaSurfaceCard {
            HpaSecondaryButton(
              text = stringResource(R.string.nav_reading_preferences),
              onClick = onOpenReadingPreferences,
              leadingIcon = Icons.Outlined.Tune,
              modifier = Modifier.fillMaxWidth().testTag("settings_open_reading_prefs_button"),
            )
          }
        }
      }

      item(key = "settings_about") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(title = stringResource(R.string.settings_about_section))
          HpaSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              SettingsMetadataRow(
                label = stringResource(R.string.settings_about_product_label),
                value = uiState.foundationInfo.productName,
                isTechnicalLtr = true,
              )
              HpaHairlineDivider()
              SettingsMetadataRow(
                label = stringResource(R.string.settings_about_phase_label),
                value = uiState.foundationInfo.phaseIdentifier,
                isTechnicalLtr = true,
              )
              HpaHairlineDivider()
              SettingsMetadataRow(
                label = stringResource(R.string.settings_about_version_label),
                value = uiState.foundationInfo.versionName,
                isTechnicalLtr = true,
              )
              HpaHairlineDivider()
              SettingsMetadataRow(
                label = stringResource(R.string.settings_about_appid_label),
                value = uiState.foundationInfo.applicationId,
                isTechnicalLtr = true,
              )
            }
          }
        }
      }

      item(key = "settings_local_data") {
        Column(
          modifier = Modifier.padding(bottom = HpaTheme.spacing.md),
          verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
        ) {
          HpaSectionHeader(title = stringResource(R.string.settings_local_data_section))
          HpaSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              SettingsMetadataRow(
                label = stringResource(R.string.settings_local_db_status_label),
                value =
                  if (uiState.localData.isDatabaseInitialized) {
                    stringResource(R.string.progress_db_ready)
                  } else {
                    stringResource(R.string.progress_db_pending)
                  },
                isTechnicalLtr = false,
              )
              HpaHairlineDivider()
              SettingsMetadataRow(
                label = stringResource(R.string.settings_local_schema_label),
                value = "v${uiState.localData.schemaVersion}",
                isTechnicalLtr = true,
              )
              HpaHairlineDivider()
              SettingsMetadataRow(
                label = stringResource(R.string.settings_local_packages_label),
                value = uiState.localData.importedPackagesCount.toString(),
                isTechnicalLtr = true,
              )
              HpaHairlineDivider()
              SettingsMetadataRow(
                label = stringResource(R.string.settings_local_persistence_label),
                value = stringResource(R.string.settings_local_persistence_value),
                isTechnicalLtr = true,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsRadioRow(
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

@Composable
private fun SettingsMetadataRow(
  label: String,
  value: String,
  isTechnicalLtr: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f).padding(end = 8.dp),
    )
    if (isTechnicalLtr) {
      HpaTechnicalTag(text = value)
    } else {
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}
