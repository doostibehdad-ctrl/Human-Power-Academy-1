package com.humanpoweracademy.core.database.repository

import androidx.room.withTransaction
import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.content.ContentPackageParser
import com.humanpoweracademy.core.content.ContentPackageType
import com.humanpoweracademy.core.content.ExistingPackageRef
import com.humanpoweracademy.core.content.PackageCounts
import com.humanpoweracademy.core.content.PackageOperationResult
import com.humanpoweracademy.core.content.PackageOperationType
import com.humanpoweracademy.core.content.PackageUpdateDiff
import com.humanpoweracademy.core.content.PackageValidationContext
import com.humanpoweracademy.core.content.ParsedContentItem
import com.humanpoweracademy.core.content.ParsedContentPackage
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.entity.ContentImportHistoryEntity
import com.humanpoweracademy.core.database.entity.ContentItemEntity
import com.humanpoweracademy.core.database.entity.ContentPackageEntity
import com.humanpoweracademy.core.database.entity.ContentPackageVersionEntity
import com.humanpoweracademy.core.database.entity.ContentValidationEntity
import com.humanpoweracademy.core.database.entity.PackageDependencyEntity
import com.humanpoweracademy.core.database.entity.UserContentProgressEntity
import com.humanpoweracademy.core.database.storage.LocalContentPackageFileStore
import com.humanpoweracademy.core.reference.ActiveReferenceInput
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.JsonDocumentProcessor
import com.humanpoweracademy.core.reference.JsonParseOutcome
import com.humanpoweracademy.core.reference.ParsedJsonDocument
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
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

interface ContentPackageRepository {
  val packagesFlow: Flow<List<ContentPackageSummary>>
  val contentItemsFlow: Flow<List<ContentItemSummary>>
  val importHistoryFlow: Flow<List<ContentImportHistoryRecord>>
  val orphanedProgressFlow: Flow<List<UserContentProgressRecord>>

  fun observePackageDetail(packageId: String): Flow<ContentPackageDetail?>

  suspend fun inspectPackageBytes(bytes: ByteArray): PackageInspectionOutcome

  suspend fun inspectPackageString(rawJson: String): PackageInspectionOutcome

  suspend fun importOrUpdatePackage(
    parsedPackage: ParsedContentPackage,
    confirmWarnings: Boolean = false,
    confirmUpdate: Boolean = false,
    onBeforeCommitForTest: (() -> Unit)? = null,
  ): ImportPackageOutcome

  suspend fun recordCancelledImport(
    parsedPackage: ParsedContentPackage,
    reason: BilingualMessage,
  )

  suspend fun setPackageActive(
    packageId: String,
    active: Boolean,
    confirmWithDependents: Boolean = false,
  ): PackageStateChangeOutcome

  suspend fun revalidatePackage(packageId: String): ReferenceValidationStatus?

  suspend fun revalidateAllPackages(): Int

  suspend fun compareVersions(
    packageId: String,
    versionA: String,
    versionB: String,
  ): ContentPackageVersionComparison?

  suspend fun restoreVersion(packageId: String, version: String): Boolean

  suspend fun loadOriginalJson(packageId: String, version: String): String?

  suspend fun removePackage(
    packageId: String,
    confirmWithDependents: Boolean = false,
  ): RemovePackageOutcome

  suspend fun upsertUserProgress(
    contentId: String,
    itemType: ContentItemType,
    progressState: String,
    noteText: String? = null,
    scorePercent: Int? = null,
  )
}

class RoomContentPackageRepository(
  private val database: HumanPowerDatabase,
  private val fileStore: LocalContentPackageFileStore,
  private val referenceRegistry: ReferenceRegistryRepository,
  private val jsonProcessor: JsonDocumentProcessor,
  private val resolutionEngine: ReferenceResolutionEngine,
  private val packageParser: ContentPackageParser,
  private val dispatchers: DispatcherProvider,
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : ContentPackageRepository {

  private val packageDao = database.contentPackageDao()
  private val versionDao = database.contentPackageVersionDao()
  private val itemDao = database.contentItemDao()
  private val dependencyDao = database.packageDependencyDao()
  private val historyDao = database.contentImportHistoryDao()
  private val validationDao = database.contentValidationDao()
  private val progressDao = database.userContentProgressDao()
  private val lessonProgressDao = database.lessonProgressDao()
  private val refDocDao = database.referenceDocumentDao()
  private val metadataDao = database.localApplicationMetadataDao()

  private val json = Json { ignoreUnknownKeys = true }

  override val packagesFlow: Flow<List<ContentPackageSummary>> =
    combine(
      packageDao.observeAllPackages(),
      dependencyDao.observeAllDependencies(),
      itemDao.observeAllItems(),
      refDocDao.observeAllDocuments(),
    ) { pkgs, deps, items, refDocs ->
      val pkgById = pkgs.associateBy { it.packageId }
      val refById = refDocs.associateBy { it.documentId }
      val depsByPkg = deps.groupBy { it.packageId }
      val stagesByPkg =
        items
          .groupBy { it.packageId }
          .mapValues { (_, list) -> list.mapNotNull { it.stageId }.distinct() }

      pkgs.map { entity ->
        val pkgDeps = depsByPkg[entity.packageId].orEmpty()
        val hasDepIssue =
          pkgDeps.any { dep ->
            val targetRef = refById[dep.targetId]
            val targetPkg = pkgById[dep.targetId]
            when {
              targetRef != null ->
                !targetRef.activeStatus ||
                  (dep.requiredVersion != null && targetRef.version != dep.requiredVersion)
              targetPkg != null ->
                !targetPkg.activeStatus ||
                  (dep.requiredVersion != null && targetPkg.packageVersion != dep.requiredVersion)
              else -> true
            }
          }
        entity.toSummary(
          hasDependencyIssue = hasDepIssue,
          stageIds = stagesByPkg[entity.packageId].orEmpty(),
        )
      }
    }

  override val contentItemsFlow: Flow<List<ContentItemSummary>> =
    combine(
      itemDao.observeAllItems(),
      packageDao.observeAllPackages(),
    ) { items, pkgs ->
      val activeByPkgId = pkgs.associate { it.packageId to it.activeStatus }
      items.map { it.toSummary(isPackageActive = activeByPkgId[it.packageId] == true) }
    }

  override val importHistoryFlow: Flow<List<ContentImportHistoryRecord>> =
    historyDao.observeAllHistory().map { list ->
      list.map { entity ->
        ContentImportHistoryRecord(
          id = entity.id,
          packageId = entity.packageId,
          packageVersion = entity.packageVersion,
          operationType =
            runCatching { PackageOperationType.valueOf(entity.operationType) }
              .getOrDefault(PackageOperationType.IMPORT),
          result =
            runCatching { PackageOperationResult.valueOf(entity.result) }
              .getOrDefault(PackageOperationResult.SUCCESS),
          errorCount = entity.errorCount,
          warningCount = entity.warningCount,
          summary = BilingualMessage(fa = entity.summaryFa, en = entity.summaryEn),
          detailsJson = entity.detailsJson,
          occurredAt = entity.occurredAt,
        )
      }
    }

  override val orphanedProgressFlow: Flow<List<UserContentProgressRecord>> =
    progressDao.observeOrphanedProgress().map { rows ->
      rows.map { row ->
        UserContentProgressRecord(
          contentId = row.contentId,
          itemType =
            runCatching { ContentItemType.valueOf(row.itemType) }
              .getOrDefault(ContentItemType.LESSON),
          progressState = row.progressState,
          noteText = row.noteText,
          scorePercent = row.scorePercent,
          isOrphaned = row.isOrphaned,
          updatedAt = row.updatedAt,
        )
      }
    }

  override fun observePackageDetail(packageId: String): Flow<ContentPackageDetail?> =
    combine(
      packageDao.observePackageById(packageId),
      packageDao.observeAllPackages(),
      dependencyDao.observeAllDependencies(),
      refDocDao.observeAllDocuments(),
      itemDao.observeItemsForPackage(packageId),
      versionDao.observeVersionMetadataForPackage(packageId),
      validationDao.observeValidationsForPackage(packageId),
    ) { values ->
      val pkgEntity = values[0] as? com.humanpoweracademy.core.database.entity.ContentPackageEntity
        ?: return@combine null
      @Suppress("UNCHECKED_CAST")
      val allPkgs = values[1] as List<ContentPackageEntity>
      @Suppress("UNCHECKED_CAST")
      val allDeps = values[2] as List<PackageDependencyEntity>
      @Suppress("UNCHECKED_CAST")
      val allRefs = values[3] as List<com.humanpoweracademy.core.database.entity.ReferenceDocumentEntity>
      @Suppress("UNCHECKED_CAST")
      val pkgItems = values[4] as List<ContentItemEntity>
      @Suppress("UNCHECKED_CAST")
      val versions = values[5] as List<com.humanpoweracademy.core.database.dao.ContentPackageVersionProjection>
      @Suppress("UNCHECKED_CAST")
      val validations = values[6] as List<ContentValidationEntity>

      val pkgById = allPkgs.associateBy { it.packageId }
      val refById = allRefs.associateBy { it.documentId }
      val depsByPkg = allDeps.groupBy { it.packageId }
      val pkgDeps = depsByPkg[packageId].orEmpty()

      val depItems =
        pkgDeps.map { dep ->
          val isCircular = dep.targetId == packageId || hasCycle(packageId, dep.targetId, depsByPkg)
          val targetRef = refById[dep.targetId]
          val targetPkg = pkgById[dep.targetId]
          val issue =
            when {
              isCircular ->
                BilingualMessage(
                  fa = "وابستگی چرخه‌ای به «${dep.targetId}» وجود دارد.",
                  en = "Circular dependency detected involving '${dep.targetId}'.",
                )
              targetRef != null ->
                when {
                  !targetRef.activeStatus ->
                    BilingualMessage(
                      fa = "سند مرجع وابسته «${dep.targetId}» غیرفعال است.",
                      en = "Dependent reference '${dep.targetId}' is inactive.",
                    )
                  dep.requiredVersion != null && targetRef.version != dep.requiredVersion ->
                    BilingualMessage(
                      fa = "نسخه مرجع «${dep.targetId}» با نسخه موردنیاز (${dep.requiredVersion}) متفاوت است.",
                      en = "Reference '${dep.targetId}' version mismatch (required ${dep.requiredVersion}).",
                    )
                  else -> null
                }
              targetPkg != null ->
                when {
                  !targetPkg.activeStatus ->
                    BilingualMessage(
                      fa = "بسته وابسته «${dep.targetId}» غیرفعال است.",
                      en = "Dependency package '${dep.targetId}' is inactive.",
                    )
                  dep.requiredVersion != null && targetPkg.packageVersion != dep.requiredVersion ->
                    BilingualMessage(
                      fa = "نسخه بسته «${dep.targetId}» (${targetPkg.packageVersion}) با نسخه موردنیاز (${dep.requiredVersion}) متفاوت است.",
                      en = "Package '${dep.targetId}' version (${targetPkg.packageVersion}) does not match required (${dep.requiredVersion}).",
                    )
                  else -> null
                }
              else ->
                BilingualMessage(
                  fa = "بسته یا مرجع موردنیاز «${dep.targetId}» هنوز وارد نشده است.",
                  en = "Required dependency '${dep.targetId}' is not imported yet.",
                )
            }
          PackageDependencyStatusItem(
            targetId = dep.targetId,
            requiredVersion = dep.requiredVersion,
            dependencyType = dep.dependencyType,
            isSatisfied = issue == null,
            isCircular = isCircular,
            issueMessage = issue,
          )
        }

      val dependentPkgIds =
        allDeps
          .filter { it.targetId == packageId && it.packageId != packageId }
          .map { it.packageId }
          .distinct()
          .sorted()

      val summary =
        pkgEntity.toSummary(
          hasDependencyIssue = depItems.any { !it.isSatisfied },
          stageIds = pkgItems.mapNotNull { it.stageId }.distinct(),
        )

      ContentPackageDetail(
        summary = summary,
        items = pkgItems.map { it.toSummary(isPackageActive = pkgEntity.activeStatus) },
        versions =
          versions.map { v ->
            ContentPackageVersionRecord(
              version = v.package_version,
              checksum = v.checksum,
              importedAt = v.imported_at,
              validationStatus =
                runCatching { ReferenceValidationStatus.valueOf(v.validation_status) }
                  .getOrDefault(ReferenceValidationStatus.VALID),
              storageRelativePath = v.storage_relative_path,
              byteSize = v.byte_size,
              isCurrent = v.package_version == pkgEntity.packageVersion,
            )
          },
        dependencies = depItems,
        dependentPackageIds = dependentPkgIds,
        validations =
          validations.map { ve ->
            ValidationFinding(
              ruleId = ve.ruleId,
              classification =
                runCatching { ValidationRuleClassification.valueOf(ve.classification) }
                  .getOrDefault(ValidationRuleClassification.DESCRIPTIVE),
              severity =
                runCatching { ValidationSeverity.valueOf(ve.severity) }
                  .getOrDefault(ValidationSeverity.INFORMATION),
              sourceDocumentId = ve.sourceDocumentId,
              sourceDocumentVersion = ve.packageVersion,
              fieldPath = ve.fieldPath,
              message = BilingualMessage(fa = ve.messageFa, en = ve.messageEn),
            )
          },
      )
    }

  override suspend fun inspectPackageBytes(bytes: ByteArray): PackageInspectionOutcome =
    withContext(dispatchers.io) {
      when (val outcome = jsonProcessor.processBytes(bytes)) {
        is JsonParseOutcome.Failure -> PackageInspectionOutcome.ParseError(outcome.message)
        is JsonParseOutcome.Success -> inspectParsedOutcome(outcome)
      }
    }

  override suspend fun inspectPackageString(rawJson: String): PackageInspectionOutcome =
    withContext(dispatchers.io) {
      when (val outcome = jsonProcessor.processUtf8String(rawJson)) {
        is JsonParseOutcome.Failure -> PackageInspectionOutcome.ParseError(outcome.message)
        is JsonParseOutcome.Success -> inspectParsedOutcome(outcome)
      }
    }

  private suspend fun inspectParsedOutcome(outcome: JsonParseOutcome.Success): PackageInspectionOutcome {
    val parsedDoc = outcome.document
    if (parsedDoc.category != ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE) {
      return PackageInspectionOutcome.NotAContentPackage(parsedDoc)
    }
    val context = buildValidationContext()
    val resolution = referenceRegistry.resolveActiveReferences()
    val pkgReport =
      resolutionEngine.validateContentPackage(
        packageRoot = outcome.rootObject,
        resolution = resolution,
        packageContext = context.validationContext,
        requireActiveDependencies = false,
      )
    val mergedFindings =
      mergeValidationFindings(parsedDoc.validationReport.findings, pkgReport.findings)
    val mergedReport = JsonDocumentProcessor.buildReport(mergedFindings)

    val parsedPkg =
      packageParser.parsePackage(
        parsedDocument = parsedDoc,
        rootObject = outcome.rootObject,
        validationReport = mergedReport,
        existingStageByItemId = context.existingStageByItemId,
      )

    val existingEntity = packageDao.getPackageOnce(parsedPkg.manifest.packageId)
    val existingSummary =
      existingEntity?.let {
        val existingItems = itemDao.getItemsForPackageOnce(it.packageId)
        it.toSummary(
          hasDependencyIssue = false,
          stageIds = existingItems.mapNotNull { item -> item.stageId }.distinct(),
        )
      }

    val isDup =
      existingEntity != null && existingEntity.packageVersion == parsedPkg.manifest.packageVersion

    val updateDiff =
      if (existingEntity != null && !isDup) {
        val existingItems = itemDao.getItemsForPackageOnce(existingEntity.packageId).map { it.toParsedItem() }
        val progressIds = progressDao.getAllProgressOnce().map { it.contentId }.toSet()
        val externalChildRefs =
          itemDao.getAllItemsOnce()
            .filter { it.packageId != existingEntity.packageId && it.parentId != null }
            .groupBy({ it.parentId!! }, { it.contentId })
        packageParser.computeUpdateDiff(
          existingPackageId = existingEntity.packageId,
          existingVersion = existingEntity.packageVersion,
          incomingVersion = parsedPkg.manifest.packageVersion,
          existingItems = existingItems,
          incomingItems = parsedPkg.items,
          existingProgressContentIds = progressIds.intersect(existingItems.map { it.contentId }.toSet()),
          externalChildReferencesByParentId = externalChildRefs,
        )
      } else {
        null
      }

    return PackageInspectionOutcome.Ready(
      parsedPackage = parsedPkg,
      existingPackage = existingSummary,
      updateDiff = updateDiff,
      isDuplicateVersion = isDup,
      requiresWarningConfirmation = mergedReport.warningCount > 0 || (updateDiff?.orphanedProgressContentIds?.isNotEmpty() == true),
    )
  }

  override suspend fun importOrUpdatePackage(
    parsedPackage: ParsedContentPackage,
    confirmWarnings: Boolean,
    confirmUpdate: Boolean,
    onBeforeCommitForTest: (() -> Unit)?,
  ): ImportPackageOutcome =
    withContext(dispatchers.io) {
      val pkgId = parsedPackage.manifest.packageId
      val pkgVersion = parsedPackage.manifest.packageVersion
      val now = nowProvider()

      // Re-run validation synchronously against latest DB state
      val rootObj =
        runCatching { json.parseToJsonElement(parsedPackage.originalJsonContent) as? JsonObject }
          .getOrNull()
          ?: return@withContext ImportPackageOutcome.Failed(
            pkgId,
            BilingualMessage(fa = "ساختار JSON بسته قابل پردازش نیست.", en = "Unable to re-parse package JSON."),
          )

      val context = buildValidationContext()
      val resolution = referenceRegistry.resolveActiveReferences()
      val freshReport =
        resolutionEngine.validateContentPackage(
          packageRoot = rootObj,
          resolution = resolution,
          packageContext = context.validationContext,
          requireActiveDependencies = false,
        )
      val mergedReport =
        JsonDocumentProcessor.buildReport(
          mergeValidationFindings(
            parsedPackage.validationReport.findings.filter { it.ruleId.startsWith("PKG_") },
            freshReport.findings,
          )
        )

      val existing = packageDao.getPackageOnce(pkgId)
      if (existing != null && existing.packageVersion == pkgVersion) {
        logHistory(
          packageId = pkgId,
          packageVersion = pkgVersion,
          op = if (parsedPackage.manifest.isUpdate) PackageOperationType.UPDATE else PackageOperationType.IMPORT,
          result = PackageOperationResult.BLOCKED,
          report = mergedReport,
          summary =
            BilingualMessage(
              fa = "بسته تکراری «$pkgId» نسخه $pkgVersion مسدود شد.",
              en = "Duplicate package '$pkgId' version $pkgVersion blocked.",
            ),
          detailsJson = buildHistoryDetailsJson(parsedPackage.counts, mergedReport, null),
          occurredAt = now,
        )
        return@withContext ImportPackageOutcome.DuplicateDetected(
          packageId = pkgId,
          version = pkgVersion,
          existingChecksum = existing.checksum,
          incomingChecksum = parsedPackage.checksumSha256,
        )
      }

      if (mergedReport.errorCount > 0) {
        logHistory(
          packageId = pkgId,
          packageVersion = pkgVersion,
          op = if (existing != null) PackageOperationType.UPDATE else PackageOperationType.IMPORT,
          result = PackageOperationResult.BLOCKED,
          report = mergedReport,
          summary =
            BilingualMessage(
              fa = "ورود بسته «$pkgId» به دلیل ${mergedReport.errorCount} خطای اعتبارسنجی متوقف شد.",
              en = "Import of '$pkgId' blocked due to ${mergedReport.errorCount} validation error(s).",
            ),
          detailsJson = buildHistoryDetailsJson(parsedPackage.counts, mergedReport, null),
          occurredAt = now,
        )
        return@withContext ImportPackageOutcome.BlockedByValidation(pkgId, mergedReport)
      }

      val diff =
        if (existing != null) {
          val existingItems = itemDao.getItemsForPackageOnce(existing.packageId).map { it.toParsedItem() }
          val progressIds = progressDao.getAllProgressOnce().map { it.contentId }.toSet()
          val externalRefs =
            itemDao.getAllItemsOnce()
              .filter { it.packageId != existing.packageId && it.parentId != null }
              .groupBy({ it.parentId!! }, { it.contentId })
          packageParser.computeUpdateDiff(
            existingPackageId = existing.packageId,
            existingVersion = existing.packageVersion,
            incomingVersion = pkgVersion,
            existingItems = existingItems,
            incomingItems = parsedPackage.items,
            existingProgressContentIds = progressIds.intersect(existingItems.map { it.contentId }.toSet()),
            externalChildReferencesByParentId = externalRefs,
          )
        } else {
          null
        }

      if (existing != null && !confirmUpdate) {
        return@withContext ImportPackageOutcome.UpdateConfirmationRequired(
          parsedPackage = parsedPackage.copy(validationReport = mergedReport),
          existingVersion = existing.packageVersion,
          diff = diff,
        )
      }

      val hasWarnings =
        mergedReport.warningCount > 0 || (diff?.orphanedProgressContentIds?.isNotEmpty() == true)
      if (hasWarnings && !confirmWarnings) {
        return@withContext ImportPackageOutcome.WarningConfirmationRequired(
          parsedPackage = parsedPackage.copy(validationReport = mergedReport),
          diff = diff,
        )
      }

      // Check whether mandatory dependencies are currently present & active
      val strictDepReport =
        resolutionEngine.validateContentPackage(
          packageRoot = rootObj,
          resolution = resolution,
          packageContext = context.validationContext,
          requireActiveDependencies = true,
        )
      val canActivate = strictDepReport.errorCount == 0

      val storedFile =
        fileStore.writePackageVersion(
          packageId = pkgId,
          version = pkgVersion,
          checksumSha256 = parsedPackage.checksumSha256,
          jsonContent = parsedPackage.originalJsonContent,
        )

      var historyId = 0L
      val opType = if (existing == null) PackageOperationType.IMPORT else PackageOperationType.UPDATE

      val txResult =
        runCatching {
          database.withTransaction {
            val previousItemIds =
              if (existing != null) {
                itemDao.getItemsForPackageOnce(pkgId).map { it.contentId }.toSet()
              } else {
                emptySet()
              }

            val incomingItemIds = parsedPackage.items.map { it.contentId }.toSet()
            val removedItemIds = (previousItemIds - incomingItemIds).toList()

            val pkgEntity =
              ContentPackageEntity(
                packageId = pkgId,
                packageType = parsedPackage.manifest.packageType,
                packageRole = parsedPackage.manifest.packageRole,
                schemaVersion = parsedPackage.manifest.schemaVersion,
                packageVersion = pkgVersion,
                language = parsedPackage.manifest.language,
                title = parsedPackage.manifest.title,
                description = parsedPackage.manifest.description,
                createdAt = parsedPackage.manifest.createdAt,
                importedAt = existing?.importedAt ?: now,
                updatedAt = now,
                validationStatus = mergedReport.status.name,
                activeStatus = if (existing != null) existing.activeStatus && canActivate else canActivate,
                checksum = parsedPackage.checksumSha256,
                storageRelativePath = storedFile.relativePath,
                partsCount = parsedPackage.counts.partsCount,
                chaptersCount = parsedPackage.counts.chaptersCount,
                lessonsCount = parsedPackage.counts.lessonsCount,
                scenariosCount = parsedPackage.counts.scenariosCount,
                practicesCount = parsedPackage.counts.practicesCount,
                examsCount = parsedPackage.counts.examsCount,
                sourcesCount = parsedPackage.counts.sourcesCount,
                isUpdate = parsedPackage.manifest.isUpdate,
                replacesPackageId = parsedPackage.manifest.replacesPackageId,
                contentIdsJson = json.encodeToString(ListSerializer(String.serializer()), parsedPackage.manifest.contentIds),
              )
            packageDao.upsertPackage(pkgEntity)

            versionDao.upsertVersion(
              ContentPackageVersionEntity(
                packageId = pkgId,
                packageVersion = pkgVersion,
                checksum = parsedPackage.checksumSha256,
                importedAt = now,
                validationStatus = mergedReport.status.name,
                storageRelativePath = storedFile.relativePath,
                byteSize = storedFile.byteSize,
                originalJsonContent = parsedPackage.originalJsonContent,
              )
            )

            itemDao.deleteItemsForPackage(pkgId)
            if (parsedPackage.items.isNotEmpty()) {
              itemDao.insertItems(
                parsedPackage.items.map { item ->
                  ContentItemEntity(
                    contentId = item.contentId,
                    packageId = pkgId,
                    itemType = item.itemType.name,
                    parentId = item.parentId,
                    stageId = item.stageId,
                    orderNumber = item.orderNumber,
                    title = item.title,
                    description = item.description,
                    checksum = item.checksumSha256,
                    rawJsonObject = item.rawJsonObject,
                  )
                }
              )
            }

            dependencyDao.deleteDependenciesForPackage(pkgId)
            if (parsedPackage.dependencies.isNotEmpty()) {
              dependencyDao.insertDependencies(
                parsedPackage.dependencies.map { dep ->
                  PackageDependencyEntity(
                    packageId = pkgId,
                    targetId = dep.targetDocumentId,
                    requiredVersion = dep.requiredVersion,
                    dependencyType = dep.dependencyType,
                  )
                }
              )
            }

            validationDao.deleteValidationsForPackage(pkgId)
            if (mergedReport.findings.isNotEmpty()) {
              validationDao.insertValidations(
                mergedReport.findings.map { f ->
                  ContentValidationEntity(
                    packageId = pkgId,
                    packageVersion = pkgVersion,
                    ruleId = f.ruleId,
                    classification = f.classification.name,
                    severity = f.severity.name,
                    sourceDocumentId = f.sourceDocumentId,
                    fieldPath = f.fieldPath,
                    messageFa = f.message.fa,
                    messageEn = f.message.en,
                    validatedAt = now,
                  )
                }
              )
            }

            // Preserve user progress; mark removed IDs orphaned & recover restored IDs
            if (removedItemIds.isNotEmpty()) {
              progressDao.setOrphanedForContentIds(removedItemIds, orphaned = true, updatedAt = now)
              lessonProgressDao.setOrphanedForLessonIds(removedItemIds, orphaned = true, updatedAt = now)
            }
            if (incomingItemIds.isNotEmpty()) {
              progressDao.setOrphanedForContentIds(incomingItemIds.toList(), orphaned = false, updatedAt = now)
              lessonProgressDao.setOrphanedForLessonIds(incomingItemIds.toList(), orphaned = false, updatedAt = now)
            }

            val totalCount = packageDao.countPackages()
            metadataDao.getMetadataOnce()?.let { meta ->
              metadataDao.upsertMetadata(
                meta.copy(
                  contentPackagesImportedCount = totalCount,
                  lastOpenedAtEpochMillis = now,
                )
              )
            }

            historyId =
              historyDao.insertEntry(
                ContentImportHistoryEntity(
                  packageId = pkgId,
                  packageVersion = pkgVersion,
                  operationType = opType.name,
                  result = PackageOperationResult.SUCCESS.name,
                  errorCount = mergedReport.errorCount,
                  warningCount = mergedReport.warningCount,
                  summaryFa =
                    if (existing == null) "بسته «$pkgId» نسخه $pkgVersion با موفقیت وارد شد."
                    else "بسته «$pkgId» به نسخه $pkgVersion به‌روزرسانی شد.",
                  summaryEn =
                    if (existing == null) "Imported package '$pkgId' v$pkgVersion."
                    else "Updated package '$pkgId' to v$pkgVersion.",
                  detailsJson = buildHistoryDetailsJson(parsedPackage.counts, mergedReport, diff),
                  occurredAt = now,
                )
              )

            onBeforeCommitForTest?.invoke()
          }
        }

      if (txResult.isFailure) {
        // Transaction rolled back automatically; remove orphaned file written for this version
        fileStore.deleteRelativePaths(listOf(storedFile.relativePath))
        val causeMsg = txResult.exceptionOrNull()?.message ?: "Transaction failed"
        logHistory(
          packageId = pkgId,
          packageVersion = pkgVersion,
          op = opType,
          result = PackageOperationResult.FAILED,
          report = mergedReport,
          summary =
            BilingualMessage(
              fa = "خطای اتمیک در ذخیره بسته «$pkgId»: تمامی تغییرات بازگردانی شدند.",
              en = "Atomic transaction failed for '$pkgId': rolled back cleanly ($causeMsg).",
            ),
          detailsJson = buildHistoryDetailsJson(parsedPackage.counts, mergedReport, diff),
          occurredAt = now,
        )
        return@withContext ImportPackageOutcome.Failed(
          packageId = pkgId,
          message =
            BilingualMessage(
              fa = "ذخیره بسته «$pkgId» ناموفق بود و تمام تغییرات به‌صورت اتمیک بازگردانی شد.",
              en = "Failed to import '$pkgId'; all changes were rolled back atomically ($causeMsg).",
            ),
        )
      }

      val finalIsActive = packageDao.getPackageOnce(pkgId)?.activeStatus ?: canActivate
      if (existing == null) {
        ImportPackageOutcome.Imported(
          packageId = pkgId,
          version = pkgVersion,
          isActive = finalIsActive,
          counts = parsedPackage.counts,
          warningCount = mergedReport.warningCount,
          historyEntryId = historyId,
        )
      } else {
        ImportPackageOutcome.Updated(
          packageId = pkgId,
          previousVersion = existing.packageVersion,
          newVersion = pkgVersion,
          isActive = finalIsActive,
          counts = parsedPackage.counts,
          diff = diff,
          warningCount = mergedReport.warningCount,
          historyEntryId = historyId,
        )
      }
    }

  override suspend fun recordCancelledImport(
    parsedPackage: ParsedContentPackage,
    reason: BilingualMessage,
  ) {
    withContext(dispatchers.io) {
      logHistory(
        packageId = parsedPackage.manifest.packageId,
        packageVersion = parsedPackage.manifest.packageVersion,
        op =
          if (parsedPackage.manifest.isUpdate) PackageOperationType.UPDATE
          else PackageOperationType.IMPORT,
        result = PackageOperationResult.CANCELLED,
        report = parsedPackage.validationReport,
        summary = reason,
        detailsJson = buildHistoryDetailsJson(parsedPackage.counts, parsedPackage.validationReport, null),
        occurredAt = nowProvider(),
      )
    }
  }

  override suspend fun setPackageActive(
    packageId: String,
    active: Boolean,
    confirmWithDependents: Boolean,
  ): PackageStateChangeOutcome =
    withContext(dispatchers.io) {
      val pkg = packageDao.getPackageOnce(packageId)
        ?: return@withContext PackageStateChangeOutcome.Blocked(
          packageId = packageId,
          message = BilingualMessage(fa = "بسته یافت نشد.", en = "Package not found."),
        )
      val now = nowProvider()

      if (active) {
        val rawJson = loadOriginalJson(packageId, pkg.packageVersion)
        val rootObj = rawJson?.let { runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
        if (rootObj == null) {
          return@withContext PackageStateChangeOutcome.Blocked(
            packageId = packageId,
            message = BilingualMessage(fa = "فایل JSON بسته در دسترس نیست.", en = "Original package JSON is missing."),
          )
        }
        val context = buildValidationContext(excludingPackageId = packageId)
        val resolution = referenceRegistry.resolveActiveReferences()
        val strictReport =
          resolutionEngine.validateContentPackage(
            packageRoot = rootObj,
            resolution = resolution,
            packageContext = context.validationContext,
            requireActiveDependencies = true,
          )
        if (strictReport.errorCount > 0) {
          val firstError = strictReport.findings.firstOrNull { it.severity == ValidationSeverity.ERROR }
          logHistory(
            packageId = packageId,
            packageVersion = pkg.packageVersion,
            op = PackageOperationType.ACTIVATE,
            result = PackageOperationResult.BLOCKED,
            report = strictReport,
            summary =
              firstError?.message
                ?: BilingualMessage(
                  fa = "فعال‌سازی بسته به دلیل وابستگی یا خطای اسکیما مسدود شد.",
                  en = "Activation blocked due to missing dependencies or schema conflicts.",
                ),
            detailsJson = buildHistoryDetailsJson(pkg.toCounts(), strictReport, null),
            occurredAt = now,
          )
          return@withContext PackageStateChangeOutcome.Blocked(
            packageId = packageId,
            message =
              firstError?.message
                ?: BilingualMessage(
                  fa = "فعال‌سازی بسته ممکن نیست؛ وابستگی‌های الزامی فعال نیستند.",
                  en = "Cannot activate package until mandatory dependencies are imported and active.",
                ),
            findings = strictReport.findings,
          )
        }

        packageDao.setActiveStatus(packageId, true, now)
        historyDao.insertEntry(
          ContentImportHistoryEntity(
            packageId = packageId,
            packageVersion = pkg.packageVersion,
            operationType = PackageOperationType.ACTIVATE.name,
            result = PackageOperationResult.SUCCESS.name,
            errorCount = strictReport.errorCount,
            warningCount = strictReport.warningCount,
            summaryFa = "بسته «$packageId» فعال شد.",
            summaryEn = "Activated package '$packageId'.",
            detailsJson = "{}",
            occurredAt = now,
          )
        )
        PackageStateChangeOutcome.Updated(packageId, true)
      } else {
        val activeDependents = findActiveDependents(packageId)
        if (activeDependents.isNotEmpty() && !confirmWithDependents) {
          return@withContext PackageStateChangeOutcome.DependentWarningRequired(
            packageId = packageId,
            activeDependentIds = activeDependents,
          )
        }
        packageDao.setActiveStatus(packageId, false, now)
        historyDao.insertEntry(
          ContentImportHistoryEntity(
            packageId = packageId,
            packageVersion = pkg.packageVersion,
            operationType = PackageOperationType.DEACTIVATE.name,
            result = PackageOperationResult.SUCCESS.name,
            errorCount = 0,
            warningCount = if (activeDependents.isNotEmpty()) 1 else 0,
            summaryFa = "بسته «$packageId» غیرفعال شد.",
            summaryEn = "Deactivated package '$packageId'.",
            detailsJson = "{}",
            occurredAt = now,
          )
        )
        PackageStateChangeOutcome.Updated(packageId, false)
      }
    }

  override suspend fun revalidatePackage(packageId: String): ReferenceValidationStatus? =
    withContext(dispatchers.io) {
      val pkg = packageDao.getPackageOnce(packageId) ?: return@withContext null
      val rawJson = loadOriginalJson(packageId, pkg.packageVersion) ?: return@withContext null
      val rootObj = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
        ?: return@withContext null

      val context = buildValidationContext(excludingPackageId = packageId)
      val resolution = referenceRegistry.resolveActiveReferences()
      val report =
        resolutionEngine.validateContentPackage(
          packageRoot = rootObj,
          resolution = resolution,
          packageContext = context.validationContext,
          requireActiveDependencies = pkg.activeStatus,
        )
      val now = nowProvider()
      database.withTransaction {
        val updatedActive = if (report.errorCount > 0) false else pkg.activeStatus
        packageDao.upsertPackage(
          pkg.copy(
            validationStatus = report.status.name,
            activeStatus = updatedActive,
            updatedAt = now,
          )
        )
        validationDao.deleteValidationsForPackage(packageId)
        if (report.findings.isNotEmpty()) {
          validationDao.insertValidations(
            report.findings.map { f ->
              ContentValidationEntity(
                packageId = packageId,
                packageVersion = pkg.packageVersion,
                ruleId = f.ruleId,
                classification = f.classification.name,
                severity = f.severity.name,
                sourceDocumentId = f.sourceDocumentId,
                fieldPath = f.fieldPath,
                messageFa = f.message.fa,
                messageEn = f.message.en,
                validatedAt = now,
              )
            }
          )
        }
      }
      report.status
    }

  override suspend fun revalidateAllPackages(): Int =
    withContext(dispatchers.io) {
      val all = packageDao.getAllPackagesOnce()
      all.forEach { revalidatePackage(it.packageId) }
      all.size
    }

  override suspend fun compareVersions(
    packageId: String,
    versionA: String,
    versionB: String,
  ): ContentPackageVersionComparison? =
    withContext(dispatchers.io) {
      val currentPkg = packageDao.getPackageOnce(packageId) ?: return@withContext null
      val entityA = versionDao.getVersionFull(packageId, versionA) ?: return@withContext null
      val entityB = versionDao.getVersionFull(packageId, versionB) ?: return@withContext null

      val rawA = fileStore.readJson(entityA.storageRelativePath) ?: entityA.originalJsonContent
      val rawB = fileStore.readJson(entityB.storageRelativePath) ?: entityB.originalJsonContent

      val objA = runCatching { json.parseToJsonElement(rawA) as? JsonObject }.getOrNull()
      val objB = runCatching { json.parseToJsonElement(rawB) as? JsonObject }.getOrNull()

      val keysA = objA?.keys.orEmpty()
      val keysB = objB?.keys.orEmpty()
      val addedKeys = (keysB - keysA).sorted()
      val removedKeys = (keysA - keysB).sorted()
      val modifiedKeys =
        (keysA intersect keysB).filter { key -> objA?.get(key) != objB?.get(key) }.sorted()

      val itemDiff =
        if (objA != null && objB != null) {
          val parsedA =
            (jsonProcessor.processUtf8String(rawA) as? JsonParseOutcome.Success)?.let {
              packageParser.parsePackage(it.document, objA, it.document.validationReport)
            }
          val parsedB =
            (jsonProcessor.processUtf8String(rawB) as? JsonParseOutcome.Success)?.let {
              packageParser.parsePackage(it.document, objB, it.document.validationReport)
            }
          if (parsedA != null && parsedB != null) {
            packageParser.computeUpdateDiff(
              existingPackageId = packageId,
              existingVersion = versionA,
              incomingVersion = versionB,
              existingItems = parsedA.items,
              incomingItems = parsedB.items,
              existingProgressContentIds = emptySet(),
            )
          } else {
            null
          }
        } else {
          null
        }

      ContentPackageVersionComparison(
        packageId = packageId,
        versionA = entityA.toRecord(isCurrent = entityA.packageVersion == currentPkg.packageVersion),
        versionB = entityB.toRecord(isCurrent = entityB.packageVersion == currentPkg.packageVersion),
        addedTopLevelKeys = addedKeys,
        removedTopLevelKeys = removedKeys,
        modifiedTopLevelKeys = modifiedKeys,
        sameChecksum = entityA.checksum == entityB.checksum,
        itemDiff = itemDiff,
      )
    }

  override suspend fun restoreVersion(packageId: String, version: String): Boolean =
    withContext(dispatchers.io) {
      val currentPkg = packageDao.getPackageOnce(packageId) ?: return@withContext false
      val targetVersion = versionDao.getVersionFull(packageId, version) ?: return@withContext false
      val rawJson =
        fileStore.readJson(targetVersion.storageRelativePath) ?: targetVersion.originalJsonContent
      val parseOutcome = jsonProcessor.processUtf8String(rawJson) as? JsonParseOutcome.Success
        ?: return@withContext false

      val context = buildValidationContext(excludingPackageId = packageId)
      val resolution = referenceRegistry.resolveActiveReferences()
      val pkgReport =
        resolutionEngine.validateContentPackage(
          packageRoot = parseOutcome.rootObject,
          resolution = resolution,
          packageContext = context.validationContext,
          requireActiveDependencies = false,
        )
      val parsedPkg =
        packageParser.parsePackage(
          parsedDocument = parseOutcome.document,
          rootObject = parseOutcome.rootObject,
          validationReport = pkgReport,
          existingStageByItemId = context.existingStageByItemId,
        )
      val now = nowProvider()

      database.withTransaction {
        val currentItemIds = itemDao.getItemsForPackageOnce(packageId).map { it.contentId }.toSet()
        val restoredItemIds = parsedPkg.items.map { it.contentId }.toSet()
        val removedIds = (currentItemIds - restoredItemIds).toList()

        packageDao.upsertPackage(
          currentPkg.copy(
            packageType = parsedPkg.manifest.packageType,
            packageRole = parsedPkg.manifest.packageRole,
            schemaVersion = parsedPkg.manifest.schemaVersion,
            packageVersion = targetVersion.packageVersion,
            language = parsedPkg.manifest.language,
            title = parsedPkg.manifest.title,
            description = parsedPkg.manifest.description,
            createdAt = parsedPkg.manifest.createdAt,
            updatedAt = now,
            validationStatus = pkgReport.status.name,
            checksum = targetVersion.checksum,
            storageRelativePath = targetVersion.storageRelativePath,
            partsCount = parsedPkg.counts.partsCount,
            chaptersCount = parsedPkg.counts.chaptersCount,
            lessonsCount = parsedPkg.counts.lessonsCount,
            scenariosCount = parsedPkg.counts.scenariosCount,
            practicesCount = parsedPkg.counts.practicesCount,
            examsCount = parsedPkg.counts.examsCount,
            sourcesCount = parsedPkg.counts.sourcesCount,
            isUpdate = parsedPkg.manifest.isUpdate,
            replacesPackageId = parsedPkg.manifest.replacesPackageId,
            contentIdsJson = json.encodeToString(ListSerializer(String.serializer()), parsedPkg.manifest.contentIds),
          )
        )

        itemDao.deleteItemsForPackage(packageId)
        if (parsedPkg.items.isNotEmpty()) {
          itemDao.insertItems(
            parsedPkg.items.map { item ->
              ContentItemEntity(
                contentId = item.contentId,
                packageId = packageId,
                itemType = item.itemType.name,
                parentId = item.parentId,
                stageId = item.stageId,
                orderNumber = item.orderNumber,
                title = item.title,
                description = item.description,
                checksum = item.checksumSha256,
                rawJsonObject = item.rawJsonObject,
              )
            }
          )
        }

        dependencyDao.deleteDependenciesForPackage(packageId)
        if (parsedPkg.dependencies.isNotEmpty()) {
          dependencyDao.insertDependencies(
            parsedPkg.dependencies.map { dep ->
              PackageDependencyEntity(
                packageId = packageId,
                targetId = dep.targetDocumentId,
                requiredVersion = dep.requiredVersion,
                dependencyType = dep.dependencyType,
              )
            }
          )
        }

        validationDao.deleteValidationsForPackage(packageId)
        if (pkgReport.findings.isNotEmpty()) {
          validationDao.insertValidations(
            pkgReport.findings.map { f ->
              ContentValidationEntity(
                packageId = packageId,
                packageVersion = targetVersion.packageVersion,
                ruleId = f.ruleId,
                classification = f.classification.name,
                severity = f.severity.name,
                sourceDocumentId = f.sourceDocumentId,
                fieldPath = f.fieldPath,
                messageFa = f.message.fa,
                messageEn = f.message.en,
                validatedAt = now,
              )
            }
          )
        }

        if (removedIds.isNotEmpty()) {
          progressDao.setOrphanedForContentIds(removedIds, orphaned = true, updatedAt = now)
          lessonProgressDao.setOrphanedForLessonIds(removedIds, orphaned = true, updatedAt = now)
        }
        if (restoredItemIds.isNotEmpty()) {
          progressDao.setOrphanedForContentIds(restoredItemIds.toList(), orphaned = false, updatedAt = now)
          lessonProgressDao.setOrphanedForLessonIds(restoredItemIds.toList(), orphaned = false, updatedAt = now)
        }

        historyDao.insertEntry(
          ContentImportHistoryEntity(
            packageId = packageId,
            packageVersion = targetVersion.packageVersion,
            operationType = PackageOperationType.ROLLBACK.name,
            result = PackageOperationResult.SUCCESS.name,
            errorCount = pkgReport.errorCount,
            warningCount = pkgReport.warningCount,
            summaryFa = "بسته «$packageId» به نسخه ${targetVersion.packageVersion} بازگردانده شد.",
            summaryEn = "Rolled back '$packageId' to v${targetVersion.packageVersion}.",
            detailsJson = buildHistoryDetailsJson(parsedPkg.counts, pkgReport, null),
            occurredAt = now,
          )
        )
      }
      true
    }

  override suspend fun loadOriginalJson(packageId: String, version: String): String? =
    withContext(dispatchers.io) {
      val versionEntity = versionDao.getVersionFull(packageId, version) ?: return@withContext null
      fileStore.readJson(versionEntity.storageRelativePath) ?: versionEntity.originalJsonContent
    }

  override suspend fun removePackage(
    packageId: String,
    confirmWithDependents: Boolean,
  ): RemovePackageOutcome =
    withContext(dispatchers.io) {
      val activeDependents = findActiveDependents(packageId)
      if (activeDependents.isNotEmpty() && !confirmWithDependents) {
        return@withContext RemovePackageOutcome.DependentWarningRequired(
          packageId = packageId,
          activeDependentIds = activeDependents,
        )
      }

      val pkg = packageDao.getPackageOnce(packageId)
      val versions = versionDao.getVersionMetadataOnce(packageId)
      val paths = versions.map { it.storage_relative_path }
      val now = nowProvider()
      var orphanedCount = 0

      database.withTransaction {
        val itemIds = itemDao.getItemsForPackageOnce(packageId).map { it.contentId }
        if (itemIds.isNotEmpty()) {
          orphanedCount = progressDao.getProgressForContentIds(itemIds).size
          if (orphanedCount > 0) {
            progressDao.setOrphanedForContentIds(itemIds, orphaned = true, updatedAt = now)
          }
          lessonProgressDao.setOrphanedForLessonIds(itemIds, orphaned = true, updatedAt = now)
        }
        packageDao.deletePackageById(packageId)
        val totalCount = packageDao.countPackages()
        metadataDao.getMetadataOnce()?.let { meta ->
          metadataDao.upsertMetadata(
            meta.copy(
              contentPackagesImportedCount = totalCount,
              lastOpenedAtEpochMillis = now,
            )
          )
        }
        historyDao.insertEntry(
          ContentImportHistoryEntity(
            packageId = packageId,
            packageVersion = pkg?.packageVersion ?: "-",
            operationType = PackageOperationType.REMOVE.name,
            result = PackageOperationResult.SUCCESS.name,
            errorCount = 0,
            warningCount = if (orphanedCount > 0) 1 else 0,
            summaryFa = "بسته «$packageId» حذف شد؛ $orphanedCount سابقه پیشرفت کاربر حفظ گردید.",
            summaryEn = "Removed '$packageId'; preserved $orphanedCount user progress record(s).",
            detailsJson = "{}",
            occurredAt = now,
          )
        )
      }

      fileStore.deleteRelativePaths(paths)
      RemovePackageOutcome.Removed(packageId = packageId, orphanedProgressCount = orphanedCount)
    }

  override suspend fun upsertUserProgress(
    contentId: String,
    itemType: ContentItemType,
    progressState: String,
    noteText: String?,
    scorePercent: Int?,
  ) {
    withContext(dispatchers.io) {
      progressDao.upsertProgress(
        UserContentProgressEntity(
          contentId = contentId,
          itemType = itemType.name,
          progressState = progressState,
          noteText = noteText,
          scorePercent = scorePercent,
          isOrphaned = false,
          updatedAt = nowProvider(),
        )
      )
    }
  }

  private suspend fun findActiveDependents(packageId: String): List<String> {
    val activePkgIds = packageDao.getAllPackagesOnce().filter { it.activeStatus }.map { it.packageId }.toSet()
    return dependencyDao.getAllDependenciesOnce()
      .filter { it.targetId == packageId && it.packageId != packageId && it.packageId in activePkgIds }
      .map { it.packageId }
      .distinct()
      .sorted()
  }

  private suspend fun buildValidationContext(excludingPackageId: String? = null): InternalContext {
    val activeRefs =
      refDocDao.getAllDocumentsOnce().filter { it.activeStatus }.map { it.documentId }.toSet()
    val allPkgs = packageDao.getAllPackagesOnce().filter { it.packageId != excludingPackageId }
    val allDeps = dependencyDao.getAllDependenciesOnce().groupBy { it.packageId }
    val allItems = itemDao.getAllItemsOnce().filter { it.packageId != excludingPackageId }

    val existingPkgsMap =
      allPkgs.associate { pkg ->
        pkg.packageId to
          ExistingPackageRef(
            packageId = pkg.packageId,
            packageVersion = pkg.packageVersion,
            schemaVersion = pkg.schemaVersion,
            isActive = pkg.activeStatus,
            dependsOn = allDeps[pkg.packageId].orEmpty().map { it.targetId },
          )
      }

    val ownerById = allItems.associate { it.contentId to it.packageId }
    val typeById =
      allItems.associate {
        it.contentId to
          runCatching { ContentItemType.valueOf(it.itemType) }.getOrDefault(ContentItemType.LESSON)
      }
    val stageById =
      allItems.mapNotNull { item -> item.stageId?.let { item.contentId to it } }.toMap()

    return InternalContext(
      validationContext =
        PackageValidationContext(
          knownRegistryDocumentIds = activeRefs,
          existingPackagesById = existingPkgsMap,
          existingContentOwnerById = ownerById,
          existingItemTypeById = typeById,
        ),
      existingStageByItemId = stageById,
    )
  }

  private suspend fun logHistory(
    packageId: String,
    packageVersion: String,
    op: PackageOperationType,
    result: PackageOperationResult,
    report: com.humanpoweracademy.core.reference.ValidationReport,
    summary: BilingualMessage,
    detailsJson: String,
    occurredAt: Long,
  ) {
    historyDao.insertEntry(
      ContentImportHistoryEntity(
        packageId = packageId,
        packageVersion = packageVersion,
        operationType = op.name,
        result = result.name,
        errorCount = report.errorCount,
        warningCount = report.warningCount,
        summaryFa = summary.fa,
        summaryEn = summary.en,
        detailsJson = detailsJson,
        occurredAt = occurredAt,
      )
    )
  }

  private fun buildHistoryDetailsJson(
    counts: PackageCounts,
    report: com.humanpoweracademy.core.reference.ValidationReport,
    diff: PackageUpdateDiff?,
  ): String =
    buildJsonObject {
      put(
        "counts",
        buildJsonObject {
          put("parts", counts.partsCount)
          put("chapters", counts.chaptersCount)
          put("lessons", counts.lessonsCount)
          put("scenarios", counts.scenariosCount)
          put("practices", counts.practicesCount)
          put("exams", counts.examsCount)
          put("sources", counts.sourcesCount)
        },
      )
      put(
        "findings",
        buildJsonArray {
          report.findings.forEach { f ->
            add(
              buildJsonObject {
                put("rule_id", f.ruleId)
                put("severity", f.severity.name)
                put("field_path", f.fieldPath ?: "")
                put("message_en", f.message.en)
                put("message_fa", f.message.fa)
              }
            )
          }
        },
      )
      if (diff != null) {
        put(
          "diff",
          buildJsonObject {
            put("added", diff.addedContentIds.size)
            put("modified", diff.modifiedContentIds.size)
            put("removed", diff.removedContentIds.size)
            put("preserved_progress", diff.preservedProgressCount)
            put("orphaned_progress", diff.orphanedProgressContentIds.size)
          },
        )
      }
    }.toString()

  private fun mergeValidationFindings(
    first: List<ValidationFinding>,
    second: List<ValidationFinding>,
  ): List<ValidationFinding> {
    val result = first.toMutableList()
    second.forEach { f ->
      if (result.none { it.ruleId == f.ruleId && it.fieldPath == f.fieldPath }) {
        result += f
      }
    }
    return result
  }

  private fun hasCycle(
    rootId: String,
    startDepId: String,
    depsByPkg: Map<String, List<PackageDependencyEntity>>,
  ): Boolean {
    val visited = mutableSetOf<String>()
    val stack = ArrayDeque<String>()
    stack.add(startDepId)
    while (stack.isNotEmpty()) {
      val cur = stack.removeLast()
      if (cur == rootId) return true
      if (!visited.add(cur)) continue
      depsByPkg[cur].orEmpty().forEach { next ->
        if (next.targetId !in visited) stack.add(next.targetId)
      }
    }
    return false
  }

  private fun ContentPackageEntity.toSummary(
    hasDependencyIssue: Boolean,
    stageIds: List<String>,
  ): ContentPackageSummary =
    ContentPackageSummary(
      packageId = packageId,
      packageType = ContentPackageType.fromWireValue(packageType),
      rawPackageType = packageType,
      packageRole = packageRole,
      schemaVersion = schemaVersion,
      packageVersion = packageVersion,
      language = language,
      title = title,
      description = description,
      createdAt = createdAt,
      importedAt = importedAt,
      updatedAt = updatedAt,
      validationStatus =
        runCatching { ReferenceValidationStatus.valueOf(validationStatus) }
          .getOrDefault(ReferenceValidationStatus.VALID),
      isActive = activeStatus,
      checksum = checksum,
      storageRelativePath = storageRelativePath,
      counts = toCounts(),
      isUpdate = isUpdate,
      replacesPackageId = replacesPackageId,
      contentIds =
        runCatching { json.decodeFromString(ListSerializer(String.serializer()), contentIdsJson) }
          .getOrDefault(emptyList()),
      hasDependencyIssue = hasDependencyIssue,
      stageIds = stageIds,
    )

  private fun ContentPackageEntity.toCounts(): PackageCounts =
    PackageCounts(
      partsCount = partsCount,
      chaptersCount = chaptersCount,
      lessonsCount = lessonsCount,
      scenariosCount = scenariosCount,
      practicesCount = practicesCount,
      examsCount = examsCount,
      sourcesCount = sourcesCount,
    )

  private fun ContentItemEntity.toSummary(isPackageActive: Boolean): ContentItemSummary =
    ContentItemSummary(
      contentId = contentId,
      packageId = packageId,
      itemType = runCatching { ContentItemType.valueOf(itemType) }.getOrDefault(ContentItemType.LESSON),
      parentId = parentId,
      stageId = stageId,
      orderNumber = orderNumber,
      title = title,
      description = description,
      checksum = checksum,
      isPackageActive = isPackageActive,
    )

  private fun ContentItemEntity.toParsedItem(): ParsedContentItem =
    ParsedContentItem(
      contentId = contentId,
      itemType = runCatching { ContentItemType.valueOf(itemType) }.getOrDefault(ContentItemType.LESSON),
      parentId = parentId,
      stageId = stageId,
      orderNumber = orderNumber,
      title = title,
      description = description,
      checksumSha256 = checksum,
      rawJsonObject = rawJsonObject,
    )

  private fun ContentPackageVersionEntity.toRecord(isCurrent: Boolean): ContentPackageVersionRecord =
    ContentPackageVersionRecord(
      version = packageVersion,
      checksum = checksum,
      importedAt = importedAt,
      validationStatus =
        runCatching { ReferenceValidationStatus.valueOf(validationStatus) }
          .getOrDefault(ReferenceValidationStatus.VALID),
      storageRelativePath = storageRelativePath,
      byteSize = byteSize,
      isCurrent = isCurrent,
    )

  private data class InternalContext(
    val validationContext: PackageValidationContext,
    val existingStageByItemId: Map<String, String>,
  )
}
