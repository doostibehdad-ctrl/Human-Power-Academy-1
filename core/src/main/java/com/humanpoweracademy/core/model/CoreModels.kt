package com.humanpoweracademy.core.model

data class UserPreferences(
  val language: AppLanguage = AppLanguage.PERSIAN,
  val themeMode: AppThemeMode = AppThemeMode.DARK_OBSIDIAN,
)

data class AppFoundationInfo(
  val productName: String = "HUMAN POWER ACADEMY",
  val applicationId: String = "com.humanpoweracademy.app",
  val phaseIdentifier: String = "PHASE_04_EDUCATIONAL_EXPERIENCE",
  val versionName: String = "1.0",
)

data class LocalDataSnapshot(
  val isDatabaseInitialized: Boolean = false,
  val schemaVersion: Int = 4,
  val architecturePhase: String = "PHASE_04_EDUCATIONAL_EXPERIENCE",
  val importedPackagesCount: Int = 0,
  val createdAtEpochMillis: Long = 0L,
  val lastOpenedAtEpochMillis: Long = 0L,
)
