package com.humanpoweracademy.core.reference

enum class ReferenceDocumentCategory {
  EDUCATIONAL_ARCHITECTURE_REFERENCE,
  CONTENT_SCHEMA_REFERENCE,
  EXPLICIT_OTHER_REFERENCE,
  CONTENT_PACKAGE_FIXTURE,
  UNSUPPORTED,
}

enum class ValidationRuleClassification {
  REQUIRED,
  RECOMMENDED,
  DESCRIPTIVE,
  OPTIONAL,
}

enum class ValidationSeverity {
  ERROR,
  WARNING,
  INFORMATION,
}

enum class ReferenceValidationStatus {
  VALID,
  VALID_WITH_WARNINGS,
  INVALID,
}

data class BilingualMessage(
  val fa: String,
  val en: String,
)

data class ValidationFinding(
  val ruleId: String,
  val classification: ValidationRuleClassification,
  val severity: ValidationSeverity,
  val sourceDocumentId: String? = null,
  val sourceDocumentVersion: String? = null,
  val fieldPath: String? = null,
  val message: BilingualMessage,
)

data class ValidationReport(
  val status: ReferenceValidationStatus,
  val findings: List<ValidationFinding>,
) {
  val isAcceptable: Boolean
    get() = status != ReferenceValidationStatus.INVALID

  val errorCount: Int
    get() = findings.count { it.severity == ValidationSeverity.ERROR }

  val warningCount: Int
    get() = findings.count { it.severity == ValidationSeverity.WARNING }

  val informationCount: Int
    get() = findings.count { it.severity == ValidationSeverity.INFORMATION }
}

data class ReferenceDependencySpec(
  val targetDocumentId: String,
  val requiredVersion: String? = null,
  val dependencyType: String = "REQUIRES",
)

data class SchemaMetadata(
  val formatName: String,
  val schemaVersion: String,
  val templateType: String,
)

data class ParsedJsonDocument(
  val category: ReferenceDocumentCategory,
  val documentId: String,
  val documentType: String,
  val title: String,
  val version: String,
  val languages: List<String>,
  val checksumSha256: String,
  val dependencies: List<ReferenceDependencySpec>,
  val schemaMetadata: SchemaMetadata?,
  val unknownCompatibleFields: List<String>,
  val originalJsonContent: String,
  val validationReport: ValidationReport,
)
