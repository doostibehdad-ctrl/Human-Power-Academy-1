package com.humanpoweracademy.core.database.repository

import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.entity.ApplicationSettingsEntity
import com.humanpoweracademy.core.database.entity.LocalApplicationMetadataEntity
import com.humanpoweracademy.core.database.entity.ReadingPreferenceEntity
import com.humanpoweracademy.core.database.migration.DatabaseMigrations
import com.humanpoweracademy.core.model.AppLanguage
import com.humanpoweracademy.core.model.AppThemeMode
import com.humanpoweracademy.core.model.LocalDataSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface DatabaseFoundationRepository {
  val localDataSnapshotFlow: Flow<LocalDataSnapshot>

  suspend fun ensureInitialized(appVersionName: String)

  suspend fun syncSettingsMirror(language: AppLanguage, themeMode: AppThemeMode)

  suspend fun getPersistedSettingsMirror(): ApplicationSettingsEntity?
}

class RoomDatabaseFoundationRepository(
  private val database: HumanPowerDatabase,
  private val dispatchers: DispatcherProvider,
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : DatabaseFoundationRepository {

  private val metadataDao = database.localApplicationMetadataDao()
  private val settingsDao = database.applicationSettingsDao()
  private val readingPreferenceDao = database.readingPreferenceDao()

  override val localDataSnapshotFlow: Flow<LocalDataSnapshot> =
    metadataDao.observeMetadata().map { entity ->
      if (entity == null) {
        LocalDataSnapshot(isDatabaseInitialized = false)
      } else {
        LocalDataSnapshot(
          isDatabaseInitialized = true,
          schemaVersion = entity.schemaVersion,
          architecturePhase = entity.architecturePhase,
          importedPackagesCount = entity.contentPackagesImportedCount,
          createdAtEpochMillis = entity.createdAtEpochMillis,
          lastOpenedAtEpochMillis = entity.lastOpenedAtEpochMillis,
        )
      }
    }

  override suspend fun ensureInitialized(appVersionName: String) {
    withContext(dispatchers.io) {
      val now = nowProvider()
      val existingMetadata = metadataDao.getMetadataOnce()
      if (existingMetadata == null) {
        metadataDao.upsertMetadata(
          LocalApplicationMetadataEntity(
            schemaVersion = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
            architecturePhase = "PHASE_04_EDUCATIONAL_EXPERIENCE",
            appVersionName = appVersionName,
            createdAtEpochMillis = now,
            lastOpenedAtEpochMillis = now,
            contentPackagesImportedCount = 0,
          )
        )
      } else {
        metadataDao.upsertMetadata(
          existingMetadata.copy(
            schemaVersion = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
            architecturePhase = "PHASE_04_EDUCATIONAL_EXPERIENCE",
            appVersionName = appVersionName,
            lastOpenedAtEpochMillis = now,
          )
        )
      }

      val existingSettings = settingsDao.getSettingsOnce()
      if (existingSettings == null) {
        settingsDao.upsertSettings(
          ApplicationSettingsEntity(
            languageCode = AppLanguage.PERSIAN.code,
            themeModeKey = AppThemeMode.DARK_OBSIDIAN.storageKey,
            updatedAtEpochMillis = now,
          )
        )
      }

      if (readingPreferenceDao.getReadingPreferencesOnce() == null) {
        readingPreferenceDao.upsertReadingPreferences(
          ReadingPreferenceEntity(updatedAt = now)
        )
      }
    }
  }

  override suspend fun syncSettingsMirror(language: AppLanguage, themeMode: AppThemeMode) {
    withContext(dispatchers.io) {
      settingsDao.upsertSettings(
        ApplicationSettingsEntity(
          languageCode = language.code,
          themeModeKey = themeMode.storageKey,
          updatedAtEpochMillis = nowProvider(),
        )
      )
    }
  }

  override suspend fun getPersistedSettingsMirror(): ApplicationSettingsEntity? =
    withContext(dispatchers.io) { settingsDao.getSettingsOnce() }
}
