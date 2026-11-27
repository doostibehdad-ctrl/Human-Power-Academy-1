package com.example

import android.app.Application
import com.example.di.AppContainer
import com.example.di.DefaultAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HumanPowerApplication : Application() {
  lateinit var container: AppContainer
    private set

  private lateinit var applicationScope: CoroutineScope

  override fun onCreate() {
    super.onCreate()
    container = DefaultAppContainer(this)
    applicationScope = CoroutineScope(SupervisorJob() + container.dispatchers.io)
    applicationScope.launch {
      container.databaseRepository.ensureInitialized(appVersionName = BuildConfig.VERSION_NAME)
      container.referenceRegistryRepository.seedInitialReferencesIfNeeded {
        listOf(
          assets
            .open("references/HUMAN_POWER_ACADEMY_REFERENCE_ARCHITECTURE.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() },
          assets
            .open("references/human_power_academy_master_json_v2.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() },
        )
      }
    }
  }
}
