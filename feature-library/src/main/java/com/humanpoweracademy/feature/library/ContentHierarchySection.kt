package com.humanpoweracademy.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.humanpoweracademy.core.content.ContentPackageType
import com.humanpoweracademy.core.database.repository.ContentPackageSummary
import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.reference.ReferenceValidationStatus
import com.humanpoweracademy.core.ui.R
import com.humanpoweracademy.core.ui.components.HpaEmptyStateCard
import com.humanpoweracademy.core.ui.components.HpaPrimaryButton
import com.humanpoweracademy.core.ui.components.HpaSecondaryButton
import com.humanpoweracademy.core.ui.components.HpaSectionHeader
import com.humanpoweracademy.core.ui.components.HpaSurfaceCard
import com.humanpoweracademy.core.ui.components.HpaTechnicalTag
import com.humanpoweracademy.core.ui.theme.HpaTheme

@Composable
internal fun ContentMetricsRow(metrics: ContentLibraryMetrics) {
  Row(
    modifier = Modifier.fillMaxWidth().testTag("pkg_summary_row"),
    horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
  ) {
    MetricMiniTile(
      label = stringResource(R.string.pkg_stat_packages),
      value = metrics.totalPackages.toString(),
      modifier = Modifier.weight(1f),
    )
    MetricMiniTile(
      label = stringResource(R.string.pkg_stat_chapters),
      value = metrics.totalChapters.toString(),
      modifier = Modifier.weight(1f),
    )
    MetricMiniTile(
      label = stringResource(R.string.pkg_stat_lessons),
      value = metrics.totalLessons.toString(),
      modifier = Modifier.weight(1f),
    )
    MetricMiniTile(
      label = stringResource(R.string.pkg_stat_assessments),
      value = metrics.totalAssessmentsAndPractices.toString(),
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
internal fun ContentPackageActionBar(
  hasPackages: Boolean,
  onImportPackageClick: () -> Unit,
  onOpenHistoryClick: () -> Unit,
  onRevalidateAllClick: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
    HpaPrimaryButton(
      text = stringResource(R.string.pkg_import_button),
      onClick = onImportPackageClick,
      leadingIcon = Icons.Outlined.UploadFile,
      modifier = Modifier.fillMaxWidth().testTag("pkg_import_button"),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs),
    ) {
      HpaSecondaryButton(
        text = stringResource(R.string.pkg_history_button),
        onClick = onOpenHistoryClick,
        leadingIcon = Icons.Outlined.History,
        modifier = Modifier.weight(1f).testTag("pkg_history_button"),
      )
      if (hasPackages) {
        HpaSecondaryButton(
          text = stringResource(R.string.pkg_revalidate_all_button),
          onClick = onRevalidateAllClick,
          leadingIcon = Icons.Outlined.Refresh,
          modifier = Modifier.weight(1f).testTag("pkg_revalidate_all_button"),
        )
      }
    }
  }
}

@Composable
internal fun PackageFilterPanel(
  filter: PackageFilterState,
  onSearchQueryChange: (String) -> Unit,
  onStageFilterChange: (String?) -> Unit,
  onTypeFilterChange: (ContentPackageType?) -> Unit,
  onLanguageFilterChange: (String?) -> Unit,
  onActiveFilterChange: (Boolean?) -> Unit,
  onVersionQueryChange: (String) -> Unit,
  onDateFilterChange: (PackageDateFilter) -> Unit,
  onSortOrderChange: (PackageSortOrder) -> Unit,
  onClearFilters: () -> Unit,
) {
  HpaSurfaceCard {
    OutlinedTextField(
      value = filter.searchQuery,
      onValueChange = onSearchQueryChange,
      placeholder = { Text(stringResource(R.string.pkg_search_hint)) },
      leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("pkg_search_input"),
    )

    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

    OutlinedTextField(
      value = filter.versionQuery,
      onValueChange = onVersionQueryChange,
      placeholder = { Text(stringResource(R.string.pkg_filter_version_hint)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("pkg_version_filter_input"),
    )

    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

    // Stage Filter row
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = filter.stageFilter == null,
        onClick = { onStageFilterChange(null) },
        label = { Text(stringResource(R.string.pkg_filter_stage_all)) },
      )
      AscentStage.entries.forEach { stage ->
        FilterChip(
          selected = filter.stageFilter == stage.stableId,
          onClick = {
            onStageFilterChange(if (filter.stageFilter == stage.stableId) null else stage.stableId)
          },
          label = { Text(stage.orderIndex.toString() + " · " + stage.stableId.removePrefix("ASCENT_")) },
        )
      }
    }

    // Type + Language + Status + Date + Sort filters
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = filter.typeFilter == null,
        onClick = { onTypeFilterChange(null) },
        label = { Text(stringResource(R.string.pkg_filter_type_all)) },
      )
      ContentPackageType.entries.forEach { type ->
        FilterChip(
          selected = filter.typeFilter == type,
          onClick = { onTypeFilterChange(if (filter.typeFilter == type) null else type) },
          label = { Text(packageTypeLabel(type)) },
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = filter.activeFilter == null,
        onClick = { onActiveFilterChange(null) },
        label = { Text(stringResource(R.string.pkg_filter_status_all)) },
      )
      FilterChip(
        selected = filter.activeFilter == true,
        onClick = { onActiveFilterChange(true) },
        label = { Text(stringResource(R.string.pkg_filter_status_active)) },
      )
      FilterChip(
        selected = filter.activeFilter == false,
        onClick = { onActiveFilterChange(false) },
        label = { Text(stringResource(R.string.pkg_filter_status_inactive)) },
      )
      FilterChip(
        selected = filter.languageFilter == null,
        onClick = { onLanguageFilterChange(null) },
        label = { Text(stringResource(R.string.pkg_filter_lang_all)) },
      )
      FilterChip(
        selected = filter.languageFilter == "fa",
        onClick = { onLanguageFilterChange("fa") },
        label = { Text("FA") },
      )
      FilterChip(
        selected = filter.languageFilter == "en",
        onClick = { onLanguageFilterChange("en") },
        label = { Text("EN") },
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = filter.dateFilter == PackageDateFilter.ALL,
        onClick = { onDateFilterChange(PackageDateFilter.ALL) },
        label = { Text(stringResource(R.string.pkg_filter_date_all)) },
      )
      FilterChip(
        selected = filter.dateFilter == PackageDateFilter.LAST_7_DAYS,
        onClick = { onDateFilterChange(PackageDateFilter.LAST_7_DAYS) },
        label = { Text(stringResource(R.string.pkg_filter_date_7d)) },
      )
      FilterChip(
        selected = filter.dateFilter == PackageDateFilter.LAST_30_DAYS,
        onClick = { onDateFilterChange(PackageDateFilter.LAST_30_DAYS) },
        label = { Text(stringResource(R.string.pkg_filter_date_30d)) },
      )
      FilterChip(
        selected = filter.sortOrder == PackageSortOrder.NEWEST_IMPORT,
        onClick = { onSortOrderChange(PackageSortOrder.NEWEST_IMPORT) },
        label = { Text(stringResource(R.string.pkg_sort_newest)) },
      )
      FilterChip(
        selected = filter.sortOrder == PackageSortOrder.OLDEST_IMPORT,
        onClick = { onSortOrderChange(PackageSortOrder.OLDEST_IMPORT) },
        label = { Text(stringResource(R.string.pkg_sort_oldest)) },
      )
      FilterChip(
        selected = filter.sortOrder == PackageSortOrder.VERSION_DESC,
        onClick = { onSortOrderChange(PackageSortOrder.VERSION_DESC) },
        label = { Text(stringResource(R.string.pkg_sort_version)) },
      )
      if (filter.hasActiveFilters) {
        FilterChip(
          selected = false,
          onClick = onClearFilters,
          label = { Text("✕") },
        )
      }
    }
  }
}

@Composable
internal fun HierarchyStageCard(
  node: HierarchyStageNode,
  isRtl: Boolean,
) {
  var expanded by remember(node.stage.stableId) { mutableStateOf(!node.isEmptyStage) }

  HpaSurfaceCard(
    modifier = Modifier.testTag("hierarchy_stage_${node.stage.stableId}"),
    elevatedLayer = !node.isEmptyStage,
    onClick = { expanded = !expanded },
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        HpaTechnicalTag(text = node.stage.stableId)
        Text(
          text = node.partItem?.title ?: if (isRtl) node.stage.persianTitle else node.stage.englishTitle,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      HpaTechnicalTag(
        text = stringResource(R.string.pkg_hierarchy_chapters_count, node.totalChapters, node.totalLessons)
      )
    }

    if (expanded) {
      Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))
      if (node.isEmptyStage) {
        Text(
          text = stringResource(R.string.pkg_hierarchy_empty_stage),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(HpaTheme.spacing.xs)) {
          node.chapters.forEach { chapterNode ->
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
                Text(
                  text = chapterNode.chapter.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.weight(1f),
                )
                HpaTechnicalTag(text = chapterNode.chapter.contentId)
              }
              chapterNode.lessons.forEach { lesson ->
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "• ${lesson.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                  )
                  HpaTechnicalTag(text = lesson.contentId)
                }
              }
            }
          }
          node.directLessons.forEach { lesson ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "• ${lesson.title}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              HpaTechnicalTag(text = lesson.contentId)
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ContentPackageCard(
  pkg: ContentPackageSummary,
  onClick: () -> Unit,
) {
  HpaSurfaceCard(
    modifier = Modifier.testTag("pkg_card_${pkg.packageId}"),
    elevatedLayer = pkg.isActive,
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = pkg.packageType?.let { packageTypeLabel(it) } ?: pkg.rawPackageType,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.weight(1f),
      )
      HpaStatusPill(
        text =
          if (pkg.isActive) stringResource(R.string.ref_state_active)
          else stringResource(R.string.ref_state_inactive),
        highlighted = pkg.isActive,
      )
    }

    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

    Text(
      text = pkg.title,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )

    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      HpaTechnicalTag(text = pkg.packageId)
      HpaTechnicalTag(text = "v${pkg.packageVersion}")
      HpaTechnicalTag(text = pkg.language.uppercase())
      HpaStatusPill(
        text = validationStatusLabel(pkg.validationStatus),
        highlighted = pkg.validationStatus == ReferenceValidationStatus.VALID,
        isError = pkg.validationStatus == ReferenceValidationStatus.INVALID,
      )
      if (pkg.hasDependencyIssue) {
        HpaStatusPill(
          text = stringResource(R.string.ref_dep_issue_badge),
          highlighted = false,
          isError = true,
        )
      }
    }

    Spacer(modifier = Modifier.height(HpaTheme.spacing.xs))

    Text(
      text =
        "${pkg.counts.partsCount}P · ${pkg.counts.chaptersCount}C · ${pkg.counts.lessonsCount}L · ${pkg.counts.practicesCount}Pr · ${pkg.counts.examsCount}Ex",
      style = HpaTheme.editorialText.technicalIdentifier,
      color = HpaTheme.semanticColors.textMuted,
    )
  }
}

@Composable
internal fun MetricMiniTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(12.dp))
        .border(HpaTheme.borders.hairline, HpaTheme.semanticColors.surfaceHairline, RoundedCornerShape(12.dp))
        .padding(horizontal = 8.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
internal fun packageTypeLabel(type: ContentPackageType): String =
  when (type) {
    ContentPackageType.PART_PACKAGE -> stringResource(R.string.pkg_type_part)
    ContentPackageType.CHAPTER_PACKAGE -> stringResource(R.string.pkg_type_chapter)
    ContentPackageType.LESSON_PACKAGE -> stringResource(R.string.pkg_type_lesson)
    ContentPackageType.ASSESSMENT_PACKAGE -> stringResource(R.string.pkg_type_assessment)
    ContentPackageType.MIXED_CONTENT_PACKAGE -> stringResource(R.string.pkg_type_mixed)
  }
