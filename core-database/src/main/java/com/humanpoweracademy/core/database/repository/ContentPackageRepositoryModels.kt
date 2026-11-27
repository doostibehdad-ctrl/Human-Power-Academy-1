package com.humanpoweracademy.core.database.repository

import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.content.ContentPackageType
import com.humanpoweracademy.core.content.PackageCounts
import com.humanpoweracademy.core.content.PackageOperationResult
import com.humanpoweracademy.core.content.PackageOperationType
import com.humanpoweracademy.core.content.PackageUpdateDiff
import com.humanpoweracademy.core.content.ParsedContentPackage
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.ParsedJsonDocument
import com.humanpoweracademy.core.reference.ReferenceValidationStatus
import com.humanpoweracademy.core.reference.ValidationFinding
import com.humanpoweracademy.core.reference.ValidationReport

data class ContentPackageSummary(
  val packageId: String,
  val packageType: ContentPackageType?,
  val rawPackageType: String,
  val packageRole: String,
  val schemaVersion: String,
  val packageVersion: String,
  val language: String,
  val title: String,
  val description: String,
  val createdAt: String,
  val importedAt: Long,
  val updatedAt: Long,
  val validationStatus: ReferenceValidationStatus,
  val isActive: Boolean,
  val checksum: String,
  val storageRelativePath: String,
  val counts: PackageCounts,
  val isUpdate: Boolean,
  val replacesPackageId: String?,
  val contentIds: List<String>,
  val hasDependencyIssue: Boolean,
  val stageIds: List<String>,
)

data class ContentItemSummary(
  val contentId: String,
  val packageId: String,
  val itemType: ContentItemType,
  val parentId: String?,
  val stageId: String?,
  val orderNumber: Int,
  val title: String,
  val description: String,
  val checksum: String,
  val isPackageActive: Boolean,
)

data class ContentPackageVersionRecord(
  val version: String,
  val checksum: String,
  val importedAt: Long,
  val validationStatus: ReferenceValidationStatus,
  val storageRelativePath: String,
  val byteSize: Long,
  val isCurrent: Boolean,
)

data class PackageDependencyStatusItem(
  val targetId: String,
  val requiredVersion: String?,
  val dependencyType: String,
  val isSatisfied: Boolean,
  val isCircular: Boolean,
  val issueMessage: BilingualMessage?,
)

data class ContentPackageDetail(
  val summary: ContentPackageSummary,
  val items: List<ContentItemSummary>,
  val versions: List<ContentPackageVersionRecord>,
  val dependencies: List<PackageDependencyStatusItem>,
  val dependentPackageIds: List<String>,
  val validations: List<ValidationFinding>,
)

data class ContentPackageVersionComparison(
  val packageId: String,
  val versionA: ContentPackageVersionRecord,
  val versionB: ContentPackageVersionRecord,
  val addedTopLevelKeys: List<String>,
  val removedTopLevelKeys: List<String>,
  val modifiedTopLevelKeys: List<String>,
  val sameChecksum: Boolean,
  val itemDiff: PackageUpdateDiff?,
)

data class ContentImportHistoryRecord(
  val id: Long,
  val packageId: String,
  val packageVersion: String,
  val operationType: PackageOperationType,
  val result: PackageOperationResult,
  val errorCount: Int,
  val warningCount: Int,
  val summary: BilingualMessage,
  val detailsJson: String,
  val occurredAt: Long,
)

data class UserContentProgressRecord(
  val contentId: String,
  val itemType: ContentItemType,
  val progressState: String,
  val noteText: String?,
  val scorePercent: Int?,
  val isOrphaned: Boolean,
  val updatedAt: Long,
)

sealed interface PackageInspectionOutcome {
  data class ParseError(val message: BilingualMessage) : PackageInspectionOutcome

  data class NotAContentPackage(val parsedDocument: ParsedJsonDocument) : PackageInspectionOutcome

  data class Ready(
    val parsedPackage: ParsedContentPackage,
    val existingPackage: ContentPackageSummary?,
    val updateDiff: PackageUpdateDiff?,
    val isDuplicateVersion: Boolean,
    val requiresWarningConfirmation: Boolean,
  ) : PackageInspectionOutcome
}

sealed interface ImportPackageOutcome {
  data class Imported(
    val packageId: String,
    val version: String,
    val isActive: Boolean,
    val counts: PackageCounts,
    val warningCount: Int,
    val historyEntryId: Long,
  ) : ImportPackageOutcome

  data class Updated(
    val packageId: String,
    val previousVersion: String,
    val newVersion: String,
    val isActive: Boolean,
    val counts: PackageCounts,
    val diff: PackageUpdateDiff?,
    val warningCount: Int,
    val historyEntryId: Long,
  ) : ImportPackageOutcome

  data class DuplicateDetected(
    val packageId: String,
    val version: String,
    val existingChecksum: String,
    val incomingChecksum: String,
  ) : ImportPackageOutcome

  data class UpdateConfirmationRequired(
    val parsedPackage: ParsedContentPackage,
    val existingVersion: String,
    val diff: PackageUpdateDiff?,
  ) : ImportPackageOutcome

  data class WarningConfirmationRequired(
    val parsedPackage: ParsedContentPackage,
    val diff: PackageUpdateDiff?,
  ) : ImportPackageOutcome

  data class BlockedByValidation(
    val packageId: String,
    val report: ValidationReport,
  ) : ImportPackageOutcome

  data class Failed(
    val packageId: String,
    val message: BilingualMessage,
  ) : ImportPackageOutcome
}

sealed interface PackageStateChangeOutcome {
  data class Updated(val packageId: String, val isActive: Boolean) : PackageStateChangeOutcome

  data class Blocked(val packageId: String, val message: BilingualMessage, val findings: List<ValidationFinding> = emptyList()) :
    PackageStateChangeOutcome

  data class DependentWarningRequired(
    val packageId: String,
    val activeDependentIds: List<String>,
  ) : PackageStateChangeOutcome
}

sealed interface RemovePackageOutcome {
  data class Removed(val packageId: String, val orphanedProgressCount: Int) : RemovePackageOutcome

  data class DependentWarningRequired(
    val packageId: String,
    val activeDependentIds: List<String>,
  ) : RemovePackageOutcome
}
