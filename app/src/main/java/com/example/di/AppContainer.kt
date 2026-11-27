package com.example.di

import android.content.Context
import com.humanpoweracademy.core.ascent.AscentStructureMapper
import com.humanpoweracademy.core.content.ContentPackageParser
import com.humanpoweracademy.core.coroutines.DefaultDispatcherProvider
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.DatabaseFactory
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.repository.ContentPackageRepository
import com.humanpoweracademy.core.database.repository.DatabaseFoundationRepository
import com.humanpoweracademy.core.database.repository.ReferenceRegistryRepository
import com.humanpoweracademy.core.database.repository.RoomContentPackageRepository
import com.humanpoweracademy.core.database.repository.RoomDatabaseFoundationRepository
import com.humanpoweracademy.core.database.repository.RoomReferenceRegistryRepository
import com.humanpoweracademy.core.database.storage.LocalContentPackageFileStore
import com.humanpoweracademy.core.database.storage.LocalReferenceFileStore
import com.humanpoweracademy.core.preferences.DataStorePreferencesRepository
import com.humanpoweracademy.core.preferences.PreferencesRepository
import com.humanpoweracademy.core.preferences.hpaPreferencesDataStore
import com.humanpoweracademy.core.reference.JsonDocumentProcessor
import com.humanpoweracademy.core.reference.ReferenceResolutionEngine

interface AppContainer {
  val dispatchers: DispatcherProvider
  val preferencesRepository: PreferencesRepository
  val databaseRepository: DatabaseFoundationRepository
  val jsonProcessor: JsonDocumentProcessor
  val referenceResolutionEngine: ReferenceResolutionEngine
  val referenceRegistryRepository: ReferenceRegistryRepository
  val contentPackageRepository: ContentPackageRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
  private val appContext = context.applicationContext

  override val dispatchers: DispatcherProvider = DefaultDispatcherProvider()

  override val preferencesRepository: PreferencesRepository by lazy {
    DataStorePreferencesRepository(appContext.hpaPreferencesDataStore)
  }

  private val database: HumanPowerDatabase by lazy {
    DatabaseFactory.create(appContext)
  }

  override val databaseRepository: DatabaseFoundationRepository by lazy {
    RoomDatabaseFoundationRepository(
      database = database,
      dispatchers = dispatchers,
    )
  }

  override val jsonProcessor: JsonDocumentProcessor by lazy {
    JsonDocumentProcessor()
  }

  override val referenceResolutionEngine: ReferenceResolutionEngine by lazy {
    ReferenceResolutionEngine(AscentStructureMapper())
  }

  private val localReferenceFileStore: LocalReferenceFileStore by lazy {
    LocalReferenceFileStore(appContext)
  }

  private val localContentPackageFileStore: LocalContentPackageFileStore by lazy {
    LocalContentPackageFileStore(appContext)
  }

  private val contentPackageParser: ContentPackageParser by lazy {
    ContentPackageParser(jsonProcessor)
  }

  override val referenceRegistryRepository: ReferenceRegistryRepository by lazy {
    RoomReferenceRegistryRepository(
      database = database,
      fileStore = localReferenceFileStore,
      jsonProcessor = jsonProcessor,
      resolutionEngine = referenceResolutionEngine,
      dispatchers = dispatchers,
    )
  }

  override val contentPackageRepository: ContentPackageRepository by lazy {
    RoomContentPackageRepository(
      database = database,
      fileStore = localContentPackageFileStore,
      referenceRegistry = referenceRegistryRepository,
      jsonProcessor = jsonProcessor,
      resolutionEngine = referenceResolutionEngine,
      packageParser = contentPackageParser,
      dispatchers = dispatchers,
    )
  }
}
