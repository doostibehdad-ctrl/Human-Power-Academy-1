package com.humanpoweracademy.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.content.ContentPackageType
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.repository.ContentImportHistoryRecord
import com.humanpoweracademy.core.database.repository.ContentItemSummary
import com.humanpoweracademy.core.database.repository.ContentPackageRepository
import com.humanpoweracademy.core.database.repository.ContentPackageSummary
import com.humanpoweracademy.core.database.repository.ContentPackageVersionComparison
import com.humanpoweracademy.core.database.repository.DatabaseFoundationRepository
import com.humanpoweracademy.core.database.repository.ImportPackageOutcome
import com.humanpoweracademy.core.database.repository.ImportReferenceOutcome
import com.humanpoweracademy.core.database.repository.PackageInspectionOutcome
import com.humanpoweracademy.core.database.repository.PackageStateChangeOutcome
import com.humanpoweracademy.core.database.repository.ReferenceDocumentSummary
import com.humanpoweracademy.core.database.repository.ReferenceRegistryRepository
import com.humanpoweracademy.core.database.repository.ReferenceRegistrySummary
import com.humanpoweracademy.core.database.repository.ReferenceVersionComparison
import com.humanpoweracademy.core.database.repository.RemovePackageOutcome
import com.humanpoweracademy.core.reference.BilingualMessage
import com.humanpoweracademy.core.reference.JsonDocumentProcessor
import com.humanpoweracademy.core.reference.JsonParseOutcome
import com.humanpoweracademy.core.reference.ReferenceDocumentCategory
import com.humanpoweracademy.core.reference.ReferenceResolutionEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
  databaseRepository: DatabaseFoundationRepository,
  private val registryRepository: ReferenceRegistryRepository,
  private val contentPackageRepository: ContentPackageRepository,
  private val jsonProcessor: JsonDocumentProcessor,
  private val resolutionEngine: ReferenceResolutionEngine,
  private val dispatchers: DispatcherProvider,
) : ViewModel() {

  private val selectedDocIdFlow = MutableStateFlow<String?>(null)
  private val selectedPackageIdFlow = MutableStateFlow<String?>(null)
  private val filterStateFlow = MutableStateFlow(PackageFilterState())
  private val refTransientFlow = MutableStateFlow(RefTransientState())
  private val pkgTransientFlow = MutableStateFlow(PkgTransientState())

  private val selectedDetailFlow =
    selectedDocIdFlow.flatMapLatest { docId ->
      if (docId == null) flowOf(null) else registryRepository.observeDocumentDetail(docId)
    }

  private val selectedPackageDetailFlow =
    selectedPackageIdFlow.flatMapLatest { pkgId ->
      if (pkgId == null) flowOf(null) else contentPackageRepository.observePackageDetail(pkgId)
    }

  private val referenceBundleFlow: Flow<ReferenceBundle> =
    combine(
      registryRepository.registrySummaryFlow,
      registryRepository.documentsFlow,
      selectedDetailFlow,
      refTransientFlow,
    ) { summary, docs, detail, refTransient ->
      ReferenceBundle(
        registrySummary = summary,
        documents = docs,
        selectedDetail = detail,
        refTransient = refTransient,
      )
    }

  private val packageBundleFlow: Flow<PackageBundle> =
    combine(
      contentPackageRepository.packagesFlow,
      contentPackageRepository.contentItemsFlow,
      contentPackageRepository.importHistoryFlow,
      contentPackageRepository.orphanedProgressFlow,
      selectedPackageDetailFlow,
      filterStateFlow,
      pkgTransientFlow,
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      val pkgs = values[0] as List<ContentPackageSummary>
      @Suppress("UNCHECKED_CAST")
      val items = values[1] as List<ContentItemSummary>
      @Suppress("UNCHECKED_CAST")
      val history = values[2] as List<ContentImportHistoryRecord>
      @Suppress("UNCHECKED_CAST")
      val orphaned = values[3] as List<com.humanpoweracademy.core.database.repository.UserContentProgressRecord>
      val detail = values[4] as? com.humanpoweracademy.core.database.repository.ContentPackageDetail
      val filter = values[5] as PackageFilterState
      val transient = values[6] as PkgTransientState
      PackageBundle(pkgs, items, history, orphaned.size, detail, filter, transient)
    }

  val uiState: StateFlow<LibraryUiState> =
    combine(
        databaseRepository.localDataSnapshotFlow,
        referenceBundleFlow,
        packageBundleFlow,
      ) { snapshot, refBundle, pkgBundle ->
        val filteredPkgs =
          ContentHierarchyMapper.filterAndSortPackages(pkgBundle.packages, pkgBundle.items, pkgBundle.filter)
        val hierarchy = ContentHierarchyMapper.buildHierarchyStages(pkgBundle.items, pkgBundle.filter)
        val metrics =
          ContentLibraryMetrics(
            totalPackages = pkgBundle.packages.size,
            activePackages = pkgBundle.packages.count { it.isActive },
            totalChapters = pkgBundle.packages.sumOf { it.counts.chaptersCount },
            totalLessons = pkgBundle.packages.sumOf { it.counts.lessonsCount },
            totalAssessmentsAndPractices =
              pkgBundle.packages.sumOf { it.counts.practicesCount + it.counts.examsCount + it.counts.scenariosCount },
            orphanedProgressCount = pkgBundle.orphanedCount,
          )

        LibraryUiState(
          importedPackagesCount = snapshot.importedPackagesCount,
          packageMetrics = metrics,
          packageFilter = pkgBundle.filter,
          allPackages = pkgBundle.packages,
          filteredPackages = filteredPkgs,
          hierarchyStages = hierarchy,
          packageImportPreview = pkgBundle.transient.importPreview,
          selectedPackageDetail = pkgBundle.selectedDetail,
          loadedPackageJson = pkgBundle.transient.loadedJson,
          isPackageJsonLoading = pkgBundle.transient.isJsonLoading,
          packageVersionComparison = pkgBundle.transient.versionComparison,
          pendingRemovalPackageId = pkgBundle.transient.pendingRemovalPackageId,
          pendingDependentAction = pkgBundle.transient.pendingDependentAction,
          showImportHistory = pkgBundle.transient.showImportHistory,
          importHistory = pkgBundle.history,
          selectedHistoryEntry = pkgBundle.transient.selectedHistoryEntry,
          pendingExportPayload = pkgBundle.transient.pendingExportPayload,
          registrySummary = refBundle.registrySummary,
          documents = refBundle.documents,
          importPreview = refBundle.refTransient.importPreview,
          selectedDetail = refBundle.selectedDetail,
          loadedOriginalJson = refBundle.refTransient.loadedOriginalJson,
          isJsonLoading = refBundle.refTransient.isJsonLoading,
          versionComparison = refBundle.refTransient.versionComparison,
          pendingRemovalDocumentId = refBundle.refTransient.pendingRemovalDocumentId,
          feedbackMessage = pkgBundle.transient.feedbackMessage ?: refBundle.refTransient.feedbackMessage,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(),
      )

  // --- Phase 03: Content Package Import & Management ---

  fun inspectPackageBytes(bytes: ByteArray) {
    viewModelScope.launch {
      pkgTransientFlow.update {
        it.copy(importPreview = PackageImportPreviewState.Parsing, feedbackMessage = null)
      }
      when (val outcome = contentPackageRepository.inspectPackageBytes(bytes)) {
        is PackageInspectionOutcome.ParseError -> {
          pkgTransientFlow.update {
            it.copy(importPreview = PackageImportPreviewState.ParseError(outcome.message))
          }
        }
        is PackageInspectionOutcome.NotAContentPackage -> {
          pkgTransientFlow.update {
            it.copy(
              importPreview =
                PackageImportPreviewState.ParseError(
                  BilingualMessage(
                    fa =
                      "فایل انتخاب‌شده یک بسته محتوایی نیست (${outcome.parsedDocument.documentType}). برای اسناد مرجع از بخش مخزن اسناد مرجع استفاده کنید.",
                    en =
                      "Selected file is not a content package (${outcome.parsedDocument.documentType}). Use Reference Registry for reference documents.",
                  )
                )
            )
          }
        }
        is PackageInspectionOutcome.Ready -> {
          pkgTransientFlow.update {
            it.copy(
              importPreview =
                PackageImportPreviewState.Ready(
                  parsedPackage = outcome.parsedPackage,
                  existingPackage = outcome.existingPackage,
                  updateDiff = outcome.updateDiff,
                  isDuplicateVersion = outcome.isDuplicateVersion,
                  requiresWarningConfirmation = outcome.requiresWarningConfirmation,
                )
            )
          }
        }
      }
    }
  }

  fun showPackageReadError(message: BilingualMessage) {
    pkgTransientFlow.update {
      it.copy(importPreview = PackageImportPreviewState.ParseError(message))
    }
  }

  fun confirmPackageImport(confirmWarnings: Boolean, confirmUpdate: Boolean) {
    val ready = pkgTransientFlow.value.importPreview as? PackageImportPreviewState.Ready ?: return
    viewModelScope.launch {
      when (
        val outcome =
          contentPackageRepository.importOrUpdatePackage(
            parsedPackage = ready.parsedPackage,
            confirmWarnings = confirmWarnings,
            confirmUpdate = confirmUpdate,
          )
      ) {
        is ImportPackageOutcome.Imported -> {
          pkgTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa =
                    if (outcome.isActive) "بسته «${outcome.packageId}» نسخه ${outcome.version} وارد و فعال شد."
                    else "بسته «${outcome.packageId}» نسخه ${outcome.version} وارد شد (به دلیل وابستگی غیرفعال باقی ماند).",
                  en =
                    if (outcome.isActive) "Imported and activated '${outcome.packageId}' v${outcome.version}."
                    else "Imported '${outcome.packageId}' v${outcome.version} (kept inactive pending dependencies).",
                ),
            )
          }
        }
        is ImportPackageOutcome.Updated -> {
          pkgTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "بسته «${outcome.packageId}» از نسخه ${outcome.previousVersion} به ${outcome.newVersion} به‌روزرسانی شد.",
                  en = "Updated '${outcome.packageId}' from v${outcome.previousVersion} to v${outcome.newVersion}.",
                ),
            )
          }
        }
        is ImportPackageOutcome.DuplicateDetected -> {
          pkgTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "بسته تکراری «${outcome.packageId}» نسخه ${outcome.version} نادیده گرفته شد.",
                  en = "Duplicate package '${outcome.packageId}' v${outcome.version} skipped.",
                ),
            )
          }
        }
        is ImportPackageOutcome.BlockedByValidation -> {
          pkgTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "ورود بسته «${outcome.packageId}» به دلیل ${outcome.report.errorCount} خطای اعتبارسنجی متوقف شد.",
                  en = "Import blocked for '${outcome.packageId}' due to ${outcome.report.errorCount} error(s).",
                ),
            )
          }
        }
        is ImportPackageOutcome.Failed -> {
          pkgTransientFlow.update {
            it.copy(importPreview = null, feedbackMessage = outcome.message)
          }
        }
        is ImportPackageOutcome.UpdateConfirmationRequired,
        is ImportPackageOutcome.WarningConfirmationRequired -> Unit
      }
    }
  }

  fun dismissPackageImportPreview() {
    val current = pkgTransientFlow.value.importPreview as? PackageImportPreviewState.Ready
    if (current != null && !current.isDuplicateVersion) {
      viewModelScope.launch {
        contentPackageRepository.recordCancelledImport(
          parsedPackage = current.parsedPackage,
          reason =
            BilingualMessage(
              fa = "ورود بسته «${current.parsedPackage.manifest.packageId}» توسط کاربر لغو شد.",
              en = "Package import '${current.parsedPackage.manifest.packageId}' cancelled by user.",
            ),
        )
      }
    }
    pkgTransientFlow.update { it.copy(importPreview = null) }
  }

  // --- Package Filters & Search ---

  fun updateSearchQuery(query: String) {
    filterStateFlow.update { it.copy(searchQuery = query) }
  }

  fun updateStageFilter(stageId: String?) {
    filterStateFlow.update { it.copy(stageFilter = stageId) }
  }

  fun updateTypeFilter(type: ContentPackageType?) {
    filterStateFlow.update { it.copy(typeFilter = type) }
  }

  fun updateLanguageFilter(lang: String?) {
    filterStateFlow.update { it.copy(languageFilter = lang) }
  }

  fun updateActiveFilter(active: Boolean?) {
    filterStateFlow.update { it.copy(activeFilter = active) }
  }

  fun updateVersionQuery(version: String) {
    filterStateFlow.update { it.copy(versionQuery = version) }
  }

  fun updateDateFilter(dateFilter: PackageDateFilter) {
    filterStateFlow.update { it.copy(dateFilter = dateFilter) }
  }

  fun updateSortOrder(sortOrder: PackageSortOrder) {
    filterStateFlow.update { it.copy(sortOrder = sortOrder) }
  }

  fun clearPackageFilters() {
    filterStateFlow.value = PackageFilterState()
  }

  // --- Package Detail, Dependencies, Versioning, Export & History ---

  fun openPackageDetail(packageId: String) {
    selectedPackageIdFlow.value = packageId
    pkgTransientFlow.update {
      it.copy(loadedJson = null, isJsonLoading = false, versionComparison = null)
    }
  }

  fun closePackageDetail() {
    selectedPackageIdFlow.value = null
    pkgTransientFlow.update {
      it.copy(loadedJson = null, isJsonLoading = false, versionComparison = null)
    }
  }

  fun loadPackageOriginalJson(packageId: String, version: String) {
    viewModelScope.launch {
      pkgTransientFlow.update { it.copy(isJsonLoading = true) }
      val jsonText = contentPackageRepository.loadOriginalJson(packageId, version)
      pkgTransientFlow.update { it.copy(loadedJson = jsonText, isJsonLoading = false) }
    }
  }

  fun preparePackageExport(packageId: String, version: String) {
    viewModelScope.launch {
      val jsonText = contentPackageRepository.loadOriginalJson(packageId, version)
      if (jsonText != null) {
        val fileName = "${packageId}_v${version}.json"
        pkgTransientFlow.update { it.copy(pendingExportPayload = fileName to jsonText) }
      } else {
        pkgTransientFlow.update {
          it.copy(
            feedbackMessage =
              BilingualMessage(
                fa = "فایل JSON اصلی برای خروجی یافت نشد.",
                en = "Original package JSON is unavailable for export.",
              )
          )
        }
      }
    }
  }

  fun consumeExportResult(success: Boolean) {
    pkgTransientFlow.update {
      it.copy(
        pendingExportPayload = null,
        feedbackMessage =
          if (success) {
            BilingualMessage(
              fa = "فایل JSON اصلی بسته با موفقیت ذخیره شد.",
              en = "Original package JSON exported successfully.",
            )
          } else {
            BilingualMessage(
              fa = "ذخیره فایل JSON خروجی انجام نشد.",
              en = "Failed to export original package JSON.",
            )
          },
      )
    }
  }

  fun clearPendingExport() {
    pkgTransientFlow.update { it.copy(pendingExportPayload = null) }
  }

  fun togglePackageActive(packageId: String, active: Boolean) {
    viewModelScope.launch {
      when (val outcome = contentPackageRepository.setPackageActive(packageId, active, confirmWithDependents = false)) {
        is PackageStateChangeOutcome.Updated -> {
          pkgTransientFlow.update {
            it.copy(
              feedbackMessage =
                BilingualMessage(
                  fa = if (outcome.isActive) "بسته «$packageId» فعال شد." else "بسته «$packageId» غیرفعال شد.",
                  en = if (outcome.isActive) "Activated '$packageId'." else "Deactivated '$packageId'.",
                )
            )
          }
        }
        is PackageStateChangeOutcome.Blocked -> {
          pkgTransientFlow.update { it.copy(feedbackMessage = outcome.message) }
        }
        is PackageStateChangeOutcome.DependentWarningRequired -> {
          pkgTransientFlow.update {
            it.copy(
              pendingDependentAction =
                DependentActionRequest(
                  packageId = packageId,
                  activeDependentIds = outcome.activeDependentIds,
                  isRemoval = false,
                )
            )
          }
        }
      }
    }
  }

  fun revalidatePackage(packageId: String) {
    viewModelScope.launch {
      val status = contentPackageRepository.revalidatePackage(packageId)
      if (status != null) {
        pkgTransientFlow.update {
          it.copy(
            feedbackMessage =
              BilingualMessage(
                fa = "اعتبارسنجی مجدد بسته «$packageId» انجام شد: ${status.name}",
                en = "Revalidated '$packageId': ${status.name}",
              )
          )
        }
      }
    }
  }

  fun revalidateAllPackages() {
    viewModelScope.launch {
      val count = contentPackageRepository.revalidateAllPackages()
      pkgTransientFlow.update {
        it.copy(
          feedbackMessage =
            BilingualMessage(
              fa = "اعتبارسنجی مجدد برای $count بسته انجام شد.",
              en = "Revalidated $count package(s).",
            )
        )
      }
    }
  }

  fun restorePackageVersion(packageId: String, version: String) {
    viewModelScope.launch {
      val ok = contentPackageRepository.restoreVersion(packageId, version)
      if (ok) {
        pkgTransientFlow.update {
          it.copy(
            loadedJson = null,
            feedbackMessage =
              BilingualMessage(
                fa = "بسته «$packageId» به نسخه $version بازگردانده شد.",
                en = "Rolled back '$packageId' to v$version.",
              ),
          )
        }
      }
    }
  }

  fun comparePackageVersions(packageId: String, targetVersion: String, currentVersion: String) {
    viewModelScope.launch {
      val comparison = contentPackageRepository.compareVersions(packageId, targetVersion, currentVersion)
      pkgTransientFlow.update { it.copy(versionComparison = comparison) }
    }
  }

  fun dismissPackageComparison() {
    pkgTransientFlow.update { it.copy(versionComparison = null) }
  }

  fun requestRemovePackage(packageId: String) {
    pkgTransientFlow.update { it.copy(pendingRemovalPackageId = packageId) }
  }

  fun confirmRemovePackage() {
    val pkgId = pkgTransientFlow.value.pendingRemovalPackageId ?: return
    viewModelScope.launch {
      when (val outcome = contentPackageRepository.removePackage(pkgId, confirmWithDependents = false)) {
        is RemovePackageOutcome.Removed -> handlePackageRemoved(outcome)
        is RemovePackageOutcome.DependentWarningRequired -> {
          pkgTransientFlow.update {
            it.copy(
              pendingRemovalPackageId = null,
              pendingDependentAction =
                DependentActionRequest(
                  packageId = pkgId,
                  activeDependentIds = outcome.activeDependentIds,
                  isRemoval = true,
                ),
            )
          }
        }
      }
    }
  }

  fun cancelRemovePackage() {
    pkgTransientFlow.update { it.copy(pendingRemovalPackageId = null) }
  }

  fun confirmDependentAction() {
    val req = pkgTransientFlow.value.pendingDependentAction ?: return
    viewModelScope.launch {
      if (req.isRemoval) {
        val outcome = contentPackageRepository.removePackage(req.packageId, confirmWithDependents = true)
        if (outcome is RemovePackageOutcome.Removed) {
          handlePackageRemoved(outcome)
        }
      } else {
        contentPackageRepository.setPackageActive(req.packageId, active = false, confirmWithDependents = true)
        pkgTransientFlow.update {
          it.copy(
            pendingDependentAction = null,
            feedbackMessage =
              BilingualMessage(
                fa = "بسته «${req.packageId}» غیرفعال شد.",
                en = "Deactivated '${req.packageId}'.",
              ),
          )
        }
      }
    }
  }

  fun cancelDependentAction() {
    pkgTransientFlow.update { it.copy(pendingDependentAction = null) }
  }

  private fun handlePackageRemoved(outcome: RemovePackageOutcome.Removed) {
    if (selectedPackageIdFlow.value == outcome.packageId) {
      selectedPackageIdFlow.value = null
    }
    pkgTransientFlow.update {
      it.copy(
        pendingRemovalPackageId = null,
        pendingDependentAction = null,
        loadedJson = null,
        versionComparison = null,
        feedbackMessage =
          BilingualMessage(
            fa = "بسته «${outcome.packageId}» حذف شد (${outcome.orphanedProgressCount} سابقه پیشرفت حفظ شد).",
            en = "Removed '${outcome.packageId}' (${outcome.orphanedProgressCount} user progress preserved).",
          ),
      )
    }
  }

  fun openImportHistory() {
    pkgTransientFlow.update { it.copy(showImportHistory = true, selectedHistoryEntry = null) }
  }

  fun closeImportHistory() {
    pkgTransientFlow.update { it.copy(showImportHistory = false, selectedHistoryEntry = null) }
  }

  fun selectHistoryEntry(entry: ContentImportHistoryRecord) {
    pkgTransientFlow.update { it.copy(selectedHistoryEntry = entry) }
  }

  fun dismissHistoryEntry() {
    pkgTransientFlow.update { it.copy(selectedHistoryEntry = null) }
  }

  // --- Phase 02: Reference Registry Methods (Preserved) ---

  fun inspectBytes(bytes: ByteArray) {
    viewModelScope.launch {
      refTransientFlow.update {
        it.copy(importPreview = ImportPreviewState.Parsing, feedbackMessage = null)
      }
      val outcome = withContext(dispatchers.default) { jsonProcessor.processBytes(bytes) }
      when (outcome) {
        is JsonParseOutcome.Failure -> {
          refTransientFlow.update {
            it.copy(importPreview = ImportPreviewState.ParseError(outcome.message))
          }
        }
        is JsonParseOutcome.Success -> {
          val parsed = outcome.document
          val existing =
            uiState.value.documents.firstOrNull { it.documentId == parsed.documentId }
          val pkgReport =
            if (parsed.category == ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE) {
              val resolved = registryRepository.resolveActiveReferences()
              resolutionEngine.validateContentPackage(
                packageRoot = outcome.rootObject,
                resolution = resolved,
                knownRegistryDocumentIds = uiState.value.documents.map { it.documentId }.toSet(),
              )
            } else {
              null
            }
          refTransientFlow.update {
            it.copy(
              importPreview =
                ImportPreviewState.Ready(
                  parsedDocument = parsed,
                  existingDocument = existing,
                  packageValidationReport = pkgReport,
                )
            )
          }
        }
      }
    }
  }

  fun showReadError(message: BilingualMessage) {
    refTransientFlow.update {
      it.copy(importPreview = ImportPreviewState.ParseError(message))
    }
  }

  fun confirmImport(confirmUpdate: Boolean) {
    val preview = refTransientFlow.value.importPreview as? ImportPreviewState.Ready ?: return
    viewModelScope.launch {
      when (
        val outcome =
          registryRepository.importParsedDocument(
            parsedDocument = preview.parsedDocument,
            activateOnImport = true,
            confirmUpdate = confirmUpdate,
          )
      ) {
        is ImportReferenceOutcome.Imported -> {
          refTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "سند «${outcome.documentId}» با نسخه ${outcome.version} ثبت شد.",
                  en = "Registered '${outcome.documentId}' v${outcome.version}.",
                ),
            )
          }
        }
        is ImportReferenceOutcome.Updated -> {
          refTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "سند «${outcome.documentId}» از نسخه ${outcome.previousVersion} به ${outcome.newVersion} به‌روزرسانی شد.",
                  en = "Updated '${outcome.documentId}' from v${outcome.previousVersion} to v${outcome.newVersion}.",
                ),
            )
          }
        }
        is ImportReferenceOutcome.DuplicateDetected -> {
          refTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "سند «${outcome.documentId}» نسخه ${outcome.version} تکراری است.",
                  en = "Duplicate '${outcome.documentId}' v${outcome.version} skipped.",
                ),
            )
          }
        }
        is ImportReferenceOutcome.RejectedContentPackage -> {
          refTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "برای بسته‌های محتوایی از دکمه «وارد کردن بسته محتوایی» استفاده کنید.",
                  en = "Use 'Import Content Package' for content packages.",
                ),
            )
          }
        }
        is ImportReferenceOutcome.ValidationFailed -> {
          refTransientFlow.update {
            it.copy(
              importPreview = null,
              feedbackMessage =
                BilingualMessage(
                  fa = "سند به دلیل خطاهای اعتبارسنجی ثبت نشد.",
                  en = "Document rejected due to validation errors.",
                ),
            )
          }
        }
        is ImportReferenceOutcome.UpdateConfirmationRequired -> Unit
      }
    }
  }

  fun dismissImportPreview() {
    refTransientFlow.update { it.copy(importPreview = null) }
  }

  fun openDocumentDetail(documentId: String) {
    selectedDocIdFlow.value = documentId
    refTransientFlow.update {
      it.copy(loadedOriginalJson = null, isJsonLoading = false, versionComparison = null)
    }
  }

  fun closeDocumentDetail() {
    selectedDocIdFlow.value = null
    refTransientFlow.update {
      it.copy(loadedOriginalJson = null, isJsonLoading = false, versionComparison = null)
    }
  }

  fun loadOriginalJson(documentId: String, version: String) {
    viewModelScope.launch {
      refTransientFlow.update { it.copy(isJsonLoading = true) }
      val content = registryRepository.loadOriginalJson(documentId, version)
      refTransientFlow.update {
        it.copy(loadedOriginalJson = content, isJsonLoading = false)
      }
    }
  }

  fun toggleDocumentActive(documentId: String, active: Boolean) {
    viewModelScope.launch {
      registryRepository.setDocumentActive(documentId, active)
    }
  }

  fun restoreVersion(documentId: String, version: String) {
    viewModelScope.launch {
      val restored = registryRepository.restoreVersion(documentId, version)
      if (restored) {
        refTransientFlow.update {
          it.copy(
            loadedOriginalJson = null,
            feedbackMessage =
              BilingualMessage(
                fa = "نسخه $version با موفقیت بازیابی شد.",
                en = "Version $version restored successfully.",
              ),
          )
        }
      }
    }
  }

  fun compareWithCurrent(documentId: String, targetVersion: String, currentVersion: String) {
    viewModelScope.launch {
      val comparison = registryRepository.compareVersions(documentId, targetVersion, currentVersion)
      refTransientFlow.update { it.copy(versionComparison = comparison) }
    }
  }

  fun dismissComparison() {
    refTransientFlow.update { it.copy(versionComparison = null) }
  }

  fun requestRemoveDocument(documentId: String) {
    refTransientFlow.update { it.copy(pendingRemovalDocumentId = documentId) }
  }

  fun confirmRemoveDocument() {
    val docId = refTransientFlow.value.pendingRemovalDocumentId ?: return
    viewModelScope.launch {
      registryRepository.removeDocument(docId)
      if (selectedDocIdFlow.value == docId) {
        selectedDocIdFlow.value = null
      }
      refTransientFlow.update {
        it.copy(
          pendingRemovalDocumentId = null,
          loadedOriginalJson = null,
          versionComparison = null,
          feedbackMessage =
            BilingualMessage(
              fa = "سند مرجع «$docId» حذف شد.",
              en = "Reference document '$docId' removed.",
            ),
        )
      }
    }
  }

  fun cancelRemoveDocument() {
    refTransientFlow.update { it.copy(pendingRemovalDocumentId = null) }
  }

  fun clearFeedbackMessage() {
    refTransientFlow.update { it.copy(feedbackMessage = null) }
    pkgTransientFlow.update { it.copy(feedbackMessage = null) }
  }

  private data class RefTransientState(
    val importPreview: ImportPreviewState? = null,
    val loadedOriginalJson: String? = null,
    val isJsonLoading: Boolean = false,
    val versionComparison: ReferenceVersionComparison? = null,
    val pendingRemovalDocumentId: String? = null,
    val feedbackMessage: BilingualMessage? = null,
  )

  private data class PkgTransientState(
    val importPreview: PackageImportPreviewState? = null,
    val loadedJson: String? = null,
    val isJsonLoading: Boolean = false,
    val versionComparison: ContentPackageVersionComparison? = null,
    val pendingRemovalPackageId: String? = null,
    val pendingDependentAction: DependentActionRequest? = null,
    val showImportHistory: Boolean = false,
    val selectedHistoryEntry: ContentImportHistoryRecord? = null,
    val pendingExportPayload: Pair<String, String>? = null,
    val feedbackMessage: BilingualMessage? = null,
  )

  private data class ReferenceBundle(
    val registrySummary: ReferenceRegistrySummary,
    val documents: List<ReferenceDocumentSummary>,
    val selectedDetail: com.humanpoweracademy.core.database.repository.ReferenceDocumentDetail?,
    val refTransient: RefTransientState,
  )

  private data class PackageBundle(
    val packages: List<ContentPackageSummary>,
    val items: List<ContentItemSummary>,
    val history: List<ContentImportHistoryRecord>,
    val orphanedCount: Int,
    val selectedDetail: com.humanpoweracademy.core.database.repository.ContentPackageDetail?,
    val filter: PackageFilterState,
    val transient: PkgTransientState,
  )

  class Factory(
    private val databaseRepository: DatabaseFoundationRepository,
    private val registryRepository: ReferenceRegistryRepository,
    private val contentPackageRepository: ContentPackageRepository,
    private val jsonProcessor: JsonDocumentProcessor,
    private val resolutionEngine: ReferenceResolutionEngine,
    private val dispatchers: DispatcherProvider,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(LibraryViewModel::class.java))
      return LibraryViewModel(
        databaseRepository = databaseRepository,
        registryRepository = registryRepository,
        contentPackageRepository = contentPackageRepository,
        jsonProcessor = jsonProcessor,
        resolutionEngine = resolutionEngine,
        dispatchers = dispatchers,
      ) as T
    }
  }
}
