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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.di.AppContainer
import com.example.ui.MainAppShell
import com.humanpoweracademy.core.ascent.AscentStructureMapper
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.migration.DatabaseMigrations
import com.humanpoweracademy.core.database.repository.ImportReferenceOutcome
import com.humanpoweracademy.core.database.repository.RoomDatabaseFoundationRepository
import com.humanpoweracademy.core.database.repository.RoomReferenceRegistryRepository
import com.humanpoweracademy.core.database.storage.LocalReferenceFileStore
import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.navigation.AppRoute
import com.humanpoweracademy.core.preferences.DataStorePreferencesRepository
import com.humanpoweracademy.core.reference.JsonDocumentProcessor
import com.humanpoweracademy.core.reference.JsonErrorCode
import com.humanpoweracademy.core.reference.JsonParseOutcome
import com.humanpoweracademy.core.reference.ReferenceDocumentCategory
import com.humanpoweracademy.core.reference.ReferenceResolutionEngine
import com.humanpoweracademy.core.reference.ReferenceValidationStatus
import com.humanpoweracademy.core.reference.ValidationSeverity
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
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
class Phase02ReferenceFoundationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val processor = JsonDocumentProcessor()
  private val mapper = AscentStructureMapper()
  private val resolutionEngine = ReferenceResolutionEngine(mapper)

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
      "Missing test fixture: $resourcePath"
    }.bufferedReader(Charsets.UTF_8).use { it.readText() }

  // --- 1. JSON PARSING ---

  @Test
  fun jsonParsing_validFiles_invalidJson_emptyFile_badEncoding_and_missingRootFields() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val archJson = readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
    val validOutcome = processor.processBytes(archJson.toByteArray(Charsets.UTF_8))
    assertTrue(validOutcome is JsonParseOutcome.Success)

    val emptyOutcome = processor.processBytes(ByteArray(0))
    assertEquals(JsonErrorCode.EMPTY_FILE, (emptyOutcome as JsonParseOutcome.Failure).errorCode)

    val malformedOutcome = processor.processUtf8String("{ invalid json ")
    assertEquals(JsonErrorCode.MALFORMED_JSON, (malformedOutcome as JsonParseOutcome.Failure).errorCode)

    val invalidUtf8Bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x80.toByte())
    val encodingOutcome = processor.processBytes(invalidUtf8Bytes)
    assertEquals(
      JsonErrorCode.INVALID_UTF8_ENCODING,
      (encodingOutcome as JsonParseOutcome.Failure).errorCode,
    )

    val missingRootOutcome =
      processor.processUtf8String("""{"document_type":"HUMAN_POWER_ACADEMY_REFERENCE"}""")
        as JsonParseOutcome.Success
    assertFalse(missingRootOutcome.document.validationReport.isAcceptable)
    assertTrue(missingRootOutcome.document.validationReport.errorCount >= 3)
  }

  // --- 2. DOCUMENT CLASSIFICATION ---

  @Test
  fun documentClassification_identifiesArchitectureSchemaPackageAndUnsupported() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val archOutcome =
      processor.processUtf8String(
        readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
      ) as JsonParseOutcome.Success
    assertEquals(
      ReferenceDocumentCategory.EDUCATIONAL_ARCHITECTURE_REFERENCE,
      archOutcome.document.category,
    )
    assertEquals("HPA_REFERENCE_ASCENT_ARCHITECTURE_001", archOutcome.document.documentId)
    assertTrue(archOutcome.document.validationReport.isAcceptable)

    val schemaOutcome =
      processor.processUtf8String(
        readAsset(context, "references/human_power_academy_master_json_v2.json")
      ) as JsonParseOutcome.Success
    assertEquals(
      ReferenceDocumentCategory.CONTENT_SCHEMA_REFERENCE,
      schemaOutcome.document.category,
    )
    assertEquals("HUMAN_POWER_ACADEMY_CONTENT", schemaOutcome.document.schemaMetadata?.formatName)
    assertEquals("2.0.0", schemaOutcome.document.schemaMetadata?.schemaVersion)
    assertEquals(
      "master_content_format_reference",
      schemaOutcome.document.schemaMetadata?.templateType,
    )
    assertTrue(schemaOutcome.document.validationReport.isAcceptable)

    val pkgOutcome =
      processor.processUtf8String(readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json"))
        as JsonParseOutcome.Success
    assertEquals(ReferenceDocumentCategory.CONTENT_PACKAGE_FIXTURE, pkgOutcome.document.category)
    assertEquals("hpa_ascent_structure_v1", pkgOutcome.document.documentId)

    val unsupportedOutcome =
      processor.processUtf8String("""{"random":"object"}""") as JsonParseOutcome.Success
    assertEquals(ReferenceDocumentCategory.UNSUPPORTED, unsupportedOutcome.document.category)
    assertFalse(unsupportedOutcome.document.validationReport.isAcceptable)
  }

  // --- 3. REGISTRY LIFECYCLE ---

  @Test
  fun registry_supportsRegisterDuplicateActivateDeactivateUpdateCompareRestoreAndRemove() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, HumanPowerDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val fileStore = LocalReferenceFileStore(context)
      val registry =
        RoomReferenceRegistryRepository(
          database = db,
          fileStore = fileStore,
          jsonProcessor = processor,
          resolutionEngine = resolutionEngine,
          dispatchers = immediateDispatchers,
        )

      val archV1Raw =
        readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
      val archV1Parsed = (processor.processUtf8String(archV1Raw) as JsonParseOutcome.Success).document

      // Register new reference
      val firstImport = registry.importParsedDocument(archV1Parsed)
      assertTrue(firstImport is ImportReferenceOutcome.Imported)
      assertEquals(1, registry.documentsFlow.first().size)

      // Duplicate detection (same document_id + version)
      val dupOutcome = registry.importParsedDocument(archV1Parsed)
      assertTrue(dupOutcome is ImportReferenceOutcome.DuplicateDetected)

      // Content package must be rejected from reference registration
      val fixtureParsed =
        (processor.processUtf8String(
          readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
        ) as JsonParseOutcome.Success).document
      val pkgRejected = registry.importParsedDocument(fixtureParsed)
      assertTrue(pkgRejected is ImportReferenceOutcome.RejectedContentPackage)

      // Deactivate and Activate
      registry.setDocumentActive(archV1Parsed.documentId, false)
      assertFalse(registry.documentsFlow.first().first().isActive)
      registry.setDocumentActive(archV1Parsed.documentId, true)
      assertTrue(registry.documentsFlow.first().first().isActive)

      // Newer version without confirmation asks for explicit update
      val archV2Raw =
        archV1Raw
          .replace("\"version\": \"1.0.0\"", "\"version\": \"1.1.0\"")
          .replace("}", ",\n  \"revision_note\": \"updated\"\n}")
      val archV2Parsed = (processor.processUtf8String(archV2Raw) as JsonParseOutcome.Success).document

      val needsConfirm = registry.importParsedDocument(archV2Parsed, confirmUpdate = false)
      assertTrue(needsConfirm is ImportReferenceOutcome.UpdateConfirmationRequired)

      // Confirmed version update keeps 1.0.0 recoverable
      val updated = registry.importParsedDocument(archV2Parsed, confirmUpdate = true)
      assertTrue(updated is ImportReferenceOutcome.Updated)

      val detailAfterUpdate = registry.observeDocumentDetail(archV1Parsed.documentId).first()!!
      assertEquals("1.1.0", detailAfterUpdate.summary.version)
      assertEquals(2, detailAfterUpdate.versions.size)

      // Compare versions
      val comparison = registry.compareVersions(archV1Parsed.documentId, "1.0.0", "1.1.0")!!
      assertFalse(comparison.sameChecksum)
      assertTrue(comparison.addedTopLevelKeys.contains("revision_note"))

      // Restore previous version 1.0.0
      assertTrue(registry.restoreVersion(archV1Parsed.documentId, "1.0.0"))
      val restoredDetail = registry.observeDocumentDetail(archV1Parsed.documentId).first()!!
      assertEquals("1.0.0", restoredDetail.summary.version)
      assertEquals(archV1Raw, registry.loadOriginalJson(archV1Parsed.documentId, "1.0.0"))

      // Remove document after confirmation
      registry.removeDocument(archV1Parsed.documentId)
      assertTrue(registry.documentsFlow.first().isEmpty())
      assertNull(registry.loadOriginalJson(archV1Parsed.documentId, "1.0.0"))

      db.close()
    }

  // --- 4. DETERMINISTIC VALIDATION & RESOLUTION ENGINE ---

  @Test
  fun validationEngine_checksRequiredFieldsTypesSchemaVersionDuplicatesUnknownFieldsDepsAndConflicts() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, HumanPowerDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val registry =
        RoomReferenceRegistryRepository(
          database = db,
          fileStore = LocalReferenceFileStore(context),
          jsonProcessor = processor,
          resolutionEngine = resolutionEngine,
          dispatchers = immediateDispatchers,
        )

      val archRaw = readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
      val schemaRaw = readAsset(context, "references/human_power_academy_master_json_v2.json")

      registry.importParsedDocument((processor.processUtf8String(archRaw) as JsonParseOutcome.Success).document)
      registry.importParsedDocument((processor.processUtf8String(schemaRaw) as JsonParseOutcome.Success).document)

      val resolution = registry.resolveActiveReferences()
      assertFalse(resolution.hasConflicts)
      assertNotNull(resolution.schemaContract)
      assertEquals(7, resolution.expectedAscentStages.size)

      // Validate bad package: missing required manifest fields, bad schema version, wrong part_number type, duplicate IDs, missing dependency, unknown compatible field
      val brokenPkgJson =
        """
        {
          "package_manifest": {
            "package_id": "broken_pkg",
            "package_type": "invalid_type",
            "schema_version": "9.0.0",
            "content_ids": ["DUP_1", "DUP_1"],
            "depends_on": ["MISSING_REF_999"]
          },
          "parts": [
            {
              "part_id": "PART_X",
              "part_number": "not_an_int",
              "title": "T",
              "description": "D",
              "chapter_ids": [],
              "future_optional_tag": "ok"
            },
            {
              "part_id": "PART_X",
              "part_number": 2,
              "title": "T2",
              "description": "D2",
              "chapter_ids": []
            }
          ],
          "future_root_extension": true
        }
        """.trimIndent()
      val brokenParsed = processor.processUtf8String(brokenPkgJson) as JsonParseOutcome.Success
      val report =
        resolutionEngine.validateContentPackage(
          packageRoot = brokenParsed.rootObject,
          resolution = resolution,
          knownRegistryDocumentIds = setOf("HPA_REFERENCE_ASCENT_ARCHITECTURE_001", "HPA_CONTENT_SCHEMA_V2"),
        )
      assertEquals(ReferenceValidationStatus.INVALID, report.status)
      assertTrue(report.findings.any { it.ruleId == "SCHEMA_VERSION_INCOMPATIBLE" })
      assertTrue(report.findings.any { it.ruleId == "MANIFEST_PACKAGE_TYPE_INVALID" })
      assertTrue(report.findings.any { it.ruleId == "MANIFEST_DUPLICATE_CONTENT_ID" })
      assertTrue(report.findings.any { it.ruleId == "PACKAGE_MISSING_DEPENDENCY" })
      assertTrue(report.findings.any { it.ruleId == "CONTENT_PART_NUMBER_TYPE_INVALID" })
      assertTrue(report.findings.any { it.ruleId == "CONTENT_DUPLICATE_PART_ID" })
      assertTrue(
        report.findings.any {
          it.ruleId == "COMPAT_UNKNOWN_ROOT_FIELDS" && it.severity == ValidationSeverity.INFORMATION
        }
      )

      // Test conflicting active references (two active schemas with differing schema_version)
      val conflictingSchemaRaw =
        schemaRaw
          .replace("\"schema_version\": \"2.0.0\"", "\"schema_version\": \"2.1.0\"")
          .replace("\"format_name\": \"HUMAN_POWER_ACADEMY_CONTENT\"", "\"document_id\": \"HPA_CONTENT_SCHEMA_ALT\", \"format_name\": \"HUMAN_POWER_ACADEMY_CONTENT\"")
      val conflictingSchemaParsed =
        (processor.processUtf8String(conflictingSchemaRaw) as JsonParseOutcome.Success).document
      registry.importParsedDocument(conflictingSchemaParsed)

      val conflictedResolution = registry.resolveActiveReferences()
      assertTrue(conflictedResolution.hasConflicts)
      assertTrue(conflictedResolution.conflicts.any { it.ruleKey == "schema_version" })

      db.close()
    }

  // --- 5. ASCENT STRUCTURE FIXTURE ---

  @Test
  fun ascentStructureFixture_validatesSevenStagesInOrder_preservesPartsContract_andAcceptsEmptyChapters() =
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, HumanPowerDatabase::class.java)
          .allowMainThreadQueries()
          .build()
      val dbRepo = RoomDatabaseFoundationRepository(db, immediateDispatchers)
      dbRepo.ensureInitialized("1.0")

      val registry =
        RoomReferenceRegistryRepository(
          database = db,
          fileStore = LocalReferenceFileStore(context),
          jsonProcessor = processor,
          resolutionEngine = resolutionEngine,
          dispatchers = immediateDispatchers,
        )

      registry.importParsedDocument(
        (processor.processUtf8String(
          readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
        ) as JsonParseOutcome.Success).document
      )
      registry.importParsedDocument(
        (processor.processUtf8String(
          readAsset(context, "references/human_power_academy_master_json_v2.json")
        ) as JsonParseOutcome.Success).document
      )

      val resolution = registry.resolveActiveReferences()
      val fixtureRaw = readFixture("fixtures/HUMAN_POWER_ACADEMY_01_ASCENT_STRUCTURE.json")
      val fixtureParsed = processor.processUtf8String(fixtureRaw) as JsonParseOutcome.Success

      // Verify master schema's parts & part_id field names remain unchanged
      val partsArray = fixtureParsed.rootObject["parts"] as JsonArray
      assertEquals(7, partsArray.size)
      assertNull(fixtureParsed.rootObject["stages"])
      partsArray.forEach { el ->
        val obj = el as JsonObject
        assertTrue(obj.containsKey("part_id"))
        assertFalse(obj.containsKey("stage_id"))
      }

      // Validate against active references
      val report = resolutionEngine.validateContentPackage(fixtureParsed.rootObject, resolution)
      assertEquals(ReferenceValidationStatus.VALID, report.status)
      assertEquals(0, report.errorCount)
      assertEquals(0, report.warningCount)

      // Verify AscentStructureMapper output
      val mapping = mapper.mapParts(fixtureParsed.rootObject)
      assertTrue(mapping.hasAllSevenStagesInOrder)
      assertEquals(AscentStage.entries.map { it.stableId }, mapping.mappedParts.map { it.partId })
      assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), mapping.mappedParts.map { it.partNumber })
      assertTrue(mapping.mappedParts.all { it.isEmptyUnpublishedStage && it.chapterIds.isEmpty() })

      // Confirm NO course content was imported into production database metadata
      val snapshot = dbRepo.localDataSnapshotFlow.first()
      assertEquals(0, snapshot.importedPackagesCount)
      assertFalse(registry.documentsFlow.first().any { it.documentId == "hpa_ascent_structure_v1" })

      db.close()
    }

  // --- 6. MIGRATION 1 -> 2 & RESTART PERSISTENCE ---

  @Test
  fun migration1To2_preservesPhase01Data_andRegistrySurvivesRestart() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val dbName = "test_migration_v1_to_v2_${System.nanoTime()}.db"
      val dbFile = context.getDatabasePath(dbName)
      dbFile.parentFile?.mkdirs()

      // Create an authentic Phase 01 v1 SQLite database manually
      val rawV1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
      rawV1Db.execSQL(
        "CREATE TABLE IF NOT EXISTS `application_settings` (`id` INTEGER NOT NULL, `language_code` TEXT NOT NULL, `theme_mode_key` TEXT NOT NULL, `updated_at_epoch_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
      )
      rawV1Db.execSQL(
        "CREATE TABLE IF NOT EXISTS `local_application_metadata` (`id` INTEGER NOT NULL, `schema_version` INTEGER NOT NULL, `architecture_phase` TEXT NOT NULL, `app_version_name` TEXT NOT NULL, `created_at_epoch_millis` INTEGER NOT NULL, `last_opened_at_epoch_millis` INTEGER NOT NULL, `content_packages_imported_count` INTEGER NOT NULL, PRIMARY KEY(`id`))"
      )
      rawV1Db.execSQL(
        "INSERT INTO `application_settings` VALUES (1, 'en', 'graphite_dark', 123456)"
      )
      rawV1Db.execSQL(
        "INSERT INTO `local_application_metadata` VALUES (1, 1, 'PHASE_01_FOUNDATION', '1.0', 111111, 111111, 0)"
      )
      rawV1Db.version = 1
      rawV1Db.close()

      // Open with Room v2 + MIGRATION_1_2
      val roomV2 =
        Room.databaseBuilder(context, HumanPowerDatabase::class.java, dbName)
          .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
          .allowMainThreadQueries()
          .build()

      val preservedSettings = roomV2.applicationSettingsDao().getSettingsOnce()
      assertNotNull(preservedSettings)
      assertEquals("en", preservedSettings?.languageCode)
      assertEquals("graphite_dark", preservedSettings?.themeModeKey)

      val migratedMetadata = roomV2.localApplicationMetadataDao().getMetadataOnce()
      assertNotNull(migratedMetadata)
      assertEquals(111111L, migratedMetadata?.createdAtEpochMillis)
      assertEquals(3, migratedMetadata?.schemaVersion)
      assertEquals("PHASE_03_CONTENT_MANAGEMENT", migratedMetadata?.architecturePhase)

      // Register reference, close DB, reopen DB, verify persistence & original JSON intact
      val fileStore = LocalReferenceFileStore(context)
      val registry1 =
        RoomReferenceRegistryRepository(
          database = roomV2,
          fileStore = fileStore,
          jsonProcessor = processor,
          resolutionEngine = resolutionEngine,
          dispatchers = immediateDispatchers,
        )
      val archRaw = readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
      registry1.importParsedDocument((processor.processUtf8String(archRaw) as JsonParseOutcome.Success).document)
      roomV2.close()

      val reopenedRoom =
        Room.databaseBuilder(context, HumanPowerDatabase::class.java, dbName)
          .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
          .allowMainThreadQueries()
          .build()
      val registry2 =
        RoomReferenceRegistryRepository(
          database = reopenedRoom,
          fileStore = fileStore,
          jsonProcessor = processor,
          resolutionEngine = resolutionEngine,
          dispatchers = immediateDispatchers,
        )
      val docsAfterRestart = registry2.documentsFlow.first()
      assertEquals(1, docsAfterRestart.size)
      assertEquals(
        archRaw,
        registry2.loadOriginalJson("HPA_REFERENCE_ASCENT_ARCHITECTURE_001", "1.0.0"),
      )

      reopenedRoom.close()
      context.deleteDatabase(dbName)
    }
  }

  // --- 7. REFERENCE MANAGEMENT UI ---

  @Test
  fun libraryReferenceUi_displaysSeededReferences_detailTabs_andRemovalConfirmation() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testDb =
      Room.inMemoryDatabaseBuilder(context, HumanPowerDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    val dbRepo = RoomDatabaseFoundationRepository(testDb, immediateDispatchers)
    val fileStore = LocalReferenceFileStore(context)
    val registryRepo =
      RoomReferenceRegistryRepository(
        database = testDb,
        fileStore = fileStore,
        jsonProcessor = processor,
        resolutionEngine = resolutionEngine,
        dispatchers = immediateDispatchers,
      )
    val prefsFile = File(context.filesDir, "test_ui_prefs_${System.nanoTime()}.preferences_pb")
    val prefsRepo =
      DataStorePreferencesRepository(
        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
          produceFile = { prefsFile }
        )
      )

    runBlocking {
      dbRepo.ensureInitialized("1.0")
      registryRepo.importParsedDocument(
        (processor.processUtf8String(
          readAsset(context, "references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
        ) as JsonParseOutcome.Success).document
      )
      registryRepo.importParsedDocument(
        (processor.processUtf8String(
          readAsset(context, "references/human_power_academy_master_json_v2.json")
        ) as JsonParseOutcome.Success).document
      )
    }

    val pkgFileStore = com.humanpoweracademy.core.database.storage.LocalContentPackageFileStore(context)
    val contentPkgRepo =
      com.humanpoweracademy.core.database.repository.RoomContentPackageRepository(
        database = testDb,
        fileStore = pkgFileStore,
        referenceRegistry = registryRepo,
        jsonProcessor = processor,
        resolutionEngine = resolutionEngine,
        packageParser = com.humanpoweracademy.core.content.ContentPackageParser(processor),
        dispatchers = immediateDispatchers,
      )

    val container =
      object : AppContainer {
        override val dispatchers = immediateDispatchers
        override val preferencesRepository = prefsRepo
        override val databaseRepository = dbRepo
        override val jsonProcessor = processor
        override val referenceResolutionEngine = resolutionEngine
        override val referenceRegistryRepository = registryRepo
        override val contentPackageRepository = contentPkgRepo
      }

    composeTestRule.setContent {
      MainAppShell(appContainer = container, startRoute = AppRoute.Library)
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("library_list")
      .performScrollToNode(hasTestTag("ref_summary_row"))
    composeTestRule.onNodeWithTag("ref_summary_row").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("library_list")
      .performScrollToNode(hasTestTag("ref_import_button"))
    composeTestRule.onNodeWithTag("ref_import_button").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("library_list")
      .performScrollToNode(hasTestTag("ref_card_HPA_REFERENCE_ASCENT_ARCHITECTURE_001"))
    composeTestRule
      .onNodeWithTag("ref_card_HPA_REFERENCE_ASCENT_ARCHITECTURE_001")
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("ref_tab_3").fetchSemanticsNodes().isNotEmpty()
    }

    // Inspect Original JSON tab & Versions tab, then return to Overview tab
    composeTestRule.onNodeWithTag("ref_tab_3").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ref_tab_4").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ref_tab_0").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Toggle active status inside Detail Dialog
    composeTestRule
      .onNodeWithTag("ref_toggle_active_button")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()

    // Trigger explicit removal confirmation dialog
    composeTestRule.onNodeWithTag("ref_remove_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ref_remove_confirm_button").assertIsDisplayed().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("ref_remove_confirm_button").fetchSemanticsNodes().isEmpty()
    }
    composeTestRule.waitForIdle()

    runBlocking {
      assertEquals(1, registryRepo.documentsFlow.first().size)
    }

    testDb.close()
    prefsFile.delete()
  }
}
