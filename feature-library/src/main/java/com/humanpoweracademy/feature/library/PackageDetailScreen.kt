package com.humanpoweracademy.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.humanpoweracademy.core.database.repository.ContentPackageDetail
import com.humanpoweracademy.core.database.repository.ContentPackageVersionComparison
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaHairlineDivider
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PackageDetailScreen(
  detail: ContentPackageDetail,
  loadedOriginalJson: String?,
  isJsonLoading: Boolean,
  onLoadOriginalJson: () -> Unit,
  onExportOriginalJson: () -> Unit,
  onToggleActive: () -> Unit,
  onRevalidate: () -> Unit,
  onRestoreVersion: (String) -> Unit,
  onCompareWithCurrent: (String) -> Unit,
  onRequestRemove: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onClose)

  var selectedTab by remember { mutableIntStateOf(0) }
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  LaunchedEffect(selectedTab, detail.summary.packageVersion) {
    if (selectedTab == 4 && loadedOriginalJson == null && !isJsonLoading) {
      onLoadOriginalJson()
    }
  }

  val tabTitles =
    listOf(
      stringResource(R.string.pkg_tab_overview),
      stringResource(R.string.pkg_tab_items),
      stringResource(R.string.pkg_tab_validation),
      stringResource(R.string.pkg_tab_dependencies),
      stringResource(R.string.pkg_tab_json),
      stringResource(R.string.pkg_tab_versions),
    )

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .testTag("screen_package_detail"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.testTag("pkg_detail_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(R.string.cd_navigate_back),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.pkg_detail_title),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = detail.summary.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }
      HpaStatusPill(
        text =
          if (detail.summary.isActive) stringResource(R.string.ref_state_active)
          else stringResource(R.string.ref_state_inactive),
        highlighted = detail.summary.isActive,
      )
    }

    ScrollableTabRow(
      selectedTabIndex = selectedTab,
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
      edgePadding = 12.dp,
    ) {
      tabTitles.forEachIndexed { index, title ->
        Tab(
          selected = selectedTab == index,
          onClick = { selectedTab = index },
          modifier = Modifier.testTag("pkg_tab_$index"),
          text = { Text(text = title, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
        )
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
      when (selectedTab) {
        0 -> OverviewTab(
          detail = detail,
          onExportOriginalJson = onExportOriginalJson,
          onToggleActive = onToggleActive,
          onRevalidate = onRevalidate,
          onRequestRemove = onRequestRemove,
        )
        1 -> ItemsTab(detail = detail)
        2 -> ValidationTab(detail = detail, isRtl = isRtl)
        3 -> DependenciesTab(detail = detail, isRtl = isRtl)
        4 -> OriginalJsonTab(loadedOriginalJson = loadedOriginalJson, isJsonLoading = isJsonLoading)
        5 -> VersionsTab(
          detail = detail,
          onCompareWithCurrent = onCompareWithCurrent,
          onRestoreVersion = onRestoreVersion,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewTab(
  detail: ContentPackageDetail,
  onExportOriginalJson: () -> Unit,
  onToggleActive: () -> Unit,
  onRevalidate: () -> Unit,
  onRequestRemove: () -> Unit,
) {
  val summary = detail.summary
  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
  ) {
    if (summary.description.isNotBlank()) {
      Text(
        text = summary.description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    MetadataKeyValue(stringResource(R.string.ref_meta_doc_id), summary.packageId, isLtr = true)
    MetadataKeyValue(stringResource(R.string.ref_meta_doc_type), summary.rawPackageType, isLtr = true)
    MetadataKeyValue(stringResource(R.string.ref_meta_version), summary.packageVersion, isLtr = true)
    MetadataKeyValue(stringResource(R.string.ref_meta_schema_version), summary.schemaVersion, isLtr = true)
    MetadataKeyValue(stringResource(R.string.ref_meta_languages), summary.language, isLtr = true)
    MetadataKeyValue(stringResource(R.string.ref_meta_checksum), summary.checksum.take(18) + "…", isLtr = true)
    MetadataKeyValue(stringResource(R.string.ref_meta_storage_path), summary.storageRelativePath, isLtr = true)

    HpaHairlineDivider()

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      HpaTechnicalTag("${stringResource(R.string.pkg_count_parts)}: ${summary.counts.partsCount}")
      HpaTechnicalTag("${stringResource(R.string.pkg_count_chapters)}: ${summary.counts.chaptersCount}")
      HpaTechnicalTag("${stringResource(R.string.pkg_count_lessons)}: ${summary.counts.lessonsCount}")
      HpaTechnicalTag("${stringResource(R.string.pkg_count_scenarios)}: ${summary.counts.scenariosCount}")
      HpaTechnicalTag("${stringResource(R.string.pkg_count_practices)}: ${summary.counts.practicesCount}")
      HpaTechnicalTag("${stringResource(R.string.pkg_count_exams)}: ${summary.counts.examsCount}")
      HpaTechnicalTag("${stringResource(R.string.pkg_count_sources)}: ${summary.counts.sourcesCount}")
    }

    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

    HpaPrimaryButton(
      text = stringResource(R.string.pkg_action_export),
      onClick = onExportOriginalJson,
      leadingIcon = Icons.Outlined.Download,
      modifier = Modifier.fillMaxWidth().testTag("pkg_export_json_button"),
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
    ) {
      HpaSecondaryButton(
        text =
          if (summary.isActive) stringResource(R.string.ref_action_deactivate)
          else stringResource(R.string.ref_action_activate),
        onClick = onToggleActive,
        modifier = Modifier.weight(1f).testTag("pkg_toggle_active_button"),
      )
      HpaSecondaryButton(
        text = stringResource(R.string.pkg_action_revalidate),
        onClick = onRevalidate,
        leadingIcon = Icons.Outlined.Refresh,
        modifier = Modifier.weight(1f).testTag("pkg_revalidate_button"),
      )
    }

    TextButton(
      onClick = onRequestRemove,
      modifier = Modifier.fillMaxWidth().testTag("pkg_remove_button"),
    ) {
      Text(
        text = stringResource(R.string.pkg_action_remove),
        color = MaterialTheme.colorScheme.error,
      )
    }
  }
}

@Composable
private fun ItemsTab(detail: ContentPackageDetail) {
  if (detail.items.isEmpty()) {
    Text(
      text = stringResource(R.string.pkg_empty_list),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    return
  }
  LazyColumn(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
    items(items = detail.items, key = { it.contentId }) { item ->
      HpaSurfaceCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          HpaTechnicalTag(text = item.itemType.name)
          HpaTechnicalTag(text = item.contentId)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (item.parentId != null || item.stageId != null) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "stage=${item.stageId ?: "-"} · parent=${item.parentId ?: "-"}",
            style = HpaTheme.editorialText.technicalIdentifier,
            color = HpaTheme.semanticColors.textMuted,
          )
        }
      }
    }
  }
}

@Composable
private fun ValidationTab(detail: ContentPackageDetail, isRtl: Boolean) {
  if (detail.validations.isEmpty()) {
    Text(
      text = stringResource(R.string.ref_no_findings),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    return
  }
  LazyColumn(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
    items(items = detail.validations) { finding ->
      FindingRow(finding = finding, isRtl = isRtl)
    }
  }
}

@Composable
private fun DependenciesTab(detail: ContentPackageDetail, isRtl: Boolean) {
  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.sm),
  ) {
    if (detail.dependencies.isEmpty()) {
      Text(
        text = stringResource(R.string.ref_no_dependencies),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      detail.dependencies.forEach { dep ->
        HpaSurfaceCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            HpaTechnicalTag(text = dep.targetId)
            HpaStatusPill(
              text =
                if (dep.isSatisfied) stringResource(R.string.ref_dep_satisfied)
                else stringResource(R.string.ref_dep_issue),
              highlighted = dep.isSatisfied,
              isError = !dep.isSatisfied,
            )
          }
          val msg = dep.issueMessage
          if (msg != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = if (isRtl) msg.fa else msg.en,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }

    if (detail.dependentPackageIds.isNotEmpty()) {
      HpaHairlineDivider()
      Text(
        text = stringResource(R.string.pkg_dependent_warning_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      detail.dependentPackageIds.forEach { depId ->
        HpaTechnicalTag(text = depId)
      }
    }
  }
}

@Composable
private fun OriginalJsonTab(loadedOriginalJson: String?, isJsonLoading: Boolean) {
  if (isJsonLoading) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
  } else {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
            .border(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(10.dp))
            .padding(12.dp)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState()),
      ) {
        Text(
          text = loadedOriginalJson ?: stringResource(R.string.ref_json_unavailable),
          style = HpaTheme.editorialText.technicalIdentifier,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun VersionsTab(
  detail: ContentPackageDetail,
  onCompareWithCurrent: (String) -> Unit,
  onRestoreVersion: (String) -> Unit,
) {
  LazyColumn(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
    items(items = detail.versions, key = { it.version }) { ver ->
      HpaSurfaceCard(elevatedLayer = ver.isCurrent) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          HpaTechnicalTag(text = "v${ver.version}")
          if (ver.isCurrent) {
            HpaStatusPill(text = stringResource(R.string.ref_current_version_badge), highlighted = true)
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = formatTimestamp(ver.importedAt),
          style = HpaTheme.editorialText.technicalIdentifier,
          color = HpaTheme.semanticColors.textMuted,
        )
        if (!ver.isCurrent) {
          Spacer(modifier = Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HpaSecondaryButton(
              text = stringResource(R.string.ref_action_compare),
              onClick = { onCompareWithCurrent(ver.version) },
              modifier = Modifier.weight(1f).testTag("pkg_compare_${ver.version}"),
            )
            HpaPrimaryButton(
              text = stringResource(R.string.ref_action_restore),
              onClick = { onRestoreVersion(ver.version) },
              modifier = Modifier.weight(1f).testTag("pkg_restore_${ver.version}"),
            )
          }
        }
      }
    }
  }
}

@Composable
fun PackageVersionComparisonDialog(
  comparison: ContentPackageVersionComparison,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = stringResource(R.string.ref_compare_title),
        style = MaterialTheme.typography.titleMedium,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
      ) {
        HpaTechnicalTag(text = "v${comparison.versionA.version}  ↔  v${comparison.versionB.version}")
        if (comparison.sameChecksum) {
          NoticeBox(text = stringResource(R.string.ref_compare_same_checksum), isError = false)
        } else {
          ComparisonKeyGroup(stringResource(R.string.ref_compare_added_keys), comparison.addedTopLevelKeys)
          ComparisonKeyGroup(stringResource(R.string.ref_compare_removed_keys), comparison.removedTopLevelKeys)
          ComparisonKeyGroup(stringResource(R.string.ref_compare_modified_keys), comparison.modifiedTopLevelKeys)
          comparison.itemDiff?.let { diff ->
            HpaHairlineDivider()
            Text(
              text = stringResource(R.string.pkg_preview_diff_title),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "+${diff.addedContentIds.size} · ~${diff.modifiedContentIds.size} · -${diff.removedContentIds.size}",
              style = HpaTheme.editorialText.technicalIdentifier,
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
