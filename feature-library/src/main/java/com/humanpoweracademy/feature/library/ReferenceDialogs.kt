package com.humanpoweracademy.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.humanpoweracademy.core.database.repository.ReferenceDocumentDetail
import com.humanpoweracademy.core.database.repository.ReferenceVersionComparison
import com.humanpoweracademy.core.reference.ReferenceDocumentCategory
import com.humanpoweracademy.core.reference.ValidationFinding
import com.humanpoweracademy.core.reference.ValidationSeverity
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
fun ReferenceImportPreviewDialog(
  previewState: ImportPreviewState,
  onConfirmImport: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.ref_preview_title),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
      ) {
        when (previewState) {
          ImportPreviewState.Parsing -> {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
          is ImportPreviewState.ParseError -> {
            Text(
              text = if (isRtl) previewState.message.fa else previewState.message.en,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
          is ImportPreviewState.Ready -> {
            val doc = previewState.parsedDocument
            Text(
              text = categoryLabel(doc.category),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = doc.title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            MetadataKeyValue(stringResource(R.string.ref_meta_doc_id), doc.documentId, isLtr = true)
            MetadataKeyValue(stringResource(R.string.ref_meta_version), doc.version, isLtr = true)
            MetadataKeyValue(
              stringResource(R.string.ref_meta_checksum),
              doc.checksumSha256.take(16) + "…",
              isLtr = true,
            )

            if (doc.category == ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE) {
              NoticeBox(
                text = stringResource(R.string.ref_preview_package_notice),
                isError = false,
              )
            } else if (previewState.isDuplicate) {
              NoticeBox(
                text = stringResource(R.string.ref_preview_duplicate_notice),
                isError = true,
              )
            } else if (previewState.isUpdateCandidate) {
              NoticeBox(
                text = stringResource(R.string.ref_preview_update_notice),
                isError = false,
              )
            }

            val allFindings =
              (previewState.packageValidationReport?.findings ?: doc.validationReport.findings)
            HpaHairlineDivider()
            if (allFindings.isEmpty()) {
              Text(
                text = stringResource(R.string.ref_no_findings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              allFindings.forEach { finding ->
                FindingRow(finding = finding, isRtl = isRtl)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (previewState is ImportPreviewState.Ready) {
        val doc = previewState.parsedDocument
        val canRegister =
          doc.category != ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE &&
            doc.category != ReferenceDocumentCategory.UNSUPPORTED &&
            doc.validationReport.isAcceptable &&
            !previewState.isDuplicate
        if (canRegister) {
          TextButton(
            onClick = { onConfirmImport(previewState.isUpdateCandidate) },
            modifier = Modifier.testTag("ref_preview_confirm_button"),
          ) {
            Text(
              text =
                if (previewState.isUpdateCandidate) {
                  stringResource(R.string.ref_preview_confirm_update)
                } else {
                  stringResource(R.string.ref_preview_confirm_import)
                }
            )
          }
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(R.string.ref_close))
      }
    },
  )
}

@Composable
fun ReferenceDocumentDetailDialog(
  detail: ReferenceDocumentDetail,
  loadedOriginalJson: String?,
  isJsonLoading: Boolean,
  onLoadOriginalJson: () -> Unit,
  onToggleActive: () -> Unit,
  onRestoreVersion: (String) -> Unit,
  onCompareWithCurrent: (String) -> Unit,
  onRequestRemove: () -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  LaunchedEffect(selectedTab, detail.summary.version) {
    if (selectedTab == 3 && loadedOriginalJson == null && !isJsonLoading) {
      onLoadOriginalJson()
    }
  }

  val tabTitles =
    listOf(
      stringResource(R.string.ref_tab_overview),
      stringResource(R.string.ref_tab_validation),
      stringResource(R.string.ref_tab_dependencies),
      stringResource(R.string.ref_tab_json),
      stringResource(R.string.ref_tab_versions),
    )

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.ref_detail_title),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = detail.summary.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        ScrollableTabRow(
          selectedTabIndex = selectedTab,
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
          edgePadding = 0.dp,
        ) {
          tabTitles.forEachIndexed { index, title ->
            Tab(
              selected = selectedTab == index,
              onClick = { selectedTab = index },
              modifier = Modifier.testTag("ref_tab_$index"),
              text = {
                Text(
                  text = title,
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                )
              },
            )
          }
        }

        Spacer(modifier = Modifier.height(HpaTheme.spacing.sm))

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 180.dp, max = 360.dp)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
        ) {
          when (selectedTab) {
            0 -> OverviewTab(detail = detail, onToggleActive = onToggleActive, onRequestRemove = onRequestRemove)
            1 -> ValidationTab(findings = detail.validations, isRtl = isRtl)
            2 -> DependenciesTab(detail = detail, isRtl = isRtl)
            3 ->
              OriginalJsonTab(
                jsonText = loadedOriginalJson,
                isLoading = isJsonLoading,
              )
            4 ->
              VersionsTab(
                detail = detail,
                onRestoreVersion = onRestoreVersion,
                onCompareWithCurrent = onCompareWithCurrent,
              )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("ref_detail_close_button"),
      ) {
        Text(text = stringResource(R.string.ref_close))
      }
    },
  )
}

@Composable
private fun OverviewTab(
  detail: ReferenceDocumentDetail,
  onToggleActive: () -> Unit,
  onRequestRemove: () -> Unit,
) {
  val doc = detail.summary
  MetadataKeyValue(stringResource(R.string.ref_meta_doc_id), doc.documentId, isLtr = true)
  MetadataKeyValue(stringResource(R.string.ref_meta_doc_type), doc.documentType, isLtr = true)
  MetadataKeyValue(stringResource(R.string.ref_meta_version), doc.version, isLtr = true)
  MetadataKeyValue(
    stringResource(R.string.ref_meta_languages),
    doc.languages.joinToString(", ").ifBlank { "-" },
    isLtr = true,
  )
  MetadataKeyValue(stringResource(R.string.ref_meta_checksum), doc.checksum.take(20) + "…", isLtr = true)
  doc.formatName?.let { formatName ->
    MetadataKeyValue(stringResource(R.string.ref_meta_format_name), formatName, isLtr = true)
  }
  doc.schemaVersion?.let { schemaVersion ->
    MetadataKeyValue(stringResource(R.string.ref_meta_schema_version), schemaVersion, isLtr = true)
  }
  doc.templateType?.let { templateType ->
    MetadataKeyValue(stringResource(R.string.ref_meta_template_type), templateType, isLtr = true)
  }
  MetadataKeyValue(stringResource(R.string.ref_meta_storage_path), doc.storageRelativePath, isLtr = true)

  Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
  ) {
    HpaPrimaryButton(
      text =
        if (doc.isActive) stringResource(R.string.ref_action_deactivate)
        else stringResource(R.string.ref_action_activate),
      onClick = onToggleActive,
      modifier = Modifier.weight(1f).testTag("ref_toggle_active_button"),
    )
    HpaSecondaryButton(
      text = stringResource(R.string.ref_action_remove),
      onClick = onRequestRemove,
      modifier = Modifier.weight(1f).testTag("ref_remove_button"),
    )
  }
}

@Composable
private fun ValidationTab(
  findings: List<ValidationFinding>,
  isRtl: Boolean,
) {
  if (findings.isEmpty()) {
    Text(
      text = stringResource(R.string.ref_no_findings),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  } else {
    findings.forEach { finding ->
      FindingRow(finding = finding, isRtl = isRtl)
    }
  }
}

@Composable
private fun DependenciesTab(
  detail: ReferenceDocumentDetail,
  isRtl: Boolean,
) {
  if (detail.dependencies.isEmpty()) {
    Text(
      text = stringResource(R.string.ref_no_dependencies),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  } else {
    detail.dependencies.forEach { dep ->
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
            .border(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          HpaTechnicalTag(text = dep.targetDocumentId)
          HpaStatusPill(
            text =
              if (dep.isSatisfied) stringResource(R.string.ref_dep_satisfied)
              else stringResource(R.string.ref_dep_issue),
            highlighted = dep.isSatisfied,
            isError = !dep.isSatisfied,
          )
        }
        val issue = dep.issueMessage
        if (issue != null) {
          Text(
            text = if (isRtl) issue.fa else issue.en,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

@Composable
private fun OriginalJsonTab(
  jsonText: String?,
  isLoading: Boolean,
) {
  when {
    isLoading -> {
      Text(
        text = stringResource(R.string.ref_json_loading),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    jsonText == null -> {
      Text(
        text = stringResource(R.string.ref_json_unavailable),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    else -> {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(10.dp))
              .border(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(10.dp))
              .horizontalScroll(rememberScrollState())
              .padding(10.dp)
              .testTag("ref_original_json_viewer"),
        ) {
          Text(
            text = jsonText.take(24_000),
            style = HpaTheme.editorialText.technicalIdentifier,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

@Composable
private fun VersionsTab(
  detail: ReferenceDocumentDetail,
  onRestoreVersion: (String) -> Unit,
  onCompareWithCurrent: (String) -> Unit,
) {
  detail.versions.forEach { version ->
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
          .border(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(10.dp))
          .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HpaTechnicalTag(text = "v${version.version}")
        if (version.isCurrent) {
          HpaStatusPill(
            text = stringResource(R.string.ref_current_version_badge),
            highlighted = true,
          )
        }
      }
      MetadataKeyValue(
        label = stringResource(R.string.ref_meta_checksum),
        value = version.checksum.take(14) + "…",
        isLtr = true,
      )
      if (!version.isCurrent) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TextButton(
            onClick = { onCompareWithCurrent(version.version) },
            modifier = Modifier.testTag("ref_compare_${version.version}"),
          ) {
            Text(text = stringResource(R.string.ref_action_compare))
          }
          TextButton(
            onClick = { onRestoreVersion(version.version) },
            modifier = Modifier.testTag("ref_restore_${version.version}"),
          ) {
            Text(text = stringResource(R.string.ref_action_restore))
          }
        }
      }
    }
  }
}

@Composable
fun ReferenceVersionComparisonDialog(
  comparison: ReferenceVersionComparison,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.ref_compare_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
      ) {
        HpaTechnicalTag(
          text = "v${comparison.versionA.version} vs v${comparison.versionB.version}",
        )
        if (comparison.sameChecksum) {
          Text(
            text = stringResource(R.string.ref_compare_same_checksum),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          ComparisonKeyGroup(
            label = stringResource(R.string.ref_compare_added_keys),
            keys = comparison.addedTopLevelKeys,
          )
          ComparisonKeyGroup(
            label = stringResource(R.string.ref_compare_removed_keys),
            keys = comparison.removedTopLevelKeys,
          )
          ComparisonKeyGroup(
            label = stringResource(R.string.ref_compare_modified_keys),
            keys = comparison.modifiedTopLevelKeys,
          )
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

@Composable
fun RemoveReferenceConfirmDialog(
  documentId: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.ref_remove_confirm_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HpaTechnicalTag(text = documentId)
        Text(
          text = stringResource(R.string.ref_remove_confirm_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = onConfirm,
        modifier = Modifier.testTag("ref_remove_confirm_button"),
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
internal fun ComparisonKeyGroup(
  label: String,
  keys: List<String>,
) {
  val none = stringResource(R.string.ref_compare_none)
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Text(
        text = if (keys.isEmpty()) none else keys.joinToString(", "),
        style = HpaTheme.editorialText.technicalIdentifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
internal fun FindingRow(
  finding: ValidationFinding,
  isRtl: Boolean,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
        .border(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(10.dp))
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      HpaTechnicalTag(text = finding.classification.name)
      HpaStatusPill(
        text = finding.severity.name,
        highlighted = finding.severity == ValidationSeverity.INFORMATION,
        isError = finding.severity == ValidationSeverity.ERROR,
      )
    }
    Text(
      text = if (isRtl) finding.message.fa else finding.message.en,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    val path = finding.fieldPath
    if (path != null) {
      HpaTechnicalTag(text = path)
    }
  }
}

@Composable
internal fun NoticeBox(
  text: String,
  isError: Boolean,
) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(
          color =
            if (isError) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
          shape = RoundedCornerShape(10.dp),
        )
        .padding(10.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color =
        if (isError) MaterialTheme.colorScheme.onErrorContainer
        else MaterialTheme.colorScheme.onPrimaryContainer,
    )
  }
}

@Composable
internal fun MetadataKeyValue(
  label: String,
  value: String,
  isLtr: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f).padding(end = 8.dp),
    )
    if (isLtr) {
      HpaTechnicalTag(text = value)
    } else {
      Text(
        text = value,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
