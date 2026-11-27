package com.humanpoweracademy.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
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
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun ProgressScreen(
  viewModel: ProgressViewModel,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  ProgressScreenContent(uiState = uiState, modifier = modifier)
}

@Composable
fun ProgressScreenContent(
  uiState: ProgressUiState,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize().testTag("screen_progress"),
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
      item(key = "progress_header") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
          Text(
            text = stringResource(R.string.progress_header_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }

      item(key = "progress_empty_card") {
        HpaEmptyStateCard(
          icon = Icons.Outlined.Insights,
          iconContentDescription = stringResource(R.string.progress_header_title),
          title = stringResource(R.string.progress_empty_title),
          description = stringResource(R.string.progress_empty_desc),
          technicalTag = "ANALYTICS_FOUNDATION · READY",
        )
      }

      item(key = "progress_readiness_card") {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
          HpaSectionHeader(title = stringResource(R.string.progress_foundation_title))
          HpaSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm)) {
              ReadinessRow(
                label = stringResource(R.string.settings_local_db_status_label),
                value =
                  if (uiState.localData.isDatabaseInitialized) {
                    stringResource(R.string.progress_db_ready)
                  } else {
                    stringResource(R.string.progress_db_pending)
                  },
              )
              HpaHairlineDivider()
              ReadinessRow(
                label = stringResource(R.string.progress_schema_label),
                value = "v${uiState.localData.schemaVersion}",
              )
              HpaHairlineDivider()
              ReadinessRow(
                label = stringResource(R.string.progress_packages_label),
                value = uiState.localData.importedPackagesCount.toString(),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ReadinessRow(
  label: String,
  value: String,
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
    )
    HpaTechnicalTag(text = value)
  }
}
