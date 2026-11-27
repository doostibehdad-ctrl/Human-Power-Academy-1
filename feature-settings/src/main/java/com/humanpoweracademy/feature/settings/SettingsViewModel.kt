package com.humanpoweracademy.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.humanpoweracademy.core.database.repository.DatabaseFoundationRepository
import com.humanpoweracademy.core.model.AppFoundationInfo
import com.humanpoweracademy.core.model.AppLanguage
import com.humanpoweracademy.core.model.AppThemeMode
import com.humanpoweracademy.core.model.LocalDataSnapshot
import com.humanpoweracademy.core.model.UserPreferences
import com.humanpoweracademy.core.preferences.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
  val preferences: UserPreferences = UserPreferences(),
  val foundationInfo: AppFoundationInfo = AppFoundationInfo(),
  val localData: LocalDataSnapshot = LocalDataSnapshot(),
)

class SettingsViewModel(
  private val preferencesRepository: PreferencesRepository,
  private val databaseRepository: DatabaseFoundationRepository,
) : ViewModel() {

  val uiState: StateFlow<SettingsUiState> =
    combine(
        preferencesRepository.preferencesFlow,
        databaseRepository.localDataSnapshotFlow,
      ) { prefs, snapshot ->
        SettingsUiState(
          preferences = prefs,
          foundationInfo = AppFoundationInfo(),
          localData = snapshot,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
      )

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch {
      preferencesRepository.setLanguage(language)
      databaseRepository.syncSettingsMirror(
        language = language,
        themeMode = uiState.value.preferences.themeMode,
      )
    }
  }

  fun setThemeMode(themeMode: AppThemeMode) {
    viewModelScope.launch {
      preferencesRepository.setThemeMode(themeMode)
      databaseRepository.syncSettingsMirror(
        language = uiState.value.preferences.language,
        themeMode = themeMode,
      )
    }
  }

  class Factory(
    private val preferencesRepository: PreferencesRepository,
    private val databaseRepository: DatabaseFoundationRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(SettingsViewModel::class.java))
      return SettingsViewModel(preferencesRepository, databaseRepository) as T
    }
  }
}
