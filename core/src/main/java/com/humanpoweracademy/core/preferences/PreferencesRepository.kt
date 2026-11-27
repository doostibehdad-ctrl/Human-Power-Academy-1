package com.humanpoweracademy.core.preferences

import com.humanpoweracademy.core.model.AppLanguage
import com.humanpoweracademy.core.model.AppThemeMode
import com.humanpoweracademy.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
  val preferencesFlow: Flow<UserPreferences>

  suspend fun setLanguage(language: AppLanguage)

  suspend fun setThemeMode(themeMode: AppThemeMode)
}
