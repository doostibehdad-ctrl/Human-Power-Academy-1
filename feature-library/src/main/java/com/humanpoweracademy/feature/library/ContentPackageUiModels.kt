package com.humanpoweracademy.feature.library

import com.humanpoweracademy.core.content.ContentPackageType
import com.humanpoweracademy.core.content.PackageUpdateDiff
import com.humanpoweracademy.core.content.ParsedContentPackage
import com.humanpoweracademy.core.database.repository.ContentImportHistoryRecord
import com.humanpoweracademy.core.database.repository.ContentItemSummary
import com.humanpoweracademy.core.database.repository.ContentPackageDetail
import com.humanpoweracademy.core.database.repository.ContentPackageSummary
import com.humanpoweracademy.core.database.repository.ContentPackageVersionComparison
import com.humanpoweracademy.core.database.repository.ReferenceDocumentDetail
import com.humanpoweracademy.core.database.repository.ReferenceDocumentSummary
import com.humanpoweracademy.core.database.repository.ReferenceRegistrySummary
import com.humanpoweracademy.core.database.repository.ReferenceVersionComparison
import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.ParsedJsonDocument
import com.humanpoweracademy.core.reference.ValidationReport

enum class PackageSortOrder {
  NEWEST_IMPORT,
  OLDEST_IMPORT,
  VERSION_DESC,
}

enum class PackageDateFilter {
  ALL,
  LAST_7_DAYS,
  LAST_30_DAYS,
}

data class PackageFilterState(
  val searchQuery: String = "",
  val stageFilter: String? = null,
  val typeFilter: ContentPackageType? = null,
  val languageFilter: String? = null,
  val activeFilter: Boolean? = null,
  val versionQuery: String = "",
  val dateFilter: PackageDateFilter = PackageDateFilter.ALL,
  val sortOrder: PackageSortOrder = PackageSortOrder.NEWEST_IMPORT,
) {
  val hasActiveFilters: Boolean
    get() =
      searchQuery.isNotBlank() ||
        stageFilter != null ||
        typeFilter != null ||
        languageFilter != null ||
        activeFilter != null ||
        versionQuery.isNotBlank() ||
        dateFilter != PackageDateFilter.ALL
}

data class HierarchyChapterNode(
  val chapter: ContentItemSummary,
  val lessons: List<ContentItemSummary>,
)

data class HierarchyStageNode(
  val stage: AscentStage,
  val partItem: ContentItemSummary?,
  val chapters: List<HierarchyChapterNode>,
  val directLessons: List<ContentItemSummary>,
  val assessmentsCount: Int,
) {
  val totalChapters: Int
    get() = chapters.size

  val totalLessons: Int
    get() = chapters.sumOf { it.lessons.size } + directLessons.size

  val isEmptyStage: Boolean
    get() = chapters.isEmpty() && directLessons.isEmpty()
}

data class ContentLibraryMetrics(
  val totalPackages: Int = 0,
  val activePackages: Int = 0,
  val totalChapters: Int = 0,
  val totalLessons: Int = 0,
  val totalAssessmentsAndPractices: Int = 0,
  val orphanedProgressCount: Int = 0,
)

sealed interface ImportPreviewState {
  data object Parsing : ImportPreviewState

  data class Ready(
    val parsedDocument: ParsedJsonDocument,
    val existingDocument: ReferenceDocumentSummary?,
    val packageValidationReport: ValidationReport? = null,
  ) : ImportPreviewState {
    val isDuplicate: Boolean
      get() = existingDocument != null && existingDocument.version == parsedDocument.version

    val isUpdateCandidate: Boolean
      get() = existingDocument != null && existingDocument.version != parsedDocument.version
  }

  data class ParseError(val message: BilingualMessage) : ImportPreviewState
}

sealed interface PackageImportPreviewState {
  data object Parsing : PackageImportPreviewState

  data class Ready(
    val parsedPackage: ParsedContentPackage,
    val existingPackage: ContentPackageSummary?,
    val updateDiff: PackageUpdateDiff?,
    val isDuplicateVersion: Boolean,
    val requiresWarningConfirmation: Boolean,
  ) : PackageImportPreviewState {
    val isUpdateCandidate: Boolean
      get() = existingPackage != null && !isDuplicateVersion
  }

  data class ParseError(val message: BilingualMessage) : PackageImportPreviewState
}

data class DependentActionRequest(
  val packageId: String,
  val activeDependentIds: List<String>,
  val isRemoval: Boolean,
)

data class LibraryUiState(
  val importedPackagesCount: Int = 0,
  val packageMetrics: ContentLibraryMetrics = ContentLibraryMetrics(),
  val packageFilter: PackageFilterState = PackageFilterState(),
  val allPackages: List<ContentPackageSummary> = emptyList(),
  val filteredPackages: List<ContentPackageSummary> = emptyList(),
  val hierarchyStages: List<HierarchyStageNode> = emptyList(),
  val packageImportPreview: PackageImportPreviewState? = null,
  val selectedPackageDetail: ContentPackageDetail? = null,
  val loadedPackageJson: String? = null,
  val isPackageJsonLoading: Boolean = false,
  val packageVersionComparison: ContentPackageVersionComparison? = null,
  val pendingRemovalPackageId: String? = null,
  val pendingDependentAction: DependentActionRequest? = null,
  val showImportHistory: Boolean = false,
  val importHistory: List<ContentImportHistoryRecord> = emptyList(),
  val selectedHistoryEntry: ContentImportHistoryRecord? = null,
  val pendingExportPayload: Pair<String, String>? = null,
  // Phase 02 Reference Registry state preserved
  val registrySummary: ReferenceRegistrySummary = ReferenceRegistrySummary(),
  val documents: List<ReferenceDocumentSummary> = emptyList(),
  val importPreview: ImportPreviewState? = null,
  val selectedDetail: ReferenceDocumentDetail? = null,
  val loadedOriginalJson: String? = null,
  val isJsonLoading: Boolean = false,
  val versionComparison: ReferenceVersionComparison? = null,
  val pendingRemovalDocumentId: String? = null,
  val feedbackMessage: BilingualMessage? = null,
)
