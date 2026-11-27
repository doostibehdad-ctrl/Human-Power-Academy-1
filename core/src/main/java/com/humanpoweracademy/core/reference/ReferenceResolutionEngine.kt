package com.humanpoweracademy.core.reference

import com.humanpoweracademy.core.ascent.AscentStructureMapper
import com.humanpoweracademy.core.content.PackageValidationContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

data class ActiveReferenceInput(
  val documentId: String,
  val version: String,
  val category: ReferenceDocumentCategory,
  val rootObject: JsonObject,
)

data class ResolvedValidationRule(
  val ruleId: String,
  val classification: ValidationRuleClassification,
  val sourceDocumentId: String,
  val sourceDocumentVersion: String,
  val targetPath: String,
  val summary: String,
)

data class ReferenceConflict(
  val ruleKey: String,
  val sourceDocumentA: String,
  val valueA: String,
  val sourceDocumentB: String,
  val valueB: String,
  val message: BilingualMessage,
)

data class ExpectedStageSpec(
  val id: String,
  val order: Int,
  val nameEn: String,
  val nameFa: String,
)

data class ResolvedSchemaContract(
  val sourceDocumentId: String,
  val sourceVersion: String,
  val schemaVersion: String,
  val manifestRequiredFields: List<String>,
  val allowedPackageTypes: List<String>,
  val partRequiredFields: List<String>,
  val partFieldTypes: Map<String, String>,
  val ignoreUnknownCompatibleFields: Boolean,
)

data class ReferenceResolutionResult(
  val activeDocumentIds: List<String>,
  val rules: List<ResolvedValidationRule>,
  val schemaContract: ResolvedSchemaContract?,
  val expectedAscentStages: List<ExpectedStageSpec>,
  val conflicts: List<ReferenceConflict>,
) {
  val hasConflicts: Boolean
    get() = conflicts.isNotEmpty()
}

/**
 * Deterministic Reference Resolution Engine for HUMAN POWER ACADEMY.
 *
 * Extracts explicit machine-readable structural requirements from active references with full
 * source traceability, keeps descriptive educational prose out of hard validation rules, and
 * detects/reports conflicts across active references without silently picking one.
 */
class ReferenceResolutionEngine(
  private val ascentMapper: AscentStructureMapper = AscentStructureMapper(),
) {
  private val packageSchemaValidator = ContentPackageSchemaValidator()

  fun resolve(activeDocuments: List<ActiveReferenceInput>): ReferenceResolutionResult {
    val rules = mutableListOf<ResolvedValidationRule>()
    val conflicts = mutableListOf<ReferenceConflict>()

    val schemaContracts = mutableListOf<ResolvedSchemaContract>()
    val archStageSpecs = mutableListOf<Pair<String, List<ExpectedStageSpec>>>()

    activeDocuments.forEach { doc ->
      when (doc.category) {
        ReferenceDocumentCategory.CONTENT_SCHEMA_REFERENCE -> {
          val contract = extractSchemaContract(doc, rules)
          if (contract != null) {
            schemaContracts += contract
          }
        }
        ReferenceDocumentCategory.EDUCATIONAL_ARCHITECTURE_REFERENCE -> {
          val stages = extractArchitectureRules(doc, rules)
          if (stages.isNotEmpty()) {
            archStageSpecs += doc.documentId to stages
          }
        }
        ReferenceDocumentCategory.EXPLICIT_OTHER_REFERENCE -> {
          rules +=
            ResolvedValidationRule(
              ruleId = "OTHER_REF_REGISTERED_${doc.documentId}",
              classification = ValidationRuleClassification.DESCRIPTIVE,
              sourceDocumentId = doc.documentId,
              sourceDocumentVersion = doc.version,
              targetPath = "$",
              summary = "Registered supplementary reference ${doc.documentId}",
            )
        }
        else -> Unit
      }
    }

    // Detect conflicts between active Content Schema references
    if (schemaContracts.size > 1) {
      val baseline = schemaContracts.first()
      schemaContracts.drop(1).forEach { candidate ->
        if (baseline.schemaVersion != candidate.schemaVersion) {
          conflicts +=
            ReferenceConflict(
              ruleKey = "schema_version",
              sourceDocumentA = baseline.sourceDocumentId,
              valueA = baseline.schemaVersion,
              sourceDocumentB = candidate.sourceDocumentId,
              valueB = candidate.schemaVersion,
              message =
                BilingualMessage(
                  fa =
                    "تعارض نسخه اسکیما میان دو مرجع فعال ${baseline.sourceDocumentId} (${baseline.schemaVersion}) و ${candidate.sourceDocumentId} (${candidate.schemaVersion}).",
                  en =
                    "Schema version conflict between active references ${baseline.sourceDocumentId} (${baseline.schemaVersion}) and ${candidate.sourceDocumentId} (${candidate.schemaVersion}).",
                ),
            )
        }
        if (baseline.manifestRequiredFields.toSet() != candidate.manifestRequiredFields.toSet()) {
          conflicts +=
            ReferenceConflict(
              ruleKey = "package_manifest.required_fields",
              sourceDocumentA = baseline.sourceDocumentId,
              valueA = baseline.manifestRequiredFields.joinToString(),
              sourceDocumentB = candidate.sourceDocumentId,
              valueB = candidate.manifestRequiredFields.joinToString(),
              message =
                BilingualMessage(
                  fa =
                    "تعارض فیلدهای الزامی مانیفست میان ${baseline.sourceDocumentId} و ${candidate.sourceDocumentId}.",
                  en =
                    "Manifest required_fields conflict between ${baseline.sourceDocumentId} and ${candidate.sourceDocumentId}.",
                ),
            )
        }
        if (baseline.allowedPackageTypes.toSet() != candidate.allowedPackageTypes.toSet()) {
          conflicts +=
            ReferenceConflict(
              ruleKey = "package_manifest.package_type_allowed",
              sourceDocumentA = baseline.sourceDocumentId,
              valueA = baseline.allowedPackageTypes.joinToString(),
              sourceDocumentB = candidate.sourceDocumentId,
              valueB = candidate.allowedPackageTypes.joinToString(),
              message =
                BilingualMessage(
                  fa =
                    "تعارض انواع بسته مجاز میان ${baseline.sourceDocumentId} و ${candidate.sourceDocumentId}.",
                  en =
                    "Allowed package_type conflict between ${baseline.sourceDocumentId} and ${candidate.sourceDocumentId}.",
                ),
            )
        }
      }
    }

    // Detect conflicts between active Educational Architecture references
    if (archStageSpecs.size > 1) {
      val (baseDocId, baseStages) = archStageSpecs.first()
      archStageSpecs.drop(1).forEach { (otherDocId, otherStages) ->
        val baseIds = baseStages.map { it.id to it.order }
        val otherIds = otherStages.map { it.id to it.order }
        if (baseIds != otherIds) {
          conflicts +=
            ReferenceConflict(
              ruleKey = "ascent_stages",
              sourceDocumentA = baseDocId,
              valueA = baseIds.joinToString(),
              sourceDocumentB = otherDocId,
              valueB = otherIds.joinToString(),
              message =
                BilingualMessage(
                  fa = "تعارض ساختار مراحل صعود میان $baseDocId و $otherDocId.",
                  en = "Ascent stage definition conflict between $baseDocId and $otherDocId.",
                ),
            )
        }
      }
    }

    val resolvedContract = if (conflicts.isEmpty()) schemaContracts.firstOrNull() else null
    val resolvedStages =
      if (conflicts.isEmpty()) archStageSpecs.firstOrNull()?.second.orEmpty() else emptyList()

    return ReferenceResolutionResult(
      activeDocumentIds = activeDocuments.map { it.documentId },
      rules = rules,
      schemaContract = resolvedContract,
      expectedAscentStages = resolvedStages,
      conflicts = conflicts,
    )
  }

  /**
   * Validates a content package JSON against resolved active references.
   * Designed both for Phase 02 fixture validation and Phase 03 Content Package Importer.
   */
  fun validateContentPackage(
    packageRoot: JsonObject,
    resolution: ReferenceResolutionResult,
    knownRegistryDocumentIds: Set<String> = emptySet(),
    packageContext: PackageValidationContext = PackageValidationContext(knownRegistryDocumentIds = knownRegistryDocumentIds),
    requireActiveDependencies: Boolean = false,
  ): ValidationReport {
    val findings = mutableListOf<ValidationFinding>()
    val effectiveContext =
      if (knownRegistryDocumentIds.isNotEmpty()) {
        packageContext.copy(
          knownRegistryDocumentIds = packageContext.knownRegistryDocumentIds + knownRegistryDocumentIds
        )
      } else {
        packageContext
      }

    if (resolution.hasConflicts) {
      resolution.conflicts.forEach { conflict ->
        findings +=
          ValidationFinding(
            ruleId = "ACTIVE_REFERENCE_CONFLICT_${conflict.ruleKey.uppercase()}",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = conflict.sourceDocumentA,
            fieldPath = conflict.ruleKey,
            message = conflict.message,
          )
      }
      return JsonDocumentProcessor.buildReport(findings)
    }

    val contract = resolution.schemaContract
    if (contract == null) {
      findings +=
        ValidationFinding(
          ruleId = "MISSING_ACTIVE_SCHEMA_REFERENCE",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          fieldPath = "package_manifest",
          message =
            BilingualMessage(
              fa = "هیچ مرجع فعال اسکیمای محتوا برای اعتبارسنجی بسته وجود ندارد.",
              en = "No active Content Schema Reference is available to validate this package.",
            ),
        )
      return JsonDocumentProcessor.buildReport(findings)
    }

    val manifest = packageRoot["package_manifest"] as? JsonObject
    if (manifest == null) {
      findings +=
        ValidationFinding(
          ruleId = "SCHEMA_MANIFEST_MISSING",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          sourceDocumentId = contract.sourceDocumentId,
          sourceDocumentVersion = contract.sourceVersion,
          fieldPath = "package_manifest",
          message =
            BilingualMessage(
              fa = "آبجکت الزامی package_manifest در بسته وجود ندارد.",
              en = "Required 'package_manifest' object is missing.",
            ),
        )
      return JsonDocumentProcessor.buildReport(findings)
    }

    // 1. Validate required manifest fields defined by master schema
    contract.manifestRequiredFields.forEach { field ->
      if (!manifest.containsKey(field)) {
        findings +=
          ValidationFinding(
            ruleId = "MANIFEST_REQUIRED_${field.uppercase()}",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = contract.sourceDocumentId,
            sourceDocumentVersion = contract.sourceVersion,
            fieldPath = "package_manifest.$field",
            message =
              BilingualMessage(
                fa = "فیلد الزامی «package_manifest.$field» در مانیفست وجود ندارد.",
                en = "Required manifest field 'package_manifest.$field' is missing.",
              ),
          )
      }
    }

    // 2. Validate schema_version compatibility
    val pkgSchemaVersion = (manifest["schema_version"] as? JsonPrimitive)?.contentOrNull
    val expectedMajor = contract.schemaVersion.substringBefore('.')
    val actualMajor = pkgSchemaVersion?.substringBefore('.')
    if (pkgSchemaVersion.isNullOrBlank() || actualMajor != expectedMajor) {
      findings +=
        ValidationFinding(
          ruleId = "SCHEMA_VERSION_INCOMPATIBLE",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          sourceDocumentId = contract.sourceDocumentId,
          sourceDocumentVersion = contract.sourceVersion,
          fieldPath = "package_manifest.schema_version",
          message =
            BilingualMessage(
              fa =
                "نسخه اسکیمای بسته ($pkgSchemaVersion) با مرجع فعال (${contract.schemaVersion}) سازگار نیست.",
              en =
                "Package schema_version '$pkgSchemaVersion' is incompatible with active schema '${contract.schemaVersion}'.",
            ),
        )
    }

    // 3. Validate package_type against allowed values
    val packageType = (manifest["package_type"] as? JsonPrimitive)?.contentOrNull
    if (packageType == null || packageType !in contract.allowedPackageTypes) {
      findings +=
        ValidationFinding(
          ruleId = "MANIFEST_PACKAGE_TYPE_INVALID",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          sourceDocumentId = contract.sourceDocumentId,
          sourceDocumentVersion = contract.sourceVersion,
          fieldPath = "package_manifest.package_type",
          message =
            BilingualMessage(
              fa =
                "نوع بسته ($packageType) مجاز نیست. مقادیر مجاز: ${contract.allowedPackageTypes.joinToString()}",
              en =
                "Invalid package_type '$packageType'. Allowed: ${contract.allowedPackageTypes.joinToString()}",
            ),
        )
    }

    // 4. Validate content_ids uniqueness
    val contentIdsArray = manifest["content_ids"] as? JsonArray
    val seenContentIds = mutableSetOf<String>()
    contentIdsArray?.forEachIndexed { idx, el ->
      val id = (el as? JsonPrimitive)?.contentOrNull
      if (id.isNullOrBlank()) {
        findings +=
          ValidationFinding(
            ruleId = "MANIFEST_CONTENT_ID_TYPE_INVALID",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = contract.sourceDocumentId,
            sourceDocumentVersion = contract.sourceVersion,
            fieldPath = "package_manifest.content_ids[$idx]",
            message =
              BilingualMessage(
                fa = "عضو content_ids[$idx] باید رشته غیرخالی باشد.",
                en = "content_ids[$idx] must be a non-empty string.",
              ),
          )
      } else if (!seenContentIds.add(id)) {
        findings +=
          ValidationFinding(
            ruleId = "MANIFEST_DUPLICATE_CONTENT_ID",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            sourceDocumentId = contract.sourceDocumentId,
            sourceDocumentVersion = contract.sourceVersion,
            fieldPath = "package_manifest.content_ids[$idx]",
            message =
              BilingualMessage(
                fa = "شناسه تکراری در content_ids یافت شد: $id",
                en = "Duplicate identifier in content_ids: $id",
              ),
          )
      }
    }

    // 5. Full Phase 03 schema, type, dependency, exam, relationship, and update validation
    val packageId = (manifest["package_id"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val packageVersion = (manifest["package_version"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val isUpdate = (manifest["is_update"] as? JsonPrimitive)?.booleanOrNull ?: false
    val replacesPackageId = (manifest["replaces_package_id"] as? JsonPrimitive)?.contentOrNull

    packageSchemaValidator.validateDetails(
      packageRoot = packageRoot,
      manifest = manifest,
      contract = contract,
      packageId = packageId,
      packageVersion = packageVersion,
      isUpdate = isUpdate,
      replacesPackageId = replacesPackageId,
      context = effectiveContext,
      requireActiveDependencies = requireActiveDependencies,
      findings = findings,
    )

    // 6. Validate parts array against content_model.part
    val partsArray = packageRoot["parts"] as? JsonArray
    if (partsArray != null) {
      val seenPartIds = mutableSetOf<String>()
      partsArray.forEachIndexed { index, el ->
        val partObj = el as? JsonObject
        if (partObj == null) {
          findings +=
            ValidationFinding(
              ruleId = "CONTENT_PART_OBJECT_INVALID",
              classification = ValidationRuleClassification.REQUIRED,
              severity = ValidationSeverity.ERROR,
              sourceDocumentId = contract.sourceDocumentId,
              sourceDocumentVersion = contract.sourceVersion,
              fieldPath = "parts[$index]",
              message =
                BilingualMessage(
                  fa = "عضو parts[$index] باید آبجکت باشد.",
                  en = "parts[$index] must be an object.",
                ),
            )
          return@forEachIndexed
        }

        contract.partRequiredFields.forEach { reqField ->
          if (!partObj.containsKey(reqField)) {
            findings +=
              ValidationFinding(
                ruleId = "CONTENT_PART_REQUIRED_${reqField.uppercase()}",
                classification = ValidationRuleClassification.REQUIRED,
                severity = ValidationSeverity.ERROR,
                sourceDocumentId = contract.sourceDocumentId,
                sourceDocumentVersion = contract.sourceVersion,
                fieldPath = "parts[$index].$reqField",
                message =
                  BilingualMessage(
                    fa = "فیلد الزامی «$reqField» در parts[$index] وجود ندارد.",
                    en = "Required field '$reqField' missing in parts[$index].",
                  ),
              )
          }
        }

        val partId = (partObj["part_id"] as? JsonPrimitive)?.contentOrNull
        if (partObj.containsKey("part_id")) {
          if (partId == null || !(partObj["part_id"] as JsonPrimitive).isString) {
            findings +=
              ValidationFinding(
                ruleId = "CONTENT_PART_ID_TYPE_INVALID",
                classification = ValidationRuleClassification.REQUIRED,
                severity = ValidationSeverity.ERROR,
                sourceDocumentId = contract.sourceDocumentId,
                sourceDocumentVersion = contract.sourceVersion,
                fieldPath = "parts[$index].part_id",
                message =
                  BilingualMessage(
                    fa = "نوع داده part_id در parts[$index] باید رشته (string) باشد.",
                    en = "Field 'part_id' at parts[$index] must be a string.",
                  ),
              )
          } else if (!seenPartIds.add(partId)) {
            findings +=
              ValidationFinding(
                ruleId = "CONTENT_DUPLICATE_PART_ID",
                classification = ValidationRuleClassification.REQUIRED,
                severity = ValidationSeverity.ERROR,
                sourceDocumentId = contract.sourceDocumentId,
                sourceDocumentVersion = contract.sourceVersion,
                fieldPath = "parts[$index].part_id",
                message =
                  BilingualMessage(
                    fa = "شناسه تکراری part_id: $partId",
                    en = "Duplicate part_id: $partId",
                  ),
              )
          }
        }

        val partNumberPrim = partObj["part_number"] as? JsonPrimitive
        if (partObj.containsKey("part_number") &&
          (partNumberPrim == null || partNumberPrim.isString || partNumberPrim.intOrNull == null)
        ) {
          findings +=
            ValidationFinding(
              ruleId = "CONTENT_PART_NUMBER_TYPE_INVALID",
              classification = ValidationRuleClassification.REQUIRED,
              severity = ValidationSeverity.ERROR,
              sourceDocumentId = contract.sourceDocumentId,
              sourceDocumentVersion = contract.sourceVersion,
              fieldPath = "parts[$index].part_number",
              message =
                BilingualMessage(
                  fa = "نوع داده part_number در parts[$index] باید عدد صحیح (integer) باشد.",
                  en = "Field 'part_number' at parts[$index] must be an integer.",
                ),
            )
        }

        val chapterIdsEl = partObj["chapter_ids"]
        if (partObj.containsKey("chapter_ids") && chapterIdsEl !is JsonArray) {
          findings +=
            ValidationFinding(
              ruleId = "CONTENT_CHAPTER_IDS_TYPE_INVALID",
              classification = ValidationRuleClassification.REQUIRED,
              severity = ValidationSeverity.ERROR,
              sourceDocumentId = contract.sourceDocumentId,
              sourceDocumentVersion = contract.sourceVersion,
              fieldPath = "parts[$index].chapter_ids",
              message =
                BilingualMessage(
                  fa = "فیلد chapter_ids در parts[$index] باید آرایه باشد.",
                  en = "Field 'chapter_ids' at parts[$index] must be an array.",
                ),
            )
        }

        val unknownPartFields =
          partObj.keys.filter { it !in contract.partRequiredFields }.sorted()
        if (unknownPartFields.isNotEmpty() && contract.ignoreUnknownCompatibleFields) {
          findings +=
            ValidationFinding(
              ruleId = "COMPAT_UNKNOWN_PART_FIELDS",
              classification = ValidationRuleClassification.OPTIONAL,
              severity = ValidationSeverity.INFORMATION,
              sourceDocumentId = contract.sourceDocumentId,
              sourceDocumentVersion = contract.sourceVersion,
              fieldPath = "parts[$index]",
              message =
                BilingualMessage(
                  fa =
                    "فیلدهای ناشناخته سازگار در parts[$index] نادیده گرفته و حفظ شدند: ${unknownPartFields.joinToString()}",
                  en =
                    "Compatible unknown fields preserved at parts[$index]: ${unknownPartFields.joinToString()}",
                ),
            )
        }
      }

      // 7. If ASCENT_* stages are present or package is ascent structure, run AscentStructureMapper
      val containsAscentStage =
        partsArray.any {
          ((it as? JsonObject)?.get("part_id") as? JsonPrimitive)?.contentOrNull?.startsWith("ASCENT_") == true
        }
      if (containsAscentStage) {
        val archSourceRule =
          resolution.rules.firstOrNull { it.ruleId == "ARCH_ASCENT_STAGE_IDS" }
        val mappingResult =
          ascentMapper.mapParts(
            packageRoot = packageRoot,
            sourceDocumentId = archSourceRule?.sourceDocumentId ?: contract.sourceDocumentId,
            sourceDocumentVersion = archSourceRule?.sourceDocumentVersion ?: contract.sourceVersion,
          )
        mappingResult.findings.forEach { finding ->
          if (findings.none { it.ruleId == finding.ruleId && it.fieldPath == finding.fieldPath }) {
            findings += finding
          }
        }
      }
    }

    // 8. Check unknown top-level fields on package root
    val unknownTopFields =
      packageRoot.keys.filter { it !in KNOWN_PACKAGE_TOP_FIELDS }.sorted()
    if (unknownTopFields.isNotEmpty() && contract.ignoreUnknownCompatibleFields) {
      findings +=
        ValidationFinding(
          ruleId = "COMPAT_UNKNOWN_ROOT_FIELDS",
          classification = ValidationRuleClassification.OPTIONAL,
          severity = ValidationSeverity.INFORMATION,
          sourceDocumentId = contract.sourceDocumentId,
          sourceDocumentVersion = contract.sourceVersion,
          fieldPath = "$",
          message =
            BilingualMessage(
              fa =
                "فیلدهای ناشناخته ریشه‌ای سازگار با حفظ سازگاری پذیرفته شدند: ${unknownTopFields.joinToString()}",
              en =
                "Compatible unknown root fields preserved: ${unknownTopFields.joinToString()}",
            ),
        )
    }

    return JsonDocumentProcessor.buildReport(findings)
  }

  private fun extractSchemaContract(
    doc: ActiveReferenceInput,
    rules: MutableList<ResolvedValidationRule>,
  ): ResolvedSchemaContract? {
    val root = doc.rootObject
    val schemaVersion = (root["schema_version"] as? JsonPrimitive)?.contentOrNull ?: return null
    val packageContract = root["package_contract"] as? JsonObject ?: return null
    val manifestSpec = packageContract["package_manifest"] as? JsonObject ?: return null
    val contentModel = root["content_model"] as? JsonObject ?: return null
    val partSpec = contentModel["part"] as? JsonObject ?: return null

    val manifestRequired =
      (manifestSpec["required_fields"] as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        .orEmpty()
    val allowedTypes =
      (manifestSpec["package_type_allowed"] as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        .orEmpty()
    val partRequired =
      (partSpec["required_fields"] as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        .orEmpty()
    val partTypes =
      (partSpec["field_types"] as? JsonObject)
        ?.mapValues { (_, v) -> (v as? JsonPrimitive)?.contentOrNull ?: "string" }
        .orEmpty()
    val ignoreUnknown =
      ((root["compatibility_policy"] as? JsonObject)?.get("unknown_fields_should_be_ignored_when_compatible")
        as? JsonPrimitive)
        ?.booleanOrNull ?: true

    rules +=
      ResolvedValidationRule(
        ruleId = "SCHEMA_MANIFEST_REQUIRED_FIELDS",
        classification = ValidationRuleClassification.REQUIRED,
        sourceDocumentId = doc.documentId,
        sourceDocumentVersion = doc.version,
        targetPath = "package_manifest",
        summary = "Required fields: ${manifestRequired.joinToString()}",
      )
    rules +=
      ResolvedValidationRule(
        ruleId = "SCHEMA_ALLOWED_PACKAGE_TYPES",
        classification = ValidationRuleClassification.REQUIRED,
        sourceDocumentId = doc.documentId,
        sourceDocumentVersion = doc.version,
        targetPath = "package_manifest.package_type",
        summary = "Allowed package_type: ${allowedTypes.joinToString()}",
      )
    rules +=
      ResolvedValidationRule(
        ruleId = "SCHEMA_PART_REQUIRED_FIELDS",
        classification = ValidationRuleClassification.REQUIRED,
        sourceDocumentId = doc.documentId,
        sourceDocumentVersion = doc.version,
        targetPath = "parts[*]",
        summary = "Required part fields: ${partRequired.joinToString()}",
      )

    // Quality standards remain RECOMMENDED / DESCRIPTIVE, never hard REQUIRED errors
    val qualityStandards = root["quality_standards"] as? JsonObject
    qualityStandards?.keys?.forEach { section ->
      rules +=
        ResolvedValidationRule(
          ruleId = "SCHEMA_QUALITY_${section.uppercase()}",
          classification = ValidationRuleClassification.RECOMMENDED,
          sourceDocumentId = doc.documentId,
          sourceDocumentVersion = doc.version,
          targetPath = "quality_standards.$section",
          summary = "Editorial quality guideline ($section)",
        )
    }

    return ResolvedSchemaContract(
      sourceDocumentId = doc.documentId,
      sourceVersion = doc.version,
      schemaVersion = schemaVersion,
      manifestRequiredFields = manifestRequired,
      allowedPackageTypes = allowedTypes,
      partRequiredFields = partRequired,
      partFieldTypes = partTypes,
      ignoreUnknownCompatibleFields = ignoreUnknown,
    )
  }

  private fun extractArchitectureRules(
    doc: ActiveReferenceInput,
    rules: MutableList<ResolvedValidationRule>,
  ): List<ExpectedStageSpec> {
    val root = doc.rootObject
    val stagesArray = root["ascent_stages"] as? JsonArray
    val stageSpecs =
      stagesArray?.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val id = (obj["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
        val order = (obj["order"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
        val nameEn = (obj["name_en"] as? JsonPrimitive)?.contentOrNull ?: ""
        val nameFa = (obj["name_fa"] as? JsonPrimitive)?.contentOrNull ?: ""
        ExpectedStageSpec(id = id, order = order, nameEn = nameEn, nameFa = nameFa)
      }.orEmpty()

    if (stageSpecs.isNotEmpty()) {
      rules +=
        ResolvedValidationRule(
          ruleId = "ARCH_ASCENT_STAGE_IDS",
          classification = ValidationRuleClassification.REQUIRED,
          sourceDocumentId = doc.documentId,
          sourceDocumentVersion = doc.version,
          targetPath = "ascent_stages",
          summary = "Official 7 Ascent stage IDs and order",
        )
    }

    // Educational prose sections remain DESCRIPTIVE / RECOMMENDED only
    listOf("architecture_principles", "learning_unit_blueprint", "story_system", "practice_system")
      .forEach { proseKey ->
        if (root.containsKey(proseKey)) {
          rules +=
            ResolvedValidationRule(
              ruleId = "ARCH_GUIDANCE_${proseKey.uppercase()}",
              classification = ValidationRuleClassification.DESCRIPTIVE,
              sourceDocumentId = doc.documentId,
              sourceDocumentVersion = doc.version,
              targetPath = proseKey,
              summary = "Descriptive educational architecture section ($proseKey)",
            )
        }
      }

    return stageSpecs
  }

  companion object {
    private val KNOWN_PACKAGE_TOP_FIELDS =
      setOf(
        "package_manifest",
        "parts",
        "chapters",
        "lessons",
        "scenarios",
        "practices",
        "exams",
        "sources",
      )
  }
}
