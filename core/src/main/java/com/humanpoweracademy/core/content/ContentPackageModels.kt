package com.humanpoweracademy.core.content

import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.ReferenceDependencySpec
import com.humanpoweracademy.core.reference.ValidationReport

enum class ContentPackageType(val wireValue: String) {
  PART_PACKAGE("part_package"),
  CHAPTER_PACKAGE("chapter_package"),
  LESSON_PACKAGE("lesson_package"),
  ASSESSMENT_PACKAGE("assessment_package"),
  MIXED_CONTENT_PACKAGE("mixed_content_package");

  companion object {
    fun fromWireValue(value: String?): ContentPackageType? =
      entries.firstOrNull { it.wireValue == value }
  }
}

enum class ContentItemType {
  PART,
  CHAPTER,
  LESSON,
  SCENARIO,
  PRACTICE,
  EXAM,
  SOURCE,
}

enum class PackageOperationType {
  IMPORT,
  UPDATE,
  ROLLBACK,
  ACTIVATE,
  DEACTIVATE,
  REMOVE,
}

enum class PackageOperationResult {
  SUCCESS,
  BLOCKED,
  FAILED,
  CANCELLED,
}

data class PackageManifest(
  val packageId: String,
  val packageType: String,
  val packageRole: String,
  val schemaVersion: String,
  val packageVersion: String,
  val language: String,
  val title: String,
  val description: String,
  val createdAt: String,
  val contentIds: List<String>,
  val dependsOn: List<String>,
  val isUpdate: Boolean,
  val replacesPackageId: String?,
)

data class PackageCounts(
  val partsCount: Int = 0,
  val chaptersCount: Int = 0,
  val lessonsCount: Int = 0,
  val scenariosCount: Int = 0,
  val practicesCount: Int = 0,
  val examsCount: Int = 0,
  val sourcesCount: Int = 0,
) {
  val totalContentItems: Int
    get() =
      partsCount +
        chaptersCount +
        lessonsCount +
        scenariosCount +
        practicesCount +
        examsCount +
        sourcesCount
}

data class ParsedContentItem(
  val contentId: String,
  val itemType: ContentItemType,
  val parentId: String?,
  val stageId: String?,
  val orderNumber: Int,
  val title: String,
  val description: String,
  val checksumSha256: String,
  val rawJsonObject: String,
)

data class ParsedContentPackage(
  val manifest: PackageManifest,
  val resolvedPackageType: ContentPackageType?,
  val checksumSha256: String,
  val byteSize: Long,
  val counts: PackageCounts,
  val items: List<ParsedContentItem>,
  val dependencies: List<ReferenceDependencySpec>,
  val unknownCompatibleFields: List<String>,
  val originalJsonContent: String,
  val validationReport: ValidationReport,
)

data class PackageUpdateDiff(
  val existingPackageId: String,
  val existingVersion: String,
  val incomingVersion: String,
  val addedContentIds: List<String>,
  val modifiedContentIds: List<String>,
  val removedContentIds: List<String>,
  val brokenExternalReferences: List<String>,
  val compatibilityNotes: List<BilingualMessage>,
  val preservedProgressCount: Int,
  val orphanedProgressContentIds: List<String>,
)

data class ExistingPackageRef(
  val packageId: String,
  val packageVersion: String,
  val schemaVersion: String,
  val isActive: Boolean,
  val dependsOn: List<String>,
)

data class PackageValidationContext(
  val knownRegistryDocumentIds: Set<String> = emptySet(),
  val existingPackagesById: Map<String, ExistingPackageRef> = emptyMap(),
  val existingContentOwnerById: Map<String, String> = emptyMap(),
  val existingItemTypeById: Map<String, ContentItemType> = emptyMap(),
)

fun compareSemanticVersions(a: String, b: String): Int {
  val partsA = a.split('.').map { it.toIntOrNull() ?: 0 }
  val partsB = b.split('.').map { it.toIntOrNull() ?: 0 }
  val max = maxOf(partsA.size, partsB.size)
  for (i in 0 until max) {
    val va = partsA.getOrElse(i) { 0 }
    val vb = partsB.getOrElse(i) { 0 }
    if (va != vb) return va.compareTo(vb)
  }
  return a.compareTo(b)
}
