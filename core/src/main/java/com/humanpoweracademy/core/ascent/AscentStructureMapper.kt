package com.humanpoweracademy.core.ascent

import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.ValidationFinding
import com.humanpoweracademy.core.reference.ValidationRuleClassification
import com.humanpoweracademy.core.reference.ValidationSeverity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

data class MappedAscentPart(
  val stage: AscentStage,
  val partId: String,
  val partNumber: Int,
  val persianTitle: String,
  val description: String,
  val chapterIds: List<String>,
) {
  val isEmptyUnpublishedStage: Boolean
    get() = chapterIds.isEmpty()
}

data class AscentMappingResult(
  val mappedParts: List<MappedAscentPart>,
  val findings: List<ValidationFinding>,
) {
  val hasAllSevenStagesInOrder: Boolean
    get() = mappedParts.map { it.stage } == AscentStage.entries
}

/**
 * Backward-compatible mapping layer that reads the master schema's `parts` and `part_id`
 * fields verbatim without renaming them, and maps the seven official ASCENT_* IDs to
 * [AscentStage]. Empty `chapter_ids` arrays are accepted as valid unpublished stage states.
 */
class AscentStructureMapper {

  fun mapParts(
    packageRoot: JsonObject,
    sourceDocumentId: String? = null,
    sourceDocumentVersion: String? = null,
  ): AscentMappingResult {
    val findings = mutableListOf<ValidationFinding>()
    val partsElement = packageRoot["parts"]

    if (partsElement !is JsonArray) {
      findings +=
        ValidationFinding(
          ruleId = "ASCENT_PARTS_ARRAY_MISSING",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          sourceDocumentId = sourceDocumentId,
          sourceDocumentVersion = sourceDocumentVersion,
          fieldPath = "parts",
          message =
            BilingualMessage(
              fa = "آرایه «parts» در ساختار صعود وجود ندارد.",
              en = "The 'parts' array is missing from the Ascent structure.",
            ),
        )
      return AscentMappingResult(emptyList(), findings)
    }

    val mapped = mutableListOf<MappedAscentPart>()
    val seenPartIds = mutableSetOf<String>()

    partsElement.forEachIndexed { index, element ->
      val partObj = element as? JsonObject
      if (partObj == null) {
        findings +=
          ValidationFinding(
            ruleId = "ASCENT_PART_TYPE_INVALID",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = sourceDocumentId,
            sourceDocumentVersion = sourceDocumentVersion,
            fieldPath = "parts[$index]",
            message =
              BilingualMessage(
                fa = "عضو $index در آرایه parts باید یک آبجکت معتبر باشد.",
                en = "Element at parts[$index] must be a JSON object.",
              ),
          )
        return@forEachIndexed
      }

      val partId = (partObj["part_id"] as? JsonPrimitive)?.contentOrNull
      val partNumber = (partObj["part_number"] as? JsonPrimitive)?.intOrNull
      val title = (partObj["title"] as? JsonPrimitive)?.contentOrNull ?: ""
      val description = (partObj["description"] as? JsonPrimitive)?.contentOrNull ?: ""
      val chapterIdsEl = partObj["chapter_ids"] as? JsonArray

      if (partId.isNullOrBlank()) {
        findings +=
          ValidationFinding(
            ruleId = "ASCENT_PART_ID_MISSING",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = sourceDocumentId,
            sourceDocumentVersion = sourceDocumentVersion,
            fieldPath = "parts[$index].part_id",
            message =
              BilingualMessage(
                fa = "شناسه part_id در parts[$index] وجود ندارد.",
                en = "Missing 'part_id' at parts[$index].",
              ),
          )
        return@forEachIndexed
      }

      if (!seenPartIds.add(partId)) {
        findings +=
          ValidationFinding(
            ruleId = "ASCENT_DUPLICATE_PART_ID",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = sourceDocumentId,
            sourceDocumentVersion = sourceDocumentVersion,
            fieldPath = "parts[$index].part_id",
            message =
              BilingualMessage(
                fa = "شناسه تکراری part_id یافت شد: $partId",
                en = "Duplicate 'part_id' detected: $partId",
              ),
          )
        return@forEachIndexed
      }

      val stage = AscentStage.entries.firstOrNull { it.stableId == partId }
      if (stage == null) {
        findings +=
          ValidationFinding(
            ruleId = "ASCENT_UNRECOGNIZED_STAGE_ID",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = sourceDocumentId,
            sourceDocumentVersion = sourceDocumentVersion,
            fieldPath = "parts[$index].part_id",
            message =
              BilingualMessage(
                fa = "شناسه مرحله صعود شناخته‌شده نیست: $partId",
                en = "Unrecognized Ascent stage part_id: $partId",
              ),
          )
        return@forEachIndexed
      }

      if (partNumber == null || partNumber != stage.orderIndex) {
        findings +=
          ValidationFinding(
            ruleId = "ASCENT_STAGE_ORDER_MISMATCH",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = sourceDocumentId,
            sourceDocumentVersion = sourceDocumentVersion,
            fieldPath = "parts[$index].part_number",
            message =
              BilingualMessage(
                fa =
                  "ترتیب مرحله $partId باید ${stage.orderIndex} باشد (مقدار فعلی: $partNumber).",
                en =
                  "Stage order for $partId must be ${stage.orderIndex} (found $partNumber).",
              ),
          )
      }

      val chapterIds =
        chapterIdsEl?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()

      mapped +=
        MappedAscentPart(
          stage = stage,
          partId = partId,
          partNumber = partNumber ?: stage.orderIndex,
          persianTitle = title,
          description = description,
          chapterIds = chapterIds,
        )
    }

    val missingStages = AscentStage.entries.filter { stage -> mapped.none { it.stage == stage } }
    if (missingStages.isNotEmpty()) {
      findings +=
        ValidationFinding(
          ruleId = "ASCENT_MISSING_OFFICIAL_STAGES",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          sourceDocumentId = sourceDocumentId,
          sourceDocumentVersion = sourceDocumentVersion,
          fieldPath = "parts",
          message =
            BilingualMessage(
              fa =
                "مراحل رسمی صعود کامل نیستند. موارد جاافتاده: ${missingStages.joinToString { it.stableId }}",
              en =
                "Official Ascent stages missing: ${missingStages.joinToString { it.stableId }}",
            ),
        )
    }

    if (mapped.isNotEmpty() && mapped.all { it.chapterIds.isEmpty() }) {
      findings +=
        ValidationFinding(
          ruleId = "ASCENT_EMPTY_CHAPTER_LISTS_VALID",
          classification = ValidationRuleClassification.DESCRIPTIVE,
          severity = ValidationSeverity.INFORMATION,
          sourceDocumentId = sourceDocumentId,
          sourceDocumentVersion = sourceDocumentVersion,
          fieldPath = "parts[*].chapter_ids",
          message =
            BilingualMessage(
              fa =
                "فهرست فصل‌های مراحل خالی است؛ این وضعیت به‌عنوان مرحله منتشرنشده معتبر پذیرفته شد.",
              en =
                "Stage chapter_ids arrays are empty; accepted as valid unpublished stage state.",
            ),
        )
    }

    return AscentMappingResult(
      mappedParts = mapped.sortedBy { it.partNumber },
      findings = findings,
    )
  }
}
