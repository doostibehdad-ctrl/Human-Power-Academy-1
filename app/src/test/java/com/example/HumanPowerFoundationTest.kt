package com.example

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.di.AppContainer
import com.example.ui.MainAppShell
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.repository.RoomDatabaseFoundationRepository
import com.humanpoweracademy.core.model.AppLanguage
import com.humanpoweracademy.core.model.AppThemeMode
import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.navigation.AppRoute
import com.humanpoweracademy.core.preferences.DataStorePreferencesRepository
import com.humanpoweracademy.core.ui.theme.HumanPowerTheme
import com.humanpoweracademy.core.ui.tokens.HpaPalette
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HumanPowerMainActivityStartupTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun mainActivity_startsOnSplash_andTransitionsToHome() {
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(1_500L)
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodes(hasTestTag("screen_home")).fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("screen_home").assertIsDisplayed()
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HumanPowerFoundationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun navigation_opensAllPrimaryTabs_sevenAscentStages_andSettings() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val testDb =
      Room.inMemoryDatabaseBuilder(context, HumanPowerDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    val testDispatchers =
      object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Main
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
      }
    val dbRepo = RoomDatabaseFoundationRepository(testDb, testDispatchers)
    val dataStoreFile = File(context.filesDir, "test_nav_prefs_${System.nanoTime()}.preferences_pb")
    val prefsRepo =
      DataStorePreferencesRepository(
        PreferenceDataStoreFactory.create(produceFile = { dataStoreFile })
      )

    val jsonProcessor = com.humanpoweracademy.core.reference.JsonDocumentProcessor()
    val resolutionEngine = com.humanpoweracademy.core.reference.ReferenceResolutionEngine()
    val fileStore = com.humanpoweracademy.core.database.storage.LocalReferenceFileStore(context)
    val registryRepo =
      com.humanpoweracademy.core.database.repository.RoomReferenceRegistryRepository(
        database = testDb,
        fileStore = fileStore,
        jsonProcessor = jsonProcessor,
        resolutionEngine = resolutionEngine,
        dispatchers = testDispatchers,
      )

    val pkgFileStore = com.humanpoweracademy.core.database.storage.LocalContentPackageFileStore(context)
    val contentPackageRepo =
      com.humanpoweracademy.core.database.repository.RoomContentPackageRepository(
        database = testDb,
        fileStore = pkgFileStore,
        referenceRegistry = registryRepo,
        jsonProcessor = jsonProcessor,
        resolutionEngine = resolutionEngine,
        packageParser = com.humanpoweracademy.core.content.ContentPackageParser(jsonProcessor),
        dispatchers = testDispatchers,
      )

    kotlinx.coroutines.runBlocking { dbRepo.ensureInitialized("1.0") }

    val container =
      object : AppContainer {
        override val dispatchers: DispatcherProvider = testDispatchers
        override val preferencesRepository = prefsRepo
        override val databaseRepository = dbRepo
        override val jsonProcessor = jsonProcessor
        override val referenceResolutionEngine = resolutionEngine
        override val referenceRegistryRepository = registryRepo
        override val contentPackageRepository = contentPackageRepo
      }

    composeTestRule.setContent {
      MainAppShell(appContainer = container, startRoute = AppRoute.Home)
    }
    composeTestRule.waitForIdle()

    // Home
    composeTestRule.onNodeWithTag("screen_home").assertIsDisplayed()

    // Ascent & 7 stages
    composeTestRule.onNodeWithTag("nav_tab_ascent").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_ascent").assertIsDisplayed()
    AscentStage.entries.forEach { stage ->
      composeTestRule
        .onNodeWithTag("ascent_stages_list")
        .performScrollToNode(hasTestTag("ascent_stage_${stage.stableId}"))
      composeTestRule.onNodeWithTag("ascent_stage_${stage.stableId}").assertIsDisplayed()
    }

    // Library
    composeTestRule.onNodeWithTag("nav_tab_library").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_library").assertIsDisplayed()

    // Practice
    composeTestRule.onNodeWithTag("nav_tab_practice").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_practice").assertIsDisplayed()

    // Progress
    composeTestRule.onNodeWithTag("nav_tab_progress").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_progress").assertIsDisplayed()

    // Settings & Back navigation
    composeTestRule.onNodeWithTag("top_bar_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_settings").assertIsDisplayed()

    composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("screen_progress").assertIsDisplayed()

    testDb.close()
    dataStoreFile.delete()
  }

  @Test
  fun rtlLayout_and_themeRendering_followSelectedPreferences() {
    var persianDirection: LayoutDirection? = null
    var englishDirection: LayoutDirection? = null
    var darkBgColor: androidx.compose.ui.graphics.Color? = null
    var lightBgColor: androidx.compose.ui.graphics.Color? = null

    composeTestRule.setContent {
      HumanPowerTheme(
        themeMode = AppThemeMode.DARK_OBSIDIAN,
        language = AppLanguage.PERSIAN,
      ) {
        persianDirection = LocalLayoutDirection.current
        darkBgColor = MaterialTheme.colorScheme.background
      }
      HumanPowerTheme(
        themeMode = AppThemeMode.LIGHT_EDITORIAL,
        language = AppLanguage.ENGLISH,
      ) {
        englishDirection = LocalLayoutDirection.current
        lightBgColor = MaterialTheme.colorScheme.background
      }
    }
    composeTestRule.waitForIdle()

    assertEquals(LayoutDirection.Rtl, persianDirection)
    assertEquals(LayoutDirection.Ltr, englishDirection)
    assertEquals(HpaPalette.ObsidianBlack, darkBgColor)
    assertEquals(HpaPalette.AlabasterPaper, lightBgColor)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun settingsPersistence_survivesRepositoryRecreation() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefsFile = File(context.filesDir, "test_persist_${System.nanoTime()}.preferences_pb")

    val job1 = kotlinx.coroutines.Job()
    val scope1 = kotlinx.coroutines.CoroutineScope(StandardTestDispatcher(testScheduler) + job1)
    val ds1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { prefsFile })
    val repo1 = DataStorePreferencesRepository(ds1)
    repo1.setLanguage(AppLanguage.ENGLISH)
    repo1.setThemeMode(AppThemeMode.DARK_GRAPHITE)
    job1.cancel()
    job1.join()

    val job2 = kotlinx.coroutines.Job()
    val scope2 = kotlinx.coroutines.CoroutineScope(StandardTestDispatcher(testScheduler) + job2)
    val ds2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { prefsFile })
    val repo2 = DataStorePreferencesRepository(ds2)
    val loaded = repo2.preferencesFlow.first()

    assertEquals(AppLanguage.ENGLISH, loaded.language)
    assertEquals(AppThemeMode.DARK_GRAPHITE, loaded.themeMode)

    job2.cancel()
    job2.join()
    prefsFile.delete()
  }

  @Test
  fun roomDatabase_initializesNonDestructively_andPreservesExistingRecords() =
    kotlinx.coroutines.runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val db =
        Room.inMemoryDatabaseBuilder(context, HumanPowerDatabase::class.java)
          .allowMainThreadQueries()
          .build()

      var currentTime = 1_000_000L
      val testDispatchers =
        object : DispatcherProvider {
          override val main: CoroutineDispatcher = Dispatchers.Main
          override val io: CoroutineDispatcher = Dispatchers.Unconfined
          override val default: CoroutineDispatcher = Dispatchers.Unconfined
        }
      val repo =
        RoomDatabaseFoundationRepository(
          database = db,
          dispatchers = testDispatchers,
          nowProvider = { currentTime },
        )

      // First startup initialization
      repo.ensureInitialized("1.0")
      val firstSnapshot = repo.localDataSnapshotFlow.first()
      assertTrue(firstSnapshot.isDatabaseInitialized)
      assertEquals(3, firstSnapshot.schemaVersion)
      assertEquals("PHASE_03_CONTENT_MANAGEMENT", firstSnapshot.architecturePhase)
      assertEquals(0, firstSnapshot.importedPackagesCount)
      assertEquals(1_000_000L, firstSnapshot.createdAtEpochMillis)

      // Persist settings change
      repo.syncSettingsMirror(AppLanguage.ENGLISH, AppThemeMode.DARK_GRAPHITE)

      // Second startup must NOT reset createdAt or wipe settings
      currentTime = 2_500_000L
      repo.ensureInitialized("1.0")
      val secondSnapshot = repo.localDataSnapshotFlow.first()
      assertEquals(1_000_000L, secondSnapshot.createdAtEpochMillis)
      assertEquals(2_500_000L, secondSnapshot.lastOpenedAtEpochMillis)

      val settingsMirror = repo.getPersistedSettingsMirror()
      assertNotNull(settingsMirror)
      assertEquals("en", settingsMirror?.languageCode)
      assertEquals("graphite_dark", settingsMirror?.themeModeKey)

      db.close()
    }
}
