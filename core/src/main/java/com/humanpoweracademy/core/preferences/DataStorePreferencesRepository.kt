package com.humanpoweracademy.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.humanpoweracademy.core.model.AppLanguage
import com.humanpoweracademy.core.model.AppThemeMode
import com.humanpoweracademy.core.model.UserPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

val Context.hpaPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "hpa_app_preferences"
)

class DataStorePreferencesRepository(
  private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

  private object Keys {
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val THEME_MODE = stringPreferencesKey("theme_mode")
  }

  override val preferencesFlow: Flow<UserPreferences> =
    dataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs ->
        UserPreferences(
          language = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE]),
          themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]),
        )
      }

  override suspend fun setLanguage(language: AppLanguage) {
    dataStore.edit { prefs ->
      prefs[Keys.LANGUAGE_CODE] = language.code
    }
  }

  override suspend fun setThemeMode(themeMode: AppThemeMode) {
    dataStore.edit { prefs ->
      prefs[Keys.THEME_MODE] = themeMode.storageKey
    }
  }
}
