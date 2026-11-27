package com.humanpoweracademy.core.reference

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

sealed interface JsonParseOutcome {
  data class Success(
    val document: ParsedJsonDocument,
    val rootObject: JsonObject,
  ) : JsonParseOutcome

  data class Failure(
    val errorCode: JsonErrorCode,
    val message: BilingualMessage,
  ) : JsonParseOutcome
}

enum class JsonErrorCode {
  EMPTY_FILE,
  INVALID_UTF8_ENCODING,
  MALFORMED_JSON,
  ROOT_NOT_JSON_OBJECT,
}

class JsonDocumentProcessor {

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = false
  }

  fun processBytes(rawBytes: ByteArray): JsonParseOutcome {
    if (rawBytes.isEmpty()) {
      return JsonParseOutcome.Failure(
        errorCode = JsonErrorCode.EMPTY_FILE,
        message =
          BilingualMessage(
            fa = "فایل انتخاب‌شده خالی است و هیچ محتوای JSON ندارد.",
            en = "The selected file is empty and contains no JSON content.",
          ),
      )
    }

    val decodedText =
      try {
        decodeStrictUtf8(rawBytes)
      } catch (_: CharacterCodingException) {
        return JsonParseOutcome.Failure(
          errorCode = JsonErrorCode.INVALID_UTF8_ENCODING,
          message =
            BilingualMessage(
              fa = "کدگذاری فایل معتبر نیست. فایل‌های مرجع باید با فرمت UTF-8 ذخیره شده باشند.",
              en = "Invalid file encoding. Reference files must be UTF-8 encoded.",
            ),
        )
      }

    return processUtf8String(decodedText)
  }

  fun processUtf8String(rawJson: String): JsonParseOutcome {
    val trimmed = rawJson.trimStart('\uFEFF').trim()
    if (trimmed.isEmpty()) {
      return JsonParseOutcome.Failure(
        errorCode = JsonErrorCode.EMPTY_FILE,
        message =
          BilingualMessage(
            fa = "فایل انتخاب‌شده خالی است و هیچ محتوای JSON ندارد.",
            en = "The selected file is empty and contains no JSON content.",
          ),
      )
    }

    val parsedElement =
      try {
        json.parseToJsonElement(trimmed)
      } catch (_: Exception) {
        return JsonParseOutcome.Failure(
          errorCode = JsonErrorCode.MALFORMED_JSON,
          message =
            BilingualMessage(
              fa = "ساختار JSON فایل نامعتبر است و قابل خواندن نیست.",
              en = "The file contains malformed JSON syntax and cannot be parsed.",
            ),
        )
      }

    val rootObject =
      parsedElement as? JsonObject
        ?: return JsonParseOutcome.Failure(
          errorCode = JsonErrorCode.ROOT_NOT_JSON_OBJECT,
          message =
            BilingualMessage(
              fa = "ریشه سند JSON باید یک آبجکت معتبر باشد.",
              en = "The JSON root element must be a valid JSON object.",
            ),
        )

    val checksum = sha256Hex(rawJson.toByteArray(StandardCharsets.UTF_8))
    val parsedDocument = classifyAndInspect(rootObject, rawJson, checksum)
    return JsonParseOutcome.Success(document = parsedDocument, rootObject = rootObject)
  }

  fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
  }

  private fun decodeStrictUtf8(bytes: ByteArray): String {
    val decoder =
      StandardCharsets.UTF_8
        .newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    val decoded = decoder.decode(ByteBuffer.wrap(bytes)).toString()
    return decoded.removePrefix("\uFEFF")
  }

  private fun classifyAndInspect(
    root: JsonObject,
    rawJson: String,
    checksum: String,
  ): ParsedJsonDocument {
    val findings = mutableListOf<ValidationFinding>()

    val docTypeProp = root.stringOrNull("document_type")
    val formatName = root.stringOrNull("format_name")
    val templateType = root.stringOrNull("template_type")
    val packageManifest = root["package_manifest"] as? JsonObject

    return when {
      docTypeProp == EDUCATIONAL_ARCH_DOC_TYPE -> {
        inspectArchitectureReference(root, rawJson, checksum, findings)
      }
      formatName == MASTER_FORMAT_NAME || templateType == MASTER_TEMPLATE_TYPE -> {
        inspectMasterSchemaReference(root, rawJson, checksum, findings)
      }
      docTypeProp in SUPPORTED_OTHER_DOC_TYPES -> {
        inspectOtherExplicitReference(root, rawJson, checksum, findings)
      }
      packageManifest != null -> {
        inspectContentPackage(root, packageManifest, rawJson, checksum, findings)
      }
      else -> {
        findings +=
          ValidationFinding(
            ruleId = "JSON_CLASSIFICATION_UNSUPPORTED",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            fieldPath = "document_type",
            message =
              BilingualMessage(
                fa =
                  "نوع سند پشتیبانی نمی‌شود یا ویژگی‌های ریشه‌ای مرجع در فایل یافت نشد.",
                en =
                  "Unsupported document type or missing recognized reference root properties.",
              ),
          )
        ParsedJsonDocument(
          category = ReferenceDocumentCategory.UNSUPPORTED,
          documentId = root.stringOrNull("document_id") ?: "UNSUPPORTED_${checksum.take(8)}",
          documentType = docTypeProp ?: formatName ?: "UNKNOWN",
          title = root.stringOrNull("title") ?: "Unsupported JSON Document",
          version = root.stringOrNull("version") ?: "0.0.0",
          languages = extractLanguages(root["language"]),
          checksumSha256 = checksum,
          dependencies = extractDependencies(root),
          schemaMetadata = null,
          unknownCompatibleFields = emptyList(),
          originalJsonContent = rawJson,
          validationReport = buildReport(findings),
        )
      }
    }
  }

  private fun inspectArchitectureReference(
    root: JsonObject,
    rawJson: String,
    checksum: String,
    findings: MutableList<ValidationFinding>,
  ): ParsedJsonDocument {
    val requiredRootFields = listOf("document_type", "document_id", "title", "version", "language")
    requiredRootFields.forEach { field ->
      if (!root.containsKey(field) || root[field].isEffectivelyEmpty()) {
        findings +=
          ValidationFinding(
            ruleId = "ARCH_REF_REQUIRED_${field.uppercase()}",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            fieldPath = field,
            message =
              BilingualMessage(
                fa = "فیلد الزامی «$field» در سند مرجع معماری وجود ندارد یا خالی است.",
                en = "Required field '$field' is missing or empty in architecture reference.",
              ),
          )
      }
    }

    val stages = root["ascent_stages"] as? JsonArray
    if (stages == null || stages.isEmpty()) {
      findings +=
        ValidationFinding(
          ruleId = "ARCH_REF_ASCENT_STAGES",
          classification = ValidationRuleClassification.RECOMMENDED,
          severity = ValidationSeverity.WARNING,
          fieldPath = "ascent_stages",
          message =
            BilingualMessage(
              fa = "فهرست مراحل صعود (ascent_stages) در این مرجع تعریف نشده است.",
              en = "The 'ascent_stages' list is not defined in this architecture reference.",
            ),
        )
    }

    val unknownFields =
      root.keys.filter { it !in KNOWN_ARCH_FIELDS }.sorted()
    if (unknownFields.isNotEmpty()) {
      findings +=
        ValidationFinding(
          ruleId = "COMPAT_UNKNOWN_FIELDS_PRESERVED",
          classification = ValidationRuleClassification.OPTIONAL,
          severity = ValidationSeverity.INFORMATION,
          message =
            BilingualMessage(
              fa =
                "فیلدهای ناشناخته سازگار بدون حذف حفظ شدند: ${unknownFields.joinToString(", ")}",
              en =
                "Compatible unknown fields preserved safely: ${unknownFields.joinToString(", ")}",
            ),
        )
    }

    val docId = root.stringOrNull("document_id") ?: ""
    val version = root.stringOrNull("version") ?: ""
    return ParsedJsonDocument(
      category = ReferenceDocumentCategory.EDUCATIONAL_ARCHITECTURE_REFERENCE,
      documentId = docId.ifBlank { "MISSING_ID_${checksum.take(8)}" },
      documentType = EDUCATIONAL_ARCH_DOC_TYPE,
      title = root.stringOrNull("title") ?: "Architecture Reference",
      version = version.ifBlank { "0.0.0" },
      languages = extractLanguages(root["language"]),
      checksumSha256 = checksum,
      dependencies = extractDependencies(root),
      schemaMetadata = null,
      unknownCompatibleFields = unknownFields,
      originalJsonContent = rawJson,
      validationReport = buildReport(findings),
    )
  }

  private fun inspectMasterSchemaReference(
    root: JsonObject,
    rawJson: String,
    checksum: String,
    findings: MutableList<ValidationFinding>,
  ): ParsedJsonDocument {
    val formatName = root.stringOrNull("format_name")
    val schemaVersion = root.stringOrNull("schema_version")
    val templateType = root.stringOrNull("template_type")

    if (formatName != MASTER_FORMAT_NAME) {
      findings +=
        ValidationFinding(
          ruleId = "SCHEMA_FORMAT_NAME_INVALID",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          fieldPath = "format_name",
          message =
            BilingualMessage(
              fa = "مقدار format_name باید برابر با $MASTER_FORMAT_NAME باشد.",
              en = "Field 'format_name' must equal '$MASTER_FORMAT_NAME'.",
            ),
        )
    }

    if (schemaVersion.isNullOrBlank()) {
      findings +=
        ValidationFinding(
          ruleId = "SCHEMA_VERSION_MISSING",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          fieldPath = "schema_version",
          message =
            BilingualMessage(
              fa = "فیلد الزامی schema_version در مرجع اسکیما وجود ندارد.",
              en = "Required field 'schema_version' is missing in schema reference.",
            ),
        )
    } else if (!isSupportedMajorSchemaVersion(schemaVersion)) {
      findings +=
        ValidationFinding(
          ruleId = "SCHEMA_VERSION_UNSUPPORTED",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          fieldPath = "schema_version",
          message =
            BilingualMessage(
              fa = "نسخه اسکیما ($schemaVersion) توسط این نسخه برنامه پشتیبانی نمی‌شود.",
              en = "Schema version '$schemaVersion' is not supported by this app version.",
            ),
        )
    }

    if (templateType != MASTER_TEMPLATE_TYPE) {
      findings +=
        ValidationFinding(
          ruleId = "SCHEMA_TEMPLATE_TYPE_INVALID",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          fieldPath = "template_type",
          message =
            BilingualMessage(
              fa = "فیلد template_type باید برابر با $MASTER_TEMPLATE_TYPE باشد.",
              en = "Field 'template_type' must equal '$MASTER_TEMPLATE_TYPE'.",
            ),
        )
    }

    listOf("package_contract", "content_model").forEach { requiredSection ->
      if (root[requiredSection] !is JsonObject) {
        findings +=
          ValidationFinding(
            ruleId = "SCHEMA_SECTION_MISSING_${requiredSection.uppercase()}",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            fieldPath = requiredSection,
            message =
              BilingualMessage(
                fa = "بخش الزامی «$requiredSection» در مرجع اسکیما یافت نشد.",
                en = "Required schema section '$requiredSection' is missing.",
              ),
          )
      }
    }

    findings +=
      ValidationFinding(
        ruleId = "SCHEMA_NOT_COURSE_CONTENT",
        classification = ValidationRuleClassification.DESCRIPTIVE,
        severity = ValidationSeverity.INFORMATION,
        fieldPath = "compatibility_policy.template_file_is_importable_course_content",
        message =
          BilingualMessage(
            fa =
              "این فایل مرجع قرارداد اسکیما است و هرگز به‌عنوان بسته درس یا فصل وارد نمی‌شود.",
            en =
              "This file is a content schema reference and will never be imported as course lessons.",
          ),
      )

    val unknownFields = root.keys.filter { it !in KNOWN_SCHEMA_FIELDS }.sorted()
    if (unknownFields.isNotEmpty()) {
      findings +=
        ValidationFinding(
          ruleId = "COMPAT_UNKNOWN_FIELDS_PRESERVED",
          classification = ValidationRuleClassification.OPTIONAL,
          severity = ValidationSeverity.INFORMATION,
          message =
            BilingualMessage(
              fa = "فیلدهای ناشناخته سازگار حفظ شدند: ${unknownFields.joinToString(", ")}",
              en = "Compatible unknown fields preserved: ${unknownFields.joinToString(", ")}",
            ),
        )
    }

    val majorVersion = schemaVersion?.substringBefore('.') ?: "2"
    val derivedDocId =
      root.stringOrNull("document_id") ?: "HPA_CONTENT_SCHEMA_V$majorVersion"
    val courseTitle = (root["course"] as? JsonObject)?.stringOrNull("title_fa")
    val derivedTitle =
      root.stringOrNull("title")
        ?: if (!courseTitle.isNullOrBlank()) {
          "مرجع اسکیمای محتوا v${schemaVersion ?: "2.0.0"} — $courseTitle"
        } else {
          "HUMAN POWER ACADEMY Master Content Schema v${schemaVersion ?: "2.0.0"}"
        }

    return ParsedJsonDocument(
      category = ReferenceDocumentCategory.CONTENT_SCHEMA_REFERENCE,
      documentId = derivedDocId,
      documentType = MASTER_TEMPLATE_TYPE,
      title = derivedTitle,
      version = schemaVersion ?: "0.0.0",
      languages = extractLanguages(root["language"]),
      checksumSha256 = checksum,
      dependencies = extractDependencies(root),
      schemaMetadata =
        SchemaMetadata(
          formatName = formatName ?: "",
          schemaVersion = schemaVersion ?: "",
          templateType = templateType ?: "",
        ),
      unknownCompatibleFields = unknownFields,
      originalJsonContent = rawJson,
      validationReport = buildReport(findings),
    )
  }

  private fun inspectOtherExplicitReference(
    root: JsonObject,
    rawJson: String,
    checksum: String,
    findings: MutableList<ValidationFinding>,
  ): ParsedJsonDocument {
    val docType = root.stringOrNull("document_type") ?: "EXPLICIT_REFERENCE"
    val requiredFields = listOf("document_type", "document_id", "title", "version")
    requiredFields.forEach { field ->
      if (!root.containsKey(field) || root[field].isEffectivelyEmpty()) {
        findings +=
          ValidationFinding(
            ruleId = "OTHER_REF_REQUIRED_${field.uppercase()}",
            classification = ValidationRuleClassification.REQUIRED,
            severity = ValidationSeverity.ERROR,
            fieldPath = field,
            message =
              BilingualMessage(
                fa = "فیلد الزامی «$field» در سند مرجع وجود ندارد.",
                en = "Required field '$field' is missing in reference document.",
              ),
          )
      }
    }

    val unknownFields = root.keys.filter { it !in KNOWN_ARCH_FIELDS }.sorted()
    return ParsedJsonDocument(
      category = ReferenceDocumentCategory.EXPLICIT_OTHER_REFERENCE,
      documentId = root.stringOrNull("document_id")?.takeIf { it.isNotBlank() }
        ?: "MISSING_ID_${checksum.take(8)}",
      documentType = docType,
      title = root.stringOrNull("title") ?: docType,
      version = root.stringOrNull("version")?.takeIf { it.isNotBlank() } ?: "0.0.0",
      languages = extractLanguages(root["language"]),
      checksumSha256 = checksum,
      dependencies = extractDependencies(root),
      schemaMetadata = null,
      unknownCompatibleFields = unknownFields,
      originalJsonContent = rawJson,
      validationReport = buildReport(findings),
    )
  }

  private fun inspectContentPackage(
    root: JsonObject,
    manifest: JsonObject,
    rawJson: String,
    checksum: String,
    findings: MutableList<ValidationFinding>,
  ): ParsedJsonDocument {
    val packageId = manifest.stringOrNull("package_id") ?: "UNKNOWN_PACKAGE"
    val packageType = manifest.stringOrNull("package_type") ?: "content_package"
    val schemaVersion = manifest.stringOrNull("schema_version") ?: "0.0.0"
    val packageVersion = manifest.stringOrNull("package_version") ?: "0.0.0"
    val title = manifest.stringOrNull("title") ?: packageId

    if (packageId == "UNKNOWN_PACKAGE") {
      findings +=
        ValidationFinding(
          ruleId = "PKG_MANIFEST_PACKAGE_ID_MISSING",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          fieldPath = "package_manifest.package_id",
          message =
            BilingualMessage(
              fa = "شناسه بسته (package_id) در package_manifest یافت نشد.",
              en = "Missing 'package_id' in package_manifest.",
            ),
        )
    }

    if (!isSupportedMajorSchemaVersion(schemaVersion)) {
      findings +=
        ValidationFinding(
          ruleId = "PKG_SCHEMA_VERSION_UNSUPPORTED",
          classification = ValidationRuleClassification.REQUIRED,
          severity = ValidationSeverity.ERROR,
          fieldPath = "package_manifest.schema_version",
          message =
            BilingualMessage(
              fa = "نسخه اسکیمای بسته ($schemaVersion) پشتیبانی نمی‌شود.",
              en = "Package schema_version '$schemaVersion' is unsupported.",
            ),
        )
    }

    findings +=
      ValidationFinding(
        ruleId = "PKG_CONTENT_PACKAGE_DETECTED",
        classification = ValidationRuleClassification.DESCRIPTIVE,
        severity = ValidationSeverity.INFORMATION,
        fieldPath = "package_manifest",
        message =
          BilingualMessage(
            fa =
              "این فایل به‌عنوان بسته محتوایی شناسایی شد و آماده اعتبارسنجی با مرجع اسکیما است.",
            en =
              "Identified as a content package ready for schema and dependency validation.",
          ),
      )

    val unknownFields = root.keys.filter { it !in KNOWN_PACKAGE_TOP_FIELDS }.sorted()
    if (unknownFields.isNotEmpty()) {
      findings +=
        ValidationFinding(
          ruleId = "COMPAT_UNKNOWN_FIELDS_PRESERVED",
          classification = ValidationRuleClassification.OPTIONAL,
          severity = ValidationSeverity.INFORMATION,
          message =
            BilingualMessage(
              fa = "فیلدهای ناشناخته سازگار حفظ شدند: ${unknownFields.joinToString(", ")}",
              en = "Compatible unknown fields preserved: ${unknownFields.joinToString(", ")}",
            ),
        )
    }

    return ParsedJsonDocument(
      category = ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE,
      documentId = packageId,
      documentType = packageType,
      title = title,
      version = packageVersion,
      languages = extractLanguages(manifest["language"]),
      checksumSha256 = checksum,
      dependencies = extractPackageDependencies(manifest),
      schemaMetadata =
        SchemaMetadata(
          formatName = MASTER_FORMAT_NAME,
          schemaVersion = schemaVersion,
          templateType = packageType,
        ),
      unknownCompatibleFields = unknownFields,
      originalJsonContent = rawJson,
      validationReport = buildReport(findings),
    )
  }

  private fun extractLanguages(element: JsonElement?): List<String> =
    when (element) {
      is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let(::listOf) ?: emptyList()
      is JsonArray ->
        element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
      else -> emptyList()
    }

  private fun extractDependencies(root: JsonObject): List<ReferenceDependencySpec> {
    val deps = mutableListOf<ReferenceDependencySpec>()
    val depArray = root["dependencies"] as? JsonArray
    depArray?.forEach { item ->
      when (item) {
        is JsonPrimitive ->
          item.contentOrNull?.takeIf { it.isNotBlank() }?.let {
            deps += ReferenceDependencySpec(targetDocumentId = it)
          }
        is JsonObject -> {
          val id = item.stringOrNull("document_id") ?: item.stringOrNull("id")
          if (!id.isNullOrBlank()) {
            deps +=
              ReferenceDependencySpec(
                targetDocumentId = id,
                requiredVersion = item.stringOrNull("version") ?: item.stringOrNull("required_version"),
                dependencyType = item.stringOrNull("dependency_type") ?: "REQUIRES",
              )
          }
        }
        else -> Unit
      }
    }
    return deps
  }

  private fun extractPackageDependencies(manifest: JsonObject): List<ReferenceDependencySpec> {
    val dependsOn = manifest["depends_on"] as? JsonArray ?: return emptyList()
    return dependsOn.mapNotNull { el ->
      when (el) {
        is JsonPrimitive ->
          el.contentOrNull?.takeIf { it.isNotBlank() }?.let {
            ReferenceDependencySpec(targetDocumentId = it)
          }
        is JsonObject -> {
          val id = el.stringOrNull("package_id") ?: el.stringOrNull("document_id")
          id?.takeIf { it.isNotBlank() }?.let {
            ReferenceDependencySpec(
              targetDocumentId = it,
              requiredVersion = el.stringOrNull("version"),
            )
          }
        }
        else -> null
      }
    }
  }

  private fun isSupportedMajorSchemaVersion(version: String): Boolean {
    val major = version.substringBefore('.').toIntOrNull() ?: return false
    return major == 2
  }

  companion object {
    const val EDUCATIONAL_ARCH_DOC_TYPE = "HUMAN_POWER_ACADEMY_REFERENCE"
    const val MASTER_FORMAT_NAME = "HUMAN_POWER_ACADEMY_CONTENT"
    const val MASTER_TEMPLATE_TYPE = "master_content_format_reference"

    val SUPPORTED_OTHER_DOC_TYPES =
      setOf(
        "HUMAN_POWER_ACADEMY_GLOSSARY_REFERENCE",
        "HUMAN_POWER_ACADEMY_SOURCE_REFERENCE",
        "HUMAN_POWER_ACADEMY_CURRICULUM_GUIDELINE",
      )

    private val KNOWN_ARCH_FIELDS =
      setOf(
        "document_type",
        "document_id",
        "title",
        "version",
        "language",
        "purpose",
        "project",
        "architecture_principles",
        "ascent_stages",
        "learning_unit_blueprint",
        "story_system",
        "practice_system",
        "assessment_system",
        "reference_library",
        "data_and_import_rules",
        "offline_requirements",
        "app_update_constraints",
        "relationship_to_other_files",
        "dependencies",
      )

    private val KNOWN_SCHEMA_FIELDS =
      setOf(
        "format_name",
        "schema_version",
        "template_type",
        "language",
        "direction",
        "course",
        "package_contract",
        "content_model",
        "quality_standards",
        "app_behavior_contract",
        "authoring_template",
        "compatibility_policy",
        "dependencies",
      )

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

    fun buildReport(findings: List<ValidationFinding>): ValidationReport {
      val hasError = findings.any { it.severity == ValidationSeverity.ERROR }
      val hasWarning = findings.any { it.severity == ValidationSeverity.WARNING }
      val status =
        when {
          hasError -> ReferenceValidationStatus.INVALID
          hasWarning -> ReferenceValidationStatus.VALID_WITH_WARNINGS
          else -> ReferenceValidationStatus.VALID
        }
      return ValidationReport(status = status, findings = findings)
    }
  }
}

private fun JsonObject.stringOrNull(key: String): String? =
  (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonElement?.isEffectivelyEmpty(): Boolean =
  when (this) {
    null -> true
    is JsonPrimitive -> contentOrNull.isNullOrBlank()
    is JsonArray -> isEmpty()
    is JsonObject -> isEmpty()
  }
