package com.humanpoweracademy.core.database.repository

import androidx.room.withTransaction
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.entity.ReferenceDependencyEntity
import com.humanpoweracademy.core.database.entity.ReferenceDocumentEntity
import com.humanpoweracademy.core.database.entity.ReferenceDocumentVersionEntity
import com.humanpoweracademy.core.database.entity.ReferenceValidationEntity
import com.humanpoweracademy.core.database.storage.LocalReferenceFileStore
import com.humanpoweracademy.core.reference.ActiveReferenceInput
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.JsonDocumentProcessor
import com.humanpoweracademy.core.reference.JsonParseOutcome
import com.humanpoweracademy.core.reference.ParsedJsonDocument
import com.humanpoweracademy.core.reference.ReferenceConflict
import com.humanpoweracademy.core.reference.ReferenceDocumentCategory
import com.humanpoweracademy.core.reference.ReferenceResolutionEngine
import com.humanpoweracademy.core.reference.ReferenceResolutionResult
import com.humanpoweracademy.core.reference.ReferenceValidationStatus
import com.humanpoweracademy.core.reference.ValidationFinding
import com.humanpoweracademy.core.reference.ValidationRuleClassification
import com.humanpoweracademy.core.reference.ValidationSeverity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

data class ReferenceDocumentSummary(
  val documentId: String,
  val documentType: String,
  val category: ReferenceDocumentCategory,
  val title: String,
  val version: String,
  val languages: List<String>,
  val importedAt: Long,
  val updatedAt: Long,
  val validationStatus: ReferenceValidationStatus,
  val isActive: Boolean,
  val checksum: String,
  val formatName: String?,
  val schemaVersion: String?,
  val templateType: String?,
  val storageRelativePath: String,
  val hasDependencyIssue: Boolean,
)

data class ReferenceRegistrySummary(
  val totalCount: Int = 0,
  val activeCount: Int = 0,
  val inactiveCount: Int = 0,
  val attentionRequiredCount: Int = 0,
  val activeConflicts: List<ReferenceConflict> = emptyList(),
)

data class ReferenceVersionRecord(
  val version: String,
  val checksum: String,
  val importedAt: Long,
  val validationStatus: ReferenceValidationStatus,
  val storageRelativePath: String,
  val byteSize: Long,
  val isCurrent: Boolean,
)

data class DependencyStatusItem(
  val targetDocumentId: String,
  val requiredVersion: String?,
  val dependencyType: String,
  val isSatisfied: Boolean,
  val issueMessage: BilingualMessage?,
)

data class ReferenceDocumentDetail(
  val summary: ReferenceDocumentSummary,
  val versions: List<ReferenceVersionRecord>,
  val dependencies: List<DependencyStatusItem>,
  val validations: List<ValidationFinding>,
)

data class ReferenceVersionComparison(
  val documentId: String,
  val versionA: ReferenceVersionRecord,
  val versionB: ReferenceVersionRecord,
  val addedTopLevelKeys: List<String>,
  val removedTopLevelKeys: List<String>,
  val modifiedTopLevelKeys: List<String>,
  val sameChecksum: Boolean,
)

sealed interface ImportReferenceOutcome {
  data class Imported(val documentId: String, val version: String) : ImportReferenceOutcome

  data class Updated(val documentId: String, val previousVersion: String, val newVersion: String) :
    ImportReferenceOutcome

  data class DuplicateDetected(
    val documentId: String,
    val version: String,
    val existingChecksum: String,
    val incomingChecksum: String,
  ) : ImportReferenceOutcome

  data class UpdateConfirmationRequired(
    val documentId: String,
    val existingVersion: String,
    val incomingVersion: String,
    val parsedDocument: ParsedJsonDocument,
  ) : ImportReferenceOutcome

  data class RejectedContentPackage(
    val parsedDocument: ParsedJsonDocument,
  ) : ImportReferenceOutcome

  data class ValidationFailed(
    val parsedDocument: ParsedJsonDocument,
  ) : ImportReferenceOutcome
}

interface ReferenceRegistryRepository {
  val documentsFlow: Flow<List<ReferenceDocumentSummary>>
  val registrySummaryFlow: Flow<ReferenceRegistrySummary>

  fun observeDocumentDetail(documentId: String): Flow<ReferenceDocumentDetail?>

  suspend fun importParsedDocument(
    parsedDocument: ParsedJsonDocument,
    activateOnImport: Boolean = true,
    confirmUpdate: Boolean = false,
  ): ImportReferenceOutcome

  suspend fun setDocumentActive(documentId: String, active: Boolean)

  suspend fun restoreVersion(documentId: String, version: String): Boolean

  suspend fun compareVersions(
    documentId: String,
    versionA: String,
    versionB: String,
  ): ReferenceVersionComparison?

  suspend fun loadOriginalJson(documentId: String, version: String): String?

  suspend fun removeDocument(documentId: String)

  suspend fun resolveActiveReferences(): ReferenceResolutionResult

  suspend fun seedInitialReferencesIfNeeded(initialJsonLoader: suspend () -> List<String>)
}

class RoomReferenceRegistryRepository(
  private val database: HumanPowerDatabase,
  private val fileStore: LocalReferenceFileStore,
  private val jsonProcessor: JsonDocumentProcessor,
  private val resolutionEngine: ReferenceResolutionEngine,
  private val dispatchers: DispatcherProvider,
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : ReferenceRegistryRepository {

  private val documentDao = database.referenceDocumentDao()
  private val versionDao = database.referenceDocumentVersionDao()
  private val dependencyDao = database.referenceDependencyDao()
  private val validationDao = database.referenceValidationDao()

  private val json = Json { ignoreUnknownKeys = true }

  override val documentsFlow: Flow<List<ReferenceDocumentSummary>> =
    combine(
      documentDao.observeAllDocuments(),
      dependencyDao.observeAllDependencies(),
    ) { docs, deps ->
      val docById = docs.associateBy { it.documentId }
      val depsByDoc = deps.groupBy { it.documentId }
      docs.map { entity ->
        val docDeps = depsByDoc[entity.documentId].orEmpty()
        val hasDepIssue =
          docDeps.any { dep ->
            val target = docById[dep.targetDocumentId]
            target == null || !target.activeStatus ||
              (dep.requiredVersion != null && target.version != dep.requiredVersion)
          }
        entity.toSummary(hasDependencyIssue = hasDepIssue)
      }
    }

  override val registrySummaryFlow: Flow<ReferenceRegistrySummary> =
    documentsFlow.map { docs ->
      val activeResolution = resolveActiveReferencesInternal(docs.filter { it.isActive })
      val activeCount = docs.count { it.isActive }
      val inactiveCount = docs.count { !it.isActive }
      val attentionCount =
        docs.count {
          it.validationStatus != ReferenceValidationStatus.VALID || it.hasDependencyIssue
        } + if (activeResolution.hasConflicts) 1 else 0

      ReferenceRegistrySummary(
        totalCount = docs.size,
        activeCount = activeCount,
        inactiveCount = inactiveCount,
        attentionRequiredCount = attentionCount,
        activeConflicts = activeResolution.conflicts,
      )
    }

  override fun observeDocumentDetail(documentId: String): Flow<ReferenceDocumentDetail?> =
    combine(
      documentDao.observeDocumentById(documentId),
      documentDao.observeAllDocuments(),
      versionDao.observeVersionMetadataForDocument(documentId),
      dependencyDao.observeDependenciesForDocument(documentId),
      validationDao.observeValidationsForDocument(documentId),
    ) { docEntity, allDocs, versions, deps, validations ->
      if (docEntity == null) {
        null
      } else {
        val docById = allDocs.associateBy { it.documentId }
        val depItems =
          deps.map { dep ->
            val target = docById[dep.targetDocumentId]
            val issue =
              when {
                target == null ->
                  BilingualMessage(
                    fa = "سند وابسته «${dep.targetDocumentId}» در رجیستری ثبت نشده است.",
                    en = "Required dependency '${dep.targetDocumentId}' is missing from registry.",
                  )
                !target.activeStatus ->
                  BilingualMessage(
                    fa = "سند وابسته «${dep.targetDocumentId}» غیرفعال است.",
                    en = "Required dependency '${dep.targetDocumentId}' is currently inactive.",
                  )
                dep.requiredVersion != null && target.version != dep.requiredVersion ->
                  BilingualMessage(
                    fa =
                      "نسخه سند وابسته «${dep.targetDocumentId}» (${target.version}) با نسخه موردنیاز (${dep.requiredVersion}) متفاوت است.",
                    en =
                      "Dependency '${dep.targetDocumentId}' version (${target.version}) does not match required (${dep.requiredVersion}).",
                  )
                else -> null
              }
            DependencyStatusItem(
              targetDocumentId = dep.targetDocumentId,
              requiredVersion = dep.requiredVersion,
              dependencyType = dep.dependencyType,
              isSatisfied = issue == null,
              issueMessage = issue,
            )
          }

        val hasDepIssue = depItems.any { !it.isSatisfied }
        ReferenceDocumentDetail(
          summary = docEntity.toSummary(hasDependencyIssue = hasDepIssue),
          versions =
            versions.map { v ->
              ReferenceVersionRecord(
                version = v.version,
                checksum = v.checksum,
                importedAt = v.imported_at,
                validationStatus =
                  runCatching { ReferenceValidationStatus.valueOf(v.validation_status) }
                    .getOrDefault(ReferenceValidationStatus.VALID),
                storageRelativePath = v.storage_relative_path,
                byteSize = v.byte_size,
                isCurrent = v.version == docEntity.version,
              )
            },
          dependencies = depItems,
          validations =
            validations.map { valEntity ->
              ValidationFinding(
                ruleId = valEntity.ruleId,
                classification =
                  runCatching { ValidationRuleClassification.valueOf(valEntity.classification) }
                    .getOrDefault(ValidationRuleClassification.DESCRIPTIVE),
                severity =
                  runCatching { ValidationSeverity.valueOf(valEntity.severity) }
                    .getOrDefault(ValidationSeverity.INFORMATION),
                sourceDocumentId = valEntity.sourceDocumentId,
                sourceDocumentVersion = valEntity.documentVersion,
                fieldPath = valEntity.fieldPath,
                message = BilingualMessage(fa = valEntity.messageFa, en = valEntity.messageEn),
              )
            },
        )
      }
    }

  override suspend fun importParsedDocument(
    parsedDocument: ParsedJsonDocument,
    activateOnImport: Boolean,
    confirmUpdate: Boolean,
  ): ImportReferenceOutcome =
    withContext(dispatchers.io) {
      if (parsedDocument.category == ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE) {
        return@withContext ImportReferenceOutcome.RejectedContentPackage(parsedDocument)
      }
      if (parsedDocument.category == ReferenceDocumentCategory.UNSUPPORTED ||
        !parsedDocument.validationReport.isAcceptable
      ) {
        return@withContext ImportReferenceOutcome.ValidationFailed(parsedDocument)
      }

      val existing = documentDao.getDocumentOnce(parsedDocument.documentId)
      if (existing != null) {
        if (existing.version == parsedDocument.version) {
          return@withContext ImportReferenceOutcome.DuplicateDetected(
            documentId = parsedDocument.documentId,
            version = parsedDocument.version,
            existingChecksum = existing.checksum,
            incomingChecksum = parsedDocument.checksumSha256,
          )
        }
        if (!confirmUpdate) {
          return@withContext ImportReferenceOutcome.UpdateConfirmationRequired(
            documentId = parsedDocument.documentId,
            existingVersion = existing.version,
            incomingVersion = parsedDocument.version,
            parsedDocument = parsedDocument,
          )
        }
      }

      val now = nowProvider()
      val stored =
        fileStore.writeJsonVersion(
          documentId = parsedDocument.documentId,
          version = parsedDocument.version,
          checksumSha256 = parsedDocument.checksumSha256,
          jsonContent = parsedDocument.originalJsonContent,
        )

      database.withTransaction {
        val docEntity =
          ReferenceDocumentEntity(
            documentId = parsedDocument.documentId,
            documentType = parsedDocument.documentType,
            category = parsedDocument.category.name,
            title = parsedDocument.title,
            version = parsedDocument.version,
            language = parsedDocument.languages.joinToString(","),
            importedAt = existing?.importedAt ?: now,
            updatedAt = now,
            validationStatus = parsedDocument.validationReport.status.name,
            activeStatus = existing?.activeStatus ?: activateOnImport,
            checksum = parsedDocument.checksumSha256,
            formatName = parsedDocument.schemaMetadata?.formatName,
            schemaVersion = parsedDocument.schemaMetadata?.schemaVersion,
            templateType = parsedDocument.schemaMetadata?.templateType,
            storageRelativePath = stored.relativePath,
          )
        documentDao.upsertDocument(docEntity)

        versionDao.upsertVersion(
          ReferenceDocumentVersionEntity(
            documentId = parsedDocument.documentId,
            version = parsedDocument.version,
            checksum = parsedDocument.checksumSha256,
            importedAt = now,
            validationStatus = parsedDocument.validationReport.status.name,
            storageRelativePath = stored.relativePath,
            byteSize = stored.byteSize,
            originalJsonContent = parsedDocument.originalJsonContent,
          )
        )

        dependencyDao.deleteDependenciesForDocument(parsedDocument.documentId)
        if (parsedDocument.dependencies.isNotEmpty()) {
          dependencyDao.insertDependencies(
            parsedDocument.dependencies.map { dep ->
              ReferenceDependencyEntity(
                documentId = parsedDocument.documentId,
                targetDocumentId = dep.targetDocumentId,
                requiredVersion = dep.requiredVersion,
                dependencyType = dep.dependencyType,
              )
            }
          )
        }

        validationDao.deleteValidationsForDocument(parsedDocument.documentId)
        if (parsedDocument.validationReport.findings.isNotEmpty()) {
          validationDao.insertValidations(
            parsedDocument.validationReport.findings.map { finding ->
              ReferenceValidationEntity(
                documentId = parsedDocument.documentId,
                documentVersion = parsedDocument.version,
                ruleId = finding.ruleId,
                classification = finding.classification.name,
                severity = finding.severity.name,
                sourceDocumentId = finding.sourceDocumentId,
                fieldPath = finding.fieldPath,
                messageFa = finding.message.fa,
                messageEn = finding.message.en,
                validatedAt = now,
              )
            }
          )
        }
      }

      if (existing == null) {
        ImportReferenceOutcome.Imported(parsedDocument.documentId, parsedDocument.version)
      } else {
        ImportReferenceOutcome.Updated(
          documentId = parsedDocument.documentId,
          previousVersion = existing.version,
          newVersion = parsedDocument.version,
        )
      }
    }

  override suspend fun setDocumentActive(documentId: String, active: Boolean) {
    withContext(dispatchers.io) {
      documentDao.setActiveStatus(documentId, active, nowProvider())
    }
  }

  override suspend fun restoreVersion(documentId: String, version: String): Boolean =
    withContext(dispatchers.io) {
      val currentDoc = documentDao.getDocumentOnce(documentId) ?: return@withContext false
      val targetVersion = versionDao.getVersionFull(documentId, version) ?: return@withContext false
      val jsonText =
        fileStore.readJson(targetVersion.storageRelativePath) ?: targetVersion.originalJsonContent

      val parseResult = jsonProcessor.processUtf8String(jsonText)
      if (parseResult !is JsonParseOutcome.Success) return@withContext false
      val parsed = parseResult.document
      val now = nowProvider()

      database.withTransaction {
        documentDao.upsertDocument(
          currentDoc.copy(
            documentType = parsed.documentType,
            category = parsed.category.name,
            title = parsed.title,
            version = targetVersion.version,
            language = parsed.languages.joinToString(","),
            updatedAt = now,
            validationStatus = targetVersion.validationStatus,
            checksum = targetVersion.checksum,
            formatName = parsed.schemaMetadata?.formatName,
            schemaVersion = parsed.schemaMetadata?.schemaVersion,
            templateType = parsed.schemaMetadata?.templateType,
            storageRelativePath = targetVersion.storageRelativePath,
          )
        )

        dependencyDao.deleteDependenciesForDocument(documentId)
        if (parsed.dependencies.isNotEmpty()) {
          dependencyDao.insertDependencies(
            parsed.dependencies.map { dep ->
              ReferenceDependencyEntity(
                documentId = documentId,
                targetDocumentId = dep.targetDocumentId,
                requiredVersion = dep.requiredVersion,
                dependencyType = dep.dependencyType,
              )
            }
          )
        }

        validationDao.deleteValidationsForDocument(documentId)
        if (parsed.validationReport.findings.isNotEmpty()) {
          validationDao.insertValidations(
            parsed.validationReport.findings.map { finding ->
              ReferenceValidationEntity(
                documentId = documentId,
                documentVersion = targetVersion.version,
                ruleId = finding.ruleId,
                classification = finding.classification.name,
                severity = finding.severity.name,
                sourceDocumentId = finding.sourceDocumentId,
                fieldPath = finding.fieldPath,
                messageFa = finding.message.fa,
                messageEn = finding.message.en,
                validatedAt = now,
              )
            }
          )
        }
      }
      true
    }

  override suspend fun compareVersions(
    documentId: String,
    versionA: String,
    versionB: String,
  ): ReferenceVersionComparison? =
    withContext(dispatchers.io) {
      val currentDoc = documentDao.getDocumentOnce(documentId) ?: return@withContext null
      val entityA = versionDao.getVersionFull(documentId, versionA) ?: return@withContext null
      val entityB = versionDao.getVersionFull(documentId, versionB) ?: return@withContext null

      val rawA = fileStore.readJson(entityA.storageRelativePath) ?: entityA.originalJsonContent
      val rawB = fileStore.readJson(entityB.storageRelativePath) ?: entityB.originalJsonContent

      val objA = runCatching { json.parseToJsonElement(rawA) as? JsonObject }.getOrNull()
      val objB = runCatching { json.parseToJsonElement(rawB) as? JsonObject }.getOrNull()

      val keysA = objA?.keys.orEmpty()
      val keysB = objB?.keys.orEmpty()
      val added = (keysB - keysA).sorted()
      val removed = (keysA - keysB).sorted()
      val modified =
        (keysA intersect keysB)
          .filter { key -> objA?.get(key) != objB?.get(key) }
          .sorted()

      ReferenceVersionComparison(
        documentId = documentId,
        versionA = entityA.toRecord(isCurrent = entityA.version == currentDoc.version),
        versionB = entityB.toRecord(isCurrent = entityB.version == currentDoc.version),
        addedTopLevelKeys = added,
        removedTopLevelKeys = removed,
        modifiedTopLevelKeys = modified,
        sameChecksum = entityA.checksum == entityB.checksum,
      )
    }

  override suspend fun loadOriginalJson(documentId: String, version: String): String? =
    withContext(dispatchers.io) {
      val versionEntity = versionDao.getVersionFull(documentId, version) ?: return@withContext null
      fileStore.readJson(versionEntity.storageRelativePath) ?: versionEntity.originalJsonContent
    }

  override suspend fun removeDocument(documentId: String) {
    withContext(dispatchers.io) {
      val versions = versionDao.getVersionMetadataOnce(documentId)
      val paths = versions.map { it.storage_relative_path }
      database.withTransaction {
        documentDao.deleteDocumentById(documentId)
      }
      fileStore.deleteRelativePaths(paths)
    }
  }

  override suspend fun resolveActiveReferences(): ReferenceResolutionResult =
    withContext(dispatchers.io) {
      val activeSummaries = documentDao.getActiveDocumentsOnce().map { it.toSummary(false) }
      resolveActiveReferencesInternal(activeSummaries)
    }

  override suspend fun seedInitialReferencesIfNeeded(initialJsonLoader: suspend () -> List<String>) {
    withContext(dispatchers.io) {
      if (fileStore.isInitialSeedCompleted()) return@withContext
      val existingDocs = documentDao.getAllDocumentsOnce()
      if (existingDocs.isEmpty()) {
        val rawDocs = initialJsonLoader()
        rawDocs.forEach { rawJson ->
          when (val parsed = jsonProcessor.processUtf8String(rawJson)) {
            is JsonParseOutcome.Success -> {
              importParsedDocument(
                parsedDocument = parsed.document,
                activateOnImport = true,
                confirmUpdate = false,
              )
            }
            is JsonParseOutcome.Failure -> Unit
          }
        }
      }
      fileStore.markInitialSeedCompleted()
    }
  }

  private suspend fun resolveActiveReferencesInternal(
    activeSummaries: List<ReferenceDocumentSummary>
  ): ReferenceResolutionResult {
    val inputs =
      activeSummaries.mapNotNull { summary ->
        val raw = loadOriginalJson(summary.documentId, summary.version) ?: return@mapNotNull null
        val rootObj = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
          ?: return@mapNotNull null
        ActiveReferenceInput(
          documentId = summary.documentId,
          version = summary.version,
          category = summary.category,
          rootObject = rootObj,
        )
      }
    return resolutionEngine.resolve(inputs)
  }

  private fun ReferenceDocumentEntity.toSummary(hasDependencyIssue: Boolean): ReferenceDocumentSummary =
    ReferenceDocumentSummary(
      documentId = documentId,
      documentType = documentType,
      category =
        runCatching { ReferenceDocumentCategory.valueOf(category) }
          .getOrDefault(ReferenceDocumentCategory.EXPLICIT_OTHER_REFERENCE),
      title = title,
      version = version,
      languages = language.split(",").filter { it.isNotBlank() },
      importedAt = importedAt,
      updatedAt = updatedAt,
      validationStatus =
        runCatching { ReferenceValidationStatus.valueOf(validationStatus) }
          .getOrDefault(ReferenceValidationStatus.VALID),
      isActive = activeStatus,
      checksum = checksum,
      formatName = formatName,
      schemaVersion = schemaVersion,
      templateType = templateType,
      storageRelativePath = storageRelativePath,
      hasDependencyIssue = hasDependencyIssue,
    )

  private fun ReferenceDocumentVersionEntity.toRecord(isCurrent: Boolean): ReferenceVersionRecord =
    ReferenceVersionRecord(
      version = version,
      checksum = checksum,
      importedAt = importedAt,
      validationStatus =
        runCatching { ReferenceValidationStatus.valueOf(validationStatus) }
          .getOrDefault(ReferenceValidationStatus.VALID),
      storageRelativePath = storageRelativePath,
      byteSize = byteSize,
      isCurrent = isCurrent,
    )
}
