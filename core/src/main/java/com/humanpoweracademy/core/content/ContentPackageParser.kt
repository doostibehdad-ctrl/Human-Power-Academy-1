package com.humanpoweracademy.core.content

import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.JsonDocumentProcessor
import com.humanpoweracademy.core.reference.ParsedJsonDocument
import com.humanpoweracademy.core.reference.ValidationReport
import java.nio.charset.StandardCharsets
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

class ContentPackageParser(
  private val jsonProcessor: JsonDocumentProcessor = JsonDocumentProcessor(),
) {

  fun parsePackage(
    parsedDocument: ParsedJsonDocument,
    rootObject: JsonObject,
    validationReport: ValidationReport,
    existingStageByItemId: Map<String, String> = emptyMap(),
  ): ParsedContentPackage {
    val manifestObj = rootObject["package_manifest"] as? JsonObject ?: JsonObject(emptyMap())
    val manifest =
      PackageManifest(
        packageId = manifestObj.stringOrNull("package_id") ?: parsedDocument.documentId,
        packageType = manifestObj.stringOrNull("package_type") ?: parsedDocument.documentType,
        packageRole = manifestObj.stringOrNull("package_role") ?: "content",
        schemaVersion =
          manifestObj.stringOrNull("schema_version")
            ?: parsedDocument.schemaMetadata?.schemaVersion
            ?: "2.0.0",
        packageVersion = manifestObj.stringOrNull("package_version") ?: parsedDocument.version,
        language =
          manifestObj.stringOrNull("language")
            ?: parsedDocument.languages.firstOrNull()
            ?: "fa",
        title = manifestObj.stringOrNull("title") ?: parsedDocument.title,
        description = manifestObj.stringOrNull("description") ?: "",
        createdAt = manifestObj.stringOrNull("created_at") ?: "",
        contentIds =
          (manifestObj["content_ids"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .orEmpty(),
        dependsOn = parsedDocument.dependencies.map { it.targetDocumentId },
        isUpdate = (manifestObj["is_update"] as? JsonPrimitive)?.booleanOrNull ?: false,
        replacesPackageId = manifestObj.stringOrNull("replaces_package_id"),
      )

    val parts = rootObject["parts"] as? JsonArray
    val chapters = rootObject["chapters"] as? JsonArray
    val lessons = rootObject["lessons"] as? JsonArray
    val scenarios = rootObject["scenarios"] as? JsonArray
    val practices = rootObject["practices"] as? JsonArray
    val exams = rootObject["exams"] as? JsonArray
    val sources = rootObject["sources"] as? JsonArray

    val stageLookup = existingStageByItemId.toMutableMap()
    val items = mutableListOf<ParsedContentItem>()

    parts?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val partId = obj.stringOrNull("part_id") ?: return@forEachIndexed
      val partNumber = (obj["part_number"] as? JsonPrimitive)?.intOrNull ?: (idx + 1)
      val stageId = resolveStageIdForPart(partId, partNumber)
      stageLookup[partId] = stageId
      items +=
        obj.toParsedItem(
          contentId = partId,
          itemType = ContentItemType.PART,
          parentId = null,
          stageId = stageId,
          orderNumber = partNumber,
        )
    }

    chapters?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val chapterId = obj.stringOrNull("chapter_id") ?: return@forEachIndexed
      val partId = obj.stringOrNull("part_id")
      val stageId = partId?.let { stageLookup[it] ?: resolveStageIdIfKnown(it) }
      if (stageId != null) {
        stageLookup[chapterId] = stageId
      }
      val chapterNumber = (obj["chapter_number"] as? JsonPrimitive)?.intOrNull ?: (idx + 1)
      items +=
        obj.toParsedItem(
          contentId = chapterId,
          itemType = ContentItemType.CHAPTER,
          parentId = partId,
          stageId = stageId,
          orderNumber = chapterNumber,
        )
    }

    lessons?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val lessonId = obj.stringOrNull("lesson_id") ?: return@forEachIndexed
      val chapterId = obj.stringOrNull("chapter_id")
      val stageId = chapterId?.let { stageLookup[it] }
      if (stageId != null) {
        stageLookup[lessonId] = stageId
      }
      val lessonNumber = (obj["lesson_number"] as? JsonPrimitive)?.intOrNull ?: (idx + 1)
      items +=
        obj.toParsedItem(
          contentId = lessonId,
          itemType = ContentItemType.LESSON,
          parentId = chapterId,
          stageId = stageId,
          orderNumber = lessonNumber,
          descriptionField = "subtitle",
        )
    }

    scenarios?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val scenarioId = obj.stringOrNull("scenario_id") ?: return@forEachIndexed
      val lessonId = obj.stringOrNull("lesson_id")
      val stageId = lessonId?.let { stageLookup[it] }
      if (stageId != null) {
        stageLookup[scenarioId] = stageId
      }
      items +=
        obj.toParsedItem(
          contentId = scenarioId,
          itemType = ContentItemType.SCENARIO,
          parentId = lessonId,
          stageId = stageId,
          orderNumber = idx + 1,
          descriptionField = "context",
        )
    }

    practices?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val practiceId = obj.stringOrNull("practice_id") ?: return@forEachIndexed
      val lessonId = obj.stringOrNull("lesson_id")
      val stageId = lessonId?.let { stageLookup[it] }
      if (stageId != null) {
        stageLookup[practiceId] = stageId
      }
      items +=
        obj.toParsedItem(
          contentId = practiceId,
          itemType = ContentItemType.PRACTICE,
          parentId = lessonId,
          stageId = stageId,
          orderNumber = idx + 1,
          descriptionField = "learning_objective",
        )
    }

    exams?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val examId = obj.stringOrNull("exam_id") ?: return@forEachIndexed
      val relatedIds =
        (obj["related_ids"] as? JsonArray)
          ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
          .orEmpty()
      val primaryParentId = relatedIds.firstOrNull()
      val stageId = relatedIds.firstNotNullOfOrNull { stageLookup[it] ?: resolveStageIdIfKnown(it) }
      if (stageId != null) {
        stageLookup[examId] = stageId
      }
      items +=
        obj.toParsedItem(
          contentId = examId,
          itemType = ContentItemType.EXAM,
          parentId = primaryParentId,
          stageId = stageId,
          orderNumber = idx + 1,
          descriptionField = "exam_type",
        )
    }

    sources?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val sourceId =
        obj.stringOrNull("source_id")
          ?: obj.stringOrNull("id")
          ?: "${manifest.packageId}_source_${idx + 1}"
      items +=
        obj.toParsedItem(
          contentId = sourceId,
          itemType = ContentItemType.SOURCE,
          parentId = null,
          stageId = null,
          orderNumber = idx + 1,
          titleField = "title",
          descriptionField = "citation",
        )
    }

    val counts =
      PackageCounts(
        partsCount = parts?.size ?: 0,
        chaptersCount = chapters?.size ?: 0,
        lessonsCount = lessons?.size ?: 0,
        scenariosCount = scenarios?.size ?: 0,
        practicesCount = practices?.size ?: 0,
        examsCount = exams?.size ?: 0,
        sourcesCount = sources?.size ?: 0,
      )

    return ParsedContentPackage(
      manifest = manifest,
      resolvedPackageType = ContentPackageType.fromWireValue(manifest.packageType),
      checksumSha256 = parsedDocument.checksumSha256,
      byteSize = parsedDocument.originalJsonContent.toByteArray(StandardCharsets.UTF_8).size.toLong(),
      counts = counts,
      items = items,
      dependencies = parsedDocument.dependencies,
      unknownCompatibleFields = parsedDocument.unknownCompatibleFields,
      originalJsonContent = parsedDocument.originalJsonContent,
      validationReport = validationReport,
    )
  }

  fun computeUpdateDiff(
    existingPackageId: String,
    existingVersion: String,
    incomingVersion: String,
    existingItems: List<ParsedContentItem>,
    incomingItems: List<ParsedContentItem>,
    existingProgressContentIds: Set<String>,
    externalChildReferencesByParentId: Map<String, List<String>> = emptyMap(),
  ): PackageUpdateDiff {
    val existingById = existingItems.associateBy { it.contentId }
    val incomingById = incomingItems.associateBy { it.contentId }

    val added = (incomingById.keys - existingById.keys).sorted()
    val removed = (existingById.keys - incomingById.keys).sorted()
    val modified =
      (existingById.keys intersect incomingById.keys)
        .filter { id -> existingById.getValue(id).checksumSha256 != incomingById.getValue(id).checksumSha256 }
        .sorted()

    val brokenRefs =
      removed.flatMap { removedId ->
        val refs = externalChildReferencesByParentId[removedId].orEmpty()
        refs.map { childRef -> "$removedId -> $childRef" }
      }.distinct().sorted()

    val orphanedProgress = removed.filter { it in existingProgressContentIds }.sorted()
    val preservedCount = existingProgressContentIds.size

    val notes = mutableListOf<BilingualMessage>()
    if (added.isNotEmpty() || modified.isNotEmpty() || removed.isNotEmpty()) {
      notes +=
        BilingualMessage(
          fa =
            "تغییرات بسته: ${added.size} مورد جدید، ${modified.size} مورد ویرایش‌شده و ${removed.size} مورد حذف‌شده.",
          en =
            "Package diff: ${added.size} added, ${modified.size} modified, ${removed.size} removed.",
        )
    } else {
      notes +=
        BilingualMessage(
          fa = "شناسه و محتوای آیتم‌ها بدون تغییر ساختاری است.",
          en = "Content item checksums match without structural changes.",
        )
    }

    if (preservedCount > 0) {
      notes +=
        BilingualMessage(
          fa =
            "سوابق یادگیری کاربر ($preservedCount مورد) بدون حذف حفظ می‌شوند.",
          en =
            "Existing user learning progress ($preservedCount records) will be preserved.",
        )
    }

    if (orphanedProgress.isNotEmpty()) {
      notes +=
        BilingualMessage(
          fa =
            "هشدار: ${orphanedProgress.size} سابقه یادگیری متعلق به شناسه‌های حذف‌شده است و به‌صورت مجزا (Orphaned) نگهداری می‌شود تا در نسخه‌های بعدی بازیابی شود.",
          en =
            "Warning: ${orphanedProgress.size} user progress records reference removed IDs and will be marked orphaned without deletion.",
        )
    }

    return PackageUpdateDiff(
      existingPackageId = existingPackageId,
      existingVersion = existingVersion,
      incomingVersion = incomingVersion,
      addedContentIds = added,
      modifiedContentIds = modified,
      removedContentIds = removed,
      brokenExternalReferences = brokenRefs,
      compatibilityNotes = notes,
      preservedProgressCount = preservedCount,
      orphanedProgressContentIds = orphanedProgress,
    )
  }

  private fun JsonObject.toParsedItem(
    contentId: String,
    itemType: ContentItemType,
    parentId: String?,
    stageId: String?,
    orderNumber: Int,
    titleField: String = "title",
    descriptionField: String = "description",
  ): ParsedContentItem {
    val raw = this.toString()
    return ParsedContentItem(
      contentId = contentId,
      itemType = itemType,
      parentId = parentId,
      stageId = stageId,
      orderNumber = orderNumber,
      title = stringOrNull(titleField) ?: contentId,
      description = stringOrNull(descriptionField) ?: "",
      checksumSha256 = jsonProcessor.sha256Hex(raw.toByteArray(StandardCharsets.UTF_8)),
      rawJsonObject = raw,
    )
  }

  private fun resolveStageIdForPart(partId: String, partNumber: Int): String =
    AscentStage.fromStableId(partId)?.stableId
      ?: AscentStage.entries.getOrNull(partNumber - 1)?.stableId
      ?: partId

  private fun resolveStageIdIfKnown(id: String): String? =
    AscentStage.fromStableId(id)?.stableId
}

private fun JsonObject.stringOrNull(key: String): String? =
  (this[key] as? JsonPrimitive)?.contentOrNull
