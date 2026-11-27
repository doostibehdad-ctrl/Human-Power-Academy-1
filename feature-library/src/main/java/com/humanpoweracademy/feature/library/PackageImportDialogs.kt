package com.humanpoweracademy.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PackageImportPreviewDialog(
  previewState: PackageImportPreviewState,
  onConfirmImport: (confirmWarnings: Boolean, confirmUpdate: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  var warningAcknowledged by remember(previewState) { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("pkg_import_preview_dialog"),
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.pkg_preview_title),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
      ) {
        when (previewState) {
          PackageImportPreviewState.Parsing -> {
            Box(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator()
            }
          }
          is PackageImportPreviewState.ParseError -> {
            Text(
              text = if (isRtl) previewState.message.fa else previewState.message.en,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
          is PackageImportPreviewState.Ready -> {
            val pkg = previewState.parsedPackage
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = pkg.resolvedPackageType?.let { packageTypeLabel(it) } ?: pkg.manifest.packageType,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              HpaStatusPill(
                text =
                  if (previewState.isUpdateCandidate) stringResource(R.string.pkg_preview_update_badge)
                  else stringResource(R.string.pkg_preview_new_badge),
                highlighted = !previewState.isUpdateCandidate,
              )
            }

            Text(
              text = pkg.manifest.title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (pkg.manifest.description.isNotBlank()) {
              Text(
                text = pkg.manifest.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            MetadataKeyValue(stringResource(R.string.ref_meta_doc_id), pkg.manifest.packageId, isLtr = true)
            MetadataKeyValue(stringResource(R.string.ref_meta_version), pkg.manifest.packageVersion, isLtr = true)
            MetadataKeyValue(stringResource(R.string.ref_meta_schema_version), pkg.manifest.schemaVersion, isLtr = true)
            MetadataKeyValue(stringResource(R.string.ref_meta_checksum), pkg.checksumSha256.take(16) + "…", isLtr = true)

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              HpaTechnicalTag(text = "${stringResource(R.string.pkg_count_parts)}: ${pkg.counts.partsCount}")
              HpaTechnicalTag(text = "${stringResource(R.string.pkg_count_chapters)}: ${pkg.counts.chaptersCount}")
              HpaTechnicalTag(text = "${stringResource(R.string.pkg_count_lessons)}: ${pkg.counts.lessonsCount}")
              HpaTechnicalTag(text = "${stringResource(R.string.pkg_count_scenarios)}: ${pkg.counts.scenariosCount}")
              HpaTechnicalTag(text = "${stringResource(R.string.pkg_count_practices)}: ${pkg.counts.practicesCount}")
              HpaTechnicalTag(text = "${stringResource(R.string.pkg_count_exams)}: ${pkg.counts.examsCount}")
              HpaTechnicalTag(text = "${stringResource(R.string.pkg_count_sources)}: ${pkg.counts.sourcesCount}")
            }

            if (pkg.manifest.dependsOn.isNotEmpty()) {
              Text(
                text = "${stringResource(R.string.pkg_tab_dependencies)}: ${pkg.manifest.dependsOn.joinToString()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            val diff = previewState.updateDiff
            if (diff != null) {
              HpaHairlineDivider()
              Text(
                text = stringResource(R.string.pkg_preview_diff_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                HpaTechnicalTag(text = stringResource(R.string.pkg_preview_diff_added, diff.addedContentIds.size))
                HpaTechnicalTag(text = stringResource(R.string.pkg_preview_diff_modified, diff.modifiedContentIds.size))
                HpaTechnicalTag(text = stringResource(R.string.pkg_preview_diff_removed, diff.removedContentIds.size))
                HpaTechnicalTag(text = stringResource(R.string.pkg_preview_diff_preserved, diff.preservedProgressCount))
              }
              if (diff.orphanedProgressContentIds.isNotEmpty()) {
                NoticeBox(
                  text = stringResource(R.string.pkg_preview_diff_orphaned, diff.orphanedProgressContentIds.size),
                  isError = false,
                )
              }
              diff.compatibilityNotes.forEach { note ->
                Text(
                  text = if (isRtl) note.fa else note.en,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (previewState.isDuplicateVersion) {
              NoticeBox(text = stringResource(R.string.pkg_preview_duplicate_notice), isError = true)
            } else if (pkg.validationReport.errorCount > 0) {
              NoticeBox(text = stringResource(R.string.pkg_preview_blocked_errors), isError = true)
            }

            HpaHairlineDivider()
            if (pkg.validationReport.findings.isEmpty()) {
              Text(
                text = stringResource(R.string.ref_no_findings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              pkg.validationReport.findings.forEach { finding ->
                FindingRow(finding = finding, isRtl = isRtl)
              }
            }

            if (previewState.requiresWarningConfirmation &&
              pkg.validationReport.errorCount == 0 &&
              !previewState.isDuplicateVersion
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = warningAcknowledged,
                  onCheckedChange = { warningAcknowledged = it },
                  modifier = Modifier.testTag("pkg_warning_ack_checkbox"),
                )
                Text(
                  text = stringResource(R.string.pkg_preview_warning_ack),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (previewState is PackageImportPreviewState.Ready) {
        val pkg = previewState.parsedPackage
        val canProceed =
          pkg.validationReport.errorCount == 0 &&
            !previewState.isDuplicateVersion &&
            (!previewState.requiresWarningConfirmation || warningAcknowledged)

        if (!previewState.isDuplicateVersion) {
          TextButton(
            onClick = {
              onConfirmImport(
                !previewState.requiresWarningConfirmation || warningAcknowledged,
                previewState.isUpdateCandidate,
              )
            },
            enabled = canProceed,
            modifier = Modifier.testTag("pkg_confirm_import_button"),
          ) {
            Text(
              text =
                if (previewState.isUpdateCandidate) stringResource(R.string.pkg_preview_confirm_update)
                else stringResource(R.string.pkg_preview_confirm_import)
            )
          }
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("pkg_cancel_import_button"),
      ) {
        Text(text = stringResource(R.string.ref_cancel))
      }
    },
  )
}

@Composable
fun RemovePackageConfirmDialog(
  packageId: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.pkg_remove_confirm_title),
        style = MaterialTheme.typography.titleMedium,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HpaTechnicalTag(text = packageId)
        Text(
          text = stringResource(R.string.pkg_remove_confirm_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onConfirm,
        modifier = Modifier.testTag("pkg_remove_confirm_button"),
      ) {
        Text(text = stringResource(R.string.ref_confirm), color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(R.string.ref_cancel))
      }
    },
  )
}

@Composable
fun DependentWarningConfirmDialog(
  request: DependentActionRequest,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.pkg_dependent_warning_title),
        style = MaterialTheme.typography.titleMedium,
      )
    },
    text = {
      Text(
        text = stringResource(R.string.pkg_dependent_warning_body, request.activeDependentIds.joinToString()),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    confirmButton = {
      TextButton(
        onClick = onConfirm,
        modifier = Modifier.testTag("pkg_dependent_confirm_button"),
      ) {
        Text(text = stringResource(R.string.ref_confirm), color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(R.string.ref_cancel))
      }
    },
  )
}
