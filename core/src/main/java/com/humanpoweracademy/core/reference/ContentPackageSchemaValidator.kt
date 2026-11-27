package com.humanpoweracademy.core.reference

import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.content.PackageValidationContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Validates content package sections, types, relationships, answer keys, dependencies,
 * circular dependencies, and update compatibility against the active master schema contract.
 */
internal class ContentPackageSchemaValidator {

  fun validateDetails(
    packageRoot: JsonObject,
    manifest: JsonObject,
    contract: ResolvedSchemaContract,
    packageId: String,
    packageVersion: String,
    isUpdate: Boolean,
    replacesPackageId: String?,
    context: PackageValidationContext,
    requireActiveDependencies: Boolean,
    findings: MutableList<ValidationFinding>,
  ) {
    validateManifestTypesAndUpdateCompatibility(
      manifest = manifest,
      contract = contract,
      packageId = packageId,
      packageVersion = packageVersion,
      isUpdate = isUpdate,
      replacesPackageId = replacesPackageId,
      context = context,
      findings = findings,
    )

    val hasPendingExternalDependencies =
      validateDependencies(
        manifest = manifest,
        contract = contract,
        packageId = packageId,
        context = context,
        requireActiveDependencies = requireActiveDependencies,
        findings = findings,
      )

    val inPackageIds = mutableMapOf<String, ContentItemType>()
    val inPackageStoryIds = mutableSetOf<String>()

    fun registerId(id: String, type: ContentItemType, fieldPath: String) {
      if (inPackageIds.containsKey(id)) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_DUPLICATE_ID",
            contract = contract,
            fieldPath = fieldPath,
            fa = "شناسه تکراری در بسته یافت شد: $id",
            en = "Duplicate content identifier detected in package: $id",
          )
      } else {
        inPackageIds[id] = type
      }
      val existingOwner = context.existingContentOwnerById[id]
      if (existingOwner != null && existingOwner != packageId && existingOwner != replacesPackageId) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_ID_CONFLICT_EXISTING_PACKAGE",
            contract = contract,
            fieldPath = fieldPath,
            fa = "شناسه «$id» قبلاً توسط بسته «$existingOwner» ثبت شده است.",
            en = "Content identifier '$id' is already owned by package '$existingOwner'.",
          )
      }
    }

    val parts = packageRoot["parts"] as? JsonArray
    val chapters = packageRoot["chapters"] as? JsonArray
    val lessons = packageRoot["lessons"] as? JsonArray
    val scenarios = packageRoot["scenarios"] as? JsonArray
    val practices = packageRoot["practices"] as? JsonArray
    val exams = packageRoot["exams"] as? JsonArray

    validateArrayTypeIfPresent(packageRoot, "parts", contract, findings)
    validateArrayTypeIfPresent(packageRoot, "chapters", contract, findings)
    validateArrayTypeIfPresent(packageRoot, "lessons", contract, findings)
    validateArrayTypeIfPresent(packageRoot, "scenarios", contract, findings)
    validateArrayTypeIfPresent(packageRoot, "practices", contract, findings)
    validateArrayTypeIfPresent(packageRoot, "exams", contract, findings)
    validateArrayTypeIfPresent(packageRoot, "sources", contract, findings)

    parts?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      obj.stringOrNull("part_id")?.let { registerId(it, ContentItemType.PART, "parts[$idx].part_id") }
    }

    chapters?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject
      if (obj == null) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_CHAPTER_OBJECT_INVALID",
            contract = contract,
            fieldPath = "chapters[$idx]",
            fa = "عضو chapters[$idx] باید یک آبجکت معتبر باشد.",
            en = "chapters[$idx] must be a JSON object.",
          )
        return@forEachIndexed
      }
      checkRequiredFields(obj, CHAPTER_REQUIRED_FIELDS, "chapters[$idx]", contract, findings)
      checkIntField(obj, "chapter_number", "chapters[$idx].chapter_number", contract, findings)
      checkArrayField(obj, "learning_objectives", "chapters[$idx].learning_objectives", contract, findings)
      checkArrayField(obj, "lesson_ids", "chapters[$idx].lesson_ids", contract, findings)
      checkArrayField(obj, "chapter_takeaways", "chapters[$idx].chapter_takeaways", contract, findings)
      obj.stringOrNull("chapter_id")?.let {
        registerId(it, ContentItemType.CHAPTER, "chapters[$idx].chapter_id")
      }
    }

    lessons?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject
      if (obj == null) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_LESSON_OBJECT_INVALID",
            contract = contract,
            fieldPath = "lessons[$idx]",
            fa = "عضو lessons[$idx] باید یک آبجکت معتبر باشد.",
            en = "lessons[$idx] must be a JSON object.",
          )
        return@forEachIndexed
      }
      checkRequiredFields(obj, LESSON_REQUIRED_FIELDS, "lessons[$idx]", contract, findings)
      checkIntField(obj, "lesson_number", "lessons[$idx].lesson_number", contract, findings)
      checkIntField(obj, "estimated_minutes", "lessons[$idx].estimated_minutes", contract, findings)
      checkArrayField(obj, "learning_objectives", "lessons[$idx].learning_objectives", contract, findings)
      checkArrayField(obj, "story_analysis", "lessons[$idx].story_analysis", contract, findings)
      checkArrayField(obj, "teaching_sections", "lessons[$idx].teaching_sections", contract, findings)
      checkArrayField(obj, "second_examples", "lessons[$idx].second_examples", contract, findings)
      checkArrayField(obj, "practical_techniques", "lessons[$idx].practical_techniques", contract, findings)
      checkArrayField(obj, "limitations_and_misconceptions", "lessons[$idx].limitations_and_misconceptions", contract, findings)
      checkArrayField(obj, "key_takeaways", "lessons[$idx].key_takeaways", contract, findings)
      checkArrayField(obj, "practice_ids", "lessons[$idx].practice_ids", contract, findings)
      checkArrayField(obj, "scenario_ids", "lessons[$idx].scenario_ids", contract, findings)
      checkArrayField(obj, "exam_ids", "lessons[$idx].exam_ids", contract, findings)

      val storyObj = obj["story"] as? JsonObject
      if (obj.containsKey("story") && storyObj == null) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_STORY_OBJECT_INVALID",
            contract = contract,
            fieldPath = "lessons[$idx].story",
            fa = "فیلد story در lessons[$idx] باید یک آبجکت باشد.",
            en = "Field 'story' at lessons[$idx] must be an object.",
          )
      } else if (storyObj != null) {
        checkRequiredFields(storyObj, STORY_REQUIRED_FIELDS, "lessons[$idx].story", contract, findings)
        checkArrayField(storyObj, "characters", "lessons[$idx].story.characters", contract, findings)
        storyObj.stringOrNull("story_id")?.let { inPackageStoryIds += it }
      }

      obj.stringOrNull("lesson_id")?.let {
        registerId(it, ContentItemType.LESSON, "lessons[$idx].lesson_id")
      }
    }

    scenarios?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject
      if (obj == null) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_SCENARIO_OBJECT_INVALID",
            contract = contract,
            fieldPath = "scenarios[$idx]",
            fa = "عضو scenarios[$idx] باید یک آبجکت معتبر باشد.",
            en = "scenarios[$idx] must be a JSON object.",
          )
        return@forEachIndexed
      }
      checkRequiredFields(obj, SCENARIO_REQUIRED_FIELDS, "scenarios[$idx]", contract, findings)
      checkArrayField(obj, "choices", "scenarios[$idx].choices", contract, findings)
      val feedback = obj["feedback_by_choice"] as? JsonObject
      if (obj.containsKey("feedback_by_choice") && feedback == null) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_SCENARIO_FEEDBACK_INVALID",
            contract = contract,
            fieldPath = "scenarios[$idx].feedback_by_choice",
            fa = "فیلد feedback_by_choice در scenarios[$idx] باید آبجکت باشد.",
            en = "Field 'feedback_by_choice' at scenarios[$idx] must be an object.",
          )
      } else if (feedback != null) {
        val choices = obj["choices"] as? JsonArray
        choices?.forEach { choiceEl ->
          val choiceId = (choiceEl as? JsonObject)?.stringOrNull("choice_id")
          if (!choiceId.isNullOrBlank() && !feedback.containsKey(choiceId)) {
            findings +=
              errorFinding(
                ruleId = "CONTENT_SCENARIO_MISSING_CHOICE_FEEDBACK",
                contract = contract,
                fieldPath = "scenarios[$idx].feedback_by_choice.$choiceId",
                fa = "بازخورد گزینه «$choiceId» در scenarios[$idx] ثبت نشده است.",
                en = "Missing feedback_by_choice entry for '$choiceId' in scenarios[$idx].",
              )
          }
        }
      }
      obj.stringOrNull("scenario_id")?.let {
        registerId(it, ContentItemType.SCENARIO, "scenarios[$idx].scenario_id")
      }
    }

    practices?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject
      if (obj == null) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_PRACTICE_OBJECT_INVALID",
            contract = contract,
            fieldPath = "practices[$idx]",
            fa = "عضو practices[$idx] باید یک آبجکت معتبر باشد.",
            en = "practices[$idx] must be a JSON object.",
          )
        return@forEachIndexed
      }
      checkRequiredFields(obj, PRACTICE_REQUIRED_FIELDS, "practices[$idx]", contract, findings)
      checkArrayField(obj, "instructions", "practices[$idx].instructions", contract, findings)
      checkArrayField(obj, "completion_criteria", "practices[$idx].completion_criteria", contract, findings)
      checkArrayField(obj, "reflection_questions", "practices[$idx].reflection_questions", contract, findings)
      obj.stringOrNull("practice_id")?.let {
        registerId(it, ContentItemType.PRACTICE, "practices[$idx].practice_id")
      }
    }

    exams?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject
      if (obj == null) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_EXAM_OBJECT_INVALID",
            contract = contract,
            fieldPath = "exams[$idx]",
            fa = "عضو exams[$idx] باید یک آبجکت معتبر باشد.",
            en = "exams[$idx] must be a JSON object.",
          )
        return@forEachIndexed
      }
      validateExamObject(obj, idx, contract, findings)
      obj.stringOrNull("exam_id")?.let {
        registerId(it, ContentItemType.EXAM, "exams[$idx].exam_id")
      }
    }

    validateRelationships(
      parts = parts,
      chapters = chapters,
      lessons = lessons,
      scenarios = scenarios,
      practices = practices,
      exams = exams,
      inPackageIds = inPackageIds,
      inPackageStoryIds = inPackageStoryIds,
      context = context,
      contract = contract,
      allowPendingExternalRefs = !requireActiveDependencies && hasPendingExternalDependencies,
      findings = findings,
    )

    validateManifestContentIdsConsistency(
      manifest = manifest,
      inPackageIds = inPackageIds,
      contract = contract,
      findings = findings,
    )
  }

  private fun validateManifestTypesAndUpdateCompatibility(
    manifest: JsonObject,
    contract: ResolvedSchemaContract,
    packageId: String,
    packageVersion: String,
    isUpdate: Boolean,
    replacesPackageId: String?,
    context: PackageValidationContext,
    findings: MutableList<ValidationFinding>,
  ) {
    val role = manifest.stringOrNull("package_role")
    if (manifest.containsKey("package_role") && role != "content") {
      findings +=
        errorFinding(
          ruleId = "MANIFEST_PACKAGE_ROLE_INVALID",
          contract = contract,
          fieldPath = "package_manifest.package_role",
          fa = "مقدار package_role باید برابر با 'content' باشد.",
          en = "Field 'package_role' must equal 'content'.",
        )
    }

    val isUpdatePrim = manifest["is_update"] as? JsonPrimitive
    if (manifest.containsKey("is_update") &&
      (isUpdatePrim == null || isUpdatePrim.isString || isUpdatePrim.booleanOrNull == null)
    ) {
      findings +=
        errorFinding(
          ruleId = "MANIFEST_IS_UPDATE_TYPE_INVALID",
          contract = contract,
          fieldPath = "package_manifest.is_update",
          fa = "نوع داده is_update باید boolean باشد.",
          en = "Field 'is_update' must be a boolean.",
        )
    }

    val createdAt = manifest.stringOrNull("created_at")
    if (!createdAt.isNullOrBlank() && !DATE_REGEX.matches(createdAt)) {
      findings +=
        ValidationFinding(
          ruleId = "MANIFEST_CREATED_AT_FORMAT",
          classification = ValidationRuleClassification.RECOMMENDED,
          severity = ValidationSeverity.WARNING,
          sourceDocumentId = contract.sourceDocumentId,
          sourceDocumentVersion = contract.sourceVersion,
          fieldPath = "package_manifest.created_at",
          message =
            BilingualMessage(
              fa = "فرمت created_at بهتر است YYYY-MM-DD باشد ($createdAt).",
              en = "Field 'created_at' should follow YYYY-MM-DD format ($createdAt).",
            ),
        )
    }

    val existingSameId = context.existingPackagesById[packageId]
    if (existingSameId != null) {
      if (existingSameId.packageVersion == packageVersion) {
        findings +=
          errorFinding(
            ruleId = "PKG_DUPLICATE_VERSION",
            contract = contract,
            fieldPath = "package_manifest.package_version",
            fa = "بسته «$packageId» با نسخه $packageVersion قبلاً وارد شده است.",
            en = "Package '$packageId' version $packageVersion is already imported.",
          )
      } else if (!isUpdate) {
        findings +=
          errorFinding(
            ruleId = "PKG_UPDATE_FLAG_REQUIRED",
            contract = contract,
            fieldPath = "package_manifest.is_update",
            fa =
              "بسته «$packageId» از قبل وجود دارد. برای به‌روزرسانی باید is_update=true و replaces_package_id تنظیم شود.",
            en =
              "Package '$packageId' already exists. Updates require is_update=true and a valid replaces_package_id.",
          )
      }
    }

    if (isUpdate) {
      if (replacesPackageId.isNullOrBlank()) {
        findings +=
          errorFinding(
            ruleId = "PKG_UPDATE_REPLACES_ID_MISSING",
            contract = contract,
            fieldPath = "package_manifest.replaces_package_id",
            fa = "در حالت به‌روزرسانی (is_update=true) مقدار replaces_package_id الزامی است.",
            en = "Field 'replaces_package_id' is required when is_update=true.",
          )
      } else {
        val target = context.existingPackagesById[replacesPackageId]
        if (target == null) {
          findings +=
            errorFinding(
              ruleId = "PKG_UPDATE_TARGET_NOT_FOUND",
              contract = contract,
              fieldPath = "package_manifest.replaces_package_id",
              fa = "بسته هدف برای جایگزینی یافت نشد: $replacesPackageId",
              en = "Target package for update not found: $replacesPackageId",
            )
        } else if (replacesPackageId != packageId) {
          findings +=
            errorFinding(
              ruleId = "PKG_UPDATE_ID_MISMATCH",
              contract = contract,
              fieldPath = "package_manifest.replaces_package_id",
              fa =
                "شناسه replaces_package_id ($replacesPackageId) با package_id ($packageId) هم‌خوانی ندارد.",
              en =
                "Incompatible update: replaces_package_id '$replacesPackageId' does not match package_id '$packageId'.",
            )
        } else if (compareVersions(packageVersion, target.packageVersion) <= 0) {
          findings +=
            errorFinding(
              ruleId = "PKG_UPDATE_VERSION_NOT_NEWER",
              contract = contract,
              fieldPath = "package_manifest.package_version",
              fa =
                "نسخه به‌روزرسانی ($packageVersion) باید جدیدتر از نسخه فعلی (${target.packageVersion}) باشد.",
              en =
                "Update version '$packageVersion' must be newer than existing '${target.packageVersion}'.",
            )
        }
      }
    }
  }

  private fun validateDependencies(
    manifest: JsonObject,
    contract: ResolvedSchemaContract,
    packageId: String,
    context: PackageValidationContext,
    requireActiveDependencies: Boolean,
    findings: MutableList<ValidationFinding>,
  ): Boolean {
    val dependsOnArray = manifest["depends_on"] as? JsonArray ?: return false
    var hasPendingExternalDependency = false
    val declaredDeps = mutableListOf<Pair<String, String?>>()

    dependsOnArray.forEachIndexed { idx, el ->
      val depId: String?
      val reqVersion: String?
      when (el) {
        is JsonPrimitive -> {
          depId = el.contentOrNull
          reqVersion = null
        }
        is JsonObject -> {
          depId = el.stringOrNull("package_id") ?: el.stringOrNull("document_id")
          reqVersion = el.stringOrNull("version") ?: el.stringOrNull("required_version")
        }
        else -> {
          depId = null
          reqVersion = null
        }
      }
      if (depId.isNullOrBlank()) return@forEachIndexed
      declaredDeps += depId to reqVersion

      if (depId == packageId || createsCycle(packageId, depId, context.existingPackagesById)) {
        findings +=
          errorFinding(
            ruleId = "PACKAGE_CIRCULAR_DEPENDENCY",
            contract = contract,
            fieldPath = "package_manifest.depends_on[$idx]",
            fa = "وابستگی چرخه‌ای شناسایی شد میان «$packageId» و «$depId».",
            en = "Circular dependency detected involving '$packageId' and '$depId'.",
          )
        return@forEachIndexed
      }

      val isRegistryRef = depId in context.knownRegistryDocumentIds
      val existingPkg = context.existingPackagesById[depId]
      if (!isRegistryRef && existingPkg == null) {
        hasPendingExternalDependency = true
        findings +=
          ValidationFinding(
            ruleId = "PACKAGE_MISSING_DEPENDENCY",
            classification = ValidationRuleClassification.REQUIRED,
            severity = if (requireActiveDependencies) ValidationSeverity.ERROR else ValidationSeverity.WARNING,
            sourceDocumentId = contract.sourceDocumentId,
            sourceDocumentVersion = contract.sourceVersion,
            fieldPath = "package_manifest.depends_on[$idx]",
            message =
              BilingualMessage(
                fa =
                  "وابستگی موردنیاز «$depId» هنوز وارد نشده است. این بسته تا زمان ورود وابستگی نمی‌تواند فعال شود.",
                en =
                  "Required dependency '$depId' is not imported yet. Package cannot be activated until imported.",
              ),
          )
      } else if (existingPkg != null) {
        if (!existingPkg.isActive) {
          hasPendingExternalDependency = true
          findings +=
            ValidationFinding(
              ruleId = "PACKAGE_INACTIVE_DEPENDENCY",
              classification = ValidationRuleClassification.REQUIRED,
              severity = if (requireActiveDependencies) ValidationSeverity.ERROR else ValidationSeverity.WARNING,
              sourceDocumentId = contract.sourceDocumentId,
              sourceDocumentVersion = contract.sourceVersion,
              fieldPath = "package_manifest.depends_on[$idx]",
              message =
                BilingualMessage(
                  fa = "بسته وابسته «$depId» در دستگاه وجود دارد اما در حال حاضر غیرفعال است.",
                  en = "Dependency package '$depId' exists locally but is currently inactive.",
                ),
            )
        }
        if (reqVersion != null && existingPkg.packageVersion != reqVersion) {
          findings +=
            ValidationFinding(
              ruleId = "PACKAGE_INCOMPATIBLE_DEPENDENCY_VERSION",
              classification = ValidationRuleClassification.REQUIRED,
              severity = if (requireActiveDependencies) ValidationSeverity.ERROR else ValidationSeverity.WARNING,
              sourceDocumentId = contract.sourceDocumentId,
              sourceDocumentVersion = contract.sourceVersion,
              fieldPath = "package_manifest.depends_on[$idx]",
              message =
                BilingualMessage(
                  fa =
                    "نسخه بسته وابسته «$depId» (${existingPkg.packageVersion}) با نسخه موردنیاز ($reqVersion) ناسازگار است.",
                  en =
                    "Dependency '$depId' version (${existingPkg.packageVersion}) does not match required '$reqVersion'.",
                ),
            )
        }
      }
    }
    return hasPendingExternalDependency
  }

  private fun validateExamObject(
    obj: JsonObject,
    examIdx: Int,
    contract: ResolvedSchemaContract,
    findings: MutableList<ValidationFinding>,
  ) {
    checkRequiredFields(obj, EXAM_REQUIRED_FIELDS, "exams[$examIdx]", contract, findings)
    val examType = obj.stringOrNull("exam_type")
    if (examType != null && examType !in ALLOWED_EXAM_TYPES) {
      findings +=
        errorFinding(
          ruleId = "CONTENT_EXAM_TYPE_INVALID",
          contract = contract,
          fieldPath = "exams[$examIdx].exam_type",
          fa = "نوع آزمون ($examType) معتبر نیست.",
          en = "Invalid exam_type '$examType'.",
        )
    }
    checkArrayField(obj, "related_ids", "exams[$examIdx].related_ids", contract, findings)

    val questions = obj["questions"] as? JsonArray
    val qCount = (obj["question_count"] as? JsonPrimitive)?.intOrNull
    if (obj.containsKey("question_count") && qCount == null) {
      findings +=
        errorFinding(
          ruleId = "CONTENT_EXAM_QUESTION_COUNT_INVALID",
          contract = contract,
          fieldPath = "exams[$examIdx].question_count",
          fa = "فیلد question_count باید عدد صحیح باشد.",
          en = "Field 'question_count' must be an integer.",
        )
    } else if (questions != null && qCount != null && qCount != questions.size) {
      findings +=
        errorFinding(
          ruleId = "CONTENT_EXAM_QUESTION_COUNT_MISMATCH",
          contract = contract,
          fieldPath = "exams[$examIdx].question_count",
          fa = "مقدار question_count ($qCount) با تعداد سؤالات (${questions.size}) برابر نیست.",
          en = "question_count ($qCount) does not match questions.length (${questions.size}).",
        )
    }

    val answerKey = obj["answer_key"] as? JsonObject
    if (!obj.containsKey("answer_key") || answerKey == null || answerKey.isEmpty()) {
      findings +=
        errorFinding(
          ruleId = "EXAM_ANSWER_KEY_MISSING",
          contract = contract,
          fieldPath = "exams[$examIdx].answer_key",
          fa = "کلید پاسخ (answer_key) در آزمون exams[$examIdx] وجود ندارد یا خالی است.",
          en = "Missing or empty 'answer_key' in exams[$examIdx].",
        )
    }

    val seenQuestionIds = mutableSetOf<String>()
    questions?.forEachIndexed { qIdx, qEl ->
      val qObj = qEl as? JsonObject ?: return@forEachIndexed
      checkRequiredFields(
        qObj,
        QUESTION_REQUIRED_FIELDS,
        "exams[$examIdx].questions[$qIdx]",
        contract,
        findings,
      )
      val qId = qObj.stringOrNull("question_id")
      if (!qId.isNullOrBlank()) {
        if (!seenQuestionIds.add(qId)) {
          findings +=
            errorFinding(
              ruleId = "EXAM_DUPLICATE_QUESTION_ID",
              contract = contract,
              fieldPath = "exams[$examIdx].questions[$qIdx].question_id",
              fa = "شناسه تکراری سؤال: $qId",
              en = "Duplicate question_id: $qId",
            )
        }
        val keyEntry = answerKey?.get(qId) as? JsonObject
        if (answerKey != null && answerKey.isNotEmpty() && keyEntry == null) {
          findings +=
            errorFinding(
              ruleId = "EXAM_ANSWER_KEY_MISSING",
              contract = contract,
              fieldPath = "exams[$examIdx].answer_key.$qId",
              fa = "پاسخ سؤال «$qId» در answer_key یافت نشد.",
              en = "Missing answer_key entry for question '$qId'.",
            )
        } else if (keyEntry != null) {
          checkRequiredFields(
            keyEntry,
            ANSWER_KEY_ENTRY_FIELDS,
            "exams[$examIdx].answer_key.$qId",
            contract,
            findings,
          )
          val correctOpt = keyEntry.stringOrNull("correct_option_id")
          if (correctOpt != null && correctOpt !in ALLOWED_OPTION_IDS) {
            findings +=
              errorFinding(
                ruleId = "EXAM_ANSWER_KEY_OPTION_INVALID",
                contract = contract,
                fieldPath = "exams[$examIdx].answer_key.$qId.correct_option_id",
                fa = "گزینه صحیح نامعتبر ($correctOpt) برای سؤال $qId.",
                en = "Invalid correct_option_id '$correctOpt' for question '$qId'.",
              )
          }
        }
      }
      val options = qObj["options"] as? JsonArray
      if (options != null && options.size != 4) {
        findings +=
          errorFinding(
            ruleId = "EXAM_QUESTION_OPTIONS_COUNT_INVALID",
            contract = contract,
            fieldPath = "exams[$examIdx].questions[$qIdx].options",
            fa = "هر سؤال آزمون باید دقیقاً ۴ گزینه (A-D) داشته باشد.",
            en = "Exam question must have exactly 4 options (A-D).",
          )
      }
    }
  }

  private fun validateRelationships(
    parts: JsonArray?,
    chapters: JsonArray?,
    lessons: JsonArray?,
    scenarios: JsonArray?,
    practices: JsonArray?,
    exams: JsonArray?,
    inPackageIds: Map<String, ContentItemType>,
    inPackageStoryIds: Set<String>,
    context: PackageValidationContext,
    contract: ResolvedSchemaContract,
    allowPendingExternalRefs: Boolean,
    findings: MutableList<ValidationFinding>,
  ) {
    fun existsAnywhere(id: String): Boolean =
      inPackageIds.containsKey(id) || context.existingItemTypeById.containsKey(id)

    fun externalRefFinding(
      ruleIdIfError: String,
      fieldPath: String,
      fa: String,
      en: String,
    ): ValidationFinding =
      if (allowPendingExternalRefs) {
        ValidationFinding(
          ruleId = "CONTENT_PENDING_DEPENDENCY_REFERENCE",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.WARNING,
          sourceDocumentId = contract.sourceDocumentId,
          sourceDocumentVersion = contract.sourceVersion,
          fieldPath = fieldPath,
          message = BilingualMessage(fa = fa, en = en),
        )
      } else {
        errorFinding(
          ruleId = ruleIdIfError,
          contract = contract,
          fieldPath = fieldPath,
          fa = fa,
          en = en,
        )
      }

    chapters?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val partId = obj.stringOrNull("part_id")
      if (!partId.isNullOrBlank() && !existsAnywhere(partId)) {
        findings +=
          externalRefFinding(
            ruleIdIfError = "CONTENT_BROKEN_REFERENCE",
            fieldPath = "chapters[$idx].part_id",
            fa = "ارجاع نامعتبر در chapters[$idx]: بخش «$partId» یافت نشد.",
            en = "Broken reference in chapters[$idx]: parent part '$partId' does not exist.",
          )
      }
      val lessonIds = obj["lesson_ids"] as? JsonArray
      if (lessons != null && lessonIds != null) {
        lessonIds.forEach { lEl ->
          val lid = (lEl as? JsonPrimitive)?.contentOrNull
          if (!lid.isNullOrBlank() && !existsAnywhere(lid)) {
            findings +=
              errorFinding(
                ruleId = "CONTENT_BROKEN_REFERENCE",
                contract = contract,
                fieldPath = "chapters[$idx].lesson_ids",
                fa = "ارجاع نامعتبر در chapters[$idx]: درس «$lid» یافت نشد.",
                en = "Broken reference in chapters[$idx]: lesson '$lid' does not exist.",
              )
          }
        }
      }
    }

    lessons?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val chapterId = obj.stringOrNull("chapter_id")
      if (!chapterId.isNullOrBlank() && !existsAnywhere(chapterId)) {
        findings +=
          externalRefFinding(
            ruleIdIfError = "CONTENT_BROKEN_REFERENCE",
            fieldPath = "lessons[$idx].chapter_id",
            fa = "ارجاع نامعتبر در lessons[$idx]: فصل «$chapterId» یافت نشد.",
            en = "Broken reference in lessons[$idx]: parent chapter '$chapterId' does not exist.",
          )
      }

      val continuity = (obj["story"] as? JsonObject)?.get("continuity") as? JsonObject
      val prevStoryId = continuity?.stringOrNull("previous_story_id")
      if (!prevStoryId.isNullOrBlank() && prevStoryId !in inPackageStoryIds && !existsAnywhere(prevStoryId)) {
        findings +=
          externalRefFinding(
            ruleIdIfError = "CONTENT_BROKEN_STORY_REFERENCE",
            fieldPath = "lessons[$idx].story.continuity.previous_story_id",
            fa = "ارجاع داستانی نامعتبر: داستان قبلی «$prevStoryId» یافت نشد.",
            en = "Broken story reference: previous_story_id '$prevStoryId' not found.",
          )
      }
    }

    scenarios?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val lessonId = obj.stringOrNull("lesson_id")
      if (!lessonId.isNullOrBlank() && !existsAnywhere(lessonId)) {
        findings +=
          externalRefFinding(
            ruleIdIfError = "CONTENT_BROKEN_REFERENCE",
            fieldPath = "scenarios[$idx].lesson_id",
            fa = "ارجاع نامعتبر در scenarios[$idx]: درس «$lessonId» یافت نشد.",
            en = "Broken reference in scenarios[$idx]: lesson '$lessonId' does not exist.",
          )
      }
    }

    practices?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val lessonId = obj.stringOrNull("lesson_id")
      if (!lessonId.isNullOrBlank() && !existsAnywhere(lessonId)) {
        findings +=
          externalRefFinding(
            ruleIdIfError = "CONTENT_BROKEN_REFERENCE",
            fieldPath = "practices[$idx].lesson_id",
            fa = "ارجاع نامعتبر در practices[$idx]: درس «$lessonId» یافت نشد.",
            en = "Broken reference in practices[$idx]: lesson '$lessonId' does not exist.",
          )
      }
    }

    exams?.forEachIndexed { idx, el ->
      val obj = el as? JsonObject ?: return@forEachIndexed
      val relatedIds = obj["related_ids"] as? JsonArray
      relatedIds?.forEach { rEl ->
        val rid = (rEl as? JsonPrimitive)?.contentOrNull
        if (!rid.isNullOrBlank() && !existsAnywhere(rid)) {
          findings +=
            externalRefFinding(
              ruleIdIfError = "CONTENT_BROKEN_REFERENCE",
              fieldPath = "exams[$idx].related_ids",
              fa = "ارجاع نامعتبر در exams[$idx]: شناسه مرتبط «$rid» یافت نشد.",
              en = "Broken reference in exams[$idx]: related_id '$rid' does not exist.",
            )
        }
      }
    }

    // If chapters are co-bundled in the same package, verify part.chapter_ids resolve
    if (parts != null && chapters != null && chapters.isNotEmpty()) {
      parts.forEachIndexed { idx, el ->
        val obj = el as? JsonObject ?: return@forEachIndexed
        val chapterIds = obj["chapter_ids"] as? JsonArray ?: return@forEachIndexed
        chapterIds.forEach { cEl ->
          val cid = (cEl as? JsonPrimitive)?.contentOrNull
          if (!cid.isNullOrBlank() && !existsAnywhere(cid)) {
            findings +=
              errorFinding(
                ruleId = "CONTENT_BROKEN_REFERENCE",
                contract = contract,
                fieldPath = "parts[$idx].chapter_ids",
                fa = "ارجاع نامعتبر در parts[$idx]: فصل «$cid» یافت نشد.",
                en = "Broken reference in parts[$idx]: chapter '$cid' does not exist.",
              )
          }
        }
      }
    }
  }

  private fun validateManifestContentIdsConsistency(
    manifest: JsonObject,
    inPackageIds: Map<String, ContentItemType>,
    contract: ResolvedSchemaContract,
    findings: MutableList<ValidationFinding>,
  ) {
    val contentIds =
      (manifest["content_ids"] as? JsonArray)
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        ?.toSet()
        .orEmpty()
    val missingFromManifest = inPackageIds.keys.filter { it !in contentIds }
    if (missingFromManifest.isNotEmpty()) {
      findings +=
        ValidationFinding(
          ruleId = "MANIFEST_CONTENT_IDS_INCOMPLETE",
          classification = ValidationRuleClassification.RECOMMENDED,
          severity = ValidationSeverity.WARNING,
          sourceDocumentId = contract.sourceDocumentId,
          sourceDocumentVersion = contract.sourceVersion,
          fieldPath = "package_manifest.content_ids",
          message =
            BilingualMessage(
              fa =
                "برخی شناسه‌های محتوایی داخل بسته در content_ids فهرست نشده‌اند: ${missingFromManifest.joinToString()}",
              en =
                "Some content items in package are not listed in content_ids: ${missingFromManifest.joinToString()}",
            ),
        )
    }
  }

  private fun createsCycle(
    rootPackageId: String,
    depId: String,
    existingPackagesById: Map<String, com.humanpoweracademy.core.content.ExistingPackageRef>,
  ): Boolean {
    val visited = mutableSetOf<String>()
    val stack = ArrayDeque<String>()
    stack.add(depId)
    while (stack.isNotEmpty()) {
      val current = stack.removeLast()
      if (current == rootPackageId) return true
      if (!visited.add(current)) continue
      existingPackagesById[current]?.dependsOn?.forEach { next ->
        if (next !in visited) stack.add(next)
      }
    }
    return false
  }

  private fun validateArrayTypeIfPresent(
    root: JsonObject,
    key: String,
    contract: ResolvedSchemaContract,
    findings: MutableList<ValidationFinding>,
  ) {
    if (root.containsKey(key) && root[key] !is JsonArray) {
      findings +=
        errorFinding(
          ruleId = "CONTENT_SECTION_TYPE_INVALID_${key.uppercase()}",
          contract = contract,
          fieldPath = key,
          fa = "بخش «$key» باید آرایه JSON باشد.",
          en = "Section '$key' must be a JSON array.",
        )
    }
  }

  private fun checkRequiredFields(
    obj: JsonObject,
    requiredFields: List<String>,
    path: String,
    contract: ResolvedSchemaContract,
    findings: MutableList<ValidationFinding>,
  ) {
    requiredFields.forEach { field ->
      if (!obj.containsKey(field)) {
        findings +=
          errorFinding(
            ruleId = "CONTENT_REQUIRED_${field.uppercase()}",
            contract = contract,
            fieldPath = "$path.$field",
            fa = "فیلد الزامی «$field» در $path وجود ندارد.",
            en = "Required field '$field' is missing at $path.",
          )
      }
    }
  }

  private fun checkIntField(
    obj: JsonObject,
    field: String,
    path: String,
    contract: ResolvedSchemaContract,
    findings: MutableList<ValidationFinding>,
  ) {
    if (!obj.containsKey(field)) return
    val prim = obj[field] as? JsonPrimitive
    if (prim == null || prim.isString || prim.intOrNull == null) {
      findings +=
        errorFinding(
          ruleId = "CONTENT_FIELD_INT_INVALID",
          contract = contract,
          fieldPath = path,
          fa = "نوع داده فیلد «$field» در $path باید عدد صحیح باشد.",
          en = "Field '$field' at $path must be an integer.",
        )
    }
  }

  private fun checkArrayField(
    obj: JsonObject,
    field: String,
    path: String,
    contract: ResolvedSchemaContract,
    findings: MutableList<ValidationFinding>,
  ) {
    if (obj.containsKey(field) && obj[field] !is JsonArray) {
      findings +=
        errorFinding(
          ruleId = "CONTENT_FIELD_ARRAY_INVALID",
          contract = contract,
          fieldPath = path,
          fa = "فیلد «$field» در $path باید آرایه باشد.",
          en = "Field '$field' at $path must be an array.",
        )
    }
  }

  private fun errorFinding(
    ruleId: String,
    contract: ResolvedSchemaContract,
    fieldPath: String,
    fa: String,
    en: String,
  ): ValidationFinding =
    ValidationFinding(
      ruleId = ruleId,
      classification = ValidationRuleClassification.REQUIRED,
      severity = ValidationSeverity.ERROR,
      sourceDocumentId = contract.sourceDocumentId,
      sourceDocumentVersion = contract.sourceVersion,
      fieldPath = fieldPath,
      message = BilingualMessage(fa = fa, en = en),
    )

  companion object {
    fun compareVersions(a: String, b: String): Int {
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

    private val DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

    private val CHAPTER_REQUIRED_FIELDS =
      listOf(
        "chapter_id",
        "part_id",
        "chapter_number",
        "title",
        "description",
        "learning_objectives",
        "lesson_ids",
        "chapter_takeaways",
      )

    private val LESSON_REQUIRED_FIELDS =
      listOf(
        "lesson_id",
        "chapter_id",
        "lesson_number",
        "title",
        "subtitle",
        "estimated_minutes",
        "learning_objectives",
        "opening_hook",
        "story",
        "central_question",
        "story_analysis",
        "teaching_sections",
        "second_examples",
        "practical_techniques",
        "limitations_and_misconceptions",
        "key_takeaways",
        "practice_ids",
        "scenario_ids",
        "exam_ids",
      )

    private val STORY_REQUIRED_FIELDS =
      listOf("story_id", "title", "setting", "characters", "narrative", "continuity")

    private val SCENARIO_REQUIRED_FIELDS =
      listOf(
        "scenario_id",
        "lesson_id",
        "title",
        "context",
        "prompt",
        "choices",
        "feedback_by_choice",
        "best_choice_id",
        "learning_objective",
      )

    private val PRACTICE_REQUIRED_FIELDS =
      listOf(
        "practice_id",
        "lesson_id",
        "title",
        "instructions",
        "completion_criteria",
        "reflection_questions",
      )

    private val EXAM_REQUIRED_FIELDS =
      listOf(
        "exam_id",
        "exam_type",
        "title",
        "related_ids",
        "question_count",
        "questions",
        "answer_key",
      )

    private val QUESTION_REQUIRED_FIELDS =
      listOf(
        "question_id",
        "question_type",
        "difficulty",
        "prompt",
        "options",
        "learning_objective",
      )

    private val ANSWER_KEY_ENTRY_FIELDS =
      listOf("correct_option_id", "correct_reason", "option_analysis", "learning_point")

    private val ALLOWED_EXAM_TYPES =
      setOf("lesson_exam", "chapter_exam", "part_exam", "final_exam")

    private val ALLOWED_OPTION_IDS = setOf("A", "B", "C", "D")
  }
}

private fun JsonObject.stringOrNull(key: String): String? =
  (this[key] as? JsonPrimitive)?.contentOrNull
