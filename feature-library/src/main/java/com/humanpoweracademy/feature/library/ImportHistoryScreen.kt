package com.humanpoweracademy.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.humanpoweracademy.core.content.PackageOperationResult
import com.humanpoweracademy.core.database.repository.ContentImportHistoryRecord
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun ImportHistoryScreen(
  history: List<ContentImportHistoryRecord>,
  selectedEntry: ContentImportHistoryRecord?,
  onSelectEntry: (ContentImportHistoryRecord) -> Unit,
  onDismissEntry: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .testTag("screen_import_history"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("pkg_history_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(R.string.cd_navigate_back),
        )
      }
      Text(
        text = stringResource(R.string.pkg_history_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    if (history.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        HpaEmptyStateCard(
          icon = Icons.Outlined.History,
          iconContentDescription = stringResource(R.string.pkg_history_title),
          title = stringResource(R.string.pkg_history_title),
          description = stringResource(R.string.pkg_history_empty),
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("pkg_history_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
      ) {
        items(items = history, key = { it.id }) { entry ->
          HpaSurfaceCard(
            modifier = Modifier.testTag("pkg_history_item_${entry.id}"),
            onClick = { onSelectEntry(entry) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              HpaTechnicalTag(text = "${entry.operationType.name} · ${entry.packageId}")
              HpaStatusPill(
                text = entry.result.name,
                highlighted = entry.result == PackageOperationResult.SUCCESS,
                isError = entry.result == PackageOperationResult.BLOCKED || entry.result == PackageOperationResult.FAILED,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = if (isRtl) entry.summary.fa else entry.summary.en,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              HpaTechnicalTag(text = "v${entry.packageVersion} · E:${entry.errorCount} W:${entry.warningCount}")
              Text(
                text = formatTimestamp(entry.occurredAt),
                style = HpaTheme.editorialText.technicalIdentifier,
                color = HpaTheme.semanticColors.textMuted,
              )
            }
          }
        }
      }
    }
  }

  if (selectedEntry != null) {
    OperationReportDialog(
      entry = selectedEntry,
      isRtl = isRtl,
      onDismiss = onDismissEntry,
    )
  }
}

@Composable
private fun OperationReportDialog(
  entry: ContentImportHistoryRecord,
  isRtl: Boolean,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.pkg_history_report_title),
        style = MaterialTheme.typography.titleMedium,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
      ) {
        HpaTechnicalTag(text = "${entry.operationType.name} · ${entry.result.name}")
        MetadataKeyValue(stringResource(R.string.ref_meta_doc_id), entry.packageId, isLtr = true)
        MetadataKeyValue(stringResource(R.string.ref_meta_version), entry.packageVersion, isLtr = true)
        Text(
          text = if (isRtl) entry.summary.fa else entry.summary.en,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        HpaHairlineDivider()
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
                .border(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(8.dp))
                .padding(10.dp)
                .horizontalScroll(rememberScrollState()),
          ) {
            Text(
              text = entry.detailsJson.ifBlank { "{}" },
              style = HpaTheme.editorialText.technicalIdentifier,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(R.string.ref_close))
      }
    },
  )
}
