package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.di.AppContainer
import com.example.ui.MainAppShell
import com.humanpoweracademy.core.ascent.AscentStructureMapper
import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.content.ContentPackageParser
import com.humanpoweracademy.core.content.PackageOperationResult
import com.humanpoweracademy.core.content.PackageOperationType
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.migration.DatabaseMigrations
import com.humanpoweracademy.core.database.repository.ImportPackageOutcome
import com.humanpoweracademy.core.database.repository.PackageInspectionOutcome
import com.humanpoweracademy.core.database.repository.PackageStateChangeOutcome
import com.humanpoweracademy.core.database.repository.RemovePackageOutcome
import com.humanpoweracademy.core.database.repository.RoomContentPackageRepository
import com.humanpoweracademy.core.database.repository.RoomDatabaseFoundationRepository
import com.humanpoweracademy.core.database.repository.RoomReferenceRegistryRepository
import com.humanpoweracademy.core.database.storage.LocalContentPackageFileStore
import com.humanpoweracademy.core.database.storage.LocalReferenceFileStore
import com.humanpoweracademy.core.navigation.AppRoute
import com.humanpoweracademy.core.preferences.DataStorePreferencesRepository
import com.humanpoweracademy.core.reference.JsonDocumentProcessor
import com.humanpoweracademy.core.reference.JsonParseOutcome
import com.humanpoweracademy.core.reference.ReferenceResolutionEngine
import com.humanpoweracademy.core.reference.ValidationSeverity
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase03ContentManagementTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val processor = JsonDocumentProcessor()
  private val resolutionEngine = ReferenceResolutionEngine(AscentStructureMapper())
  private val parser = ContentPackageParser(processor)

  private val immediateDispatchers =
    object : DispatcherProvider {
      override val main: CoroutineDispatcher = Dispatchers.Main
      override val io: CoroutineDispatcher = Dispatchers.Unconfined
      override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }

  private fun readAsset(context: Context, path: String): String =
    context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

  private fun readFixture(resourcePath: String): String =
    requireNotNull(javaClass.classLoader?.getResourceAsStream(resourcePath)) {
      "Missing fixture: $resourcePath"
    }.bufferedReader(Charsets.UTF_8).use { it.readText() }

  private suspend fun seedActiveReferences(
    context: Context,
    registry: RoomReferenceRegistryRepository,
  ) {
    val arch = readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
    val schema = readAsset(context, "references/human_power_academy_master_json_v2.json")
    registry.importParsedDocument((processor.processUtf8String(arch) as JsonParseOutcome.Success).document)
    registry.importParsedDocument((processor.processUtf8String(schema) as JsonParseOutcome.Success).document)
  }

  private fun createEnv(context: Context): TestEnv {
    val db =
      Room.inMemoryDatabaseBuilder(context, HumanPowerDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    val dbRepo = RoomDatabaseFoundationRepository(db, immediateDispatchers)
    val refStore = LocalReferenceFileStore(context)
    val pkgStore = LocalContentPackageFileStore(context)
    val refRepo =
      RoomReferenceRegistryRepository(
        database = db,
        fileStore = refStore,
        jsonProcessor = processor,
        resolutionEngine = resolutionEngine,
        dispatchers = immediateDispatchers,
      )
    val pkgRepo =
      RoomContentPackageRepository(
        database = db,
        fileStore = pkgStore,
        referenceRegistry = refRepo,
        jsonProcessor = processor,
        resolutionEngine = resolutionEngine,
        packageParser = parser,
        dispatchers = immediateDispatchers,
      )
    return TestEnv(db, dbRepo, refRepo, pkgRepo, pkgStore)
  }

  // --- 1. ALL 5 PACKAGE TYPES + UNKNOWN COMPATIBLE FIELDS + EXPORT FIDELITY ---

  @Test
  fun validPackageTypes_importValidateHierarchyAndPreserveOriginalJson() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val env = createEnv(context)
      env.dbRepo.ensureInitialized("1.0")
      seedActiveReferences(context, env.refRepo)

      // 1. part_package (Ascent structure)
      val ascentRaw = readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
      val ascentInspection = env.pkgRepo.inspectPackageString(ascentRaw) as PackageInspectionOutcome.Ready
      assertEquals(0, ascentInspection.parsedPackage.validationReport.errorCount)
      assertEquals(7, ascentInspection.parsedPackage.counts.partsCount)
      val ascentImport = env.pkgRepo.importOrUpdatePackage(ascentInspection.parsedPackage)
      assertTrue(ascentImport is ImportPackageOutcome.Imported)

      // 2. chapter_package
      val chapterRaw = buildChapterPackageJson("pkg_ch_01", "1.0.0", dependsOn = listOf("hpa_ascent_structure_v1"))
      val chapterInspection = env.pkgRepo.inspectPackageString(chapterRaw) as PackageInspectionOutcome.Ready
      assertEquals(0, chapterInspection.parsedPackage.validationReport.errorCount)
      assertTrue(env.pkgRepo.importOrUpdatePackage(chapterInspection.parsedPackage) is ImportPackageOutcome.Imported)

      // 3. lesson_package (with unknown compatible field preserved on export!)
      val lessonRaw = buildLessonPackageJson(
        packageId = "pkg_lesson_01",
        version = "1.0.0",
        lessonIds = listOf("LES_01_01"),
        dependsOn = listOf("pkg_ch_01"),
        extraRootField = """"future_metadata_tag": "preserved-compat-v2",""",
      )
      val lessonInspection = env.pkgRepo.inspectPackageString(lessonRaw) as PackageInspectionOutcome.Ready
      assertEquals(0, lessonInspection.parsedPackage.validationReport.errorCount)
      assertTrue(
        lessonInspection.parsedPackage.validationReport.findings.any {
          it.ruleId == "COMPAT_UNKNOWN_ROOT_FIELDS" && it.severity == ValidationSeverity.INFORMATION
        }
      )
      assertTrue(env.pkgRepo.importOrUpdatePackage(lessonInspection.parsedPackage) is ImportPackageOutcome.Imported)

      // Verify exact original JSON preserved for SAF export
      assertEquals(lessonRaw, env.pkgRepo.loadOriginalJson("pkg_lesson_01", "1.0.0"))

      // 4. assessment_package
      val assessRaw = buildAssessmentPackageJson("pkg_assess_01", "1.0.0", dependsOn = listOf("pkg_lesson_01"))
      val assessInspection = env.pkgRepo.inspectPackageString(assessRaw) as PackageInspectionOutcome.Ready
      assertEquals(0, assessInspection.parsedPackage.validationReport.errorCount)
      assertTrue(env.pkgRepo.importOrUpdatePackage(assessInspection.parsedPackage) is ImportPackageOutcome.Imported)

      // 5. mixed_content_package (new stage 2 chapter + lesson + scenario + practice + exam + source)
      val mixedRaw = buildMixedPackageJson("pkg_mixed_01", "1.0.0", dependsOn = listOf("hpa_ascent_structure_v1"))
      val mixedInspection = env.pkgRepo.inspectPackageString(mixedRaw) as PackageInspectionOutcome.Ready
      assertEquals(0, mixedInspection.parsedPackage.validationReport.errorCount)
      assertTrue(env.pkgRepo.importOrUpdatePackage(mixedInspection.parsedPackage) is ImportPackageOutcome.Imported)

      // Verify counts, metadata, and Ascent stage mapping
      val pkgs = env.pkgRepo.packagesFlow.first()
      assertEquals(5, pkgs.size)
      assertEquals(5, env.dbRepo.localDataSnapshotFlow.first().importedPackagesCount)

      val items = env.pkgRepo.contentItemsFlow.first()
      assertTrue(items.any { it.contentId == "LES_01_01" && it.stageId == "ASCENT_01_SEE" })
      assertTrue(items.any { it.contentId == "EX_01_01" && it.stageId == "ASCENT_01_SEE" })
      assertTrue(items.any { it.contentId == "CH_02_01" && it.stageId == "ASCENT_02_UNDERSTAND" })

      env.db.close()
    }
  }

  // --- 2. NEGATIVE VALIDATION CASES ---

  @Test
  fun validationRejectsMalformedManifestMissingFieldsWrongTypesBrokenRefsBadExamAndCircularDeps() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val env = createEnv(context)
      env.dbRepo.ensureInitialized("1.0")
      seedActiveReferences(context, env.refRepo)

      // Malformed JSON
      assertTrue(env.pkgRepo.inspectPackageString("{broken") is PackageInspectionOutcome.ParseError)

      // Missing manifest (classified as non-content package)
      assertTrue(
        env.pkgRepo.inspectPackageString("""{"parts":[]}""") is PackageInspectionOutcome.NotAContentPackage
      )

      // Unsupported type, unsupported schema, missing fields, wrong types, duplicate ID, broken ref, missing exam answer_key, self circular dep
      val invalidPkgJson =
        """
        {
          "package_manifest": {
            "package_id": "bad_pkg",
            "package_type": "unknown_pkg_type",
            "package_role": "bad_role",
            "schema_version": "9.0.0",
            "package_version": "1.0.0",
            "language": "fa",
            "title": "Bad",
            "description": "Invalid",
            "created_at": "2026-11-27",
            "content_ids": ["CH_BAD"],
            "depends_on": ["bad_pkg"],
            "is_update": "not_bool",
            "replaces_package_id": null
          },
          "chapters": [
            {
              "chapter_id": "CH_BAD",
              "part_id": "NON_EXISTENT_PART",
              "chapter_number": "not_int",
              "title": "Ch",
              "description": "Desc",
              "learning_objectives": [],
              "lesson_ids": [],
              "chapter_takeaways": []
            }
          ],
          "exams": [
            {
              "exam_id": "EX_BAD",
              "exam_type": "lesson_exam",
              "title": "Exam",
              "related_ids": ["NON_EXISTENT_LESSON"],
              "question_count": 1,
              "questions": [
                {
                  "question_id": "Q1",
                  "question_type": "concept",
                  "difficulty": "basic",
                  "prompt": "P?",
                  "options": [{"option_id": "A", "text": "1"}],
                  "learning_objective": "O"
                }
              ],
              "answer_key": {}
            }
          ]
        }
        """.trimIndent()

      val inspection = env.pkgRepo.inspectPackageString(invalidPkgJson) as PackageInspectionOutcome.Ready
      val rules = inspection.parsedPackage.validationReport.findings.map { it.ruleId }.toSet()
      assertTrue("MANIFEST_PACKAGE_TYPE_INVALID" in rules)
      assertTrue("MANIFEST_PACKAGE_ROLE_INVALID" in rules)
      assertTrue("SCHEMA_VERSION_INCOMPATIBLE" in rules)
      assertTrue("MANIFEST_IS_UPDATE_TYPE_INVALID" in rules)
      assertTrue("PACKAGE_CIRCULAR_DEPENDENCY" in rules)
      assertTrue("CONTENT_BROKEN_REFERENCE" in rules)
      assertTrue("CONTENT_FIELD_INT_INVALID" in rules)
      assertTrue("EXAM_ANSWER_KEY_MISSING" in rules)
      assertTrue("EXAM_QUESTION_OPTIONS_COUNT_INVALID" in rules)

      val outcome = env.pkgRepo.importOrUpdatePackage(inspection.parsedPackage)
      assertTrue(outcome is ImportPackageOutcome.BlockedByValidation)
      assertEquals(0, env.pkgRepo.packagesFlow.first().size)
      val history = env.pkgRepo.importHistoryFlow.first()
      assertTrue(history.any { it.packageId == "bad_pkg" && it.result == PackageOperationResult.BLOCKED })

      env.db.close()
    }
  }

  // --- 3. ATOMIC ROLLBACK & DUPLICATE PROTECTION ---

  @Test
  fun atomicRollback_preventsPartialWritesOnFailure_andBlocksDuplicates() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val env = createEnv(context)
      env.dbRepo.ensureInitialized("1.0")
      seedActiveReferences(context, env.refRepo)

      val ascentRaw = readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
      val inspection = env.pkgRepo.inspectPackageString(ascentRaw) as PackageInspectionOutcome.Ready

      // Simulated crash mid-transaction before commit
      val failedOutcome =
        env.pkgRepo.importOrUpdatePackage(
          parsedPackage = inspection.parsedPackage,
          onBeforeCommitForTest = { error("Simulated mid-transaction crash") },
        )
      assertTrue(failedOutcome is ImportPackageOutcome.Failed)
      assertEquals(0, env.pkgRepo.packagesFlow.first().size)
      assertEquals(0, env.pkgRepo.contentItemsFlow.first().size)
      assertEquals(0, env.dbRepo.localDataSnapshotFlow.first().importedPackagesCount)
      assertTrue(
        env.pkgRepo.importHistoryFlow.first().any {
          it.packageId == "hpa_ascent_structure_v1" && it.result == PackageOperationResult.FAILED
        }
      )

      // Real import succeeds
      val okOutcome = env.pkgRepo.importOrUpdatePackage(inspection.parsedPackage)
      assertTrue(okOutcome is ImportPackageOutcome.Imported)
      assertEquals(1, env.pkgRepo.packagesFlow.first().size)

      // Re-importing same (package_id, package_version) is detected as duplicate & blocked
      val dupInspection = env.pkgRepo.inspectPackageString(ascentRaw) as PackageInspectionOutcome.Ready
      assertTrue(dupInspection.isDuplicateVersion)
      val dupOutcome = env.pkgRepo.importOrUpdatePackage(dupInspection.parsedPackage)
      assertTrue(dupOutcome is ImportPackageOutcome.DuplicateDetected)
      assertEquals(1, env.pkgRepo.packagesFlow.first().size)

      env.db.close()
    }
  }

  // --- 4. DEPENDENCY ENFORCEMENT & WARNING CONFIRMATION ---

  @Test
  fun dependencyRules_keepMissingDepsInactive_blockActivation_andWarnDependentsOnDeactivateOrRemove() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val env = createEnv(context)
      env.dbRepo.ensureInitialized("1.0")
      seedActiveReferences(context, env.refRepo)

      val ascentRaw = readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
      val chInspection =
        env.pkgRepo.inspectPackageString(
          buildChapterPackageJson("pkg_ch_dep", "1.0.0", dependsOn = listOf("hpa_ascent_structure_v1"))
        ) as PackageInspectionOutcome.Ready

      // Missing dependency produces WARNING -> requires explicit confirmation
      assertTrue(chInspection.requiresWarningConfirmation)
      val needsConfirm = env.pkgRepo.importOrUpdatePackage(chInspection.parsedPackage, confirmWarnings = false)
      assertTrue(needsConfirm is ImportPackageOutcome.WarningConfirmationRequired)

      // Confirming warning imports package in INACTIVE state
      val importedInactive = env.pkgRepo.importOrUpdatePackage(chInspection.parsedPackage, confirmWarnings = true)
      assertTrue(importedInactive is ImportPackageOutcome.Imported)
      assertFalse((importedInactive as ImportPackageOutcome.Imported).isActive)

      // Activating while dependency is missing is BLOCKED
      val blockedActivate = env.pkgRepo.setPackageActive("pkg_ch_dep", true)
      assertTrue(blockedActivate is PackageStateChangeOutcome.Blocked)

      // Now import dependency (active) -> activating dependent succeeds!
      val ascInsp = env.pkgRepo.inspectPackageString(ascentRaw) as PackageInspectionOutcome.Ready
      env.pkgRepo.importOrUpdatePackage(ascInsp.parsedPackage)
      val nowActive = env.pkgRepo.setPackageActive("pkg_ch_dep", true)
      assertTrue(nowActive is PackageStateChangeOutcome.Updated && nowActive.isActive)

      // Deactivating dependency warns about active dependent pkg_ch_dep
      val deactivateWarn = env.pkgRepo.setPackageActive("hpa_ascent_structure_v1", false)
      assertTrue(deactivateWarn is PackageStateChangeOutcome.DependentWarningRequired)
      assertTrue("pkg_ch_dep" in (deactivateWarn as PackageStateChangeOutcome.DependentWarningRequired).activeDependentIds)

      // Confirm deactivation
      val deactivated = env.pkgRepo.setPackageActive("hpa_ascent_structure_v1", false, confirmWithDependents = true)
      assertTrue(deactivated is PackageStateChangeOutcome.Updated && !deactivated.isActive)

      // Re-activate parent, then attempt removal -> warns about active dependent
      env.pkgRepo.setPackageActive("hpa_ascent_structure_v1", true)
      val removeWarn = env.pkgRepo.removePackage("hpa_ascent_structure_v1")
      assertTrue(removeWarn is RemovePackageOutcome.DependentWarningRequired)

      env.db.close()
    }
  }

  // --- 5. UPDATE DIFF, PROGRESS PRESERVATION, ORPHAN RECOVERY, VERSION COMPARE & ROLLBACK ---

  @Test
  fun packageUpdate_preservesUserProgress_marksAndRecoversOrphans_andSupportsVersionRollback() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val env = createEnv(context)
      env.dbRepo.ensureInitialized("1.0")
      seedActiveReferences(context, env.refRepo)

      val ascInsp =
        env.pkgRepo.inspectPackageString(
          readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
        ) as PackageInspectionOutcome.Ready
      env.pkgRepo.importOrUpdatePackage(ascInsp.parsedPackage)

      val chInsp =
        env.pkgRepo.inspectPackageString(
          buildChapterPackageJson("pkg_ch_upd", "1.0.0", dependsOn = listOf("hpa_ascent_structure_v1"))
        ) as PackageInspectionOutcome.Ready
      env.pkgRepo.importOrUpdatePackage(chInsp.parsedPackage)

      // Import v1.0.0 with LES_A and LES_B
      val v1Json = buildLessonPackageJson(
        packageId = "pkg_les_upd",
        version = "1.0.0",
        lessonIds = listOf("LES_A", "LES_B"),
        dependsOn = listOf("pkg_ch_upd"),
      )
      val v1Insp = env.pkgRepo.inspectPackageString(v1Json) as PackageInspectionOutcome.Ready
      env.pkgRepo.importOrUpdatePackage(v1Insp.parsedPackage)

      // Record user progress on both LES_A and LES_B
      env.pkgRepo.upsertUserProgress("LES_A", ContentItemType.LESSON, "COMPLETED", noteText = "Keep A", scorePercent = 95)
      env.pkgRepo.upsertUserProgress("LES_B", ContentItemType.LESSON, "IN_PROGRESS", noteText = "Keep B")

      // Incompatible update check (is_update=false on existing ID -> error)
      val incompatibleJson = buildLessonPackageJson(
        packageId = "pkg_les_upd",
        version = "1.1.0",
        lessonIds = listOf("LES_A"),
        dependsOn = listOf("pkg_ch_upd"),
        isUpdate = false,
      )
      val incInsp = env.pkgRepo.inspectPackageString(incompatibleJson) as PackageInspectionOutcome.Ready
      assertTrue(incInsp.parsedPackage.validationReport.findings.any { it.ruleId == "PKG_UPDATE_FLAG_REQUIRED" })

      // Valid v1.1.0 update: modifies LES_A, removes LES_B, adds LES_C
      val v2Json = buildLessonPackageJson(
        packageId = "pkg_les_upd",
        version = "1.1.0",
        lessonIds = listOf("LES_A", "LES_C"),
        dependsOn = listOf("pkg_ch_upd"),
        isUpdate = true,
        replacesPackageId = "pkg_les_upd",
        titleSuffix = " v2",
      )
      val v2Insp = env.pkgRepo.inspectPackageString(v2Json) as PackageInspectionOutcome.Ready
      val diff = v2Insp.updateDiff
      assertNotNull(diff)
      assertEquals(listOf("LES_C"), diff!!.addedContentIds)
      assertEquals(listOf("LES_A"), diff.modifiedContentIds)
      assertEquals(listOf("LES_B"), diff.removedContentIds)
      assertEquals(listOf("LES_B"), diff.orphanedProgressContentIds)
      assertEquals(2, diff.preservedProgressCount)

      val updateOutcome = env.pkgRepo.importOrUpdatePackage(v2Insp.parsedPackage, confirmWarnings = true, confirmUpdate = true)
      assertTrue(updateOutcome is ImportPackageOutcome.Updated)

      // Verify LES_B progress is preserved and marked orphaned
      val orphansAfterUpdate = env.pkgRepo.orphanedProgressFlow.first()
      assertEquals(1, orphansAfterUpdate.size)
      assertEquals("LES_B", orphansAfterUpdate.first().contentId)
      assertEquals("Keep B", orphansAfterUpdate.first().noteText)

      // Compare v1.0.0 vs v1.1.0
      val cmp = env.pkgRepo.compareVersions("pkg_les_upd", "1.0.0", "1.1.0")!!
      assertFalse(cmp.sameChecksum)
      assertEquals(listOf("LES_C"), cmp.itemDiff?.addedContentIds)

      // Rollback to v1.0.0 -> restores LES_B and automatically clears orphaned status!
      assertTrue(env.pkgRepo.restoreVersion("pkg_les_upd", "1.0.0"))
      assertEquals(0, env.pkgRepo.orphanedProgressFlow.first().size)
      val progressAll = env.db.userContentProgressDao().getAllProgressOnce()
      assertEquals(2, progressAll.size)
      assertTrue(progressAll.none { it.isOrphaned })
      assertTrue(
        env.pkgRepo.importHistoryFlow.first().any {
          it.packageId == "pkg_les_upd" && it.operationType == PackageOperationType.ROLLBACK
        }
      )

      env.db.close()
    }
  }

  // --- 6. MIGRATION 2 -> 3 & RESTART PERSISTENCE ---

  @Test
  fun migration2To3_preservesPhase01And02Data_andContentPackagesSurviveRestart() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val dbName = "test_migration_v2_to_v3_${System.nanoTime()}.db"
      val dbFile = context.getDatabasePath(dbName)
      dbFile.parentFile?.mkdirs()

      // Create authentic v2 SQLite DB manually
      val rawV2 = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
      rawV2.execSQL("CREATE TABLE IF NOT EXISTS `application_settings` (`id` INTEGER NOT NULL, `language_code` TEXT NOT NULL, `theme_mode_key` TEXT NOT NULL, `updated_at_epoch_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      rawV2.execSQL("CREATE TABLE IF NOT EXISTS `local_application_metadata` (`id` INTEGER NOT NULL, `schema_version` INTEGER NOT NULL, `architecture_phase` TEXT NOT NULL, `app_version_name` TEXT NOT NULL, `created_at_epoch_millis` INTEGER NOT NULL, `last_opened_at_epoch_millis` INTEGER NOT NULL, `content_packages_imported_count` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      rawV2.execSQL("CREATE TABLE IF NOT EXISTS `reference_documents` (`document_id` TEXT NOT NULL, `document_type` TEXT NOT NULL, `category` TEXT NOT NULL, `title` TEXT NOT NULL, `version` TEXT NOT NULL, `language` TEXT NOT NULL, `imported_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, `validation_status` TEXT NOT NULL, `active_status` INTEGER NOT NULL, `checksum` TEXT NOT NULL, `format_name` TEXT, `schema_version` TEXT, `template_type` TEXT, `storage_relative_path` TEXT NOT NULL, PRIMARY KEY(`document_id`))")
      rawV2.execSQL("CREATE TABLE IF NOT EXISTS `reference_document_versions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `document_id` TEXT NOT NULL, `version` TEXT NOT NULL, `checksum` TEXT NOT NULL, `imported_at` INTEGER NOT NULL, `validation_status` TEXT NOT NULL, `storage_relative_path` TEXT NOT NULL, `byte_size` INTEGER NOT NULL, `original_json_content` TEXT NOT NULL, FOREIGN KEY(`document_id`) REFERENCES `reference_documents`(`document_id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
      rawV2.execSQL("CREATE INDEX IF NOT EXISTS `index_reference_document_versions_document_id` ON `reference_document_versions` (`document_id`)")
      rawV2.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_reference_document_versions_document_id_version` ON `reference_document_versions` (`document_id`, `version`)")
      rawV2.execSQL("CREATE TABLE IF NOT EXISTS `reference_dependencies` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `document_id` TEXT NOT NULL, `target_document_id` TEXT NOT NULL, `required_version` TEXT, `dependency_type` TEXT NOT NULL, FOREIGN KEY(`document_id`) REFERENCES `reference_documents`(`document_id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
      rawV2.execSQL("CREATE INDEX IF NOT EXISTS `index_reference_dependencies_document_id` ON `reference_dependencies` (`document_id`)")
      rawV2.execSQL("CREATE TABLE IF NOT EXISTS `reference_validations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `document_id` TEXT NOT NULL, `document_version` TEXT NOT NULL, `rule_id` TEXT NOT NULL, `classification` TEXT NOT NULL, `severity` TEXT NOT NULL, `source_document_id` TEXT, `field_path` TEXT, `message_fa` TEXT NOT NULL, `message_en` TEXT NOT NULL, `validated_at` INTEGER NOT NULL, FOREIGN KEY(`document_id`) REFERENCES `reference_documents`(`document_id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
      rawV2.execSQL("CREATE INDEX IF NOT EXISTS `index_reference_validations_document_id` ON `reference_validations` (`document_id`)")
      rawV2.execSQL("INSERT INTO `application_settings` VALUES (1, 'fa', 'obsidian_dark', 999999)")
      rawV2.execSQL("INSERT INTO `local_application_metadata` VALUES (1, 2, 'PHASE_02_JSON_AND_REFERENCE', '1.0', 888888, 999999, 0)")
      rawV2.version = 2
      rawV2.close()

      // Open with Room v3 + MIGRATION_2_3
      val db1 =
        Room.databaseBuilder(context, HumanPowerDatabase::class.java, dbName)
          .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
          .allowMainThreadQueries()
          .build()

      val meta = db1.localApplicationMetadataDao().getMetadataOnce()
      assertNotNull(meta)
      assertEquals(3, meta?.schemaVersion)
      assertEquals("PHASE_03_CONTENT_MANAGEMENT", meta?.architecturePhase)
      assertEquals(888888L, meta?.createdAtEpochMillis)

      val refRepo1 = RoomReferenceRegistryRepository(db1, LocalReferenceFileStore(context), processor, resolutionEngine, immediateDispatchers)
      seedActiveReferences(context, refRepo1)
      val pkgStore = LocalContentPackageFileStore(context)
      val pkgRepo1 = RoomContentPackageRepository(db1, pkgStore, refRepo1, processor, resolutionEngine, parser, immediateDispatchers)
      val ascentRaw = readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
      val insp = pkgRepo1.inspectPackageString(ascentRaw) as PackageInspectionOutcome.Ready
      pkgRepo1.importOrUpdatePackage(insp.parsedPackage)
      db1.close()

      // Reopen DB (simulating cold restart)
      val db2 =
        Room.databaseBuilder(context, HumanPowerDatabase::class.java, dbName)
          .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
          .allowMainThreadQueries()
          .build()
      val refRepo2 = RoomReferenceRegistryRepository(db2, LocalReferenceFileStore(context), processor, resolutionEngine, immediateDispatchers)
      val pkgRepo2 = RoomContentPackageRepository(db2, pkgStore, refRepo2, processor, resolutionEngine, parser, immediateDispatchers)
      assertEquals(1, pkgRepo2.packagesFlow.first().size)
      assertEquals(ascentRaw, pkgRepo2.loadOriginalJson("hpa_ascent_structure_v1", "1.0.0"))
      assertEquals(1, db2.localApplicationMetadataDao().getMetadataOnce()?.contentPackagesImportedCount)

      db2.close()
      context.deleteDatabase(dbName)
    }
  }

  // --- 7. COMPOSE UI: CONTENT HIERARCHY, FILTERS, DETAIL TABS & HISTORY ---

  @Test
  fun libraryContentPackageUi_displaysHierarchyFiltersDetailTabsAndImportHistory() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val env = createEnv(context)
    val prefsFile = File(context.filesDir, "test_p3_ui_${System.nanoTime()}.preferences_pb")
    val prefsRepo =
      DataStorePreferencesRepository(
        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(produceFile = { prefsFile })
      )

    runBlocking {
      env.dbRepo.ensureInitialized("1.0")
      seedActiveReferences(context, env.refRepo)
      val ascInsp =
        env.pkgRepo.inspectPackageString(
          readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
        ) as PackageInspectionOutcome.Ready
      env.pkgRepo.importOrUpdatePackage(ascInsp.parsedPackage)

      val chInsp =
        env.pkgRepo.inspectPackageString(
          buildChapterPackageJson("pkg_ui_ch", "1.0.0", dependsOn = listOf("hpa_ascent_structure_v1"))
        ) as PackageInspectionOutcome.Ready
      env.pkgRepo.importOrUpdatePackage(chInsp.parsedPackage)
    }

    val container =
      object : AppContainer {
        override val dispatchers = immediateDispatchers
        override val preferencesRepository = prefsRepo
        override val databaseRepository = env.dbRepo
        override val jsonProcessor = processor
        override val referenceResolutionEngine = resolutionEngine
        override val referenceRegistryRepository = env.refRepo
        override val contentPackageRepository = env.pkgRepo
      }

    composeTestRule.setContent {
      MainAppShell(appContainer = container, startRoute = AppRoute.Library)
    }
    composeTestRule.waitForIdle()

    // Check Phase 03 summary, Ascent hierarchy stage card, and filter input
    composeTestRule.onNodeWithTag("library_list").performScrollToNode(hasTestTag("pkg_summary_row"))
    composeTestRule.onNodeWithTag("pkg_summary_row").assertIsDisplayed()

    composeTestRule.onNodeWithTag("library_list").performScrollToNode(hasTestTag("pkg_search_input"))
    composeTestRule.onNodeWithTag("pkg_search_input").performTextInput("pkg_ui_ch")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("library_list").performScrollToNode(hasTestTag("pkg_card_pkg_ui_ch"))
    composeTestRule.onNodeWithTag("pkg_card_pkg_ui_ch").assertIsDisplayed().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("screen_package_detail").fetchSemanticsNodes().isNotEmpty()
    }

    // Package Detail Screen tabs + export button presence
    composeTestRule.onNodeWithTag("screen_package_detail").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pkg_tab_1").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pkg_tab_2").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pkg_tab_3").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pkg_tab_4").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pkg_tab_5").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pkg_tab_0").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pkg_export_json_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("pkg_detail_back_button").performClick()
    composeTestRule.waitForIdle()

    // Open Import History Screen & navigate back
    composeTestRule.onNodeWithTag("library_list").performScrollToNode(hasTestTag("pkg_history_button"))
    composeTestRule.onNodeWithTag("pkg_history_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("screen_import_history").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("screen_import_history").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pkg_history_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pkg_history_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_list").assertIsDisplayed()

    env.db.close()
    prefsFile.delete()
  }

  private data class TestEnv(
    val db: HumanPowerDatabase,
    val dbRepo: RoomDatabaseFoundationRepository,
    val refRepo: RoomReferenceRegistryRepository,
    val pkgRepo: RoomContentPackageRepository,
    val pkgStore: LocalContentPackageFileStore,
  )

  private fun buildChapterPackageJson(
    packageId: String,
    version: String,
    dependsOn: List<String>,
  ): String =
    """
    {
      "package_manifest": {
        "package_id": "$packageId",
        "package_type": "chapter_package",
        "package_role": "content",
        "schema_version": "2.0.0",
        "package_version": "$version",
        "language": "fa",
        "title": "فصل نمونه آزمایشی $packageId",
        "description": "فصل آزمایشی برای تست ساختار",
        "created_at": "2026-11-27",
        "content_ids": ["CH_01_01"],
        "depends_on": [${dependsOn.joinToString { "\"$it\"" }}],
        "is_update": false,
        "replaces_package_id": null
      },
      "chapters": [
        {
          "chapter_id": "CH_01_01",
          "part_id": "ASCENT_01_SEE",
          "chapter_number": 1,
          "title": "فصل اول: دقت مشاهده",
          "description": "توصیف فصل",
          "learning_objectives": ["تفکیک مشاهده از تفسیر"],
          "lesson_ids": ["LES_01_01"],
          "chapter_takeaways": [
            {
              "takeaway_id": "TK_CH_1",
              "text": "نکته",
              "explanation": "توضیح",
              "kind": "principle"
            }
          ]
        }
      ]
    }
    """.trimIndent()

  private fun buildLessonPackageJson(
    packageId: String,
    version: String,
    lessonIds: List<String>,
    dependsOn: List<String>,
    isUpdate: Boolean = false,
    replacesPackageId: String? = null,
    extraRootField: String = "",
    titleSuffix: String = "",
  ): String {
    val lessonsJson =
      lessonIds.mapIndexed { idx, lid ->
        """
        {
          "lesson_id": "$lid",
          "chapter_id": "CH_01_01",
          "lesson_number": ${idx + 1},
          "title": "درس $lid$titleSuffix",
          "subtitle": "زیرعنوان",
          "estimated_minutes": 10,
          "learning_objectives": ["هدف ۱"],
          "opening_hook": "شروع",
          "story": {
            "story_id": "ST_$lid",
            "title": "داستان",
            "setting": "دفتر",
            "characters": [{"character_id": "behdad", "name": "بهداد", "role": "protagonist", "brief_profile": "ناظر"}],
            "narrative": "متن داستان.",
            "continuity": {"type": "standalone", "arc_id": null, "sequence_number": null, "previous_story_id": null, "next_story_id": null}
          },
          "central_question": "چرا؟",
          "story_analysis": [],
          "teaching_sections": [],
          "second_examples": [],
          "practical_techniques": [],
          "limitations_and_misconceptions": [],
          "key_takeaways": [],
          "practice_ids": [],
          "scenario_ids": [],
          "exam_ids": []
        }
        """.trimIndent()
      }.joinToString(",\n")
    val replacesVal = if (replacesPackageId == null) "null" else "\"$replacesPackageId\""
    return """
      {
        $extraRootField
        "package_manifest": {
          "package_id": "$packageId",
          "package_type": "lesson_package",
          "package_role": "content",
          "schema_version": "2.0.0",
          "package_version": "$version",
          "language": "fa",
          "title": "بسته درس $packageId$titleSuffix",
          "description": "بسته درس آزمایشی",
          "created_at": "2026-11-27",
          "content_ids": [${lessonIds.joinToString { "\"$it\"" }}],
          "depends_on": [${dependsOn.joinToString { "\"$it\"" }}],
          "is_update": $isUpdate,
          "replaces_package_id": $replacesVal
        },
        "lessons": [$lessonsJson]
      }
    """.trimIndent()
  }

  private fun buildAssessmentPackageJson(
    packageId: String,
    version: String,
    dependsOn: List<String>,
  ): String =
    """
    {
      "package_manifest": {
        "package_id": "$packageId",
        "package_type": "assessment_package",
        "package_role": "content",
        "schema_version": "2.0.0",
        "package_version": "$version",
        "language": "fa",
        "title": "بسته ارزیابی $packageId",
        "description": "آزمون و تمرین",
        "created_at": "2026-11-27",
        "content_ids": ["SC_01_01", "PR_01_01", "EX_01_01"],
        "depends_on": [${dependsOn.joinToString { "\"$it\"" }}],
        "is_update": false,
        "replaces_package_id": null
      },
      "scenarios": [
        {
          "scenario_id": "SC_01_01",
          "lesson_id": "LES_01_01",
          "title": "سناریوی جلسه",
          "context": "جلسه",
          "prompt": "انتخاب؟",
          "choices": [{"choice_id": "C1", "text": "گزارش"}, {"choice_id": "C2", "text": "قضاوت"}],
          "feedback_by_choice": {"C1": {"result": "دقیق"}, "C2": {"result": "شتاب‌زده"}},
          "best_choice_id": "C1",
          "learning_objective": "تفکیک"
        }
      ],
      "practices": [
        {
          "practice_id": "PR_01_01",
          "lesson_id": "LES_01_01",
          "title": "تمرین مشاهده",
          "instructions": ["ثبت کنید"],
          "completion_criteria": ["۳ مشاهده"],
          "reflection_questions": ["چه فرقی دیدید؟"]
        }
      ],
      "exams": [
        {
          "exam_id": "EX_01_01",
          "exam_type": "lesson_exam",
          "title": "آزمون درس ۱",
          "related_ids": ["LES_01_01"],
          "question_count": 1,
          "questions": [
            {
              "question_id": "Q1",
              "question_type": "concept",
              "difficulty": "basic",
              "prompt": "کدام مشاهده است؟",
              "options": [
                {"option_id": "A", "text": "الف"},
                {"option_id": "B", "text": "ب"},
                {"option_id": "C", "text": "ج"},
                {"option_id": "D", "text": "د"}
              ],
              "learning_objective": "تشخیص مشاهده"
            }
          ],
          "answer_key": {
            "Q1": {
              "correct_option_id": "A",
              "correct_reason": "قابل مشاهده است",
              "option_analysis": {"A": "درست", "B": "تفسیر", "C": "تفسیر", "D": "قضاوت"},
              "learning_point": "مشاهده بدون قضاوت"
            }
          }
        }
      ]
    }
    """.trimIndent()

  private fun buildMixedPackageJson(
    packageId: String,
    version: String,
    dependsOn: List<String>,
  ): String =
    """
    {
      "package_manifest": {
        "package_id": "$packageId",
        "package_type": "mixed_content_package",
        "package_role": "content",
        "schema_version": "2.0.0",
        "package_version": "$version",
        "language": "en",
        "title": "Mixed Package Stage 2",
        "description": "Stage 2 chapter and lesson",
        "created_at": "2026-11-27",
        "content_ids": ["CH_02_01", "LES_02_01", "SRC_01"],
        "depends_on": [${dependsOn.joinToString { "\"$it\"" }}],
        "is_update": false,
        "replaces_package_id": null
      },
      "chapters": [
        {
          "chapter_id": "CH_02_01",
          "part_id": "ASCENT_02_UNDERSTAND",
          "chapter_number": 1,
          "title": "Understanding Motives",
          "description": "Stage 2 chapter",
          "learning_objectives": ["Analyze incentives"],
          "lesson_ids": ["LES_02_01"],
          "chapter_takeaways": []
        }
      ],
      "lessons": [
        {
          "lesson_id": "LES_02_01",
          "chapter_id": "CH_02_01",
          "lesson_number": 1,
          "title": "Incentives & Context",
          "subtitle": "Stage 2 Lesson 1",
          "estimated_minutes": 12,
          "learning_objectives": ["Identify incentives"],
          "opening_hook": "Hook",
          "story": {
            "story_id": "ST_02_01",
            "title": "Boardroom",
            "setting": "Office",
            "characters": [{"character_id": "behdad", "name": "Behdad", "role": "analyst", "brief_profile": "Observant"}],
            "narrative": "Narrative text.",
            "continuity": {"type": "standalone", "arc_id": null, "sequence_number": null, "previous_story_id": null, "next_story_id": null}
          },
          "central_question": "What drives action?",
          "story_analysis": [],
          "teaching_sections": [],
          "second_examples": [],
          "practical_techniques": [],
          "limitations_and_misconceptions": [],
          "key_takeaways": [],
          "practice_ids": [],
          "scenario_ids": [],
          "exam_ids": []
        }
      ],
      "sources": [
        {"source_id": "SRC_01", "title": "Peer Study", "citation": "2024"}
      ]
    }
    """.trimIndent()
}
