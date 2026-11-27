package com.humanpoweracademy.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.humanpoweracademy.core.database.entity.ReadingPreferenceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingPreferenceDao {
  @Query("SELECT * FROM reading_preferences WHERE id = 1 LIMIT 1")
  fun observeReadingPreferences(): Flow<ReadingPreferenceEntity?>

  @Query("SELECT * FROM reading_preferences WHERE id = 1 LIMIT 1")
  suspend fun getReadingPreferencesOnce(): ReadingPreferenceEntity?

  @Upsert
  suspend fun upsertReadingPreferences(entity: ReadingPreferenceEntity)
}
