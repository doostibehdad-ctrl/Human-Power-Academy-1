package com.humanpoweracademy.feature.library

import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.content.compareSemanticVersions
import com.humanpoweracademy.core.database.repository.ContentItemSummary
import com.humanpoweracademy.core.database.repository.ContentPackageSummary
import com.humanpoweracademy.core.model.AscentStage

internal object ContentHierarchyMapper {

  fun filterAndSortPackages(
    packages: List<ContentPackageSummary>,
    items: List<ContentItemSummary>,
    filter: PackageFilterState,
    nowMillis: Long = System.currentTimeMillis(),
  ): List<ContentPackageSummary> {
    val query = filter.searchQuery.trim().lowercase()
    val versionFilter = filter.versionQuery.trim().lowercase()
    val dateCutoff =
      when (filter.dateFilter) {
        PackageDateFilter.ALL -> 0L
        PackageDateFilter.LAST_7_DAYS -> nowMillis - 7L * 24L * 3600L * 1000L
        PackageDateFilter.LAST_30_DAYS -> nowMillis - 30L * 24L * 3600L * 1000L
      }
    val itemTitlesByPkg = items.groupBy { it.packageId }

    val filtered =
      packages.filter { pkg ->
        val matchesStage = filter.stageFilter == null || filter.stageFilter in pkg.stageIds
        val matchesType = filter.typeFilter == null || pkg.packageType == filter.typeFilter
        val matchesLang =
          filter.languageFilter == null || pkg.language.equals(filter.languageFilter, ignoreCase = true)
        val matchesActive = filter.activeFilter == null || pkg.isActive == filter.activeFilter
        val matchesVersion =
          versionFilter.isEmpty() || pkg.packageVersion.lowercase().contains(versionFilter)
        val matchesDate = filter.dateFilter == PackageDateFilter.ALL || pkg.importedAt >= dateCutoff
        val matchesQuery =
          if (query.isEmpty()) true
          else {
            pkg.title.lowercase().contains(query) ||
              pkg.packageId.lowercase().contains(query) ||
              pkg.contentIds.any { it.lowercase().contains(query) } ||
              itemTitlesByPkg[pkg.packageId].orEmpty().any {
                it.title.lowercase().contains(query) || it.contentId.lowercase().contains(query)
              }
          }
        matchesStage && matchesType && matchesLang && matchesActive && matchesVersion && matchesDate && matchesQuery
      }

    return when (filter.sortOrder) {
      PackageSortOrder.NEWEST_IMPORT -> filtered.sortedByDescending { it.importedAt }
      PackageSortOrder.OLDEST_IMPORT -> filtered.sortedBy { it.importedAt }
      PackageSortOrder.VERSION_DESC ->
        filtered.sortedWith { a, b ->
          compareSemanticVersions(b.packageVersion, a.packageVersion)
        }
    }
  }

  fun buildHierarchyStages(
    items: List<ContentItemSummary>,
    filter: PackageFilterState,
  ): List<HierarchyStageNode> {
    val query = filter.searchQuery.trim().lowercase()
    val visibleItems =
      items.filter { item ->
        when (filter.activeFilter) {
          true -> item.isPackageActive
          false -> !item.isPackageActive
          null -> true
        }
      }

    val stagePool =
      if (filter.stageFilter != null) AscentStage.entries.filter { it.stableId == filter.stageFilter }
      else AscentStage.entries

    return stagePool.map { stage ->
      val stageItems = visibleItems.filter { it.stageId == stage.stableId }
      val partItem = stageItems.firstOrNull { it.itemType == ContentItemType.PART }
      val chapters = stageItems.filter { it.itemType == ContentItemType.CHAPTER }.sortedBy { it.orderNumber }
      val lessons = stageItems.filter { it.itemType == ContentItemType.LESSON }.sortedBy { it.orderNumber }
      val assessmentsCount =
        stageItems.count {
          it.itemType == ContentItemType.PRACTICE ||
            it.itemType == ContentItemType.EXAM ||
            it.itemType == ContentItemType.SCENARIO
        }

      val chapterIdsSet = chapters.map { it.contentId }.toSet()
      val chapterNodes =
        chapters.mapNotNull { ch ->
          val chLessons = lessons.filter { it.parentId == ch.contentId }
          if (query.isEmpty() ||
            ch.title.lowercase().contains(query) ||
            ch.contentId.lowercase().contains(query) ||
            chLessons.any { it.title.lowercase().contains(query) || it.contentId.lowercase().contains(query) }
          ) {
            HierarchyChapterNode(
              chapter = ch,
              lessons =
                if (query.isEmpty()) chLessons
                else chLessons.filter {
                  it.title.lowercase().contains(query) ||
                    it.contentId.lowercase().contains(query) ||
                    ch.title.lowercase().contains(query) ||
                    ch.contentId.lowercase().contains(query)
                },
            )
          } else {
            null
          }
        }

      val directLessons =
        lessons.filter { it.parentId == null || it.parentId !in chapterIdsSet }.let { list ->
          if (query.isEmpty()) list
          else list.filter {
            it.title.lowercase().contains(query) || it.contentId.lowercase().contains(query)
          }
        }

      HierarchyStageNode(
        stage = stage,
        partItem = partItem,
        chapters = chapterNodes,
        directLessons = directLessons,
        assessmentsCount = assessmentsCount,
      )
    }
  }
}
