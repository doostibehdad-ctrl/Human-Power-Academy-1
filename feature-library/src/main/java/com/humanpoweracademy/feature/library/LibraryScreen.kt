package com.humanpoweracademy.feature.library

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.humanpoweracademy.core.database.repository.ReferenceDocumentSummary
import com.humanpoweracademy.core.database.repository.ReferenceRegistrySummary
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.ReferenceDocumentCategory
import com.humanpoweracademy.core.reference.ReferenceValidationStatus
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
  viewModel: LibraryViewModel,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val readErrorFa = stringResource(R.string.ref_err_read_file)
  val registryOwner = LocalActivityResultRegistryOwner.current

  val openRefLauncher =
    if (registryOwner != null) {
      rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
          scope.launch {
            val bytes = withContext(Dispatchers.IO) {
              runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes != null) viewModel.inspectBytes(bytes)
            else viewModel.showReadError(BilingualMessage(fa = readErrorFa, en = "Unable to read the selected file."))
          }
        }
      }
    } else null

  val openPkgLauncher =
    if (registryOwner != null) {
      rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
          scope.launch {
            val bytes = withContext(Dispatchers.IO) {
              runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes != null) viewModel.inspectPackageBytes(bytes)
            else viewModel.showPackageReadError(BilingualMessage(fa = readErrorFa, en = "Unable to read the selected file."))
          }
        }
      }
    } else null

  val exportJsonLauncher =
    if (registryOwner != null) {
      rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val payload = uiState.pendingExportPayload
        if (uri != null && payload != null) {
          scope.launch {
            val ok = withContext(Dispatchers.IO) {
              runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                  out.write(payload.second.toByteArray(Charsets.UTF_8))
                }
              }.isSuccess
            }
            viewModel.consumeExportResult(ok)
          }
        } else {
          viewModel.clearPendingExport()
        }
      }
    } else null

  LaunchedEffect(uiState.pendingExportPayload) {
    val payload = uiState.pendingExportPayload ?: return@LaunchedEffect
    if (exportJsonLauncher != null) exportJsonLauncher.launch(payload.first)
    else viewModel.clearPendingExport()
  }

  LibraryScreenContent(
    uiState = uiState,
    viewModel = viewModel,
    onImportPackageClick = {
      if (openPkgLauncher != null) openPkgLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
      else viewModel.showPackageReadError(BilingualMessage(fa = readErrorFa, en = "Document picker requires an active Activity host."))
    },
    onImportJsonClick = {
      if (openRefLauncher != null) openRefLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
      else viewModel.showReadError(BilingualMessage(fa = readErrorFa, en = "Document picker requires an active Activity host."))
    },
    modifier = modifier,
  )
}

@Composable
internal fun LibraryScreenContent(
  uiState: LibraryUiState,
  viewModel: LibraryViewModel,
  onImportPackageClick: () -> Unit,
  onImportJsonClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  Box(
    modifier = modifier.fillMaxSize().testTag("screen_library"),
    contentAlignment = Alignment.TopCenter,
  ) {
    val activePackageDetail = uiState.selectedPackageDetail
    when {
      uiState.showImportHistory -> {
        ImportHistoryScreen(
          history = uiState.importHistory,
          selectedEntry = uiState.selectedHistoryEntry,
          onSelectEntry = viewModel::selectHistoryEntry,
          onDismissEntry = viewModel::dismissHistoryEntry,
          onClose = viewModel::closeImportHistory,
        )
      }
      activePackageDetail != null -> {
        PackageDetailScreen(
          detail = activePackageDetail,
          loadedOriginalJson = uiState.loadedPackageJson,
          isJsonLoading = uiState.isPackageJsonLoading,
          onLoadOriginalJson = {
            viewModel.loadPackageOriginalJson(
              activePackageDetail.summary.packageId,
              activePackageDetail.summary.packageVersion,
            )
          },
          onExportOriginalJson = {
            viewModel.preparePackageExport(
              activePackageDetail.summary.packageId,
              activePackageDetail.summary.packageVersion,
            )
          },
          onToggleActive = {
            viewModel.togglePackageActive(
              activePackageDetail.summary.packageId,
              !activePackageDetail.summary.isActive,
            )
          },
          onRevalidate = { viewModel.revalidatePackage(activePackageDetail.summary.packageId) },
          onRestoreVersion = { ver -> viewModel.restorePackageVersion(activePackageDetail.summary.packageId, ver) },
          onCompareWithCurrent = { ver ->
            viewModel.comparePackageVersions(
              activePackageDetail.summary.packageId,
              ver,
              activePackageDetail.summary.packageVersion,
            )
          },
          onRequestRemove = { viewModel.requestRemovePackage(activePackageDetail.summary.packageId) },
          onClose = viewModel::closePackageDetail,
        )
      }
      else -> {
        LibraryOverviewList(
          uiState = uiState,
          viewModel = viewModel,
          isRtl = isRtl,
          onImportPackageClick = onImportPackageClick,
          onImportJsonClick = onImportJsonClick,
        )
      }
    }
  }

  uiState.packageImportPreview?.let { preview ->
    PackageImportPreviewDialog(
      previewState = preview,
      onConfirmImport = viewModel::confirmPackageImport,
      onDismiss = viewModel::dismissPackageImportPreview,
    )
  }
  uiState.packageVersionComparison?.let { cmp ->
    PackageVersionComparisonDialog(comparison = cmp, onDismiss = viewModel::dismissPackageComparison)
  }
  uiState.pendingRemovalPackageId?.let { pkgId ->
    RemovePackageConfirmDialog(
      packageId = pkgId,
      onConfirm = viewModel::confirmRemovePackage,
      onDismiss = viewModel::cancelRemovePackage,
    )
  }
  uiState.pendingDependentAction?.let { req ->
    DependentWarningConfirmDialog(
      request = req,
      onConfirm = viewModel::confirmDependentAction,
      onDismiss = viewModel::cancelDependentAction,
    )
  }

  uiState.importPreview?.let { preview ->
    ReferenceImportPreviewDialog(
      previewState = preview,
      onConfirmImport = viewModel::confirmImport,
      onDismiss = viewModel::dismissImportPreview,
    )
  }
  uiState.selectedDetail?.let { selectedDetail ->
    ReferenceDocumentDetailDialog(
      detail = selectedDetail,
      loadedOriginalJson = uiState.loadedOriginalJson,
      isJsonLoading = uiState.isJsonLoading,
      onLoadOriginalJson = {
        viewModel.loadOriginalJson(selectedDetail.summary.documentId, selectedDetail.summary.version)
      },
      onToggleActive = {
        viewModel.toggleDocumentActive(selectedDetail.summary.documentId, !selectedDetail.summary.isActive)
      },
      onRestoreVersion = { version -> viewModel.restoreVersion(selectedDetail.summary.documentId, version) },
      onCompareWithCurrent = { version ->
        viewModel.compareWithCurrent(selectedDetail.summary.documentId, version, selectedDetail.summary.version)
      },
      onRequestRemove = { viewModel.requestRemoveDocument(selectedDetail.summary.documentId) },
      onDismiss = viewModel::closeDocumentDetail,
    )
  }
  uiState.versionComparison?.let { comparison ->
    ReferenceVersionComparisonDialog(comparison = comparison, onDismiss = viewModel::dismissComparison)
  }
  uiState.pendingRemovalDocumentId?.let { pendingRemovalId ->
    RemoveReferenceConfirmDialog(
      documentId = pendingRemovalId,
      onConfirm = viewModel::confirmRemoveDocument,
      onDismiss = viewModel::cancelRemoveDocument,
    )
  }
}

@Composable
private fun LibraryOverviewList(
  uiState: LibraryUiState,
  viewModel: LibraryViewModel,
  isRtl: Boolean,
  onImportPackageClick: () -> Unit,
  onImportJsonClick: () -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("library_list"),
    contentPadding =
      PaddingValues(
        horizontal = HpaTheme.spacing.screenHorizontal,
        vertical = HpaTheme.spacing.screenVertical,
      ),
    verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sectionGap),
  ) {
    item(key = "library_header") {
      Text(
        text = stringResource(R.string.library_header_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    if (uiState.feedbackMessage != null) {
      item(key = "library_feedback") {
        HpaSurfaceCard(
          modifier = Modifier.testTag("library_feedback_banner"),
          elevatedLayer = true,
          onClick = viewModel::clearFeedbackMessage,
        ) {
          Text(
            text = if (isRtl) uiState.feedbackMessage.fa else uiState.feedbackMessage.en,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    item(key = "pkg_header") {
      Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
        HpaSectionHeader(title = stringResource(R.string.pkg_section_title), technicalCode = "CONTENT_PACKAGES")
        Text(
          text = stringResource(R.string.pkg_section_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item(key = "pkg_summary") { ContentMetricsRow(uiState.packageMetrics) }

    if (uiState.packageMetrics.orphanedProgressCount > 0) {
      item(key = "pkg_orphaned_notice") {
        NoticeBox(
          text = stringResource(R.string.pkg_orphaned_notice, uiState.packageMetrics.orphanedProgressCount),
          isError = false,
        )
      }
    }

    item(key = "pkg_actions") {
      ContentPackageActionBar(
        hasPackages = uiState.allPackages.isNotEmpty(),
        onImportPackageClick = onImportPackageClick,
        onOpenHistoryClick = viewModel::openImportHistory,
        onRevalidateAllClick = viewModel::revalidateAllPackages,
      )
    }

    if (uiState.allPackages.isEmpty()) {
      item(key = "library_curriculum_empty") {
        HpaEmptyStateCard(
          icon = Icons.Outlined.AutoStories,
          iconContentDescription = stringResource(R.string.library_header_title),
          title = stringResource(R.string.library_empty_title),
          description = stringResource(R.string.pkg_empty_list),
          technicalTag = "CONTENT_PACKAGES: ${uiState.importedPackagesCount}",
        )
      }
    } else {
      item(key = "pkg_filters") {
        PackageFilterPanel(
          filter = uiState.packageFilter,
          onSearchQueryChange = viewModel::updateSearchQuery,
          onStageFilterChange = viewModel::updateStageFilter,
          onTypeFilterChange = viewModel::updateTypeFilter,
          onLanguageFilterChange = viewModel::updateLanguageFilter,
          onActiveFilterChange = viewModel::updateActiveFilter,
          onVersionQueryChange = viewModel::updateVersionQuery,
          onDateFilterChange = viewModel::updateDateFilter,
          onSortOrderChange = viewModel::updateSortOrder,
          onClearFilters = viewModel::clearPackageFilters,
        )
      }

      item(key = "pkg_hierarchy_header") {
        HpaSectionHeader(title = stringResource(R.string.pkg_hierarchy_title), technicalCode = "ASCENT")
      }

      items(items = uiState.hierarchyStages, key = { "stage_${it.stage.stableId}" }) { node ->
        HierarchyStageCard(node = node, isRtl = isRtl)
      }

      items(items = uiState.filteredPackages, key = { "pkg_${it.packageId}" }) { pkg ->
        ContentPackageCard(pkg = pkg, onClick = { viewModel.openPackageDetail(pkg.packageId) })
      }
    }

    item(key = "reference_registry_header") {
      Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
        HpaSectionHeader(title = stringResource(R.string.ref_section_title), technicalCode = "REGISTRY")
        Text(
          text = stringResource(R.string.ref_section_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item(key = "reference_registry_summary") { ReferenceSummaryGrid(uiState.registrySummary) }

    item(key = "reference_registry_import") {
      HpaPrimaryButton(
        text = stringResource(R.string.ref_import_button),
        onClick = onImportJsonClick,
        leadingIcon = Icons.Outlined.UploadFile,
        modifier = Modifier.fillMaxWidth().testTag("ref_import_button"),
      )
    }

    if (uiState.registrySummary.activeConflicts.isNotEmpty()) {
      item(key = "reference_conflicts_banner") {
        HpaSurfaceCard(elevatedLayer = true) {
          Row(horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = stringResource(R.string.ref_conflict_banner_title), tint = MaterialTheme.colorScheme.error)
            Text(text = stringResource(R.string.ref_conflict_banner_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
          }
          Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))
          uiState.registrySummary.activeConflicts.forEach { conflict ->
            Text(text = if (isRtl) conflict.message.fa else conflict.message.en, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }

    if (uiState.documents.isEmpty()) {
      item(key = "reference_empty") {
        HpaEmptyStateCard(
          icon = Icons.Outlined.Description,
          iconContentDescription = stringResource(R.string.ref_section_title),
          title = stringResource(R.string.ref_section_title),
          description = stringResource(R.string.ref_empty_list),
        )
      }
    } else {
      items(items = uiState.documents, key = { it.documentId }) { doc ->
        ReferenceDocumentCard(document = doc, onClick = { viewModel.openDocumentDetail(doc.documentId) })
      }
    }
  }
}

@Composable
private fun ReferenceSummaryGrid(summary: ReferenceRegistrySummary) {
  Row(modifier = Modifier.fillMaxWidth().testTag("ref_summary_row"), horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
    SummaryMetricTile(stringResource(R.string.ref_stat_total), summary.totalCount.toString(), Modifier.weight(1f))
    SummaryMetricTile(stringResource(R.string.ref_stat_active), summary.activeCount.toString(), Modifier.weight(1f))
    SummaryMetricTile(stringResource(R.string.ref_stat_inactive), summary.inactiveCount.toString(), Modifier.weight(1f))
    SummaryMetricTile(stringResource(R.string.ref_stat_attention), summary.attentionRequiredCount.toString(), Modifier.weight(1f), summary.attentionRequiredCount > 0)
  }
}

@Composable
private fun SummaryMetricTile(label: String, value: String, modifier: Modifier = Modifier, isAlert: Boolean = false) {
  Column(
    modifier = modifier
      .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
      .border(HpaTheme.borders.hairline, if (isAlert) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(12.dp))
      .padding(horizontal = 8.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Text(text = value, style = MaterialTheme.typography.titleMedium, color = if (isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReferenceDocumentCard(document: ReferenceDocumentSummary, onClick: () -> Unit) {
  HpaSurfaceCard(modifier = Modifier.testTag("ref_card_${document.documentId}"), elevatedLayer = document.isActive, onClick = onClick) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(text = categoryLabel(document.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
      HpaStatusPill(text = if (document.isActive) stringResource(R.string.ref_state_active) else stringResource(R.string.ref_state_inactive), highlighted = document.isActive)
    }
    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))
    Text(text = document.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      HpaTechnicalTag(text = "v${document.version}")
      HpaTechnicalTag(text = document.documentType)
      HpaStatusPill(text = validationStatusLabel(document.validationStatus), highlighted = document.validationStatus == ReferenceValidationStatus.VALID, isError = document.validationStatus == ReferenceValidationStatus.INVALID)
      if (document.hasDependencyIssue) {
        HpaStatusPill(text = stringResource(R.string.ref_dep_issue_badge), highlighted = false, isError = true)
      }
    }
    Spacer(modifier = Modifier.height(HpaTheme.spacing.sm))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(text = stringResource(R.string.ref_updated_label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(text = formatTimestamp(document.updatedAt), style = HpaTheme.editorialText.technicalIdentifier, color = HpaTheme.semanticColors.textMuted)
      }
    }
  }
}

@Composable
internal fun HpaStatusPill(text: String, highlighted: Boolean, isError: Boolean = false) {
  val bg = when {
    isError -> MaterialTheme.colorScheme.errorContainer
    highlighted -> MaterialTheme.colorScheme.primaryContainer
    else -> MaterialTheme.colorScheme.surfaceContainerHigh
  }
  val fg = when {
    isError -> MaterialTheme.colorScheme.onErrorContainer
    highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  Surface(shape = RoundedCornerShape(8.dp), color = bg) {
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
  }
}

@Composable
internal fun categoryLabel(category: ReferenceDocumentCategory): String = when (category) {
  ReferenceDocumentCategory.EDUCATIONAL_ARCHITECTURE_REFERENCE -> stringResource(R.string.ref_cat_architecture)
  ReferenceDocumentCategory.CONTENT_SCHEMA_REFERENCE -> stringResource(R.string.ref_cat_schema)
  ReferenceDocumentCategory.EXPLICIT_OTHER_REFERENCE -> stringResource(R.string.ref_cat_other)
  ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE -> stringResource(R.string.ref_cat_package)
  ReferenceDocumentCategory.UNSUPPORTED -> stringResource(R.string.ref_cat_unsupported)
}

@Composable
internal fun validationStatusLabel(status: ReferenceValidationStatus): String = when (status) {
  ReferenceValidationStatus.VALID -> stringResource(R.string.ref_status_valid)
  ReferenceValidationStatus.VALID_WITH_WARNINGS -> stringResource(R.string.ref_status_warnings)
  ReferenceValidationStatus.INVALID -> stringResource(R.string.ref_status_invalid)
}

internal fun formatTimestamp(epochMillis: Long): String {
  if (epochMillis <= 0L) return "-"
  return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(epochMillis))
}
